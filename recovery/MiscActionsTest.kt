package com.tiwari.browser

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** Remaining literal keys qualified behaviorally: prefs round-trips, callback wiring, ask-then-
 *  confirm pairs, clipboard/intent effects, real store state. Host-only (Robolectric); not device
 *  proof. Secure pages go through actSecure, plain settings pages through act. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class MiscActionsTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private val pr get() = c.getSharedPreferences("tiwari", 0)
    private fun actS(p: InternalPages.Page, k: String, v: String = "") = InternalDocs.actSecure(c, p, k, v)
    private fun actP(p: InternalPages.Page, k: String, v: String = "") = InternalDocs.act(c, p, k, v)
    private fun e(t: String, u: String) = Bookmarks.Entry(t, u)
    private val saved = HashMap<String, Any?>()

    @Before fun setUp() {
        L.ctx = c
        listOf("diag", "theme", "bm_orig", "notes_unreadable", "bookmarks", "bm_sort", "dl_sort", "dl_log", "bangs_custom", "restoreTabs", "askDownload").forEach { saved[it] = pr.all[it] }
    }
    @After fun tearDown() {
        InternalDocs.clearDraft(); InternalDocs.wipeSecure()
        InternalDocs.requestLocation = null; InternalDocs.loadPerms = null; InternalDocs.dlFolder = null
        InternalDocs.bmPaste = null; InternalDocs.bmImportFile = null; InternalDocs.bmExportFile = null
        InternalDocs.shareText = null; InternalDocs.copyNote = null; InternalDocs.openUrl = null
        InternalDocs.dlAction = null; InternalDocs.dlStates = null
        LocalHistory.unhideAll(c)
        OfflineStore(java.io.File(c.filesDir, "offline")).clear()
        val ed = pr.edit(); saved.forEach { (k, v) -> when (v) { null -> ed.remove(k); is String -> ed.putString(k, v); is Boolean -> ed.putBoolean(k, v); is Int -> ed.putInt(k, v) } }
        @Suppress("UNCHECKED_CAST") (saved["bm_orig"] as? Set<String>)?.let { ed.putStringSet("bm_orig", it) }
        @Suppress("UNCHECKED_CAST") (saved["notes_unreadable"] as? Set<String>)?.let { ed.putStringSet("notes_unreadable", it) }
        ed.apply()
    }

    @Test fun crashesClearEmptiesTheDiagLog() {
        pr.edit().putString("diag", "SAMPLE-fixture-not-real restart log").apply()
        assertTrue(Diag.text(c).contains("SAMPLE-fixture-not-real"))
        assertTrue(actP(InternalPages.Page.CRASHES, "crashes.clear"))
        assertFalse(Diag.text(c).contains("SAMPLE-fixture-not-real"))
    }

    @Test fun solarPermissionButtonRequestsLocation() {
        pr.edit().putString("theme", "solar").apply()
        var n = 0; InternalDocs.requestLocation = { n++ }
        assertTrue(actP(InternalPages.Page.APPEARANCE, "look.solar.perm")); assertEquals(1, n)
    }

    @Test fun permissionsReloadInvokesTheLoader() {
        var n = 0; InternalDocs.loadPerms = { n++ }
        assertTrue(actS(InternalPages.Page.PERMS, "perm.reload")); assertTrue("first build may auto-load", n >= 1)
        n = 0
        assertTrue(actS(InternalPages.Page.PERMS, "perm.reload")); assertTrue("each reload tap triggers the loader", n >= 1)
    }

    @Test fun downloadsSortCyclesThePref() {
        pr.edit().putInt("dl_sort", 0).apply()
        assertTrue(actS(InternalPages.Page.DOWNLOADS, "dl.sort")); assertEquals(1, pr.getInt("dl_sort", -1))
    }

    @Test fun downloadsFolderAndRefreshBehave() {
        var n = 0; InternalDocs.dlFolder = { n++ }
        assertTrue(actS(InternalPages.Page.DOWNLOADS, "dl.folder")); assertEquals(1, n)
        assertTrue(actS(InternalPages.Page.DOWNLOADS, "dl.refresh"))
    }

    @Test fun downloadsClearFailedDropsOnlyFailedEntries() {
        pr.edit().putString("dl_log", DownloadLog.encode(listOf(DownloadLog.Entry(11L, "ok.pdf", 1L), DownloadLog.Entry(22L, "bad.pdf", 2L)))).apply()
        InternalDocs.dlStates = { es -> es.map { InternalDocs.Dl(it, if (it.id == 22L) android.app.DownloadManager.STATUS_FAILED else android.app.DownloadManager.STATUS_SUCCESSFUL, 0, 0, null) } }
        assertTrue(actS(InternalPages.Page.DOWNLOADS, "dl.failed"))
        assertEquals(listOf(11L), DownloadLog.decode(pr.getString("dl_log", null)).map { it.id })
    }

    @Test fun downloadSettingsToggleAndSystemList() {
        val before = Cfg.askDownload(c)
        assertTrue(actP(InternalPages.Page.DLSET, "dl.ask", if (before) "0" else "1")); assertEquals(!before, Cfg.askDownload(c))
        assertTrue(actP(InternalPages.Page.DLSET, "dl.sys"))
        assertEquals(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS, shadowOf(c as Application).nextStartedActivity?.action)
    }

    @Test fun appAccessRefreshReturns() { assertTrue(actP(InternalPages.Page.APPACCESS, "aa.refresh")) }

    @Test fun bookmarkUtilityButtonsHitTheirCallbacks() {
        BookmarkStore.put(pr, "bookmarks", listOf(e("A", "https://a.example/")))
        var paste = 0; var imp = 0; var exp = 0
        InternalDocs.bmPaste = { paste++ }; InternalDocs.bmImportFile = { imp++ }; InternalDocs.bmExportFile = { exp++ }
        assertTrue(actS(InternalPages.Page.BOOKMARKS, "bm.paste")); assertTrue(actS(InternalPages.Page.BOOKMARKS, "bm.import")); assertTrue(actS(InternalPages.Page.BOOKMARKS, "bm.export"))
        assertEquals(1, paste); assertEquals(1, imp); assertEquals(1, exp)
    }

    @Test fun bookmarkShareSendsTheBookmarkText() {
        BookmarkStore.put(pr, "bookmarks", listOf(e("A", "https://a.example/"), e("B", "https://b.example/")))
        var got: String? = null; InternalDocs.shareText = { got = it }
        assertTrue(actS(InternalPages.Page.BOOKMARKS, "bm.share"))
        assertNotNull(got); assertTrue(got!!.contains("https://a.example/")); assertTrue(got!!.contains("https://b.example/"))
    }

    @Test fun bookmarkSortCyclesThePref() {
        pr.edit().putInt("bm_sort", 0).apply()
        BookmarkStore.put(pr, "bookmarks", listOf(e("A", "https://a.example/")))
        assertTrue(actS(InternalPages.Page.BOOKMARKS, "bm.sort")); assertEquals(1, pr.getInt("bm_sort", -1))
    }

    @Test fun bookmarkFolderUpNavigatesBack() {
        BookmarkStore.put(pr, "bookmarks", listOf(Bookmarks.Entry("A", "https://a.example/", "{\"f\":\"Work\"}")))
        assertTrue(actS(InternalPages.Page.BOOKMARKS, "bm.fo.0"))       // enter the folder
        assertTrue(actS(InternalPages.Page.BOOKMARKS, "bm.up"))         // back to top
        assertFalse(actS(InternalPages.Page.BOOKMARKS, "bm.up"))        // no further up at the top level
    }

    @Test fun customBangsClearAsksFirstThenClears() {
        InternalDocs.userInputInTab = true
        try {
            pr.edit().putString(CustomBangs.PREF, CustomBangs.encode(listOf(CustomBangs.Entry("zz9", "Zed", "https://zz9.example/?q=%s")))).apply()
            assertTrue("bangs clear-ask present on the in-tab browsing page", actP(InternalPages.Page.BROWSING, "browse.bangs.ask")); assertNotNull(pr.getString(CustomBangs.PREF, null))
            assertTrue(actP(InternalPages.Page.BROWSING, "browse.bangs.ok")); assertNull(pr.getString(CustomBangs.PREF, null))
        } finally { InternalDocs.userInputInTab = Cfg.IN_TAB_USER_INPUT }
    }

    @Test fun linkCleanerOpenHandsTheCleanedUrl() {
        var got: String? = null; InternalDocs.openUrl = { got = it }
        assertTrue(actS(InternalPages.Page.LINKCLEAN, "lc.in", "https://x.example/page?utm_source=tracker&b=1"))
        assertTrue(actS(InternalPages.Page.LINKCLEAN, "lc.open"))
        assertNotNull(got); assertFalse(got!!.contains("utm_source")); assertTrue(got!!.contains("b=1"))
    }

    @Test fun noteOriginalsCopyThroughTheCallback() {
        pr.edit().putStringSet("notes_unreadable", setOf("SAMPLE-fixture-not-real note A", "SAMPLE-fixture-not-real note B")).apply()
        var got: String? = null; InternalDocs.copyNote = { got = it }
        assertTrue(actS(InternalPages.Page.NOTES, "note.orig.copy"))
        assertNotNull(got); assertTrue(got!!.contains("note A")); assertTrue(got!!.contains("note B"))
    }

    @Test fun offlineOriginalOpensTheReadingUrl() {
        val st = OfflineStore(java.io.File(c.filesDir, "offline"))
        assertEquals(OfflineStore.Result.SAVED, st.save("https://a.example/", "A", "SAMPLE-fixture-not-real body", false, false, 1000L))
        var got: String? = null; InternalDocs.openUrl = { got = it }
        assertTrue(actS(InternalPages.Page.OFFLINE, "off.read." + OfflineStore.idOf("https://a.example/")))
        assertTrue(actS(InternalPages.Page.OFFLINE, "off.orig")); assertEquals("https://a.example/", got)
    }

    @Test fun offlineResetAsksFirstThenClearsTheUnreadableStore() {
        val dir = java.io.File(c.filesDir, "offline"); dir.mkdirs()
        java.io.File(dir, "index.json").writeText("x".repeat(700_000))   // over INDEX_MAX -> unreadable
        assertTrue(actS(InternalPages.Page.OFFLINE, "off.reset.ask"))
        assertTrue("ask alone must not delete", java.io.File(dir, "index.json").exists())
        assertTrue(actS(InternalPages.Page.OFFLINE, "off.reset.ok"))
        assertFalse(OfflineStore(dir).list().unreadable); assertEquals(0, OfflineStore(dir).list().items.size)
    }

    @Test fun privacyBookmarkOriginalsCopyToTheClipboard() {
        pr.edit().putStringSet("bm_orig", setOf("SAMPLE-fixture-not-real orig")).apply()
        assertTrue(actS(InternalPages.Page.PRIVACY, "priv.orig.copy"))
        val cm = c.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        assertTrue(cm.primaryClip?.getItemAt(0)?.text?.contains("SAMPLE-fixture-not-real orig") == true)
    }

    @Test fun privacyBookmarkRepairAsksFirstThenRepairs() {
        pr.edit().putString("bookmarks", "{corrupt not json").putStringSet("bm_orig", setOf("SAMPLE-fixture-not-real orig")).apply()
        assertTrue(BookmarkStore.unreadable(pr) > 0)
        assertTrue(actS(InternalPages.Page.PRIVACY, "priv.orig.fix.ask")); assertTrue(BookmarkStore.unreadable(pr) > 0)
        assertTrue(actS(InternalPages.Page.PRIVACY, "priv.orig.fix.ok")); assertEquals(0, BookmarkStore.unreadable(pr))
    }

    @Test fun startSitesShowAllUnhidesEverything() {
        LocalHistory.hideSite(c, "a.example"); LocalHistory.hideSite(c, "b.example")
        assertEquals(2, LocalHistory.hiddenSites(c).size)
        assertTrue(actS(InternalPages.Page.STARTSITES, "ss.showall"))
        assertTrue(LocalHistory.hiddenSites(c).isEmpty())
    }

    @Test fun tabsRestoreToggleRoundTrips() {
        val before = Cfg.restoreTabs(c)
        assertTrue(actP(InternalPages.Page.TABSET, "tabs.restore", if (before) "0" else "1")); assertEquals(!before, Cfg.restoreTabs(c))
    }

    @Test fun tabsSelectionDoneAndUnpin() {
        val host = RowActionsTest.FakeTabsHost()
        host.tabs[1] = InternalDocs.TabsHost.T(2, "Two", "https://two.example/", "two.example", false, true, false, 0, "")
        InternalDocs.tabsHost = host
        try {
            assertTrue(actS(InternalPages.Page.TABS, "tabs.select")); assertTrue(actS(InternalPages.Page.TABS, "tabs.sel.all"))
            assertTrue(actS(InternalPages.Page.TABS, "tabs.sel.unpin")); assertEquals(1, host.pinned.size); assertEquals(setOf(1, 2), host.pinned[0].first.toSet()); assertFalse(host.pinned[0].second)
            assertTrue(actS(InternalPages.Page.TABS, "tabs.select")); assertTrue(actS(InternalPages.Page.TABS, "tabs.sel.done"))
            assertTrue(actS(InternalPages.Page.TABS, "tab.open.1")); assertEquals(listOf(1), host.opened)   // selection really exited: opens directly again
        } finally { InternalDocs.tabsHost = null }
    }
}
