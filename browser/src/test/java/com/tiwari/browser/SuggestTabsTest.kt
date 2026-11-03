package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class SuggestTabsTest {
    private fun t(i: Int, title: String, url: String) = Suggest.TabSrc(title, url, i)
    private val tabs = listOf(t(0, "Home", "https://example.org/"), t(1, "Wikipedia", "https://www.wikipedia.org/"), t(2, "Wiki notes", "https://notes.example.com/wiki"), t(3, "Blank", "about:blank"), t(4, "Wiki again", "https://WWW.wikipedia.org"))
    @Test fun matchesTitleAndAddressBestFirst() {
        val r = Suggest.tabMatches("wiki", tabs, -1, 5)
        assertEquals(listOf(1, 2), r.map { it.index })   // tab 4 is the same page as tab 1, shown once; about: pages never offered
    }
    @Test fun skipsCurrentTab() = assertEquals(listOf(2), Suggest.tabMatches("wiki", tabs, 1, 5).map { it.index })
    @Test fun needsTwoCharacters() { assertTrue(Suggest.tabMatches("w", tabs, -1).isEmpty()); assertTrue(Suggest.tabMatches("  ", tabs, -1).isEmpty()) }
    @Test fun limitAndSchemeStripped() {
        assertEquals(1, Suggest.tabMatches("wiki", tabs, -1, 1).size)
        assertEquals(listOf(1), Suggest.tabMatches("https://www.wikipedia", tabs, -1).map { it.index })
    }
    @Test fun noMatch() = assertTrue(Suggest.tabMatches("zzzz", tabs, -1).isEmpty())
}
