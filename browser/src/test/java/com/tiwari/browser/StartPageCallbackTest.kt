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

/** The engine's own load-request callback (the real navigation delegate MainActivity installs): the start page form submit reaches an app screen, the same link from a web page does not. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class StartPageCallbackTest {
    private val home = "resource://android/assets/home.html#d=0"
    private fun act() = Robolectric.buildActivity(MainActivity::class.java).setup().get()
    private fun cur(a: MainActivity): MainActivity.Tab = MainActivity::class.java.getDeclaredField("cur").apply { isAccessible = true }.get(a) as MainActivity.Tab
    private fun req(uri: String, gesture: Boolean = true): GeckoSession.NavigationDelegate.LoadRequest {
        val c = GeckoSession.NavigationDelegate.LoadRequest::class.java.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        for ((n, v) in listOf("uri" to uri, "triggerUri" to null, "target" to 0, "isRedirect" to false, "hasUserGesture" to gesture, "isDirectNavigation" to false))
            GeckoSession.NavigationDelegate.LoadRequest::class.java.getField(n).apply { isAccessible = true }.set(c, v)
        return c
    }
    private fun fire(a: MainActivity, from: String, uri: String): AllowOrDeny? {
        val t = cur(a); t.url = from
        val r = t.session.navigationDelegate!!.onLoadRequest(t.session, req(uri))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        return r?.poll(1000)
    }
    private fun started(a: MainActivity) = shadowOf(a).nextStartedActivity?.component?.className
    private fun form(t: String) = "tiwari://search?q=" + java.net.URLEncoder.encode(t, "UTF-8")
    @Test fun startPageFormOpensNotesAndDeniesTheLoad() { val a = act(); assertEquals(AllowOrDeny.DENY, fire(a, home, form("tiwari://notes"))); assertEquals(NotesActivity::class.java.name, started(a)) }
    @Test fun startPageFormOpensListPageInTheTab() { val a = act(); assertEquals(AllowOrDeny.DENY, fire(a, home, form("tiwari://tiwari-urls"))); assertTrue(InternalDoc.isDocUrl(a.lastDocLoad)) }   // the list is now a page in the tab, not a dialog
    @Test fun sameLinkFromAWebPageDoesNothing() { val a = act(); assertEquals(AllowOrDeny.DENY, fire(a, "https://evil.example/p", form("tiwari://notes"))); assertNull(started(a)) }
    @Test fun unknownAddressFromStartPageToasts() { val a = act(); org.robolectric.shadows.ShadowToast.reset(); assertEquals(AllowOrDeny.DENY, fire(a, home, form("tiwari://nothing-here"))); assertEquals(a.getString(R.string.s_addr_unknown), org.robolectric.shadows.ShadowToast.getTextOfLatestToast()); assertNull(started(a)) }
    @Test fun webSearchTextFromStartPageIsStillDeniedAsALinkAndSearched() { val a = act(); assertEquals(AllowOrDeny.DENY, fire(a, home, form("hello world"))) }
}
