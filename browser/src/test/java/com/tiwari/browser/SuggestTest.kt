package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class SuggestTest {
    private fun s(t: String, u: String) = Suggest.Src(t, u)
    @Test fun emptyOrBlankGivesNothing() { assertTrue(Suggest.match("", listOf(s("A", "https://a.com")), emptyList()).isEmpty()); assertTrue(Suggest.match("   ", listOf(s("A", "https://a.com")), emptyList()).isEmpty()) }
    @Test fun hostPrefixBeatsTitleWordBeatsContains() {
        val h = listOf(s("my wiki notes", "https://example.org/x"), s("Other", "https://wiki.example.com"), s("About wikipedia history", "https://zzz.net/p"))
        val r = Suggest.match("wiki", emptyList(), h).map { it.url }
        assertEquals(listOf("https://wiki.example.com", "https://example.org/x", "https://zzz.net/p"), r)
    }
    @Test fun bookmarkWinsTieOverHistory() {
        val r = Suggest.match("news", listOf(s("News B", "https://b.com/news")), listOf(s("News H", "https://h.com/news")))
        assertEquals(listOf(true, false), r.map { it.bookmark })
    }
    @Test fun samePageShownOnceBookmarkKept() {
        val r = Suggest.match("exa", listOf(s("Ex", "https://www.example.com/")), listOf(s("Ex2", "http://example.com")))
        assertEquals(1, r.size); assertTrue(r[0].bookmark)
    }
    @Test fun limitAndOrderNewestFirstForHistory() {
        val h = (1..9).map { s("Page $it", "https://site$it.com") }
        val r = Suggest.match("site", emptyList(), h, 4)
        assertEquals(listOf("https://site1.com", "https://site2.com", "https://site3.com", "https://site4.com"), r.map { it.url })
    }
    @Test fun nonWebAddressesIgnored() { assertTrue(Suggest.match("a", listOf(s("A", "javascript:alert(1)"), s("A", "file:///a")), listOf(s("A", "ftp://a"))).isEmpty()) }
    @Test fun typedSchemeAndWwwIgnoredForMatching() { assertEquals(1, Suggest.match("https://www.exam", emptyList(), listOf(s("Ex", "https://example.com/a"))).size) }
    @Test fun exactFullAddressOfOnlyHitGivesNothing() { assertTrue(Suggest.match("https://example.com", emptyList(), listOf(s("Ex", "https://www.example.com/"))).isEmpty()) }
    @Test fun veryLongInputGivesNothing() { assertTrue(Suggest.match("a".repeat(101), listOf(s("a", "https://a.com")), emptyList()).isEmpty()) }
    @Test fun caseInsensitive() { assertEquals(1, Suggest.match("EXAM", emptyList(), listOf(s("The Example", "https://Example.COM"))).size) }
    @Test fun blankTitleFallsBackToAddress() { assertEquals("https://a.com", Suggest.match("a.c", emptyList(), listOf(s("", "https://a.com"))).first().title) }
}

class ImportLinksTest {
    @Test fun findsLinksInMixedText() {
        val r = TabTools.parseLinks("My Site - https://a.example.com/x.\nhttp://b.org, and (https://c.net/p?q=1)\nnotes ftp://no.pe javascript:alert(1)")
        assertEquals(listOf("https://a.example.com/x", "http://b.org", "https://c.net/p?q=1"), r.map { it.url })
        assertEquals("My Site", r[0].title); assertEquals("b.org", r[1].title)
    }
    @Test fun samePageOnce() { assertEquals(1, TabTools.parseLinks("https://A.com/\nhttps://a.com\nhttps://a.com/").size) }
    @Test fun bareLinesFromCopyAllRoundTrip() {
        val src = listOf(Bookmarks.Entry("One", "https://one.com"), Bookmarks.Entry("Two", "https://two.com/a"))
        assertEquals(src.map { it.url }, TabTools.parseLinks(TabTools.linksOnly(src).joinToString("\n")).map { it.url })
    }
    @Test fun noLinksEmpty() { assertTrue(TabTools.parseLinks("hello world").isEmpty()); assertTrue(TabTools.parseLinks("").isEmpty()) }
    @Test fun maxRespected() { assertEquals(3, TabTools.parseLinks((1..10).joinToString("\n") { "https://s$it.com" }, 3).size) }
    @Test fun importableSkipsExistingAndKeepsRoom() {
        val ex = listOf(Bookmarks.Entry("E", "https://www.x.com/").let { Bookmarks.Entry("E", "https://x.com") })
        val p = listOf(Bookmarks.Entry("a", "https://x.com/"), Bookmarks.Entry("b", "https://b.com"), Bookmarks.Entry("c", "https://c.com"))
        assertEquals(listOf("https://b.com", "https://c.com"), TabTools.importable(ex, p).map { it.url })
        assertEquals(listOf("https://b.com"), TabTools.importable(ex, p, 2).map { it.url })
        assertTrue(TabTools.importable(ex, p, 1).isEmpty())
    }
    @Test fun longUrlSkipped() { assertTrue(TabTools.parseLinks("https://a.com/" + "x".repeat(2100)).isEmpty()) }
}
