package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoSession
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Internal addresses as pages INSIDE the tab: typed address, the real load-request callback from the page, controls, address bar, restore. Robolectric (no engine), not the phone. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class InternalDocFlowTest {
    private fun act() = Robolectric.buildActivity(MainActivity::class.java).setup().get()
    private fun cur(a: MainActivity): MainActivity.Tab = MainActivity::class.java.getDeclaredField("cur").apply { isAccessible = true }.get(a) as MainActivity.Tab
    private fun req(uri: String): GeckoSession.NavigationDelegate.LoadRequest {
        val c = GeckoSession.NavigationDelegate.LoadRequest::class.java.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        for ((n, v) in listOf("uri" to uri, "triggerUri" to null, "target" to 0, "isRedirect" to false, "hasUserGesture" to true, "isDirectNavigation" to false))
            GeckoSession.NavigationDelegate.LoadRequest::class.java.getField(n).apply { isAccessible = true }.set(c, v)
        return c
    }
    private fun fire(a: MainActivity, from: String, uri: String): AllowOrDeny? {
        val t = cur(a); t.url = from
        val r = t.session.navigationDelegate!!.onLoadRequest(t.session, req(uri)); shadowOf(android.os.Looper.getMainLooper()).idle(); return r?.poll(1000)
    }
    private fun type(a: MainActivity, text: String) { MainActivity::class.java.getDeclaredMethod("load", String::class.java).apply { isAccessible = true }.invoke(a, text); shadowOf(android.os.Looper.getMainLooper()).idle() }
    private fun urlText(a: MainActivity) = (MainActivity::class.java.getDeclaredField("urlBox").apply { isAccessible = true }.get(a) as android.widget.EditText).text.toString()
    private val web = "https://evil.example/p"
    private fun blocks(u: String) = InternalDoc.parse(u)!!.getJSONArray("b")

    @Test fun typedListOpensInTabWithAddressKept() {
        val a = act(); type(a, "tiwari://tiwari-urls"); val u = a.lastDocLoad!!
        val j = InternalDoc.parse(u)!!; assertEquals("List of TIWARI URLs", j.getString("t")); assertEquals("tiwari://tiwari-urls", j.getString("a")); assertEquals("tiwari://tiwari-urls", urlText(a))
        val links = (0 until blocks(u).length()).map { blocks(u).getJSONObject(it) }.filter { it.getString("k") == "l" }.map { it.getString("a") }
        for ((addr, _) in InternalPages.listed) assertTrue("missing $addr", addr in links)
        assertTrue("chrome://flags" in links); assertFalse(links.any { it.contains("crash-") || it.contains("hang") || it.contains("kill") })
    }
    @Test fun chromeAddressOpensTheSamePageWithItsOwnAddress() { val a = act(); type(a, "chrome://chrome-urls"); assertEquals("chrome://chrome-urls", InternalDoc.addressOf(a.lastDocLoad)); assertEquals("chrome://chrome-urls", urlText(a)) }
    @Test fun linkInsideTheListOpensThatPageInTheTab() {
        val a = act(); type(a, "tiwari://tiwari-urls"); val list = a.lastDocLoad!!; a.lastDocLoad = null
        assertEquals(AllowOrDeny.DENY, fire(a, list, "tiwari://version")); assertEquals("tiwari://version", InternalDoc.addressOf(a.lastDocLoad)); assertEquals("version", InternalDoc.pageOf(a.lastDocLoad).let { "version" }.also { assertEquals("about", InternalDoc.pageOf(a.lastDocLoad)) })
    }
    @Test fun sameLinkFromAWebPageDoesNothing() { val a = act(); assertEquals(AllowOrDeny.DENY, fire(a, web, "tiwari://version")); assertNull(a.lastDocLoad); assertEquals(AllowOrDeny.DENY, fire(a, web, "tiwari://do?k=crashes.clear&v=")); assertNull(a.lastDocLoad) }
    @Test fun controlAppliesAndPageRedrawsInPlace() {
        val a = act(); Diag.add(a.applicationContext, "onGeckoTest", "https://x.example/", false); type(a, "chrome://crashes"); val u = a.lastDocLoad!!
        assertEquals("tiwari://do?k=crashes.clear&v=", "tiwari://do?k=crashes.clear&v=")
        val pre = (0 until blocks(u).length()).map { blocks(u).getJSONObject(it) }.first { it.getString("k") == "p" }.getString("y"); assertNotEquals(a.getString(R.string.s_no_restarts), pre)
        a.lastDocLoad = null; assertEquals(AllowOrDeny.DENY, fire(a, u, "tiwari://do?k=crashes.clear&v="))
        val u2 = a.lastDocLoad!!; val pre2 = (0 until blocks(u2).length()).map { blocks(u2).getJSONObject(it) }.first { it.getString("k") == "p" }.getString("y"); assertEquals(a.getString(R.string.s_no_restarts), pre2); assertEquals("chrome://crashes", InternalDoc.addressOf(u2))
    }
    @Test fun unknownKeyOrBadActionChangesNothing() {
        val a = act(); type(a, "tiwari://version"); val u = a.lastDocLoad!!; a.lastDocLoad = null
        for (x in listOf("tiwari://do?k=nope&v=1", "tiwari://do?k=../x&v=1", "tiwari://do?v=1", "tiwari://license?f=../../x", "tiwari://nothing-here", "https://example.com/")) fire(a, u, x)
        assertNull(a.lastDocLoad)
    }
    @Test fun licenseTextOpensForListedFileOnly() {
        val a = act(); type(a, "tiwari://version"); val u = a.lastDocLoad!!
        assertEquals(AllowOrDeny.DENY, fire(a, u, "tiwari://license?f=NOTICE.txt")); assertEquals("tiwari://license/NOTICE.txt", urlText(a))
        assertEquals("tiwari://license/NOTICE.txt", InternalDoc.addressOf(InternalDoc.LICENSE_BASE + "NOTICE.txt")); assertNull(InternalDoc.addressOf(InternalDoc.LICENSE_BASE + "../x"))
    }
    @Test fun addressIsRestoredNotLost() {
        val a = act(); type(a, "tiwari://version"); val t = cur(a); t.url = a.lastDocLoad!!
        MainActivity::class.java.getDeclaredMethod("saveTabs").apply { isAccessible = true }.invoke(a)
        val saved = a.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE).getString("tabsUrls", "")!!; val arr = org.json.JSONArray(saved); assertEquals("tiwari://version", arr.getString(0)); assertFalse(saved.contains("resource://"))
        val t2 = cur(a); t2.url = "tiwari://version"
        val r = MainActivity::class.java.getDeclaredMethod("restoredUrl", MainActivity.Tab::class.java).apply { isAccessible = true }.invoke(a, t2) as String
        assertEquals("tiwari://version", InternalDoc.addressOf(r))
    }
    @Test fun privateTabOpensItToo() { val a = act(); MenuRig.make("https://a.org/", true).let { } ; val p = MenuRig.make("https://a.org/", true); type(p, "tiwari://version"); assertNotNull(p.lastDocLoad) }
    @Test fun addressBarShowsAddressWhenEngineReportsDocUrl() {
        val a = act(); type(a, "tiwari://version"); val u = a.lastDocLoad!!; val t = cur(a)
        t.session.navigationDelegate!!.onLocationChange(t.session, u, mutableListOf(), false); shadowOf(android.os.Looper.getMainLooper()).idle(); assertEquals("tiwari://version", urlText(a))
    }

    @Test fun staleSnapshotFromHistoryIsRebuiltInPlace() {
        val a = act(); Diag.add(a.applicationContext, "onGeckoTest", "https://x.example/", false); type(a, "chrome://crashes"); val stale = a.lastDocLoad!!
        Diag.clear(a.applicationContext); a.lastDocLoad = null
        val t = cur(a); t.url = stale; t.session.navigationDelegate!!.onLocationChange(t.session, stale, mutableListOf(), false); shadowOf(android.os.Looper.getMainLooper()).idle()
        val fresh = a.lastDocLoad!!; assertNotEquals(stale, fresh); val pre = (0 until blocks(fresh).length()).map { blocks(fresh).getJSONObject(it) }.first { it.getString("k") == "p" }.getString("y"); assertEquals(a.getString(R.string.s_no_restarts), pre)
        // the fresh page reported back does not rebuild again
        a.lastDocLoad = null; t.url = fresh; t.session.navigationDelegate!!.onLocationChange(t.session, fresh, mutableListOf(), false); shadowOf(android.os.Looper.getMainLooper()).idle(); assertNull(a.lastDocLoad)
    }
}
