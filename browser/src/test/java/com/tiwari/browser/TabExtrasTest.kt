package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class TabExtrasTest {
    private fun it(u: String, p: Boolean = false, v: Boolean = false) = TabTools.Item(u, p, v)
    @Test fun markdown() {
        assertEquals("[A \\[x\\]](https://a.com/p)", TabTools.markdownLink("  A  [x] ", "https://a.com/p"))
        assertNull(TabTools.markdownLink("", "https://a.com"))
        assertNull(TabTools.markdownLink("T", "https://a.com/a_(b)"))
        assertNull(TabTools.markdownLink("https://a.com", "https://a.com"))
    }
    @Test fun sortByTitle() {
        val items = listOf(it("https://a.com"), it("https://b.com", p = true), it("https://c.com"), it("https://d.com", v = true), it("https://e.com"))
        val titles = listOf("zebra", "x", "Apple", "q", "")
        // unpinned normal slots 0,2,4 -> keys: zebra, apple, https://e.com -> apple(2), https://e.com(4), zebra(0)
        assertEquals(listOf(2, 1, 4, 3, 0), TabTools.sortByTitle(items, titles, false))
        assertEquals(listOf(0, 1), TabTools.sortByTitle(listOf(it("https://a.com"), it("https://b.com")), listOf("a", "b"), false))
    }
}

class BookmarkRemoveUrlsTest {
    @Test fun removesOnlyListedAddresses() {
        val l = listOf(Bookmarks.Entry("a", "https://a.com/"), Bookmarks.Entry("b", "https://b.com/"), Bookmarks.Entry("c", "https://c.com/"))
        assertEquals(listOf("b"), Bookmarks.removeUrls(l, setOf("https://a.com/", "https://c.com/")).map { it.title })
        assertEquals(l, Bookmarks.removeUrls(l, emptySet()))
    }
}

class InvertSelectionTest {
    @Test fun flips() {
        assertEquals(listOf(1, 3), TabTools.invertSelection(listOf(0, 1, 2, 3), setOf(0, 2, 9)))
        assertEquals(listOf(0, 1), TabTools.invertSelection(listOf(0, 1), emptySet()))
        assertEquals(emptyList<Int>(), TabTools.invertSelection(listOf(0, 1), setOf(0, 1)))
    }
}

class DayStatsTest {
    @Test fun countsPagesAndSites() {
        val z = java.time.ZoneId.of("UTC"); val d = 86_400_000L
        val items = listOf(10L to "https://a.com/1", 20L to "https://www.a.com/2", 30L to "https://b.com/", 40L to "about:blank", d + 5 to "https://c.com/")
        assertEquals(4 to 2, ListTools.dayStats(items, ListTools.dayKey(10, z), z))
        assertEquals(1 to 1, ListTools.dayStats(items, ListTools.dayKey(d + 5, z), z))
        assertEquals(0 to 0, ListTools.dayStats(items, 999999L, z))
    }
}

class BookmarkRetargetTest {
    private val l = listOf(Bookmarks.Entry("a", "https://a.com/"), Bookmarks.Entry("b", "https://b.com/"))
    @Test fun retarget() {
        assertEquals(listOf("https://x.com/p", "https://b.com/"), Bookmarks.retarget(l, "https://a.com/", " https://x.com/p ")!!.map { it.url })
        assertEquals("a", Bookmarks.retarget(l, "https://a.com/", "https://x.com")!![0].title)
        assertNull(Bookmarks.retarget(l, "https://a.com/", "https://b.com/"))
        assertNull(Bookmarks.retarget(l, "https://a.com/", "not a url"))
        assertEquals(l, Bookmarks.retarget(l, "https://a.com/", "https://a.com/"))
    }
}

class AccentTest {
    @Test fun keysAndFallback() {
        assertEquals("teal", Look.accentKey("teal")); assertEquals("indigo", Look.accentKey("nope")); assertEquals("indigo", Look.accentKey(null))
        assertEquals(0xFF4F46E5.toInt(), Look.ACCENTS.first { it.first == "indigo" }.second)   // default colour unchanged
        assertEquals(Look.ACCENTS.size, Look.ACCENTS.map { it.first }.toSet().size)
    }
}

class BookmarkPinTest {
    private val l = listOf("a", "b", "c", "d").map { Bookmarks.Entry(it, "https://$it.com/") }
    @Test fun pinnedGoFirstStable() {
        assertEquals(listOf("b", "d", "a", "c"), Bookmarks.pinnedFirst(l, setOf("https://d.com/", "https://b.com/", "https://zzz.com/")).map { it.title })
        assertEquals(l, Bookmarks.pinnedFirst(l, emptySet()))
    }
    @Test fun pinsRoundTrip() {
        val p = setOf("https://b.com/", "https://a.com/")
        assertEquals(p, Bookmarks.decodePins(Bookmarks.encodePins(p)))
        assertTrue(Bookmarks.decodePins(null).isEmpty())
    }
}

class GridColumnsTest {
    @Test fun clamps() { assertEquals(2, TabTools.gridColumns(0)); assertEquals(1, TabTools.gridColumns(1)); assertEquals(3, TabTools.gridColumns(3)); assertEquals(2, TabTools.gridColumns(4)); assertEquals(2, TabTools.gridColumns(-1)) }
}

class CleanTextTest {
    @Test fun cleans() {
        assertEquals("a b c", TabTools.cleanText("  a \n\n b\t c  "))
        assertNull(TabTools.cleanText("   ")); assertNull(TabTools.cleanText(null)); assertNull(TabTools.cleanText("\u0000\u0007"))
        assertEquals(300, TabTools.cleanText("x".repeat(500))!!.length)
    }
}

class SelectSameSiteTest {
    @org.junit.Test fun sameSite() {
        val u = listOf("https://a.com/1", "https://www.a.com/2", "https://b.com/", "about:blank", "https://a.com:8080/")
        assertEquals(listOf(0, 1), TabTools.selectSameSite(listOf(0, 1, 2, 3, 4), listOf(0)) { u[it] })
        assertEquals(listOf(0, 1, 2), TabTools.selectSameSite(listOf(0, 1, 2, 3, 4), listOf(1, 2)) { u[it] })
        assertEquals(listOf(3), TabTools.selectSameSite(listOf(0, 1, 2, 3, 4), listOf(3)) { u[it] })
    }
}
