package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class BookmarkTabsTest {
    private fun e(t: String, u: String) = Bookmarks.Entry(t, u)
    @Test fun skipsBookmarkedRepeatsAndNonWeb() {
        val ex = listOf(e("A", "https://a.example/"))
        val open = listOf(e("A", "https://A.example"), e("B", "https://b.example/"), e("B2", "https://b.example/"), e("H", "resource://home"), e("C", "https://c.example/x"))
        assertEquals(listOf("https://b.example/", "https://c.example/x"), TabTools.notYetBookmarked(ex, open).map { it.url })
    }
    @Test fun emptyInputs() { assertTrue(TabTools.notYetBookmarked(emptyList(), emptyList()).isEmpty()); assertEquals(1, TabTools.notYetBookmarked(emptyList(), listOf(e("x", "https://x/"))).size) }
}
