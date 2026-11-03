package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class BookmarkFileTest {
    private fun e(t: String, u: String) = Bookmarks.Entry(t, u)

    @Test fun roundTripKeepsOrderTitlesAndSpecialCharacters() {
        val l = listOf(e("A & B <x> \"q\"", "https://a.example/p?x=1&y=2"), e("हिंदी", "http://b.example/"), e("", "https://c.example/z"))
        val back = BookmarkFile.parse(BookmarkFile.export(l))
        assertEquals(listOf("A & B <x> \"q\"", "हिंदी", "https://c.example/z"), back.map { it.title })
        assertEquals(l.map { it.url }, back.map { it.url })
    }
    @Test fun emptyListMakesValidFileWithNoLinks() {
        val s = BookmarkFile.export(emptyList())
        assertTrue(s.startsWith("<!DOCTYPE NETSCAPE-Bookmark-file-1>"))
        assertTrue(BookmarkFile.parse(s).isEmpty())
    }
    @Test fun readsChromeStyleFileWithFoldersAndAttributes() {
        val h = """<DL><p><DT><H3 ADD_DATE="1">Work</H3><DL><p>
            <DT><A HREF="https://x.example/a" ADD_DATE="123" ICON="data:image/png;base64,AAA">  Doc
              one </A>
            <DT><a href='https://y.example/b'>Single <b>quoted</b></a></DL><p>
            <DT><A HREF="javascript:alert(1)">bad</A><DT><A HREF="ftp://z/f">ftp</A><DT><A HREF="">empty</A></DL>"""
        val r = BookmarkFile.parse(h)
        assertEquals(listOf("Doc one", "Single quoted"), r.map { it.title })
        assertEquals(listOf("https://x.example/a", "https://y.example/b"), r.map { it.url })
    }
    @Test fun decodesEntitiesInUrlAndTitle() {
        val r = BookmarkFile.parse("<A HREF=\"https://a.example/?q=1&amp;r=2\">Tom &amp; Jerry &#8217;s &#x41;</A>")
        assertEquals("https://a.example/?q=1&r=2", r[0].url)
        assertEquals("Tom & Jerry \u2019s A", r[0].title)
    }
    @Test fun samePageOnlyOnceAndNoTitleUsesAddress() {
        val r = BookmarkFile.parse("<A HREF=\"https://a.example\">One</A><A HREF=\"HTTPS://A.EXAMPLE/\">Two</A><A HREF=\"https://b.example/\"> </A>")
        assertEquals(2, r.size); assertEquals("One", r[0].title); assertEquals("https://b.example/", r[1].title)
    }
    @Test fun neverMoreThanMaxAndIgnoresGarbage() {
        val big = (1..800).joinToString("") { "<A HREF=\"https://s$it.example/\">s$it</A>" }
        assertEquals(Bookmarks.MAX, BookmarkFile.parse(big).size)
        assertTrue(BookmarkFile.parse("no links <A> broken <A HREF").isEmpty())
        assertTrue(BookmarkFile.parse("").isEmpty())
    }
    @Test fun importSkipsAlreadySavedAndKeepsCap() {
        val have = listOf(e("x", "https://a.example/"))
        val add = TabTools.importable(have, BookmarkFile.parse(BookmarkFile.export(listOf(e("x", "https://a.example/"), e("y", "https://b.example/")))))
        assertEquals(listOf("https://b.example/"), add.map { it.url })
    }
}
