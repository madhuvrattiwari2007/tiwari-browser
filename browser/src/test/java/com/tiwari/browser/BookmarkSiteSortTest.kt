package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class BookmarkSiteSortTest {
    private fun e(t: String, u: String) = Bookmarks.Entry(t, u)
    @Test fun sortsByHostThenTitleIgnoringWww() {
        val l = listOf(e("Z", "https://b.example/1"), e("B", "https://www.a.example/2"), e("A", "https://a.example/1"), e("Q", "https://b.example/0"))
        assertEquals(listOf("A", "B", "Q", "Z"), Bookmarks.sorted(l, 3).map { it.title })
    }
    @Test fun emptyAndOtherModesUnchanged() { assertTrue(Bookmarks.sorted(emptyList(), 3).isEmpty()); val l = listOf(e("b", "https://x/"), e("a", "https://y/")); assertEquals(l, Bookmarks.sorted(l, 0)) }
}

class BookmarkHostRemoveTest {
    private fun e(t: String, u: String) = Bookmarks.Entry(t, u)
    @Test fun countsAndRemovesOnlyThatSite() {
        val l = listOf(e("1", "https://a.example/1"), e("2", "https://www.a.example/2"), e("3", "https://a.example:8443/"), e("4", "https://b.example/"), e("5", "https://xa.example/"))
        assertEquals(2, Bookmarks.countHost(l, "a.example"))
        assertEquals(listOf("3", "4", "5"), Bookmarks.removeHost(l, "a.example").map { it.title })
        assertEquals(l, Bookmarks.removeHost(l, "zzz.example"))
    }
}
