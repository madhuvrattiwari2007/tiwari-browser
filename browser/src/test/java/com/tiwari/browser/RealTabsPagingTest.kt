package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Host-only: the REAL tabs builder with 400 synthetic tabs (some with 3 KB thumbnails) through SecureDocs paging. Not device proof. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class RealTabsPagingTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    @Test fun manyTabsPageWithEveryCardOnceUnderTheByteCapAndNoTooLargeNotice() { L.ctx = c; InternalDocs.sensitiveInTab = false
        val all = (1..400).map { InternalDocs.TabsHost.T(it, "SAMPLE-fixture-not-real tab $it " + "title".repeat(20), "https://t$it.example/path", "t$it.example", it == 1, false, false, 0, "", "") }
        InternalDocs.tabsHost = object : InternalDocs.TabsHost { override fun tabs() = all; override fun thumb(h: Int): String? = if (h % 2 == 0) "data:image/jpeg;base64," + "A".repeat(3_000) else null; override fun privAllowed() = true
            override fun closeMany(hs: List<Int>) {}; override fun setPinned(hs: List<Int>, pinned: Boolean) {}; override fun groupNew(hs: List<Int>, name: String, priv: Boolean) {}; override fun groupAdd(hs: List<Int>, gid: String) {}; override fun groups(priv: Boolean) = listOf("g9" to "Work"); override fun closeAll(priv: Boolean) {}; override fun dupCount(priv: Boolean) = 1; override fun closeDupes(priv: Boolean) {}; override fun canSort(site: Boolean, priv: Boolean) = true; override fun sort(site: Boolean, priv: Boolean) {}; override fun siteGroupCount() = 1 to 2; override fun groupBySite() {}; override fun closedCount() = 1; override fun reopenClosed() {}; override fun curInKind(priv: Boolean) = true; override fun groupWithCurrent(name: String, priv: Boolean) {}; override fun bookmarkTabs(hs: List<Int>) {}; override fun shareTabs(hs: List<Int>) = true; override fun bookmarkAllCount() = 3; override fun bookmarkAll() {}; override fun linkCount() = 3; override fun copyLinks() {}; override fun shareLinks() {}; override fun canSaveSession() = true; override fun saveSession(name: String) = true; override fun sessionCount() = 1; override fun columns() = 2; override fun renameGroup(gid: String, name: String) {}; override fun recolorGroup(gid: String) {}; override fun ungroup(gid: String) {}; override fun staleCount(age: Int) = 2; override fun closeStale(age: Int) {}; override fun clearHistoryAsk() {}; override fun openAddr(addr: String) {}
            override fun tabMenu(h: Int) = listOf(Triple("dup", L.t(R.string.s_duplicate_tab), false), Triple("others", L.t(R.string.s_close_other_tabs), true)); override fun tabDo(h: Int, id: String) {}; override fun authPrivate(done: () -> Unit) {}
            override fun open(h: Int) {}; override fun close(h: Int) {}; override fun pin(h: Int) {}; override fun newTab(priv: Boolean) {} }
        SecureDocs.handle(c, BridgeGate.Msg.Ok("doc", "leave", JSONObject().put("p", "tabs")))
        var r = SecureDocs.handle(c, BridgeGate.Msg.Ok("doc", "ready", JSONObject().put("p", "tabs")))
        assertEquals("doc", r.getString("c")); val seen = HashSet<String>(); var pages = 0
        while (true) { pages++
            assertTrue("reply bytes " + PortPaging.bytes(r.toString()), PortPaging.bytes(r.toString()) + 120 <= PortPaging.REPLY_MAX)
            val b = r.getJSONObject("doc").getJSONArray("b"); var next = false
            for (i in 0 until b.length()) { val o = b.getJSONObject(i)
                assertNotEquals("no too-large notice", L.t(R.string.s_pp_toolarge), o.optString("x")); if (o.optString("q") == PortPaging.NEXT) next = true
                if (o.optString("k") == "tc") { val cs = o.getJSONArray("c"); for (j in 0 until cs.length()) { val q = cs.getJSONObject(j).optString("q"); assertTrue("card once $q", seen.add(q)) } } }
            if (!next) break; r = SecureDocs.handle(c, BridgeGate.Msg.Ok("doc", "act", JSONObject().put("p", "tabs").put("q", PortPaging.NEXT).put("v", ""))) }
        assertEquals(400, seen.size); assertTrue("pages $pages", pages >= 2)
        InternalDocs.tabsHost = null; InternalDocs.wipeSecure()
    }
}
