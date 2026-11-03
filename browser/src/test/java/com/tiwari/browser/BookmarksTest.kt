package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class BookmarksTest {
    @Test fun addOrderAndDedupe() {
        var l = emptyList<Bookmarks.Entry>()
        l = Bookmarks.add(l, Bookmarks.Entry("A", "https://a.example/"))
        l = Bookmarks.add(l, Bookmarks.Entry("B", "https://b.example/"))
        l = Bookmarks.add(l, Bookmarks.Entry("A2", "https://a.example/"))
        assertEquals(listOf("https://a.example/", "https://b.example/"), l.map { it.url })
        assertEquals("A2", l[0].title)
    }
    @Test fun roundTrip() {
        val l = listOf(Bookmarks.Entry("T \"q\"", "https://x.example/?a=1&b=2"))
        assertEquals(l, Bookmarks.decode(Bookmarks.encode(l)))
    }
    @Test fun rejectsNonWebUrls() {
        assertTrue(Bookmarks.add(emptyList(), Bookmarks.Entry("x", "javascript:alert(1)")).isEmpty())
        assertTrue(Bookmarks.add(emptyList(), Bookmarks.Entry("x", "resource://android/assets/home.html")).isEmpty())
        assertTrue(Bookmarks.decode("[{\"t\":\"x\",\"u\":\"file:///etc/passwd\"}]").isEmpty())
    }
    @Test fun blankTitleUsesUrl() { assertEquals("https://a.example/", Bookmarks.add(emptyList(), Bookmarks.Entry("", "https://a.example/"))[0].title) }
    @Test fun removeAndGarbage() {
        val l = Bookmarks.add(emptyList(), Bookmarks.Entry("A", "https://a.example/"))
        assertTrue(Bookmarks.remove(l, "https://a.example/").isEmpty())
        assertTrue(Bookmarks.decode("not json").isEmpty()); assertTrue(Bookmarks.decode(null).isEmpty())
    }
    @Test fun addNeverCutsEntries() { var l = emptyList<Bookmarks.Entry>(); for (i in 0 until Bookmarks.MAX + 5) l = Bookmarks.add(l, Bookmarks.Entry("t$i", "https://e.example/$i")); assertEquals(Bookmarks.MAX + 5, l.size); assertEquals(Bookmarks.MAX + 5, Bookmarks.decode(Bookmarks.encode(l)).size); assertEquals("https://e.example/${Bookmarks.MAX + 4}", l[0].url) }   // the limit is enforced by BookmarkStore.enc, which refuses the add visibly
    @Test fun filterMatchesTitleOrUrl() {
        val l = listOf(Bookmarks.Entry("Cricket News", "https://a.example/x"), Bookmarks.Entry("Maps", "https://b.example/CRICKET"), Bookmarks.Entry("Other", "https://c.example/"))
        assertEquals(2, Bookmarks.filter(l, " cricket ").size)
        assertEquals(3, Bookmarks.filter(l, "  ").size)
        assertTrue(Bookmarks.filter(l, "zzz").isEmpty())
    }
    @Test fun renameChangesOnlyTitleOfThatAddress() {
        val l = listOf(Bookmarks.Entry("A", "https://a.example/"), Bookmarks.Entry("B", "https://b.example/"))
        assertEquals(listOf(Bookmarks.Entry("New", "https://a.example/"), Bookmarks.Entry("B", "https://b.example/")), Bookmarks.rename(l, "https://a.example/", "  New "))
        assertEquals(l, Bookmarks.rename(l, "https://a.example/", "   "))
        assertEquals(l, Bookmarks.rename(l, "https://none.example/", "X"))
    }
}
