package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Dynamic row families, round 3: privacy delete flow (selection + confirm gates), blocklist
 *  extras, flags, passgen options, closed-tab rows, bookmark folder rename/delete, row
 *  copy/new-tab/share/private-open, address retarget. Host-only (Robolectric); not device proof. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class RowActions3Test {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private val pr get() = c.getSharedPreferences("tiwari", 0)
    private fun act(p: InternalPages.Page, k: String, v: String = "") = InternalDocs.actSecure(c, p, k, v)
    private fun actP(p: InternalPages.Page, k: String, v: String = "") = InternalDocs.act(c, p, k, v)
    private fun e(t: String, u: String, x: String = "") = Bookmarks.Entry(t, u, x)

    @Before fun setUp() { L.ctx = c }
    @After fun tearDown() {
        InternalDocs.clearDraft(); InternalDocs.wipeSecure()
        InternalDocs.openUrl = null; InternalDocs.sessionOpen = null; InternalDocs.copyLink = null
        InternalDocs.shareText = null; InternalDocs.openPriv = null; InternalDocs.copySecret = null
        InternalDocs.closedReopen = null
        LocalHistory.clear(c); ClosedTabs.clear()
        val ed = pr.edit(); pr.all.keys.filter { it.startsWith("xf_") }.forEach { ed.remove(it) }
        ed.remove("atExtra").remove("bookmarks").remove("bm_pins").apply()
    }

    @Test fun privacyDeleteFlowNeedsSelectionAndConfirm() {
        LocalHistory.add(c, "https://a.example/", "A"); LocalHistory.drain()
        assertTrue(act(InternalPages.Page.PRIVACY, "priv.del.ask"))
        assertTrue(act(InternalPages.Page.PRIVACY, "priv.del.ok")); assertEquals("nothing selected = nothing deleted", 1, LocalHistory.all(c).size)
        assertTrue(act(InternalPages.Page.PRIVACY, "priv.del0", "1"))
        assertTrue(act(InternalPages.Page.PRIVACY, "priv.del.ask")); assertEquals(1, LocalHistory.all(c).size)
        assertTrue(act(InternalPages.Page.PRIVACY, "priv.del.ok")); assertTrue(LocalHistory.all(c).isEmpty())
    }

    @Test fun blocklistExtraTogglesRoundTrip() {
        val bit = Cfg.AT_EXTRA[0]
        assertFalse(Cfg.extraOn(c, bit))
        assertTrue(act(InternalPages.Page.PRIVACY, "priv.ex$bit", "1")); assertTrue(Cfg.extraOn(c, bit))
        assertTrue(act(InternalPages.Page.PRIVACY, "priv.ex$bit", "0")); assertFalse(Cfg.extraOn(c, bit))
    }

    @Test fun flagsToggleRoundTripsThroughPrefs() {
        assertTrue(Flags.on(c, Flags.READER))
        assertTrue(actP(InternalPages.Page.FLAGS, "flag.reader", "0")); assertFalse(Flags.on(c, Flags.READER))
        assertTrue(actP(InternalPages.Page.FLAGS, "flag.reader", "1")); assertTrue(Flags.on(c, Flags.READER))
    }

    @Test fun passgenOptionChangesTheGeneratedCharset() {
        for (i in 0..3) assertTrue(act(InternalPages.Page.PASSGEN, "pg.opt.$i", "1"))   // isolation: pools are global; another class may have left them off
        var p1: String? = null; InternalDocs.copySecret = { p1 = it }
        assertTrue(act(InternalPages.Page.PASSGEN, "pg.copy")); assertNotNull(p1)
        assertTrue(act(InternalPages.Page.PASSGEN, "pg.opt.1", "0"))   // uppercase off
        assertTrue(act(InternalPages.Page.PASSGEN, "pg.gen"))
        var p2: String? = null; InternalDocs.copySecret = { p2 = it }
        assertTrue(act(InternalPages.Page.PASSGEN, "pg.copy")); assertNotNull(p2)
        assertTrue("no uppercase after disabling the uppercase pool", p2!!.none { it in 'A'..'Z' })
        assertEquals(p1!!.length, p2!!.length)
    }

    @Test fun passgenLengthChoiceIsRespected() {
        for (i in 0..3) assertTrue(act(InternalPages.Page.PASSGEN, "pg.opt.$i", "1"))   // isolation: pools are global; another class may have left them off
        assertTrue(act(InternalPages.Page.PASSGEN, "pg.len", "0"))     // first choice = MIN
        assertTrue(act(InternalPages.Page.PASSGEN, "pg.gen"))
        var p: String? = null; InternalDocs.copySecret = { p = it }
        assertTrue(act(InternalPages.Page.PASSGEN, "pg.copy")); assertEquals(PasswordGen.MIN, p!!.length)
    }

    @Test fun closedRowReopensWithItsIndexAndUrl() {
        ClosedTabs.current = listOf(ClosedTabs.Entry("T1", "https://t1.example/"), ClosedTabs.Entry("T2", "https://t2.example/"))
        var got: Pair<Int, String>? = null; InternalDocs.closedReopen = { i, u -> got = i to u }
        assertTrue(act(InternalPages.Page.CLOSED, "closed.1")); assertEquals(1 to "https://t2.example/", got)
    }

    @Test fun bookmarkFolderRenameAndDeleteAskFirst() {
        BookmarkStore.put(pr, "bookmarks", listOf(e("A", "https://a.example/", "{\"f\":\"Work\"}"), e("B", "https://b.example/", "{\"f\":\"Work\"}"), e("C", "https://c.example/")))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.fr.0"))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.fr.0.go", "Play"))
        assertEquals(setOf("Play"), Bookmarks.decode(pr.getString("bookmarks", null)).mapNotNull { it.folder.ifEmpty { null } }.toSet())
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.fd.0.ask")); assertEquals(setOf("Play"), Bookmarks.decode(pr.getString("bookmarks", null)).map { it.folder }.toSet() - "")
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.fd.0.ok"))
        val after = Bookmarks.decode(pr.getString("bookmarks", null))
        assertEquals("folder delete dissolves the folder, it must not delete bookmarks", 3, after.size)
        assertTrue(after.all { it.folder.isEmpty() })
    }

    @Test fun bookmarkRowCopyAndNewTab() {
        BookmarkStore.put(pr, "bookmarks", listOf(e("A", "https://a.example/")))
        var copied: String? = null; var tabbed: List<String>? = null
        InternalDocs.copyLink = { copied = it }; InternalDocs.sessionOpen = { tabbed = it }
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.more.0"))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.cp.0")); assertEquals("https://a.example/", copied)
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.nt.0")); assertEquals(listOf("https://a.example/"), tabbed)
    }

    @Test fun bookmarkRowShareAndPrivateOpenInNormalMode() {
        BookmarkStore.put(pr, "bookmarks", listOf(e("A", "https://a.example/")))
        var shared: String? = null; var priv: String? = null
        InternalDocs.shareText = { shared = it }; InternalDocs.openPriv = { priv = it }
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.more.0"))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.sh.0")); assertEquals("https://a.example/", shared)
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.pt.0")); assertEquals("https://a.example/", priv)
    }

    @Test fun bookmarkAddressEditRetargetsAndRejectsInvalid() {
        BookmarkStore.put(pr, "bookmarks", listOf(e("A", "https://a.example/")))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.more.0"))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.ad.0"))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.ad.0.go", "not a url"))
        assertEquals("invalid address rejected", "https://a.example/", Bookmarks.decode(pr.getString("bookmarks", null))[0].url)
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.ad.0"))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.ad.0.go", "https://new.example/x"))
        assertEquals("https://new.example/x", Bookmarks.decode(pr.getString("bookmarks", null))[0].url)
        assertEquals("A", Bookmarks.decode(pr.getString("bookmarks", null))[0].title)
    }
}
