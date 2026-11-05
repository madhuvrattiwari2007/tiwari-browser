package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Dynamic row-action families (tabs selection/menu, downloads rows) through the secure action
 *  map: ask-then-confirm semantics, private-segment gating, callback wiring, real prefs state.
 *  Host-only (Robolectric); not device proof. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class RowActionsTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private val pr get() = c.getSharedPreferences("tiwari", 0)
    private fun act(p: InternalPages.Page, k: String, v: String = "") = InternalDocs.actSecure(c, p, k, v)

    class FakeTabsHost(private val privOk: Boolean = true) : InternalDocs.TabsHost {
        val tabs = mutableListOf(
            InternalDocs.TabsHost.T(1, "One", "https://one.example/", "one.example", true, false, false, 0, ""),
            InternalDocs.TabsHost.T(2, "Two", "https://two.example/", "two.example", false, false, false, 0, ""),
            InternalDocs.TabsHost.T(3, "Three", "https://three.example/", "three.example", false, false, true, 0, ""))
        val opened = ArrayList<Int>(); val closedMany = ArrayList<List<Int>>(); val pinned = ArrayList<Pair<List<Int>, Boolean>>()
        val grouped = ArrayList<Triple<List<Int>, String, Boolean>>(); val bookmarked = ArrayList<List<Int>>(); var shared = 0
        val tabDone = ArrayList<Pair<Int, String>>()
        override fun tabs() = tabs
        override fun thumb(h: Int): String? = null
        override fun privAllowed() = privOk
        override fun open(h: Int) { opened.add(h) }
        override fun close(h: Int) { closedMany.add(listOf(h)) }
        override fun pin(h: Int) {}
        override fun newTab(priv: Boolean) {}
        override fun closeMany(hs: List<Int>) { closedMany.add(hs) }
        override fun setPinned(hs: List<Int>, p: Boolean) { pinned.add(hs to p) }
        override fun groupNew(hs: List<Int>, name: String, priv: Boolean) { grouped.add(Triple(hs, name, priv)) }
        override fun groupAdd(hs: List<Int>, gid: String) {}
        override fun groups(priv: Boolean) = emptyList<Pair<String, String>>()
        override fun closeAll(priv: Boolean) {}
        override fun dupCount(priv: Boolean) = 0
        override fun closeDupes(priv: Boolean) {}
        override fun canSort(site: Boolean, priv: Boolean) = false
        override fun sort(site: Boolean, priv: Boolean) {}
        override fun siteGroupCount() = 0 to 0
        override fun groupBySite() {}
        override fun closedCount() = 0
        override fun reopenClosed() {}
        override fun curInKind(priv: Boolean) = false
        override fun groupWithCurrent(name: String, priv: Boolean) {}
        override fun bookmarkTabs(hs: List<Int>) { bookmarked.add(hs) }
        override fun shareTabs(hs: List<Int>): Boolean { shared++; return true }
        override fun bookmarkAllCount() = 0
        override fun bookmarkAll() {}
        override fun linkCount() = 0
        override fun copyLinks() {}
        override fun shareLinks() {}
        override fun canSaveSession() = false
        override fun saveSession(name: String) = false
        override fun sessionCount() = 0
        override fun tabMenu(h: Int) = listOf(Triple("reload", "Reload", false), Triple("closeothers", "Close others", true))
        override fun tabDo(h: Int, id: String) { tabDone.add(h to id) }
        override fun authPrivate(done: () -> Unit) { if (privOk) done() }
        override fun columns() = 1
        override fun renameGroup(gid: String, name: String) {}
        override fun recolorGroup(gid: String) {}
        override fun ungroup(gid: String) {}
        override fun staleCount(age: Int) = 0
        override fun closeStale(age: Int) {}
        override fun clearHistoryAsk() {}
        override fun openAddr(addr: String) {}
    }
    private lateinit var host: FakeTabsHost

    @Before fun setUp() { L.ctx = c; host = FakeTabsHost(); InternalDocs.tabsHost = host }
    @After fun tearDown() {
        InternalDocs.clearDraft(); InternalDocs.wipeSecure(); InternalDocs.tabsHost = null
        InternalDocs.dlAction = null; InternalDocs.dlStates = null; InternalDocs.dlFolder = null; InternalDocs.copyLink = null
        pr.edit().remove("dl_log").remove("dl_sort").apply()
    }

    private val T = InternalPages.Page.TABS; private val D = InternalPages.Page.DOWNLOADS
    private fun selectAllNormal() { assertTrue(act(T, "tabs.select")); assertTrue(act(T, "tabs.sel.all")) }

    @Test fun tabOpenOpensDirectlyOutsideSelectionMode() {
        assertTrue(act(T, "tab.open.1")); assertEquals(listOf(1), host.opened)
    }

    @Test fun selectionModeTogglesInsteadOfOpening() {
        assertTrue(act(T, "tabs.select"))
        assertTrue(act(T, "tab.open.2")); assertTrue(act(T, "tab.open.1"))
        assertTrue("no navigation while selecting", host.opened.isEmpty())
    }

    @Test fun closeSelectedAsksFirstThenClosesExactlyTheSelection() {
        selectAllNormal()
        assertTrue(act(T, "tabs.sel.close.ask")); assertTrue(host.closedMany.isEmpty())
        assertTrue(act(T, "tabs.sel.close.ok"))
        assertEquals(listOf(listOf(1, 2)), host.closedMany)   // normal segment only; the private tab is not in it
    }

    @Test fun invertSelectionCoversTheRest() {
        assertTrue(act(T, "tabs.select")); assertTrue(act(T, "tab.open.1"))
        assertTrue(act(T, "tabs.sel.inv"))
        assertTrue(act(T, "tabs.sel.close.ask")); assertTrue(act(T, "tabs.sel.close.ok"))
        assertEquals(listOf(listOf(2)), host.closedMany)
    }

    @Test fun pinSelectedPinsTheWholeSelection() {
        selectAllNormal(); assertTrue(act(T, "tabs.sel.pin"))
        assertEquals(listOf(listOf(1, 2) to true), host.pinned)
    }

    @Test fun groupNewTrimsTheNameAndPassesTheSegment() {
        selectAllNormal(); assertTrue(act(T, "tabs.sel.gnew", "  My Group  "))
        assertEquals(listOf(Triple(listOf(1, 2), "My Group", false)), host.grouped)
    }

    @Test fun privateSegmentBookmarkSelectedRequiresConfirm() {
        assertTrue(act(T, "tabs.seg.1")); selectAllNormal()   // select-all inside the private segment
        assertTrue(act(T, "tabs.sel.bm")); assertTrue("private bookmark-all must not run without the warning confirm", host.bookmarked.isEmpty())
        assertTrue(act(T, "tabs.sel.bm.ok")); assertEquals(listOf(listOf(3)), host.bookmarked)
    }

    @Test fun normalSegmentBookmarkSelectedRunsImmediately() {
        selectAllNormal(); assertTrue(act(T, "tabs.sel.bm"))
        assertEquals(listOf(listOf(1, 2)), host.bookmarked)
    }

    @Test fun privateSegmentShareSelectedRequiresConfirm() {
        assertTrue(act(T, "tabs.seg.1")); selectAllNormal()
        assertTrue(act(T, "tabs.sel.share")); assertEquals(0, host.shared)
        assertTrue(act(T, "tabs.sel.share.ok")); assertEquals(1, host.shared)
    }

    @Test fun dangerousTabMenuItemAsksFirst() {
        assertTrue(act(T, "tab.menu.1"))
        assertTrue(act(T, "tabs.tm.1.reload")); assertEquals(listOf(1 to "reload"), host.tabDone)
        assertTrue(act(T, "tab.menu.1")); assertTrue(act(T, "tabs.tm.1.closeothers.ask"))
        assertEquals("danger item must not run on ask", 1, host.tabDone.size)
        assertTrue(act(T, "tabs.tm.1.closeothers.ok")); assertEquals(listOf(1 to "reload", 1 to "closeothers"), host.tabDone)
    }

    private fun seedDl() = pr.edit().putString("dl_log", DownloadLog.encode(listOf(
        DownloadLog.Entry(11L, "a.pdf", 1000L), DownloadLog.Entry(22L, "b.png", 2000L)))).apply()

    @Test fun downloadsClearListAsksFirstThenDropsThePref() {
        seedDl()
        assertTrue(act(D, "dl.clear.ask")); assertNotNull(pr.getString("dl_log", null))
        assertTrue(act(D, "dl.clear.ok")); assertNull(pr.getString("dl_log", null))
    }

    @Test fun downloadsRemoveFromListTouchesNoFile() {
        seedDl(); var calls = 0; InternalDocs.dlAction = { _, _ -> calls++; true }
        assertTrue(act(D, "dl.rm.11"))
        assertEquals(0, calls)
        assertEquals(listOf(22L), DownloadLog.decode(pr.getString("dl_log", null)).map { it.id })
    }

    @Test fun downloadsDeleteFileAsksFirstThenCallsTheAction() {
        seedDl()
        InternalDocs.dlStates = { es -> es.map { InternalDocs.Dl(it, android.app.DownloadManager.STATUS_SUCCESSFUL, 10, 10, "https://x.example/" + it.name) } }
        var got: Pair<String, Long>? = null; InternalDocs.dlAction = { op, id -> got = op to id; true }
        assertTrue(act(D, "dl.del.11.ask")); assertNull(got)
        assertTrue(act(D, "dl.del.11.ok")); assertEquals("delete" to 11L, got)
    }

    @Test fun downloadsRowCallbacksUseTheEntryIds() {
        seedDl()
        InternalDocs.dlStates = { es -> es.map { InternalDocs.Dl(it, if (it.id == 11L) android.app.DownloadManager.STATUS_SUCCESSFUL else android.app.DownloadManager.STATUS_FAILED, 10, 10, "https://x.example/" + it.name) } }
        val ops = ArrayList<Pair<String, Long>>(); InternalDocs.dlAction = { op, id -> ops.add(op to id); true }
        var copied: String? = null; InternalDocs.copyLink = { copied = it }
        assertTrue(act(D, "dl.open.11")); assertTrue(act(D, "dl.share.11")); assertTrue(act(D, "dl.retry.22")); assertTrue(act(D, "dl.copy.11"))
        assertEquals(listOf("open" to 11L, "share" to 11L, "retry" to 22L), ops)
        assertEquals("https://x.example/a.pdf", copied)
    }
}
