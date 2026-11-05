package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** History + start-sites row families: row identity, destructive confirm gates, callback wiring,
 *  private disclosure. Seeded via LocalHistory's test hooks (add + drain). Host-only. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class HistActionsTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private val pr get() = c.getSharedPreferences("tiwari", 0)
    private fun act(p: InternalPages.Page, k: String, v: String = "") = InternalDocs.actSecure(c, p, k, v)
    private fun addH(url: String, title: String) { LocalHistory.add(c, url, title); LocalHistory.drain() }

    @Before fun setUp() { L.ctx = c }
    @After fun tearDown() {
        InternalDocs.clearDraft(); InternalDocs.wipeSecure(); InternalDocs.curPrivate = { false }
        InternalDocs.openUrl = null; InternalDocs.sessionOpen = null; InternalDocs.openPriv = null
        InternalDocs.copyLink = null; InternalDocs.shareLink = null; InternalDocs.copyLinks = null
        LocalHistory.clear(c); LocalHistory.unhideAll(c)
        LocalHistory.pinnedSites(c).forEach { LocalHistory.unpinSite(c, it.first) }
        pr.edit().remove("bookmarks").remove("readlater").apply()
    }

    @Test fun historyRowOpenAndMoreMenuCallbacks() {
        addH("https://a.example/", "Alpha")
        var opened: String? = null; var tabbed: List<String>? = null; var priv: String? = null; var copied: String? = null; var shared: String? = null
        InternalDocs.openUrl = { opened = it }; InternalDocs.sessionOpen = { tabbed = it }; InternalDocs.openPriv = { priv = it }
        InternalDocs.copyLink = { copied = it }; InternalDocs.shareLink = { shared = it }
        assertTrue(act(InternalPages.Page.HISTORY, "hist.open.0")); assertEquals("https://a.example/", opened)
        assertTrue(act(InternalPages.Page.HISTORY, "hist.more.0"))
        assertTrue(act(InternalPages.Page.HISTORY, "hist.nt.0")); assertEquals(listOf("https://a.example/"), tabbed)
        assertTrue(act(InternalPages.Page.HISTORY, "hist.pt.0")); assertEquals("https://a.example/", priv)
        assertTrue(act(InternalPages.Page.HISTORY, "hist.cp.0")); assertEquals("https://a.example/", copied)
        assertTrue(act(InternalPages.Page.HISTORY, "hist.sh.0")); assertEquals("https://a.example/", shared)
        assertTrue(act(InternalPages.Page.HISTORY, "hist.bm.0"))
        assertEquals(listOf("https://a.example/"), Bookmarks.decode(pr.getString("bookmarks", null)).map { it.url })
        assertTrue(act(InternalPages.Page.HISTORY, "hist.rl.0"))
        assertEquals(listOf("https://a.example/"), Bookmarks.decode(pr.getString("readlater", null)).map { it.url })
    }

    @Test fun historyRowRemoveTargetsExactlyThatEntry() {
        addH("https://a.example/", "Alpha"); addH("https://b.example/", "Beta")
        val before = LocalHistory.all(c)
        assertTrue(act(InternalPages.Page.HISTORY, "hist.more.0"))
        assertTrue(act(InternalPages.Page.HISTORY, "hist.rm.0"))
        val after = LocalHistory.all(c)
        assertEquals(1, after.size); assertEquals(before[1].url, after[0].url)   // row 0 is the newest; the older one survives
    }

    @Test fun historyHostDeleteAsksFirstAndKeepsOtherHosts() {
        addH("https://one.example/a", "A1"); addH("https://one.example/b", "A2"); addH("https://other.example/c", "B1")
        // display order is newest first: row 2 is the oldest (A1, one.example)
        assertTrue(act(InternalPages.Page.HISTORY, "hist.more.2"))
        assertTrue(act(InternalPages.Page.HISTORY, "hist.host.2.ask")); assertEquals(3, LocalHistory.all(c).size)
        assertTrue(act(InternalPages.Page.HISTORY, "hist.host.2.ok"))
        assertEquals(listOf("https://other.example/c"), LocalHistory.all(c).map { it.url })
    }

    @Test fun historyDayCopyAndDeleteAsksFirst() {
        addH("https://a.example/", "Alpha")
        val dk0 = ListTools.dayKey(LocalHistory.all(c)[0].ts, java.time.ZoneId.systemDefault())
        var copied: List<String>? = null; InternalDocs.copyLinks = { copied = it }
        assertTrue(act(InternalPages.Page.HISTORY, "hist.day.$dk0.copy")); assertEquals(listOf("https://a.example/"), copied)
        assertTrue(act(InternalPages.Page.HISTORY, "hist.day.$dk0.ask")); assertEquals(1, LocalHistory.all(c).size)
        assertTrue(act(InternalPages.Page.HISTORY, "hist.day.$dk0.ok")); assertTrue(LocalHistory.all(c).isEmpty())
    }

    @Test fun historyClearLastHourKeepsOlderEntries() {
        addH("https://old.example/", "Old")
        val f = java.io.File(c.filesDir, "local_history.json")
        f.writeText(f.readText().replace(Regex("\"ts\":\\d+"), "\"ts\":" + (System.currentTimeMillis() - 2 * 3600_000L)))
        assertTrue(act(InternalPages.Page.HISTORY, "hist.clr.0.ask")); assertEquals(1, LocalHistory.all(c).size)
        assertTrue(act(InternalPages.Page.HISTORY, "hist.clr.0.ok")); assertEquals("an entry from 2h ago survives clear-last-hour", 1, LocalHistory.all(c).size)
    }

    @Test fun historyPrivateGateShowsNoRows() {
        addH("https://a.example/", "Alpha")
        InternalDocs.curPrivate = { true }
        assertFalse(act(InternalPages.Page.HISTORY, "hist.open.0"))
    }

    @Test fun startSitesHideShowAndUnpin() {
        addH("https://x.example/1", "X1"); addH("https://x.example/2", "X2")
        assertTrue(act(InternalPages.Page.STARTSITES, "ss.hide.0")); assertEquals(setOf("x.example"), LocalHistory.hiddenSites(c))
        assertTrue(act(InternalPages.Page.STARTSITES, "ss.show.0")); assertTrue(LocalHistory.hiddenSites(c).isEmpty())
        assertTrue(LocalHistory.pinSite(c, "https://x.example/"))
        assertTrue(act(InternalPages.Page.STARTSITES, "ss.unpin.0")); assertTrue(LocalHistory.pinnedSites(c).isEmpty())
    }
}
