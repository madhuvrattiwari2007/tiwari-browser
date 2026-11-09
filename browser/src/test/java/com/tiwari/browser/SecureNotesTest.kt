package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class SecureNotesTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private var allowedLater = true; private val tabLog = ArrayList<String>()
    private fun m(op: String, b: JSONObject = JSONObject()) = BridgeGate.Msg.Ok("notes", op, b)
    @Test fun putListEditDeleteRefuseBlankAndNothingElse() {
        val long = "line one\n" + "x".repeat(15000)
        var r = SecureNotes.handle(c, m("put", JSONObject().put("text", long)))
        assertNull(r.optString("err", "").ifEmpty { null })
        val id = r.getJSONArray("items").getJSONObject(0).getLong("id"); assertEquals(long, r.getJSONArray("items").getJSONObject(0).getString("text"))
        r = SecureNotes.handle(c, m("put", JSONObject().put("text", "   "))); assertEquals("blank", r.getString("err")); assertEquals(1, r.getJSONArray("items").length())
        r = SecureNotes.handle(c, m("put", JSONObject().put("id", id).put("text", "edited"))); assertEquals("edited", r.getJSONArray("items").getJSONObject(0).getString("text"))
        assertEquals("none", SecureNotes.handle(c, m("del", JSONObject().put("id", 123456789L))).getString("err"))
        assertEquals("op", SecureNotes.handle(c, m("wipe")).getString("err"))
        assertEquals("err", SecureNotes.handle(c, BridgeGate.Msg.Ok("offline", "list", JSONObject())).getString("c"))
        r = SecureNotes.handle(c, m("del", JSONObject().put("id", id))); assertEquals(0, r.getJSONArray("items").length()); assertFalse(r.has("err"))
    }
    @Test fun secureDocNotesPageBuildsActsAndRefusesBadInput() { InternalDocs.sensitiveInTab = false
        fun m(op: String, b: JSONObject) = BridgeGate.Msg.Ok("doc", op, b)
        fun blocks(r: JSONObject) = r.getJSONObject("doc").getJSONArray("b")
        var r = SecureDocs.handle(c, m("ready", JSONObject().put("p", "notes"))); assertEquals("doc", r.getString("c"))
        r = SecureDocs.handle(c, m("act", JSONObject().put("p", "notes").put("q", "note.new").put("v", "secret body Q1"))); assertTrue(r.toString().contains("secret body Q1"))
        assertEquals("err", SecureDocs.handle(c, m("act", JSONObject().put("p", "notes").put("q", "look.tz").put("v", "x"))).getString("c"))
        assertEquals("err", SecureDocs.handle(c, m("act", JSONObject().put("p", "about").put("q", "note.new").put("v", "x"))).getString("c"))
        assertEquals("err", SecureDocs.handle(c, m("act", JSONObject().put("p", "notes").put("q", "note.new").put("v", "x".repeat(20_101)))).getString("c"))
        assertEquals("err", SecureDocs.handle(c, m("wipe", JSONObject().put("p", "notes"))).getString("c"))
        assertEquals("err", SecureDocs.handle(c, m("ready", JSONObject().put("p", "about"))).getString("c"))
        InternalDocs.sensitiveInTab = false; assertFalse(InternalDocs.has(InternalPages.Page.NOTES))
    }
    @Test fun secureOfflinePageListsSearchesReadsAndDeletesWithTwoSteps() {
        InternalDocs.sensitiveInTab = false
        val st = OfflineStore(java.io.File(c.filesDir, "offline")); st.clear()
        assertEquals(OfflineStore.Result.SAVED, st.save("https://example.org/a", "Alpha title", "first paragraph\n\nzebra crossing text here", false, false, 1000L))
        fun m(op: String, q: String? = null, v: String = "") = BridgeGate.Msg.Ok("doc", op, JSONObject().put("p", "offline").apply { if (q != null) put("q", q).put("v", v) })
        var r = SecureDocs.handle(c, m("ready")); assertEquals("doc", r.getString("c")); assertTrue(r.toString().contains("Alpha title")); assertFalse(r.toString().contains("zebra"))
        r = SecureDocs.handle(c, m("act", "off.search", "zebra")); assertTrue(r.toString().contains("Alpha title")); assertTrue(r.toString().contains("zebra"))
        val id = OfflineStore.idOf("https://example.org/a")
        r = SecureDocs.handle(c, m("act", "off.read.$id")); assertTrue(r.toString().contains("zebra crossing text here")); assertTrue(r.toString().contains("off.del.ask"))
        assertTrue(r.toString().contains("\"k\":\"rd\"")); assertTrue(r.toString().contains("\"n\":100"))   // reader block carries the saved text scale
        assertEquals(1, st.list().items.size)
        assertEquals("err", SecureDocs.handle(c, m("act", "off.del.ok")).getString("c")); assertEquals(1, st.list().items.size)   // no confirm without the ask
        SecureDocs.handle(c, m("act", "off.del.ask")); r = SecureDocs.handle(c, m("act", "off.del.ok")); assertEquals("doc", r.getString("c")); assertEquals(0, st.list().items.size)
        assertFalse(InternalDocs.has(InternalPages.Page.OFFLINE))
    }
    @Test fun securePassgenGeneratesInMemoryHonoursOptionsCopiesSensitiveAndWipesOnLeave() {
        InternalDocs.sensitiveInTab = false; InternalDocs.userInputInTab = false
        var copied: String? = null; InternalDocs.copySecret = { copied = it }
        fun m(op: String, q: String? = null, v: String = "") = BridgeGate.Msg.Ok("doc", op, JSONObject().put("p", "passgen").apply { if (q != null) put("q", q).put("v", v) })
        fun pw(r: JSONObject): String { val b = r.getJSONObject("doc").getJSONArray("b"); return (0 until b.length()).map { b.getJSONObject(it) }.first { it.getString("k") == "p" }.getString("y") }
        for (i in 0..3) SecureDocs.handle(c, m("act", "pg.opt.$i", "1")); SecureDocs.handle(c, m("act", "pg.opt.4", "0")); SecureDocs.handle(c, m("act", "pg.len", "8"))   // isolation: restore passgen defaults (globals may carry another class's choices)
        var r = SecureDocs.handle(c, m("ready")); val a = pw(r); assertEquals(16, a.length)
        assertEquals(a, pw(SecureDocs.handle(c, m("act", "look.tz", "x").let { m("ready") })))   // a redraw does not change the password
        r = SecureDocs.handle(c, m("act", "pg.gen")); assertNotEquals(a, pw(r))
        r = SecureDocs.handle(c, m("act", "pg.len", "12")); assertEquals(20, pw(r).length)
        for (i in 0..3) r = SecureDocs.handle(c, m("act", "pg.opt.$i", "0")); assertEquals(c.getString(R.string.s_pg_e_none), pw(r))
        r = SecureDocs.handle(c, m("act", "pg.opt.2", "1")); assertTrue(pw(r).all { it.isDigit() })
        SecureDocs.handle(c, m("act", "pg.copy")); assertEquals(pw(r), copied)
        assertEquals("left", SecureDocs.handle(c, m("leave")).getString("c"))
        r = SecureDocs.handle(c, m("ready")); assertNotEquals(copied, pw(r))   // wiped on leave: a new one is made
        assertTrue(isSecureUrl("moz-extension://x/page.html?p=passgen", "moz-extension://x/page.html")); assertFalse(isSecureUrl("https://e.com/", "moz-extension://x/page.html")); assertFalse(isSecureUrl("moz-extension://x/page.htmlz", "moz-extension://x/page.html")); assertFalse(isSecureUrl("a", null))
    }
    @Test fun secureRouteIsOnAndBuildsOnlyFixedNamesForKnownBase() {
        assertTrue(Cfg.SECURE_PAGES)   // in-tab secure serving is the shipped behavior; only the address shape is pinned here
        assertEquals("moz-extension://x/page.html?p=notes", secureUrlFor("moz-extension://x/page.html", InternalPages.Page.NOTES))
        assertEquals("moz-extension://x/page.html?p=passgen", secureUrlFor("moz-extension://x/page.html", InternalPages.Page.PASSGEN))
        assertNull(secureUrlFor(null, InternalPages.Page.NOTES)); assertNull(secureUrlFor("https://e.com/", InternalPages.Page.NOTES)); assertNull(secureUrlFor("moz-extension://x/page.html", InternalPages.Page.ABOUT))
    }
    @Test fun secureTabsPageListsCardsSegmentsSearchAndRoutesTapsByHandle() {
        InternalDocs.sensitiveInTab = false
        val log = ArrayList<String>()
        val all = listOf(InternalDocs.TabsHost.T(1, "Alpha", "https://a.example/x", "a.example", true, false, false, 0, ""), InternalDocs.TabsHost.T(2, "Beta", "https://b.example/", "b.example", false, true, false, 0xFF112233.toInt(), "Work"), InternalDocs.TabsHost.T(3, "Secret", "https://p.example/", "", false, false, true, 0, ""))
        InternalDocs.tabsHost = object : InternalDocs.TabsHost { override fun tabs() = all; override fun thumb(h: Int) = if (h == 1) "data:image/jpeg;base64,AAAA" else null; override fun privAllowed() = true
            override fun closeMany(hs: List<Int>) { log.add("closeMany$hs") }; override fun setPinned(hs: List<Int>, pinned: Boolean) { log.add("pin$hs$pinned") }; override fun groupNew(hs: List<Int>, name: String, priv: Boolean) { log.add("gnew$hs$name$priv") }; override fun groupAdd(hs: List<Int>, gid: String) { log.add("gadd$hs$gid") }; override fun groups(priv: Boolean) = listOf("g9" to "Work"); override fun closeAll(priv: Boolean) { log.add("closeAll$priv") }; override fun dupCount(priv: Boolean) = 2; override fun closeDupes(priv: Boolean) { log.add("dupes") }; override fun canSort(site: Boolean, priv: Boolean) = true; override fun sort(site: Boolean, priv: Boolean) { log.add("sort$site") }; override fun siteGroupCount() = 1 to 2; override fun groupBySite() { log.add("gsite") }; override fun closedCount() = 1; override fun reopenClosed() { log.add("reopen") }; override fun curInKind(priv: Boolean) = true; override fun groupWithCurrent(name: String, priv: Boolean) { log.add("gcur$name") }; override fun bookmarkTabs(hs: List<Int>) { log.add("bm$hs") }; override fun shareTabs(hs: List<Int>): Boolean { log.add("sh$hs"); return true }; override fun bookmarkAllCount() = 2; override fun bookmarkAll() { log.add("bmall") }; override fun linkCount() = 2; override fun copyLinks() { log.add("copy") }; override fun shareLinks() { log.add("sharel") }; override fun canSaveSession() = true; override fun saveSession(name: String): Boolean { log.add("sess$name"); return true }; override fun sessionCount() = 1; override fun staleCount(age: Int) = 3; override fun closeStale(age: Int) { log.add("stale$age") }; override fun tabMenu(h: Int) = listOf(Triple("dup", "Duplicate", false), Triple("others", "Close others", true)); override fun tabDo(h: Int, id: String) { tabLog.add("$h$id") }; override fun authPrivate(done: () -> Unit) { log.add("auth"); if (allowedLater) done() }; override fun columns() = 2; override fun renameGroup(gid: String, name: String) { log.add("ren$gid$name") }; override fun recolorGroup(gid: String) { log.add("col$gid") }; override fun ungroup(gid: String) { log.add("ung$gid") }; override fun clearHistoryAsk() { log.add("hist") }; override fun openAddr(addr: String) { log.add("addr$addr") }
            override fun open(h: Int) { log.add("open$h") }; override fun close(h: Int) { log.add("close$h") }; override fun pin(h: Int) { log.add("pin$h") }; override fun newTab(priv: Boolean) { log.add("new$priv") } }
        fun m(op: String, q: String? = null, v: String = "") = BridgeGate.Msg.Ok("doc", op, JSONObject().put("p", "tabs").apply { if (q != null) put("q", q).put("v", v) })
        var r = SecureDocs.handle(c, m("ready")); var s = r.toString()
        assertTrue(s.contains("Alpha")); assertTrue(s.contains("Beta")); assertFalse(s.contains("Secret")); assertTrue(s.contains("AAAA")); assertTrue(s.indexOf("Beta") < s.indexOf("Alpha"))   // pinned first
        r = SecureDocs.handle(c, m("act", "tabs.seg.1")); s = r.toString(); assertTrue(s.contains("Secret")); assertFalse(s.contains("Alpha")); assertTrue(s.contains("Private tab".let { c.getString(R.string.s_private_tab) }))
        r = SecureDocs.handle(c, m("act", "tabs.seg.0")); r = SecureDocs.handle(c, m("act", "tabs.q", "beta")); s = r.toString(); assertTrue(s.contains("Beta")); assertFalse(s.contains("Alpha"))
        SecureDocs.handle(c, m("act", "tabs.q", "")); SecureDocs.handle(c, m("act", "tab.open.2")); SecureDocs.handle(c, m("act", "tab.close.1")); SecureDocs.handle(c, m("act", "tab.pin.2")); SecureDocs.handle(c, m("act", "tabs.new"))
        assertEquals(listOf("open2", "close1", "pin2", "newfalse"), log)
        assertEquals("err", SecureDocs.handle(c, m("act", "tab.open.999")).getString("c"))   // a handle not on the page is not a control
        InternalDocs.tabsHost = null
    }
    @Test fun secureTabsSelectionModeActionsAndGroupHeaders() {
        InternalDocs.sensitiveInTab = false; InternalDocs.clearDraft()
        val log = ArrayList<String>()
        val all = listOf(InternalDocs.TabsHost.T(1, "Alpha", "https://a.example/x", "a.example", true, false, false, 0, "", ""), InternalDocs.TabsHost.T(2, "Beta", "https://a.example/y", "a.example", false, true, false, 0xFF112233.toInt(), "Work", "g9"), InternalDocs.TabsHost.T(3, "Gamma", "https://c.example/", "c.example", false, false, false, 0, "", ""))
        InternalDocs.tabsHost = object : InternalDocs.TabsHost { override fun tabs() = all; override fun thumb(h: Int): String? = null; override fun privAllowed() = true
            override fun closeMany(hs: List<Int>) { log.add("closeMany$hs") }; override fun setPinned(hs: List<Int>, pinned: Boolean) { log.add("pin$hs$pinned") }; override fun groupNew(hs: List<Int>, name: String, priv: Boolean) { log.add("gnew$hs$name$priv") }; override fun groupAdd(hs: List<Int>, gid: String) { log.add("gadd$hs$gid") }; override fun groups(priv: Boolean) = listOf("g9" to "Work"); override fun closeAll(priv: Boolean) { log.add("closeAll$priv") }; override fun dupCount(priv: Boolean) = 2; override fun closeDupes(priv: Boolean) { log.add("dupes") }; override fun canSort(site: Boolean, priv: Boolean) = true; override fun sort(site: Boolean, priv: Boolean) { log.add("sort$site") }; override fun siteGroupCount() = 1 to 2; override fun groupBySite() { log.add("gsite") }; override fun closedCount() = 1; override fun reopenClosed() { log.add("reopen") }; override fun curInKind(priv: Boolean) = true; override fun groupWithCurrent(name: String, priv: Boolean) { log.add("gcur$name") }; override fun bookmarkTabs(hs: List<Int>) { log.add("bm$hs") }; override fun shareTabs(hs: List<Int>): Boolean { log.add("sh$hs"); return true }; override fun bookmarkAllCount() = 2; override fun bookmarkAll() { log.add("bmall") }; override fun linkCount() = 2; override fun copyLinks() { log.add("copy") }; override fun shareLinks() { log.add("sharel") }; override fun canSaveSession() = true; override fun saveSession(name: String): Boolean { log.add("sess$name"); return true }; override fun sessionCount() = 1; override fun staleCount(age: Int) = 3; override fun closeStale(age: Int) { log.add("stale$age") }; override fun tabMenu(h: Int) = listOf(Triple("dup", "Duplicate", false), Triple("others", "Close others", true)); override fun tabDo(h: Int, id: String) { tabLog.add("$h$id") }; override fun authPrivate(done: () -> Unit) { log.add("auth"); if (allowedLater) done() }; override fun columns() = 2; override fun renameGroup(gid: String, name: String) { log.add("ren$gid$name") }; override fun recolorGroup(gid: String) { log.add("col$gid") }; override fun ungroup(gid: String) { log.add("ung$gid") }; override fun clearHistoryAsk() { log.add("hist") }; override fun openAddr(addr: String) { log.add("addr$addr") }
            override fun open(h: Int) { log.add("open$h") }; override fun close(h: Int) { log.add("close$h") }; override fun pin(h: Int) { log.add("pin1x$h") }; override fun newTab(priv: Boolean) { log.add("new") } }
        fun m(q: String, v: String = "") = BridgeGate.Msg.Ok("doc", "act", JSONObject().put("p", "tabs").put("q", q).put("v", v))
        var s = SecureDocs.handle(c, BridgeGate.Msg.Ok("doc", "ready", JSONObject().put("p", "tabs"))).toString(); assertTrue(s.contains("tabs.col.g9")); assertTrue(s.contains("tabs.select"))
        s = SecureDocs.handle(c, m("tabs.col.g9")).toString(); assertFalse(s.contains("tab.open.2") ); assertTrue(s.contains("tabs.col.g9"))   // collapsed: header only, its card is gone
        SecureDocs.handle(c, m("tabs.col.g9"))
        SecureDocs.handle(c, m("tabs.select")); SecureDocs.handle(c, m("tab.open.1")); assertTrue(log.isEmpty())   // in selection mode a tap selects, it does not open
        s = SecureDocs.handle(c, m("tabs.sel.site")).toString(); assertTrue(s.contains("tabs.sel.close.ask"))
        assertEquals("err", SecureDocs.handle(c, m("tabs.sel.close.ok")).getString("c")); assertTrue(log.isEmpty())   // no close without the ask
        SecureDocs.handle(c, m("tabs.sel.close.ask")); SecureDocs.handle(c, m("tabs.sel.close.ok")); assertEquals(listOf("closeMany[1, 2]"), log)
        log.clear(); SecureDocs.handle(c, m("tabs.select")); SecureDocs.handle(c, m("tab.open.3")); SecureDocs.handle(c, m("tabs.sel.pin")); SecureDocs.handle(c, m("tabs.select")); SecureDocs.handle(c, m("tab.open.3"))
        SecureDocs.handle(c, m("tabs.sel.gnew", "  Reading ")); SecureDocs.handle(c, m("tabs.select")); SecureDocs.handle(c, m("tab.open.3")); SecureDocs.handle(c, m("tabs.sel.gadd.g9"))
        assertEquals(listOf("pin[3]true", "gnew[3]Readingfalse", "gadd[3]g9"), log)
        InternalDocs.tabsHost = null; InternalDocs.clearDraft()
    }
    @Test fun secureTabsPrivateSegmentStaysClosedWhileLocked() {
        InternalDocs.sensitiveInTab = false; InternalDocs.clearDraft()
        val all = listOf(InternalDocs.TabsHost.T(1, "Alpha", "https://a.example/", "a.example", true, false, false, 0, ""), InternalDocs.TabsHost.T(3, "Hidden", "https://p.example/", "", false, false, true, 0, ""))
        var allowed = false
        InternalDocs.tabsHost = object : InternalDocs.TabsHost { override fun tabs() = all; override fun thumb(h: Int): String? = null; override fun privAllowed() = allowed
            override fun closeMany(hs: List<Int>) {}; override fun setPinned(hs: List<Int>, pinned: Boolean) {}; override fun groupNew(hs: List<Int>, name: String, priv: Boolean) {}; override fun groupAdd(hs: List<Int>, gid: String) {}; override fun groups(priv: Boolean) = emptyList<Pair<String, String>>(); override fun closeAll(priv: Boolean) {}; override fun dupCount(priv: Boolean) = 0; override fun closeDupes(priv: Boolean) {}; override fun canSort(site: Boolean, priv: Boolean) = false; override fun sort(site: Boolean, priv: Boolean) {}; override fun siteGroupCount() = 0 to 0; override fun groupBySite() {}; override fun closedCount() = 0; override fun reopenClosed() {}; override fun curInKind(priv: Boolean) = false; override fun groupWithCurrent(name: String, priv: Boolean) {}; override fun bookmarkTabs(hs: List<Int>) {}; override fun shareTabs(hs: List<Int>) = false; override fun bookmarkAllCount() = 0; override fun bookmarkAll() {}; override fun linkCount() = 0; override fun copyLinks() {}; override fun shareLinks() {}; override fun canSaveSession() = false; override fun saveSession(name: String) = false; override fun sessionCount() = 0; override fun staleCount(age: Int) = 0; override fun closeStale(age: Int) {}; override fun tabMenu(h: Int) = listOf(Triple("dup", "Duplicate", false), Triple("others", "Close others", true)); override fun tabDo(h: Int, id: String) { tabLog.add("$h$id") }; override fun authPrivate(done: () -> Unit) { allowed = true; done() }; override fun columns() = 2; override fun renameGroup(gid: String, name: String) {}; override fun recolorGroup(gid: String) {}; override fun ungroup(gid: String) {}; override fun clearHistoryAsk() {}; override fun openAddr(addr: String) {}
            override fun open(h: Int) {}; override fun close(h: Int) {}; override fun pin(h: Int) {}; override fun newTab(priv: Boolean) {} }
        fun m(q: String) = BridgeGate.Msg.Ok("doc", "act", JSONObject().put("p", "tabs").put("q", q).put("v", ""))
        allowed = false; var s = SecureDocs.handle(c, BridgeGate.Msg.Ok("doc", "ready", JSONObject().put("p", "tabs"))).toString(); assertFalse(s.contains("Hidden")); assertTrue(s.contains("Alpha"))
        allowed = true; s = SecureDocs.handle(c, m("tabs.seg.1")).toString(); assertTrue(s.contains("Hidden")); assertFalse(s.contains("Alpha"))
        allowed = false; s = SecureDocs.handle(c, BridgeGate.Msg.Ok("doc", "ready", JSONObject().put("p", "tabs"))).toString(); assertFalse(s.contains("Hidden"))   // lock came back: private view drops
        allowed = false; SecureDocs.handle(c, m("tabs.seg.1")); allowed = true   // locked: the tap asks the phone lock (stub approves), then the private view opens
        assertTrue(SecureDocs.handle(c, BridgeGate.Msg.Ok("doc", "ready", JSONObject().put("p", "tabs"))).toString().contains("Hidden"))
        InternalDocs.tabsHost = null; InternalDocs.clearDraft()
    }
    @Test fun secureTabsOverflowActionsNeedTheirAskWhereTheyDestroy() {
        InternalDocs.sensitiveInTab = false; InternalDocs.clearDraft()
        val log = ArrayList<String>()
        val all = listOf(InternalDocs.TabsHost.T(1, "Alpha", "https://a.example/", "a.example", true, false, false, 0, ""), InternalDocs.TabsHost.T(2, "Beta", "https://a.example/", "a.example", false, true, false, 0, ""))
        InternalDocs.tabsHost = object : InternalDocs.TabsHost { override fun tabs() = all; override fun thumb(h: Int): String? = null; override fun privAllowed() = true
            override fun closeMany(hs: List<Int>) {}; override fun setPinned(hs: List<Int>, pinned: Boolean) {}; override fun groupNew(hs: List<Int>, name: String, priv: Boolean) {}; override fun groupAdd(hs: List<Int>, gid: String) {}; override fun groups(priv: Boolean) = emptyList<Pair<String, String>>(); override fun closeAll(priv: Boolean) { log.add("closeAll$priv") }; override fun dupCount(priv: Boolean) = 2; override fun closeDupes(priv: Boolean) { log.add("dupes") }; override fun canSort(site: Boolean, priv: Boolean) = true; override fun sort(site: Boolean, priv: Boolean) { log.add("sort$site") }; override fun siteGroupCount() = 1 to 2; override fun groupBySite() { log.add("gsite") }; override fun closedCount() = 1; override fun reopenClosed() { log.add("reopen") }; override fun curInKind(priv: Boolean) = true; override fun groupWithCurrent(name: String, priv: Boolean) { log.add("gcur$name") }; override fun bookmarkTabs(hs: List<Int>) { log.add("bm$hs") }; override fun shareTabs(hs: List<Int>): Boolean { log.add("sh$hs"); return true }; override fun bookmarkAllCount() = 2; override fun bookmarkAll() { log.add("bmall") }; override fun linkCount() = 2; override fun copyLinks() { log.add("copy") }; override fun shareLinks() { log.add("sharel") }; override fun canSaveSession() = true; override fun saveSession(name: String): Boolean { log.add("sess$name"); return true }; override fun sessionCount() = 1; override fun staleCount(age: Int) = 3; override fun closeStale(age: Int) { log.add("stale$age") }; override fun tabMenu(h: Int) = listOf(Triple("dup", "Duplicate", false), Triple("others", "Close others", true)); override fun tabDo(h: Int, id: String) { tabLog.add("$h$id") }; override fun authPrivate(done: () -> Unit) { log.add("auth"); if (allowedLater) done() }; override fun columns() = 2; override fun renameGroup(gid: String, name: String) { log.add("ren$gid$name") }; override fun recolorGroup(gid: String) { log.add("col$gid") }; override fun ungroup(gid: String) { log.add("ung$gid") }; override fun clearHistoryAsk() { log.add("hist") }; override fun openAddr(addr: String) { log.add("addr$addr") }

            override fun open(h: Int) {}; override fun close(h: Int) {}; override fun pin(h: Int) {}; override fun newTab(priv: Boolean) {} }
        fun m(q: String, v: String = "") = BridgeGate.Msg.Ok("doc", "act", JSONObject().put("p", "tabs").put("q", q).put("v", v))
        assertEquals("err", SecureDocs.handle(c, m("tabs.closeall.ok")).getString("c")); assertEquals("err", SecureDocs.handle(c, m("tabs.dupes.ok")).getString("c")); assertEquals("err", SecureDocs.handle(c, m("tabs.gsite.ok")).getString("c")); assertTrue(log.isEmpty())
        SecureDocs.handle(c, m("tabs.closeall.ask")); SecureDocs.handle(c, m("tabs.closeall.ok")); SecureDocs.handle(c, m("tabs.dupes.ask")); SecureDocs.handle(c, m("tabs.dupes.ok")); SecureDocs.handle(c, m("tabs.gsite.ask")); SecureDocs.handle(c, m("tabs.gsite.ok"))
        SecureDocs.handle(c, m("tabs.sort.site")); SecureDocs.handle(c, m("tabs.sort.title")); SecureDocs.handle(c, m("tabs.reopen")); SecureDocs.handle(c, m("tabs.gcur", " Mine "))
        assertEquals(listOf("closeAllfalse", "dupes", "gsite", "sorttrue", "sortfalse", "reopen", "gcurMine"), log)
        InternalDocs.tabsHost = null; InternalDocs.clearDraft()
    }
    @Test fun secureTabsBookmarkShareSessionsStaleHistoryAndSettingsRoutes() {
        InternalDocs.sensitiveInTab = false; InternalDocs.clearDraft()
        val log = ArrayList<String>()
        val all = listOf(InternalDocs.TabsHost.T(1, "Alpha", "https://a.example/", "a.example", true, false, false, 0, ""), InternalDocs.TabsHost.T(2, "Beta", "https://b.example/", "b.example", false, false, false, 0, ""))
        InternalDocs.tabsHost = object : InternalDocs.TabsHost { override fun tabs() = all; override fun thumb(h: Int): String? = null; override fun privAllowed() = true
            override fun closeMany(hs: List<Int>) { log.add("closeMany$hs") }; override fun setPinned(hs: List<Int>, pinned: Boolean) {}; override fun groupNew(hs: List<Int>, name: String, priv: Boolean) {}; override fun groupAdd(hs: List<Int>, gid: String) {}; override fun groups(priv: Boolean) = emptyList<Pair<String, String>>();
            override fun closeAll(priv: Boolean) {}; override fun dupCount(priv: Boolean) = 0; override fun closeDupes(priv: Boolean) {}; override fun canSort(site: Boolean, priv: Boolean) = false; override fun sort(site: Boolean, priv: Boolean) {}; override fun siteGroupCount() = 0 to 0; override fun groupBySite() {}; override fun closedCount() = 0; override fun reopenClosed() {}; override fun curInKind(priv: Boolean) = false; override fun groupWithCurrent(name: String, priv: Boolean) {}; override fun bookmarkTabs(hs: List<Int>) { log.add("bm$hs") }; override fun shareTabs(hs: List<Int>): Boolean { log.add("sh$hs"); return true }; override fun bookmarkAllCount() = 2; override fun bookmarkAll() { log.add("bmall") }; override fun linkCount() = 2; override fun copyLinks() { log.add("copy") }; override fun shareLinks() { log.add("sharel") }; override fun canSaveSession() = true; override fun saveSession(name: String): Boolean { log.add("sess$name"); return true }; override fun sessionCount() = 1; override fun staleCount(age: Int) = 3; override fun closeStale(age: Int) { log.add("stale$age") }; override fun tabMenu(h: Int) = listOf(Triple("dup", "Duplicate", false), Triple("others", "Close others", true)); override fun tabDo(h: Int, id: String) { tabLog.add("$h$id") }; override fun authPrivate(done: () -> Unit) { log.add("auth"); if (allowedLater) done() }; override fun columns() = 2; override fun renameGroup(gid: String, name: String) { log.add("ren$gid$name") }; override fun recolorGroup(gid: String) { log.add("col$gid") }; override fun ungroup(gid: String) { log.add("ung$gid") }; override fun clearHistoryAsk() { log.add("hist") }; override fun openAddr(addr: String) { log.add("addr$addr") }
            override fun open(h: Int) {}; override fun close(h: Int) {}; override fun pin(h: Int) {}; override fun newTab(priv: Boolean) {} }
        fun m(q: String, v: String = "") = BridgeGate.Msg.Ok("doc", "act", JSONObject().put("p", "tabs").put("q", q).put("v", v))
        for (k in listOf("tabs.bmall.ok", "tabs.stale.1.ok", "tabs.cm.ok")) assertEquals("err", SecureDocs.handle(c, m(k)).getString("c")); assertTrue(log.isEmpty())
        SecureDocs.handle(c, m("tabs.bmall.ask")); SecureDocs.handle(c, m("tabs.bmall.ok")); SecureDocs.handle(c, m("tabs.links.copy")); SecureDocs.handle(c, m("tabs.links.share")); SecureDocs.handle(c, m("tabs.sess.save", " Trip "))
        SecureDocs.handle(c, m("tabs.sess.open")); SecureDocs.handle(c, m("tabs.stale.1.ask")); SecureDocs.handle(c, m("tabs.stale.1.ok")); SecureDocs.handle(c, m("tabs.hist")); SecureDocs.handle(c, m("tabs.settings"))
        SecureDocs.handle(c, m("tabs.q", "alp")); SecureDocs.handle(c, m("tabs.cm.ask")); SecureDocs.handle(c, m("tabs.cm.ok")); SecureDocs.handle(c, m("tabs.q", ""))
        SecureDocs.handle(c, m("tabs.select")); SecureDocs.handle(c, m("tab.open.2")); SecureDocs.handle(c, m("tabs.sel.bm")); SecureDocs.handle(c, m("tabs.select")); SecureDocs.handle(c, m("tab.open.2")); SecureDocs.handle(c, m("tabs.sel.share"))
        assertEquals(listOf("bmall", "copy", "sharel", "sessTrip", "addrtiwari://sessions", "stale1", "hist", "addrtiwari://settings", "closeMany[1]", "bm[2]", "sh[2]"), log)
        InternalDocs.tabsHost = null; InternalDocs.clearDraft()
    }
    @Test fun secureTabsGroupHeaderMenuRenameRecolourUngroupWithAsk() {
        InternalDocs.sensitiveInTab = false; InternalDocs.clearDraft()
        val log = ArrayList<String>()
        val all = listOf(InternalDocs.TabsHost.T(2, "Beta", "https://b.example/", "b.example", true, false, false, 0xFF112233.toInt(), "Work", "g9"), InternalDocs.TabsHost.T(5, "Free tab", "https://f.example/", "f.example", false, false, false, 0, "", ""))
        InternalDocs.tabsHost = object : InternalDocs.TabsHost { override fun tabs() = all; override fun thumb(h: Int): String? = null; override fun privAllowed() = true
            override fun closeMany(hs: List<Int>) { log.add("closeMany$hs") }; override fun setPinned(hs: List<Int>, pinned: Boolean) { log.add("pin$hs$pinned") }; override fun groupNew(hs: List<Int>, name: String, priv: Boolean) { log.add("gnew$hs$name$priv") }; override fun groupAdd(hs: List<Int>, gid: String) { log.add("gadd$hs$gid") }; override fun groups(priv: Boolean) = listOf("g9" to "Work"); override fun closeAll(priv: Boolean) { log.add("closeAll$priv") }; override fun dupCount(priv: Boolean) = 2; override fun closeDupes(priv: Boolean) { log.add("dupes") }; override fun canSort(site: Boolean, priv: Boolean) = true; override fun sort(site: Boolean, priv: Boolean) { log.add("sort$site") }; override fun siteGroupCount() = 1 to 2; override fun groupBySite() { log.add("gsite") }; override fun closedCount() = 1; override fun reopenClosed() { log.add("reopen") }; override fun curInKind(priv: Boolean) = true; override fun groupWithCurrent(name: String, priv: Boolean) { log.add("gcur$name") }; override fun bookmarkTabs(hs: List<Int>) { log.add("bm$hs") }; override fun shareTabs(hs: List<Int>): Boolean { log.add("sh$hs"); return true }; override fun bookmarkAllCount() = 2; override fun bookmarkAll() { log.add("bmall") }; override fun linkCount() = 2; override fun copyLinks() { log.add("copy") }; override fun shareLinks() { log.add("sharel") }; override fun canSaveSession() = true; override fun saveSession(name: String): Boolean { log.add("sess$name"); return true }; override fun sessionCount() = 1; override fun staleCount(age: Int) = 3; override fun closeStale(age: Int) { log.add("stale$age") }; override fun tabMenu(h: Int) = listOf(Triple("dup", "Duplicate", false), Triple("others", "Close others", true)); override fun tabDo(h: Int, id: String) { tabLog.add("$h$id") }; override fun authPrivate(done: () -> Unit) { log.add("auth"); if (allowedLater) done() }; override fun columns() = 2; override fun renameGroup(gid: String, name: String) { log.add("ren$gid$name") }; override fun recolorGroup(gid: String) { log.add("col$gid") }; override fun ungroup(gid: String) { log.add("ung$gid") }; override fun clearHistoryAsk() { log.add("hist") }; override fun openAddr(addr: String) { log.add("addr$addr") }
            override fun open(h: Int) { log.add("open$h") }; override fun close(h: Int) { log.add("close$h") }; override fun pin(h: Int) { log.add("pin1x$h") }; override fun newTab(priv: Boolean) { log.add("new") } }
        fun m(q: String, v: String = "") = BridgeGate.Msg.Ok("doc", "act", JSONObject().put("p", "tabs").put("q", q).put("v", v))
        assertEquals("err", SecureDocs.handle(c, m("tabs.grename.g9", "x")).getString("c"))   // menu not open: not a control
        SecureDocs.handle(c, m("tabs.gmenu.g9")); SecureDocs.handle(c, m("tabs.grename.g9", " Jobs ")); assertTrue(SecureDocs.handle(c, m("tabs.gcolor.g9")).toString().contains("tabs.gadd.g9.5")); SecureDocs.handle(c, m("tabs.gadd.g9.5"))
        assertEquals("err", SecureDocs.handle(c, m("tabs.gungroup.g9.ok")).getString("c"))
        SecureDocs.handle(c, m("tabs.gungroup.g9.ask")); SecureDocs.handle(c, m("tabs.gungroup.g9.ok"))
        assertEquals(listOf("reng9Jobs", "colg9", "gadd[5]g9", "ungg9"), log)
        InternalDocs.tabsHost = null; InternalDocs.clearDraft()
    }
    @Test fun secureTabsDeniedOrLateAuthNeverOpensPrivateView() {
        InternalDocs.sensitiveInTab = false; InternalDocs.clearDraft()
        var allowed = false; var pending: (() -> Unit)? = null; var pushed = 0
        InternalDocs.pushRefresh = { pushed++ }
        val all = listOf(InternalDocs.TabsHost.T(1, "Alpha", "https://a.example/x", "a.example", true, false, false, 0, "", ""), InternalDocs.TabsHost.T(2, "Hidden", "https://hidden.example/", "hidden.example", false, false, true, 0, "", ""))
        InternalDocs.tabsHost = object : InternalDocs.TabsHost { override fun tabs() = all; override fun thumb(h: Int): String? = if (h == 2) "data:image/jpeg;base64,PRIV" else null; override fun privAllowed() = allowed
            override fun tabMenu(h: Int) = listOf(Triple("dup", "Duplicate", false), Triple("others", "Close others", true)); override fun tabDo(h: Int, id: String) { tabLog.add("$h$id") }; override fun authPrivate(done: () -> Unit) { pending = done }
            override fun closeMany(hs: List<Int>) {}; override fun setPinned(hs: List<Int>, pinned: Boolean) {}; override fun groupNew(hs: List<Int>, name: String, priv: Boolean) {}; override fun groupAdd(hs: List<Int>, gid: String) {}; override fun groups(priv: Boolean) = emptyList<Pair<String, String>>(); override fun closeAll(priv: Boolean) {}; override fun dupCount(priv: Boolean) = 0; override fun closeDupes(priv: Boolean) {}; override fun canSort(site: Boolean, priv: Boolean) = false; override fun sort(site: Boolean, priv: Boolean) {}; override fun siteGroupCount() = 0 to 0; override fun groupBySite() {}; override fun closedCount() = 0; override fun reopenClosed() {}; override fun curInKind(priv: Boolean) = false; override fun groupWithCurrent(name: String, priv: Boolean) {}; override fun bookmarkTabs(hs: List<Int>) {}; override fun shareTabs(hs: List<Int>) = false; override fun bookmarkAllCount() = 0; override fun bookmarkAll() {}; override fun linkCount() = 0; override fun copyLinks() {}; override fun shareLinks() {}; override fun canSaveSession() = false; override fun saveSession(name: String) = false; override fun sessionCount() = 0; override fun columns() = 2; override fun renameGroup(gid: String, name: String) {}; override fun recolorGroup(gid: String) {}; override fun ungroup(gid: String) {}; override fun staleCount(age: Int) = 0; override fun closeStale(age: Int) {}; override fun clearHistoryAsk() {}; override fun openAddr(addr: String) {}
            override fun open(h: Int) {}; override fun close(h: Int) {}; override fun pin(h: Int) {}; override fun newTab(priv: Boolean) {} }
        fun act(q: String) = SecureDocs.handle(c, BridgeGate.Msg.Ok("doc", "act", JSONObject().put("p", "tabs").put("q", q).put("v", ""))).toString()
        fun ready() = SecureDocs.handle(c, BridgeGate.Msg.Ok("doc", "ready", JSONObject().put("p", "tabs"))).toString()
        // denied: the prompt never returns; nothing private appears and no refresh is pushed
        var s = act("tabs.seg.1"); assertFalse(s.contains("Hidden")); assertFalse(s.contains("PRIV")); assertFalse(s.contains("hidden.example")); assertEquals(0, pushed)
        assertEquals("err", SecureDocs.handle(c, BridgeGate.Msg.Ok("doc", "act", JSONObject().put("p", "tabs").put("q", "tabs.open.2").put("v", ""))).getString("c").let { if (ready().contains("Hidden")) "leak" else "err" })
        // a callback that says "done" while the lock is still on does nothing
        pending?.invoke(); assertEquals(0, pushed); assertFalse(ready().contains("Hidden"))
        // late approval after the page was left (tab navigation) cannot unlock a later visit
        act("tabs.seg.1"); val late = pending; InternalDocs.wipeSecure(); allowed = true
        late?.invoke(); assertEquals(0, pushed); assertFalse(ready().contains("Hidden"))
        // a fresh, current approval does open it and pushes one content-free refresh
        allowed = false; act("tabs.seg.1"); allowed = true; pending?.invoke(); assertEquals(1, pushed); assertTrue(ready().contains("Hidden"))
        InternalDocs.pushRefresh = null; InternalDocs.tabsHost = null; InternalDocs.wipeSecure(); InternalDocs.clearDraft()
    }
    @Test fun secureTabsPerTabMenuRunsItemsAndConfirmsDestructiveOnes() {
        InternalDocs.sensitiveInTab = false; InternalDocs.clearDraft(); tabLog.clear()
        val all = listOf(InternalDocs.TabsHost.T(1, "Alpha", "https://a.example/x", "a.example", true, false, false, 0, "", ""))
        InternalDocs.tabsHost = object : InternalDocs.TabsHost { override fun tabs() = all; override fun thumb(h: Int): String? = null; override fun privAllowed() = true
            override fun closeMany(hs: List<Int>) {}; override fun setPinned(hs: List<Int>, pinned: Boolean) {}; override fun groupNew(hs: List<Int>, name: String, priv: Boolean) {}; override fun groupAdd(hs: List<Int>, gid: String) {}; override fun groups(priv: Boolean) = emptyList<Pair<String, String>>(); override fun closeAll(priv: Boolean) {}; override fun dupCount(priv: Boolean) = 0; override fun closeDupes(priv: Boolean) {}; override fun canSort(site: Boolean, priv: Boolean) = false; override fun sort(site: Boolean, priv: Boolean) {}; override fun siteGroupCount() = 0 to 0; override fun groupBySite() {}; override fun closedCount() = 0; override fun reopenClosed() {}; override fun curInKind(priv: Boolean) = false; override fun groupWithCurrent(name: String, priv: Boolean) {}; override fun bookmarkTabs(hs: List<Int>) {}; override fun shareTabs(hs: List<Int>) = false; override fun bookmarkAllCount() = 0; override fun bookmarkAll() {}; override fun linkCount() = 0; override fun copyLinks() {}; override fun shareLinks() {}; override fun canSaveSession() = false; override fun saveSession(name: String) = false; override fun sessionCount() = 0; override fun columns() = 2; override fun renameGroup(gid: String, name: String) {}; override fun recolorGroup(gid: String) {}; override fun ungroup(gid: String) {}; override fun staleCount(age: Int) = 0; override fun closeStale(age: Int) {}; override fun clearHistoryAsk() {}; override fun openAddr(addr: String) {}
            override fun tabMenu(h: Int) = listOf(Triple("dup", "Duplicate", false), Triple("others", "Close others", true)); override fun tabDo(h: Int, id: String) { tabLog.add("$h$id") }; override fun authPrivate(done: () -> Unit) {}
            override fun open(h: Int) {}; override fun close(h: Int) {}; override fun pin(h: Int) {}; override fun newTab(priv: Boolean) {} }
        fun act(q: String) = SecureDocs.handle(c, BridgeGate.Msg.Ok("doc", "act", JSONObject().put("p", "tabs").put("q", q).put("v", ""))).toString()
        assertEquals("{\"c\":\"err\"}", act("tabs.tm.1.dup"))                 // menu not open: not a control
        assertTrue(act("tab.menu.1").contains("tabs.tm.1.dup"))
        act("tabs.tm.1.others.ok"); assertTrue(tabLog.isEmpty())                  // no confirm without the ask
        act("tabs.tm.1.others.ask"); assertTrue(tabLog.isEmpty()); act("tabs.tm.1.others.ok"); assertEquals(listOf("1others"), tabLog)
        act("tab.menu.1"); act("tabs.tm.1.dup"); assertEquals(listOf("1others", "1dup"), tabLog)
        InternalDocs.tabsHost = null; InternalDocs.clearDraft()
    }
}
