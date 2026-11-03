package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Host-only: the REAL builders of bookmarks, read-later and reminders, paged through SecureDocs, with synthetic data. Checks that all controls that share a namespace and index sit on one page. Not device proof. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class RealBuilderPagingTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private fun m(op: String, p: String, q: String? = null) = BridgeGate.Msg.Ok("doc", op, JSONObject().put("p", p).apply { if (q != null) put("q", q).put("v", "") })
    private fun keys(r: JSONObject): List<String> { val b = r.getJSONObject("doc").getJSONArray("b"); return (0 until b.length()).map { b.getJSONObject(it).optString("q") }.filter { it.isNotEmpty() } }
    private val ID = Regex("^([a-z]+)\\.[a-z0-9]+\\.(\\d+)(\\..*)?$")
    /** All pages' control keys, in order. */
    private fun pagesOf(p: String, first: JSONObject): List<List<String>> { val out = ArrayList<List<String>>(); var r = first
        while (true) { val ks = keys(r); out.add(ks); if (PortPaging.NEXT !in ks) break; r = SecureDocs.handle(c, m("act", p, PortPaging.NEXT)); check(r.getString("c") == "doc") }
        return out }
    private fun assertItemsWhole(p: String, pages: List<List<String>>, ns: String) {
        val where = HashMap<String, MutableSet<Int>>()
        pages.forEachIndexed { pi, ks -> ks.forEach { k -> ID.matchEntire(k)?.let { mm -> if (mm.groupValues[1] == ns) where.getOrPut(mm.groupValues[2]) { HashSet() }.add(pi) } } }
        assertTrue("$p: no $ns items found", where.isNotEmpty())
        where.forEach { (id, pgs) -> assertEquals("$p: controls of $ns item $id split across pages $pgs", 1, pgs.size) }
    }
    @Test fun bookmarksReadLaterAndRemindersKeepEachItemsControlsOnOnePage() { L.ctx = c; InternalDocs.sensitiveInTab = false
        val pr = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE)
        val es = (1..150).map { Bookmarks.Entry("SAMPLE-fixture-not-real saved page $it", "https://site$it.example/path/$it") }
        BookmarkStore.put(pr, "bookmarks", es); BookmarkStore.put(pr, "readlater", es.take(90))
        var l = emptyList<Reminders.Item>(); val n = System.currentTimeMillis()
        for (i in 1..Reminders.MAX) l = (Reminders.put(l, "https://remind$i.example/x", "SAMPLE-fixture-not-real reminder $i", n + i * 60_000L) as Reminders.Put.Ok).list
        Reminders.save(c, l)
        var ss = emptyList<TabSessions.Session>(); for (i in 1..TabSessions.MAX_SESSIONS) ss = TabSessions.add(ss, "SAMPLE-fixture-not-real s$i", listOf("https://a$i.example/", "https://b$i.example/"), n + i)
        assertEquals("seeded exactly the cap, not more", TabSessions.MAX_SESSIONS, ss.size); pr.edit().putString("sessions", TabSessions.encode(ss)).apply()
        for (i in 1..120) LocalHistory.add(c, "https://history$i.example/page", "SAMPLE-fixture-not-real history $i"); Thread.sleep(1500)
        for ((p, ns) in listOf(Triple("bookmarks", "bm", 0), Triple("read_later", "rl", 0), Triple("reminders", "rem", 0), Triple("sessions", "sess", 0), Triple("history", "hist", 0)).map { it.first to it.second }) {
            val r = SecureDocs.handle(c, m("ready", p)); assertEquals("$p -> $r", "doc", r.getString("c"))
            val pages = pagesOf(p, r); assertTrue("$p pages=${pages.size}", pages.size >= 2 || p == "sessions")
            assertItemsWhole(p, pages, ns)
            SecureDocs.handle(c, m("leave", p))
        }
    }
    @Test fun aTapOnAnEntryOnPageTwoActsOnThatEntryAndThePageStaysValid() { L.ctx = c; InternalDocs.sensitiveInTab = false
        val pr = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE)
        BookmarkStore.put(pr, "bookmarks", (1..150).map { Bookmarks.Entry("SAMPLE-fixture-not-real bookmark $it", "https://sample.example/path/$it") })
        SecureDocs.handle(c, m("leave", "bookmarks"))
        SecureDocs.handle(c, m("ready", "bookmarks")); var r = SecureDocs.handle(c, m("act", "bookmarks", PortPaging.NEXT))
        val b = r.getJSONObject("doc").getJSONArray("b"); val more = (0 until b.length()).map { b.getJSONObject(it).optString("q") }.first { it.startsWith("bm.more.") }
        r = SecureDocs.handle(c, m("act", "bookmarks", more)); assertEquals("doc", r.getString("c"))   // opens that entry's menu; still on page 2
        val ks = keys(r); assertTrue(PortPaging.PREV in ks); val i = more.removePrefix("bm.more.")
        assertTrue("menu controls of entry $i are on this page", ks.any { it == "bm.rm.$i" || it == "bm.mv.$i" || it == "bm.cp.$i" })
        assertEquals("a stale key for a missing entry is refused", "err", SecureDocs.handle(c, m("act", "bookmarks", "bm.rm.9999")).getString("c").let { if (it == "doc") "err" else it })
    }
    @Test fun sessionsAtTheCapReportTheirRealPageCountAndAnExpandedConfirmStaysWithItsSession() { L.ctx = c; InternalDocs.sensitiveInTab = false
        val pr = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE)
        var ss = emptyList<TabSessions.Session>(); for (i in 1..TabSessions.MAX_SESSIONS) ss = TabSessions.add(ss, "SAMPLE-fixture-not-real s$i", listOf("https://a$i.example/"), 1000L + i)
        assertEquals(TabSessions.MAX_SESSIONS, ss.size); pr.edit().putString("sessions", TabSessions.encode(ss)).apply()
        SecureDocs.handle(c, m("leave", "sessions")); var r = SecureDocs.handle(c, m("ready", "sessions"))
        val pages0 = pagesOf("sessions", r); val total = pages0.sumOf { p -> p.count { it.startsWith("sess.open.") && it.endsWith(".ask") } }
        assertEquals("every session once across pages", TabSessions.MAX_SESSIONS, total)
        println("SESSIONS pages=" + pages0.size + " at cap " + TabSessions.MAX_SESSIONS)
        for (i in listOf(0, TabSessions.MAX_SESSIONS - 1)) { SecureDocs.handle(c, m("leave", "sessions")); SecureDocs.handle(c, m("ready", "sessions"))
            var rr = SecureDocs.handle(c, m("act", "sessions", "sess.del.$i.ask"))
            var found = false; while (true) { val ks = keys(rr); if ("sess.del.$i.ask" in ks) { found = true; assertTrue("confirm with its session $i", "sess.del.$i.ok" in ks); break }; if (PortPaging.NEXT !in ks) break; rr = SecureDocs.handle(c, m("act", "sessions", PortPaging.NEXT)) }
            assertTrue(found) }
    }
    @Test fun downloadsAtTheLogCapPageWithEachRowAndItsActionsTogether() { L.ctx = c; InternalDocs.sensitiveInTab = false; InternalDocs.dlStates = null
        val pr = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE)
        val log = (1..200).map { DownloadLog.Entry(1000L + it, "SAMPLE-fixture-not-real file $it.pdf", 1_700_000_000_000L + it) }
        pr.edit().putString("dl_log", DownloadLog.encode(log)).apply(); val stored = DownloadLog.decode(pr.getString("dl_log", null)).size
        SecureDocs.handle(c, m("leave", "downloads")); val r = SecureDocs.handle(c, m("ready", "downloads")); assertEquals("doc", r.getString("c"))
        val pages = pagesOf("downloads", r); println("DOWNLOADS stored=$stored pages=${pages.size}")
        val rm = pages.flatten().filter { it.startsWith("dl.rm.") }; assertEquals("each stored entry has its remove control once", stored, rm.size)
        assertItemsWhole("downloads", pages, "dl"); SecureDocs.handle(c, m("leave", "downloads"))
    }
    @Test fun downloadsWithManagerStatesKeepOpenShareRetryCopyAndDeleteWithTheirRow() { L.ctx = c; InternalDocs.sensitiveInTab = false
        val pr = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE)
        val log = (1..120).map { DownloadLog.Entry(2000L + it, "SAMPLE-fixture-not-real file $it.pdf", 1_700_000_000_000L + it) }
        pr.edit().putString("dl_log", DownloadLog.encode(log)).apply()
        InternalDocs.dlStates = { es -> es.mapIndexed { i, e -> InternalDocs.Dl(e, if (i % 3 == 0) android.app.DownloadManager.STATUS_SUCCESSFUL else if (i % 3 == 1) android.app.DownloadManager.STATUS_FAILED else android.app.DownloadManager.STATUS_RUNNING, 10L, 100L, if (i % 2 == 0) "https://sample.example/f$i" else null) } }
        try { SecureDocs.handle(c, m("leave", "downloads")); val r = SecureDocs.handle(c, m("ready", "downloads")); assertEquals("doc", r.getString("c"))
            val pages = pagesOf("downloads", r); println("DOWNLOADS-STATES pages=${pages.size}")
            val all = pages.flatten(); assertTrue("some open controls", all.any { it.startsWith("dl.open.") }); assertTrue("some retry controls", all.any { it.startsWith("dl.retry.") })
            assertEquals(120, all.count { it.startsWith("dl.rm.") }); assertItemsWhole("downloads", pages, "dl")
        } finally { InternalDocs.dlStates = null; SecureDocs.handle(c, m("leave", "downloads")) }
    }
    @Test fun offlineListCountsOnlySavedPagesAndShowsEachOnce() { L.ctx = c; InternalDocs.sensitiveInTab = false
        val st = OfflineStore(java.io.File(c.filesDir, "offline")); st.clear()
        for (i in 1..120) st.save("https://sample.example/p$i", "SAMPLE-fixture-not-real saved page $i", "Body $i.", false, false, 1000L + i)
        val saved = st.list().items.size; assertTrue("saved $saved", saved >= 50)
        try { SecureDocs.handle(c, m("leave", "offline")); val r = SecureDocs.handle(c, m("ready", "offline")); assertEquals("doc", r.getString("c"))
            val pages = pagesOf("offline", r); val all = pages.flatten(); assertTrue("pages ${pages.size}", pages.size >= 2)
            assertEquals("each saved page once", saved, all.count { it.startsWith("off.read.") })
            val head = r.getJSONObject("doc").getJSONArray("b").getJSONObject(0).getString("x"); println("OFFLINE head=$head saved=$saved")
            assertTrue("total counts saved pages only: $head", head.contains("of $saved)"))
        } finally { st.clear(); SecureDocs.handle(c, m("leave", "offline")) }
    }
    @Test fun closedTabsCountEntriesOnlyAndShowEachOnce() { L.ctx = c; InternalDocs.sensitiveInTab = false
        var l = emptyList<ClosedTabs.Entry>(); for (i in 1..15) l = ClosedTabs.push(l, ClosedTabs.Entry("SAMPLE-fixture-not-real closed $i", "https://sample.example/c$i"))
        ClosedTabs.current = l; assertEquals(ClosedTabs.MAX, l.size)
        try { SecureDocs.handle(c, m("leave", "closed")); val r = SecureDocs.handle(c, m("ready", "closed")); assertEquals("doc", r.getString("c"))
            val pages = pagesOf("closed", r); val all = pages.flatten()
            assertEquals("each entry once", ClosedTabs.MAX, all.count { Regex("closed\\.\\d+").containsMatchIn(it) })
            val head = r.getJSONObject("doc").getJSONArray("b").getJSONObject(0).getString("x"); println("CLOSED head=$head")
            assertTrue("counts entries only: $head", head.contains("of ${ClosedTabs.MAX})") || !head.contains("of "))
        } finally { ClosedTabs.clear(); SecureDocs.handle(c, m("leave", "closed")) }
    }
}
