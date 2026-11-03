package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class ArchiveLinkTest {
    private fun c(u: String?) = ArchiveLink.clean(u)
    @Test fun dropsQueryAndFragmentKeepsHostAndPath() {
        assertEquals("https://news.site.org/a/b.html", c("https://News.Site.org/a/b.html?utm=1&x=2#top"))
        assertEquals("http://site.org/", c("http://site.org"))
        assertEquals("https://site.org/", c("https://site.org?q=1"))
    }
    @Test fun idnBecomesPunycode() { assertEquals("https://xn--bcher-kva.example.de/x", c("https://bücher.example.de/x")) }
    @Test fun refusesCredentialsPortsIpv6AndIps() {
        for (u in listOf("https://user:pw@site.org/a", "https://user@site.org/a", "https://us%40er@site.org/", "https://site.org:8443/a", "https://site.org:443/a", "https://[::1]/a", "https://192.168.1.5/a", "http://127.0.0.1/", "https://10.0.0.1:80/", "https://1.2.3.4.5/"))
            assertNull(u, c(u))
    }
    @Test fun refusesLocalAndInternalNames() {
        for (u in listOf("http://localhost/a", "https://printer.local/a", "https://wiki.internal/a", "https://router.lan/", "https://intranet/", "https://nas.home/", "https://x.onion/"))
            assertNull(u, c(u))
    }
    @Test fun refusesOtherSchemesAndGarbage() {
        for (u in listOf("file:///sdcard/a.html", "content://x/y", "about:blank", "javascript:alert(1)", "data:text/html,hi", "ftp://site.org/a", "https://", "", "not a url", "https://site.org/a b", "https://site.org\\evil"))
            assertNull(u, c(u))
        assertNull(c(null)); assertNull(c("https://site.org/" + "a".repeat(2100)))
    }
    @Test fun refusesPathsThatLookLikeTokensRatherThanGuess() {
        assertNull(c("https://site.org/reset/abc")); assertNull(c("https://site.org/invite/team"))
        assertNull(c("https://site.org/d/1a2b3c4d5e6f7a8b9c0d1e2f3a4b")); assertNull(c("https://site.org/u@name"))
        assertEquals("https://site.org/blog/my-title", c("https://site.org/blog/my-title"))
    }
    @Test fun targetIsOnlyArchiveOrgPlusCleanedAddress() {
        assertEquals("https://web.archive.org/web/https://site.org/a", ArchiveLink.target("https://site.org/a"))
    }
}
