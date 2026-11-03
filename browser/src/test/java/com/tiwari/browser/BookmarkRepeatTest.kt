package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class BookmarkRepeatTest {
    private fun e(t: String, u: String) = Bookmarks.Entry(t, u)
    @Test fun keepsFirstOfEachPageInPlace() {
        val l = listOf(e("A", "https://a.example/"), e("B", "https://b.example/x"), e("A2", "https://A.example"), e("B2", "https://b.example/x"))
        assertEquals(listOf("A", "B"), TabTools.withoutRepeats(l).map { it.title })
    }
    @Test fun differentPathQueryOrFragmentAreDifferentPages() {
        val l = listOf(e("1", "https://a.example/p"), e("2", "https://a.example/p/"), e("3", "https://a.example/p?x=1"), e("4", "https://a.example/p#f"))
        assertEquals(4, TabTools.withoutRepeats(l).size)
    }
    @Test fun emptyAndNoRepeatsUnchanged() {
        assertTrue(TabTools.withoutRepeats(emptyList()).isEmpty())
        val l = listOf(e("1", "https://a.example/"), e("2", "https://b.example/"))
        assertEquals(l, TabTools.withoutRepeats(l))
    }
}
