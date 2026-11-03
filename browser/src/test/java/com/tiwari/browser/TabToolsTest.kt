package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class TabToolsTest {
    private fun i(u: String, p: Boolean = false) = TabTools.Item(u, p)
    @Test fun noDuplicatesMeansNothingToClose() {
        assertTrue(TabTools.duplicateVictims(listOf(i("https://a.com/"), i("https://b.com/"), i("https://a.com/x"))).isEmpty())
    }
    @Test fun exactSameAddressIsDuplicateOnlySchemeAndHostIgnoreCase() {
        val v = TabTools.duplicateVictims(listOf(i("https://a.com/p"), i("https://b.com"), i("HTTPS://A.COM/p"), i("https://b.com/"), i("https://a.com/p")))
        assertEquals(listOf(2, 3, 4), v)
    }
    @Test fun caseDistinctPathOrQueryAreDifferentPages() {
        assertTrue(TabTools.duplicateVictims(listOf(i("https://a.com/Page"), i("https://a.com/page"))).isEmpty())
        assertTrue(TabTools.duplicateVictims(listOf(i("https://a.com/p?q=Abc"), i("https://a.com/p?q=abc"))).isEmpty())
        assertTrue(TabTools.duplicateVictims(listOf(i("https://a.com/p"), i("https://a.com/p?"))).isEmpty())
    }
    @Test fun trailingSlashAfterPathAndFragmentAreDifferentPages() {
        assertTrue(TabTools.duplicateVictims(listOf(i("https://a.com/p"), i("https://a.com/p/"))).isEmpty())
        assertTrue(TabTools.duplicateVictims(listOf(i("https://a.com/p"), i("https://a.com/p#top"))).isEmpty())
        assertTrue(TabTools.duplicateVictims(listOf(i("https://a.com/app#/one"), i("https://a.com/app#/two"))).isEmpty())
    }
    @Test fun httpAndHttpsAreDifferent() {
        assertTrue(TabTools.duplicateVictims(listOf(i("http://a.com/"), i("https://a.com/"))).isEmpty())
    }
    @Test fun pinnedTabsAreNeverClosedAndWinTheKeep() {
        assertEquals(listOf(0), TabTools.duplicateVictims(listOf(i("https://a.com"), i("https://a.com", true))))
        assertTrue(TabTools.duplicateVictims(listOf(i("https://a.com", true), i("https://a.com", true))).isEmpty())
    }
    @Test fun blankAndInternalPagesAreNotDuplicates() {
        assertTrue(TabTools.duplicateVictims(listOf(i(""), i(""), i("about:blank"), i("about:blank"))).isEmpty())
    }
    @Test fun bookmarksTextListsTitleAndAddress() {
        val t = TabTools.bookmarksText(listOf(Bookmarks.Entry("Site A", "https://a.com"), Bookmarks.Entry("https://b.com", "https://b.com")))
        assertEquals("Site A\nhttps://a.com\n\nhttps://b.com", t)
        assertEquals("", TabTools.bookmarksText(emptyList()))
    }
}
