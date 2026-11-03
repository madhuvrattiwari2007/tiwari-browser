package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class ClosedTabsTest {
    @Test fun newestFirstDedupeAndLimit() {
        var l = emptyList<ClosedTabs.Entry>()
        for (i in 1..12) l = ClosedTabs.push(l, ClosedTabs.Entry("t$i", "https://e.example/$i"))
        assertEquals(ClosedTabs.MAX, l.size)
        assertEquals("https://e.example/12", l.first().url)
        l = ClosedTabs.push(l, ClosedTabs.Entry("again", "https://e.example/5"))
        assertEquals("https://e.example/5", l.first().url)
        assertEquals(1, l.count { it.url == "https://e.example/5" })
    }
    @Test fun ignoresNonWebUrlsAndPopsNewest() {
        var l = ClosedTabs.push(emptyList(), ClosedTabs.Entry("x", "about:blank"))
        l = ClosedTabs.push(l, ClosedTabs.Entry("x", "resource://android/assets/home.html"))
        assertTrue(l.isEmpty())
        assertNull(ClosedTabs.pop(l).first)
        l = ClosedTabs.push(l, ClosedTabs.Entry("a", "https://a.example/"))
        l = ClosedTabs.push(l, ClosedTabs.Entry("b", "https://b.example/"))
        val (e, rest) = ClosedTabs.pop(l)
        assertEquals("https://b.example/", e!!.url); assertEquals(1, rest.size)
    }
    @Test fun clearEmptiesProcessState() {
        ClosedTabs.current = ClosedTabs.push(emptyList(), ClosedTabs.Entry("a", "https://a.example/"))
        assertEquals(1, ClosedTabs.current.size)
        ClosedTabs.clear()
        assertTrue(ClosedTabs.current.isEmpty())
    }
    @Test fun removeAtDropsOneEntry() {
        var l = emptyList<ClosedTabs.Entry>()
        for (n in 1..3) l = ClosedTabs.push(l, ClosedTabs.Entry("t$n", "https://a.example/$n"))
        assertEquals(listOf("https://a.example/3", "https://a.example/1"), ClosedTabs.removeAt(l, 1).map { it.url })
        assertEquals(l, ClosedTabs.removeAt(l, 9))
        assertEquals(l, ClosedTabs.removeAt(l, -1))
    }
}
