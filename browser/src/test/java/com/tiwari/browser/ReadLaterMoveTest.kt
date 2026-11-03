package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class ReadLaterMoveTest {
    private fun e(t: String, u: String) = Bookmarks.Entry(t, u)
    @Test fun movesAndRemoves() {
        val (b, l) = TabTools.readLaterToBookmarks(listOf(e("B", "https://b/")), listOf(e("A", "https://a/"), e("C", "https://c/")), "https://a/")
        assertEquals(listOf("https://a/", "https://b/"), b.map { it.url }.sorted()); assertEquals(listOf("https://c/"), l.map { it.url })
    }
    @Test fun alreadyBookmarkedNotDuplicatedButStillRemovedFromLater() {
        val (b, l) = TabTools.readLaterToBookmarks(listOf(e("B", "https://A.example")), listOf(e("A", "https://a.example/")), "https://a.example/")
        assertEquals(1, b.size); assertTrue(l.isEmpty())
    }
    @Test fun unknownUrlChangesNothing() {
        val bm = listOf(e("B", "https://b/")); val lt = listOf(e("A", "https://a/"))
        val (b, l) = TabTools.readLaterToBookmarks(bm, lt, "https://zzz/"); assertEquals(bm, b); assertEquals(lt, l)
    }
}
