package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class TabSessionsTest {
    @Test fun addReplacesSameNameAndKeepsNewestFirst() {
        var l = TabSessions.add(emptyList(), "Work", listOf("https://a.com", "https://a.com", "ftp://x", "https://b.com"), 1)
        assertEquals(listOf("https://a.com", "https://b.com"), l[0].urls)
        l = TabSessions.add(l, "Trip", listOf("https://t.com"), 2)
        l = TabSessions.add(l, "work", listOf("https://c.com"), 3)
        assertEquals(listOf("work", "Trip"), l.map { it.name })
        assertEquals(l, TabSessions.add(l, "", listOf("https://z.com"), 4))
        assertEquals(l, TabSessions.add(l, "X", listOf("about:blank"), 4))
    }
    @Test fun roundTripAndLimits() {
        val many = (1..80).map { "https://s$it.com" }
        val l = TabSessions.add(emptyList(), "Big", many, 5)
        assertEquals(TabSessions.MAX_URLS, l[0].urls.size)
        assertEquals(l, TabSessions.decode(TabSessions.encode(l)))
        assertTrue(TabSessions.decode("garbage").isEmpty())
        var s = emptyList<TabSessions.Session>()
        for (i in 1..25) s = TabSessions.add(s, "n$i", listOf("https://a$i.com"), i.toLong())
        assertEquals(TabSessions.MAX_SESSIONS, s.size)
        assertEquals("n25", s[0].name)
        assertEquals(listOf("n24"), TabSessions.remove(s, "n25").take(1).map { it.name })
    }
}
