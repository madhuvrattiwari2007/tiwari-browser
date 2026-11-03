package com.tiwari.browser

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.geckoview.WebRequestError as W
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class ErrorPageTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private fun pg(k: ErrorPage.Kind, host: String?) = ErrorPage.html(k, host, { ctx.getString(it) }, { id, a -> ctx.getString(id, a) })
    @Test fun kinds() {
        assertEquals(ErrorPage.Kind.SB_MALWARE, ErrorPage.kind(W.ERROR_CATEGORY_SAFEBROWSING, W.ERROR_SAFEBROWSING_MALWARE_URI))
        assertEquals(ErrorPage.Kind.SB_PHISH, ErrorPage.kind(W.ERROR_CATEGORY_SAFEBROWSING, W.ERROR_SAFEBROWSING_PHISHING_URI))
        assertEquals(ErrorPage.Kind.SB_UNWANTED, ErrorPage.kind(W.ERROR_CATEGORY_SAFEBROWSING, W.ERROR_SAFEBROWSING_UNWANTED_URI))
        assertEquals(ErrorPage.Kind.SB_HARMFUL, ErrorPage.kind(W.ERROR_CATEGORY_SAFEBROWSING, W.ERROR_SAFEBROWSING_HARMFUL_URI))
        assertEquals(ErrorPage.Kind.SB_OTHER, ErrorPage.kind(W.ERROR_CATEGORY_SAFEBROWSING, 9999))
        assertEquals(ErrorPage.Kind.NETWORK, ErrorPage.kind(W.ERROR_CATEGORY_NETWORK, 1)); assertEquals(ErrorPage.Kind.NETWORK, ErrorPage.kind(W.ERROR_CATEGORY_PROXY, 1))
        assertEquals(ErrorPage.Kind.SECURITY, ErrorPage.kind(W.ERROR_CATEGORY_SECURITY, 1)); assertEquals(ErrorPage.Kind.OTHER, ErrorPage.kind(W.ERROR_CATEGORY_CONTENT, 1))
        assertEquals(ErrorPage.Kind.HTTPS_ONLY, ErrorPage.kind(W.ERROR_CATEGORY_NETWORK, W.ERROR_HTTPS_ONLY)); assertFalse(pg(ErrorPage.Kind.HTTPS_ONLY, "e.org").contains("connection and try again"))
        assertNull(ErrorPage.kind(W.ERROR_CATEGORY_UNKNOWN, 1))
    }
    @Test fun noScriptNoLinkNoButtonNoContinue() {
        for (k in ErrorPage.Kind.values()) { val h = pg(k, "example.org").lowercase()
            for (bad in listOf("<script", "<a ", "href", "<button", "<form", "<iframe", "onclick", "http://", "https://", "proceed", "continue anyway")) assertFalse("$k $bad", h.contains(bad))
        }
    }
    @Test fun sbPageNamesTheReportedKindAndSaysNothingLoaded() {
        val m = pg(ErrorPage.Kind.SB_MALWARE, "bad.example"); assertTrue(m.contains("harmful software")); assertTrue(m.contains("This page could not be opened")); assertFalse(m.contains("Nothing from the page"))
        assertTrue(pg(ErrorPage.Kind.SB_PHISH, null).contains("fake page")); assertTrue(pg(ErrorPage.Kind.SB_UNWANTED, null).contains("unwanted software"))
        assertFalse(pg(ErrorPage.Kind.NETWORK, null).contains("Safe Browsing"))
    }
    @Test fun hostIsEscapedAndOnlyHost() {
        assertEquals("evil.example", ErrorPage.hostOf("https://evil.example/path?q=secret#x")); assertNull(ErrorPage.hostOf("not a url")); assertNull(ErrorPage.hostOf(null))
        val h = pg(ErrorPage.Kind.NETWORK, "<script>alert(1)</script>"); assertFalse(h.contains("<script>alert")); assertTrue(h.contains("&lt;script&gt;"))
        assertFalse(pg(ErrorPage.Kind.NETWORK, "e.org").contains("secret"))
    }
    @Test fun dataUriIsNotHttpAndRoundTrips() {
        val h = pg(ErrorPage.Kind.SECURITY, "e.org"); val u = ErrorPage.dataUri(h)
        assertTrue(u.startsWith("data:text/html;charset=utf-8,")); assertFalse(u.lowercase().startsWith("http"))
        assertEquals(h, android.net.Uri.decode(u.removePrefix("data:text/html;charset=utf-8,")))
    }
}
object RenderErrPage {
    fun go(tag: String) {
        val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        java.io.File("/tmp/shots").mkdirs()
        for (k in listOf(ErrorPage.Kind.SB_PHISH, ErrorPage.Kind.SECURITY, ErrorPage.Kind.NETWORK))
            java.io.File("/tmp/shots/err_${k.name}_$tag.html").writeText(ErrorPage.html(k, "example.org", { c.getString(it) }, { id, a -> c.getString(id, a) }))
    }
}
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderErrEn { @Test fun go() = RenderErrPage.go("en") }
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderErrTa { @Test fun go() = RenderErrPage.go("ta") }
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderErrMl { @Test fun go() = RenderErrPage.go("ml") }
