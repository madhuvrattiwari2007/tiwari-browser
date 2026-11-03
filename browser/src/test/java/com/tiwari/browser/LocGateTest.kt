package com.tiwari.browser
import org.junit.Assert.*
import org.junit.Test
class LocGateTest {
    private val g = "https://www.google.com:443"
    private val u = 1000L + LocGate.WINDOW_MS
    @Test fun origins() {
        assertEquals(g, LocGate.origin("https://WWW.Google.com/search?q=1"))
        assertEquals(g, LocGate.origin("https://www.google.com:443/"))
        assertEquals("http://a.com:80", LocGate.origin("http://a.com"))
        assertEquals("http://a.com:8080", LocGate.origin("http://a.com:8080/x"))
        assertNotEquals(LocGate.origin("http://a.com"), LocGate.origin("https://a.com"))   // scheme matters
        assertNotEquals(LocGate.origin("https://a.com"), LocGate.origin("https://a.com:8443")) // port matters
        assertNull(LocGate.origin("about:blank")); assertNull(LocGate.origin("file:///x")); assertNull(LocGate.origin("data:text/html,x"))
        assertNull(LocGate.origin(null)); assertNull(LocGate.origin("")); assertNull(LocGate.origin("not a url"))
        assertNull(LocGate.origin("resource://android/assets/home.html"))
    }
    @Test fun window() {
        assertTrue(LocGate.open(g, u, g, g, 1000))
        assertTrue(LocGate.open(g, u, g, g, u - 1))
        assertFalse(LocGate.open(g, u, g, g, u))                                      // ended
        assertFalse(LocGate.open(g, u + 5, g, g, 1000))                               // longer than allowed
        assertFalse(LocGate.open(null, u, g, g, 1000))                                // never granted
        assertFalse(LocGate.open(g, u, "https://other.com:443", "https://other.com:443", 1000)) // other site
        assertFalse(LocGate.open(g, u, g, "https://ads.example:443", 1000))           // embedded frame
        assertFalse(LocGate.open(g, u, g, null, 1000))                                // unknown asker
        assertFalse(LocGate.open(g, u, null, g, 1000))
        assertFalse(LocGate.open(g, u, g, "http://www.google.com:80", 1000))          // same host, other scheme/port
    }
}

class LocWindowTest {
    private class T(val name: String)
    private val a = T("a"); private val b = T("b")
    private val url = "https://www.google.com/search?q=x"; private val o = "https://www.google.com:443"
    @Test fun tabScope() {
        val w = LocWindow<T>()
        assertFalse(w.allows(a, listOf(a, b), url, o, 0))                    // nothing granted
        assertTrue(w.grant(a, url, 0))
        assertTrue(w.allows(a, listOf(a, b), url, o, 1000))
        assertFalse(w.allows(b, listOf(a, b), url, o, 1000))                 // other tab, same site
        assertFalse(w.allows(null, listOf(a, b), url, o, 1000))              // unknown session
    }
    @Test fun revoke() {
        val w = LocWindow<T>(); w.grant(a, url, 0)
        w.onPageStart(b); assertTrue(w.allows(a, listOf(a, b), url, o, 1000)) // other tab loading does not end it
        assertFalse(w.allows(a, listOf(b), url, o, 1000))                    // tab closed
        w.onPageStart(a); assertFalse(w.allows(a, listOf(a, b), url, o, 1000)) // reload / navigation in that tab
    }
    @Test fun originAndTime() {
        val w = LocWindow<T>(); w.grant(a, url, 0)
        assertFalse(w.allows(a, listOf(a), "https://other.com/", o, 1000))   // tab moved to another site
        assertFalse(w.allows(a, listOf(a), url, "https://ads.example:443", 1000)) // embedded origin
        assertFalse(w.allows(a, listOf(a), url, o, LocGate.WINDOW_MS))       // expired
        assertFalse(LocWindow<T>().grant(a, "about:blank", 0))               // cannot open on a non-web page
        w.grant(b, "https://x.org/", 5); assertFalse(w.allows(a, listOf(a, b), url, o, 1000)) // a new grant replaces the old
    }
}
