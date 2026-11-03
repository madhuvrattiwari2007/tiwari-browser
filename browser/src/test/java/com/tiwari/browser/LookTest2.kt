package com.tiwari.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class LinksOnlyTest {
    @Test fun dropsBlankAndDuplicates() {
        val l = listOf(Bookmarks.Entry("A", "https://a.example/ "), Bookmarks.Entry("B", "https://a.example/"), Bookmarks.Entry("C", "https://c.example/"), Bookmarks.Entry("D", "  "))
        assertEquals(listOf("https://a.example/", "https://c.example/"), TabTools.linksOnly(l))
    }
    @Test fun tabLinksKeepOnlyWebAndDropDuplicates() {
        val u = listOf("https://a.example/", "about:blank", "https://a.example/", "", "http://b.example/x", "javascript:alert(1)")
        assertEquals(listOf("https://a.example/", "http://b.example/x"), TabTools.openAllUrls(u, Int.MAX_VALUE))
    }
    @Test fun hostOfStripsWwwAndUserInfoKeepsPortAndRejectsNonWeb() {
        assertEquals("a.example:8080", TabTools.hostOf("https://www.A.example:8080/x?y#z"))
        assertEquals("a.example", TabTools.hostOf("http://user@a.example/"))
        assertEquals(null, TabTools.hostOf("about:blank")); assertEquals(null, TabTools.hostOf("resource://android/assets/home.html"))
    }
    @Test fun sameSiteSkipsPinnedOtherSitesOtherPortsAndOtherSide() {
        val l = listOf(TabTools.Item("https://a.example/1", false), TabTools.Item("https://www.a.example/2", false), TabTools.Item("https://a.example/3", true), TabTools.Item("https://b.example/", false),
            TabTools.Item("about:blank", false), TabTools.Item("https://a.example:8443/", false), TabTools.Item("https://a.example/p", false, true))
        assertEquals(listOf(0, 1), TabTools.sameSiteIndexes(l, 0)); assertEquals(listOf(3), TabTools.sameSiteIndexes(l, 3)); assertEquals(emptyList<Int>(), TabTools.sameSiteIndexes(l, 4))
        assertEquals(listOf(5), TabTools.sameSiteIndexes(l, 5)); assertEquals(listOf(6), TabTools.sameSiteIndexes(l, 6))
    }
}
