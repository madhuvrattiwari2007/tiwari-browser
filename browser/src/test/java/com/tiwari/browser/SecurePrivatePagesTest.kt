package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The pages kept out of a tab by default can be served over the secure Port instead: same builders, text only in the Port reply. Host test of the app side only; the engine side (extension load, Port delivery, session state, FLAG_SECURE) is NOT tested here. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class SecurePrivatePagesTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    @After fun reset() { InternalDocs.userInputInTab = Cfg.IN_TAB_USER_INPUT; InternalDocs.wipeSecure(); InternalDocs.clearDraft() }
    private fun m(p: String, op: String, q: String = "", v: String = "") = BridgeGate.Msg.Ok("doc", op, JSONObject().put("p", p).put("q", q).put("v", v))
    @Test fun secureServingIsOnAndTypedInputStaysGated() {
        assertTrue(Cfg.SECURE_PAGES); assertFalse(Cfg.IN_TAB_USER_INPUT)
        InternalDocs.userInputInTab = false
        assertNull(InternalDocs.build(c, InternalPages.Page.HISTORY, "tiwari://history"))
        assertNull(secureUrlFor(null, InternalPages.Page.CALC)); assertNull(secureUrlFor("https://x", InternalPages.Page.CALC))
    }
    @Test fun secureRouteServesTheGatedPagesAndKeepsTextOutOfTheAddress() {
        InternalDocs.userInputInTab = false
        val base = "moz-extension://abc/page.html"
        for (pg in listOf(InternalPages.Page.CALC, InternalPages.Page.LINKCLEAN, InternalPages.Page.QRCODE, InternalPages.Page.STARTSITES, InternalPages.Page.HISTORY, InternalPages.Page.BOOKMARKS, InternalPages.Page.REMINDERS, InternalPages.Page.PRIVACY, InternalPages.Page.BROWSING)) {
            val u = secureUrlFor(base, pg)!!; assertEquals("$base?p=${InternalDocs.nameOf(pg)}", u)   // only a fixed page name, never text
            val r = SecureDocs.handle(c, m(InternalDocs.nameOf(pg), "ready")); assertEquals(pg.name, "doc", r.getString("c"))
        }
        val sample = "98765*4321 SAMPLE-fixture-not-real"
        SecureDocs.handle(c, m("calculator".let { InternalDocs.nameOf(InternalPages.Page.CALC) }, "act", "calc.in", "12*(3+4)"))
        val r = SecureDocs.handle(c, m(InternalDocs.nameOf(InternalPages.Page.CALC), "act", "calc.in", "12*(3+4)"))
        assertTrue("result is in the Port reply", r.toString().contains("84"))
        SecureDocs.handle(c, m(InternalDocs.nameOf(InternalPages.Page.CALC), "act", "calc.in", sample))
        assertTrue(InternalDocs.draftSummaryForTest().isNotEmpty())
        assertEquals("left", SecureDocs.handle(c, m(InternalDocs.nameOf(InternalPages.Page.CALC), "leave")).getString("c"))
        assertEquals("leaving the secure page wipes the drafts", "", InternalDocs.draftSummaryForTest())
        val inTab = InternalDocs.build(c, InternalPages.Page.CALC, "tiwari://calculator")!!
        assertFalse("the in-tab build still shows only the explanation", InternalDoc.json(inTab).toString().contains("84"))
    }
    @Test fun unknownPagesAndPrivateKeysAreRefused() {
        assertEquals("err", SecureDocs.handle(c, m("about", "ready")).getString("c"))   // a plain settings page is not served over the Port
        assertEquals("err", SecureDocs.handle(c, m("calculator", "act", "nope.key", "x")).getString("c"))
    }
    @Test fun aLongBookmarkListIsPagedOverThePortAndNextPreviousWork() {
        val pr = c.getSharedPreferences("tiwari", 0)
        BookmarkStore.put(pr, "bookmarks", (1..400).map { Bookmarks.Entry("SAMPLE-fixture-not-real शीर्षक $it " + "लम्बा".repeat(20), "https://sample.example/" + "a".repeat(200) + "/$it") })
        val nm = InternalDocs.nameOf(InternalPages.Page.BOOKMARKS)
        fun size(r: JSONObject) = PortPaging.bytes(r.toString()) + 120
        var r = SecureDocs.handle(c, m(nm, "ready")); assertEquals("doc", r.getString("c")); assertTrue(size(r) <= PortPaging.REPLY_MAX)
        val first = r.toString(); assertTrue(first.contains("_pp.next")); assertFalse(first.contains("_pp.prev"))
        r = SecureDocs.handle(c, m(nm, "act", "_pp.next")); assertTrue(size(r) <= PortPaging.REPLY_MAX); assertTrue(r.toString().contains("_pp.prev")); assertNotEquals(first, r.toString())
        r = SecureDocs.handle(c, m(nm, "act", "_pp.prev")); assertEquals(first, r.toString())
        r = SecureDocs.handle(c, m(nm, "act", "_pp.prev")); assertEquals("never below the first page", first, r.toString())
        SecureDocs.handle(c, m(nm, "leave"))
    }
    @Test fun everyServedPageNameFitsTheSecurePageAddressPattern() {
        val js = java.io.File("src/main/assets/secure/page.js").readText()
        val pat = Regex("""\[\?&\]p=\(\[([a-z_\-]+)\]\{1,(\d+)\}\)""").find(js) ?: throw AssertionError("page.js pattern not found")
        val cls = Regex("[" + pat.groupValues[1] + "]{1," + pat.groupValues[2] + "}")
        for (pg in InternalPages.Page.values().filter { InternalDocs.secureServes(it) }) assertTrue(pg.name + " name " + InternalDocs.nameOf(pg), cls.matches(InternalDocs.nameOf(pg)))
    }
}
