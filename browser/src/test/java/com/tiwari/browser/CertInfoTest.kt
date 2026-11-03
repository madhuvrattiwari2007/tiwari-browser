package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class CertInfoTest {
    @Test fun nameTakesCnThenOrganisation() {
        assertEquals("example.org", CertInfo.name("CN=example.org,O=Example Inc,C=US"))
        assertEquals("Example Inc", CertInfo.name("O=Example Inc,C=US"))
        assertEquals("R3", CertInfo.name("CN=R3,O=Let's Encrypt,C=US"))
        assertEquals("Acme, Inc", CertInfo.name("O=Acme\\, Inc,C=US"))
        assertNull(CertInfo.name("C=US")); assertNull(CertInfo.name("")); assertNull(CertInfo.name(null))
    }
    @Test fun controlCharactersAreDroppedAndLengthBounded() {
        assertEquals("ab", CertInfo.name("CN=a\u0007b")); assertEquals(120, CertInfo.name("CN=" + "x".repeat(500))!!.length)
    }
    private fun ci(host: String?) = CertInfo(host, host?.let { "https://$it" }, "s", "i", 1L, false, false)
    @Test fun appliesOnlyToTheSameHostWhileSecure() {
        assertTrue(ci("example.org").applies("https://example.org/a", true)); assertTrue(ci("Example.org").applies("https://EXAMPLE.org/", true))
        assertFalse(ci("example.org").applies("https://other.org/", true)); assertFalse(ci("example.org").applies("https://example.org/", false)); assertFalse(ci("example.org").applies("https://example.org/", null))
        assertFalse(ci(null).applies("https://example.org/", true)); assertFalse(ci("example.org").applies("about:blank", true))
    }
    @Test fun hasCertOnlyWithSomething() { assertFalse(CertInfo("h", "https://h", null, null, null, true, false).hasCert()); assertTrue(CertInfo("h", "https://h", null, "i", null, false, false).hasCert()) }
    @Test fun sameOriginKeepsOnlyForSameSchemeHostPort() {
        assertTrue(CertInfo.sameOrigin("https://a.org/x", "https://a.org/y#z")); assertTrue(CertInfo.sameOrigin("https://A.org/", "https://a.org/p?q=1"))
        assertFalse(CertInfo.sameOrigin("https://a.org/", "http://a.org/")); assertFalse(CertInfo.sameOrigin("https://a.org/", "https://b.org/")); assertFalse(CertInfo.sameOrigin("https://a.org/", "https://a.org:8443/"))
        assertFalse(CertInfo.sameOrigin(null, "https://a.org/")); assertFalse(CertInfo.sameOrigin("about:blank", "about:blank"))
    }
    @Test fun mixedAppliesOnlyToTheNamedOrigin() {
        val c = CertInfo(null, "https://a.org", null, null, null, false, true)
        assertTrue(c.mixedApplies("https://a.org/p")); assertFalse(c.mixedApplies("https://b.org/")); assertFalse(c.mixedApplies("http://a.org/")); assertFalse(c.mixedApplies("https://a.org:8443/")); assertTrue(c.mixedApplies("https://a.org:443/")); assertFalse(CertInfo(null, "null", null, null, null, false, true).mixedApplies("https://a.org/")); assertFalse(CertInfo(null, null, null, null, null, false, true).mixedApplies("https://a.org/"))
    }
}
