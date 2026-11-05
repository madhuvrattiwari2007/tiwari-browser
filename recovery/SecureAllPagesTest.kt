package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Host-only: every page the secure Port may serve (SECURE_OK) answers ready with a real document
 *  built by its full interactive builder, while the same address in a release tab stays gated or
 *  explanation-only. Preserves which pages are interactive implementations vs placeholders.
 *  Engine side (extension load, Port delivery, session state, FLAG_SECURE) NOT tested here. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class SecureAllPagesTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private val base = "moz-extension://abc/page.html"
    private fun m(p: String, op: String) = BridgeGate.Msg.Ok("doc", op, JSONObject().put("p", p))
    private fun served() = InternalPages.Page.values().filter { InternalDocs.secureServes(it) }
    private val tools = setOf(InternalPages.Page.CALC, InternalPages.Page.LINKCLEAN, InternalPages.Page.QRCODE, InternalPages.Page.STARTSITES)
    private val sensitive = setOf(InternalPages.Page.NOTES, InternalPages.Page.OFFLINE, InternalPages.Page.PASSGEN, InternalPages.Page.TABS)

    @Before fun setUp() {
        L.ctx = c
        InternalDocs.userInputInTab = false; InternalDocs.sensitiveInTab = false
        InternalDocs.tabsHost = object : InternalDocs.TabsHost { val one = listOf(InternalDocs.TabsHost.T(1, "SAMPLE-fixture-not-real", "https://t1.example/", "t1.example", true, false, false, 0, ""))
            override fun tabs() = one; override fun thumb(h: Int): String? = null; override fun privAllowed() = true
            override fun closeMany(hs: List<Int>) {}; override fun setPinned(hs: List<Int>, pinned: Boolean) {}; override fun groupNew(hs: List<Int>, name: String, priv: Boolean) {}; override fun groupAdd(hs: List<Int>, gid: String) {}; override fun groups(priv: Boolean) = listOf<Pair<String, String>>(); override fun closeAll(priv: Boolean) {}; override fun dupCount(priv: Boolean) = 0; override fun closeDupes(priv: Boolean) {}; override fun canSort(site: Boolean, priv: Boolean) = false; override fun sort(site: Boolean, priv: Boolean) {}; override fun siteGroupCount() = 0 to 0; override fun groupBySite() {}; override fun closedCount() = 0; override fun reopenClosed() {}; override fun curInKind(priv: Boolean) = true; override fun groupWithCurrent(name: String, priv: Boolean) {}; override fun bookmarkTabs(hs: List<Int>) {}; override fun shareTabs(hs: List<Int>) = true; override fun bookmarkAllCount() = 0; override fun bookmarkAll() {}; override fun linkCount() = 1; override fun copyLinks() {}; override fun shareLinks() {}; override fun canSaveSession() = false; override fun saveSession(name: String) = false; override fun sessionCount() = 0; override fun columns() = 2; override fun renameGroup(gid: String, name: String) {}; override fun recolorGroup(gid: String) {}; override fun ungroup(gid: String) {}; override fun staleCount(age: Int) = 0; override fun closeStale(age: Int) {}; override fun clearHistoryAsk() {}; override fun openAddr(addr: String) {}
            override fun tabMenu(h: Int) = listOf<Triple<String, String, Boolean>>(); override fun tabDo(h: Int, id: String) {}; override fun authPrivate(done: () -> Unit) {}
            override fun open(h: Int) {}; override fun close(h: Int) {}; override fun pin(h: Int) {}; override fun newTab(priv: Boolean) {} }
    }
    @After fun tearDown() { InternalDocs.tabsHost = null; InternalDocs.wipeSecure(); InternalDocs.clearDraft(); InternalDocs.userInputInTab = Cfg.IN_TAB_USER_INPUT; InternalDocs.sensitiveInTab = false }

    @Test fun allTwentySecureOkPagesServeARealDocumentOverThePort() {
        assertEquals("SECURE_OK must stay 12 private-data + 4 sensitive + 4 tools", 20, served().size)
        for (pg in served()) {
            val name = InternalDocs.nameOf(pg)
            assertEquals("$name address carries only the page name", "$base?p=$name", secureUrlFor(base, pg))
            val r = SecureDocs.handle(c, m(name, "ready"))
            assertEquals("$name ready -> doc", "doc", r.getString("c"))
            assertTrue("$name doc has content blocks", r.getJSONObject("doc").getJSONArray("b").length() >= 1)
            assertTrue("$name reply fits the Port budget", PortPaging.bytes(r.toString()) + 120 <= PortPaging.REPLY_MAX)
            SecureDocs.handle(c, m(name, "leave"))
        }
    }

    @Test fun theFourToolsAreInteractiveOverThePortButExplanationOnlyInTab() {
        val gate = L.t(R.string.s_gate_note)
        for (pg in tools) {
            val name = InternalDocs.nameOf(pg)
            val inTab = InternalDocs.build(c, pg, InternalDocs.addrOf(pg))
            assertNotNull("$name still builds its explanation in a tab", inTab)
            assertTrue("$name in-tab build is the explanation only", InternalDoc.json(inTab!!).toString().contains(gate))
            val r = SecureDocs.handle(c, m(name, "ready"))
            assertEquals("doc", r.getString("c"))
            val js = r.toString()
            assertFalse("$name secure doc is NOT the explanation placeholder", js.contains(gate))
            val b = r.getJSONObject("doc").getJSONArray("b")
            var actionable = false
            for (i in 0 until b.length()) { if (b.getJSONObject(i).optString("q").isNotEmpty()) { actionable = true; break } }
            assertTrue("$name secure doc has at least one actionable control", actionable)
            SecureDocs.handle(c, m(name, "leave"))
        }
    }

    @Test fun privateDataAndSensitivePagesBuildNothingInAReleaseTab() {
        for (pg in served().filter { it !in tools }) {
            assertNull(InternalDocs.nameOf(pg) + " stays out of a release tab", InternalDocs.build(c, pg, InternalDocs.addrOf(pg)))
        }
        assertEquals(16, served().filter { it !in tools }.size)
        assertEquals(4, served().filter { it in sensitive }.size)
    }
}
