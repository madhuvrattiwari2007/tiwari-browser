package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Bulk/destructive page actions through the secure action map: ask-then-confirm semantics
 *  (nothing destructive before the confirm), real store state, callback wiring. Host-only
 *  (Robolectric, secure path); not device proof. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class BulkActionsTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private val pr get() = c.getSharedPreferences("tiwari", 0)
    private fun e(t: String, u: String) = Bookmarks.Entry(t, u)
    private fun act(p: InternalPages.Page, k: String, v: String = "") = InternalDocs.actSecure(c, p, k, v)

    @Before fun setUp() { L.ctx = c }
    @After fun tearDown() {
        InternalDocs.clearDraft(); InternalDocs.wipeSecure()
        InternalDocs.sessionOpen = null; InternalDocs.copyLinks = null; InternalDocs.exportCsv = null
        InternalDocs.bmExportFile = null; InternalDocs.closedReopenAll = null; InternalDocs.openUrl = null
        ClosedTabs.clear(); pr.edit().remove("bookmarks").remove("readlater").apply()
        OfflineStore(java.io.File(c.filesDir, "offline")).clear()
    }

    @Test fun bookmarksOpenAllAsksFirstThenOpensAll() {
        BookmarkStore.put(pr, "bookmarks", listOf(e("A", "https://a.example/"), e("B", "https://b.example/"), e("C", "https://c.example/")))
        var opened: List<String>? = null; InternalDocs.sessionOpen = { opened = it }
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.all.ask"))
        assertNull("nothing opens before the confirm", opened)
        assertEquals(3, Bookmarks.decode(pr.getString("bookmarks", null)).size)
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.all.ok"))
        assertEquals(listOf("https://a.example/", "https://b.example/", "https://c.example/"), opened)
    }

    @Test fun bookmarksDedupeAsksFirstThenRewritesStore() {
        BookmarkStore.put(pr, "bookmarks", listOf(e("A", "https://a.example/"), e("A2", "https://A.example"), e("B", "https://b.example/")))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.dup.ask"))
        assertEquals("ask alone must not delete", 3, Bookmarks.decode(pr.getString("bookmarks", null)).size)
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.dup.ok"))
        val left = Bookmarks.decode(pr.getString("bookmarks", null))
        assertEquals(2, left.size); assertEquals(listOf("A", "B"), left.map { it.title })
    }

    @Test fun bookmarksDeleteFoundRemovesOnlyTheFilteredMatches() {
        BookmarkStore.put(pr, "bookmarks", listOf(e("Kotlin tutorial", "https://k1.example/"), e("Kotlin docs", "https://k2.example/"), e("Rust", "https://r.example/")))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.q", "kotlin"))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.delfound.ask"))
        assertEquals(3, Bookmarks.decode(pr.getString("bookmarks", null)).size)
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.delfound.ok"))
        val left = Bookmarks.decode(pr.getString("bookmarks", null))
        assertEquals(listOf("Rust"), left.map { it.title })
    }

    @Test fun bookmarksCopyAllYieldsLinksOnly() {
        BookmarkStore.put(pr, "bookmarks", listOf(e("A", "https://a.example/"), e("B", "https://b.example/")))
        var got: List<String>? = null; InternalDocs.copyLinks = { got = it }
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.copyall"))
        assertEquals(listOf("https://a.example/", "https://b.example/"), got)
    }

    @Test fun readLaterOpenAllAsksFirstThenOpensAll() {
        BookmarkStore.put(pr, "readlater", listOf(e("R1", "https://r1.example/"), e("R2", "https://r2.example/")))
        var opened: List<String>? = null; InternalDocs.sessionOpen = { opened = it }
        assertTrue(act(InternalPages.Page.READ_LATER, "rl.all.ask"))
        assertNull(opened)
        assertTrue(act(InternalPages.Page.READ_LATER, "rl.all.ok"))
        assertEquals(listOf("https://r1.example/", "https://r2.example/"), opened)
    }

    @Test fun closedAllReopensThroughTheCallback() {
        ClosedTabs.current = listOf(ClosedTabs.Entry("T1", "https://t1.example/"), ClosedTabs.Entry("T2", "https://t2.example/"))
        var n = 0; InternalDocs.closedReopenAll = { n++ }
        assertTrue(act(InternalPages.Page.CLOSED, "closed.all"))
        assertEquals(1, n)
        assertEquals("the list itself is the callback's job to consume; test only the wiring", 2, ClosedTabs.current.size)
    }

    @Test fun offlineDeleteAllAsksFirstThenClearsRealFiles() {
        val st = OfflineStore(java.io.File(c.filesDir, "offline"))
        assertEquals(OfflineStore.Result.SAVED, st.save("https://a.example/", "A", "SAMPLE-fixture-not-real body a", false, false, 1000L))
        assertEquals(OfflineStore.Result.SAVED, st.save("https://b.example/", "B", "SAMPLE-fixture-not-real body b", false, false, 1001L))
        assertEquals(2, st.list().items.size)
        assertTrue(act(InternalPages.Page.OFFLINE, "off.all.ask"))
        assertEquals("ask alone must not delete", 2, OfflineStore(java.io.File(c.filesDir, "offline")).list().items.size)
        assertTrue(act(InternalPages.Page.OFFLINE, "off.all.ok"))
        assertEquals(0, OfflineStore(java.io.File(c.filesDir, "offline")).list().items.size)
    }

    @Test fun offlineLeftoverDeleteKeepsIndexedItems() {
        val dir = java.io.File(c.filesDir, "offline"); val st = OfflineStore(dir)
        assertEquals(OfflineStore.Result.SAVED, st.save("https://a.example/", "A", "SAMPLE-fixture-not-real body", false, false, 1000L))
        val orphan = java.io.File(dir, "0123456789abcdef-999.txt"); orphan.writeText("SAMPLE-fixture-not-real orphan")
        assertTrue(act(InternalPages.Page.OFFLINE, "off.left.ask"))
        assertTrue("ask alone must not delete", orphan.exists())
        assertTrue(act(InternalPages.Page.OFFLINE, "off.left.ok"))
        assertFalse(orphan.exists())
        assertEquals(1, OfflineStore(dir).list().items.size)
    }

    @Test fun historyExportGoesThroughTheCallback() {
        var n = 0; InternalDocs.exportCsv = { n++ }
        assertTrue(act(InternalPages.Page.HISTORY, "hist.export"))
        assertEquals(1, n)
    }
}
