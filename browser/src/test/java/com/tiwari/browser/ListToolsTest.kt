package com.tiwari.browser

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

class ListToolsTest {
    private val z = ZoneId.of("Asia/Kolkata")
    private val noon = java.time.ZonedDateTime.of(2026, 10, 30, 12, 0, 0, 0, z).toInstant().toEpochMilli()
    @Test fun todayYesterdayAndOlder() {
        assertEquals(0L, ListTools.dayDiff(noon - 3600_000, noon, z))
        assertEquals(1L, ListTools.dayDiff(noon - 20 * 3600_000, noon, z))
        assertEquals(5L, ListTools.dayDiff(noon - 5 * 86400_000, noon, z))
    }
    @Test fun futureIsToday() = assertEquals(0L, ListTools.dayDiff(noon + 86400_000, noon, z))
    @Test fun sameDayKeySameKey() = assertEquals(ListTools.dayKey(noon, z), ListTools.dayKey(noon - 11 * 3600_000, z))
    @Test fun bookmarkSortModes() {
        val l = listOf(Bookmarks.Entry("beta", "https://b.com"), Bookmarks.Entry("Alpha", "https://a.com"), Bookmarks.Entry("charlie", "https://c.com"))
        assertEquals(l, Bookmarks.sorted(l, 0))
        assertEquals(l.reversed(), Bookmarks.sorted(l, 1))
        assertEquals(listOf("Alpha", "beta", "charlie"), Bookmarks.sorted(l, 2).map { it.title })
        assertEquals(3, l.size)
    }
    @Test fun downloadFilterAndDrop() {
        val a = DownloadLog.Entry(1, "Report.PDF", 0L)
        val b = DownloadLog.Entry(2, "song.mp3", 0L)
        assertEquals(listOf(a), DownloadLog.filter(listOf(a, b), " report "))
        assertEquals(listOf(a, b), DownloadLog.filter(listOf(a, b), "  "))
        assertEquals(listOf(b), DownloadLog.dropIds(listOf(a, b), setOf(1L)))
    }
}

class OpenAllTest {
    @Test fun capsDedupesAndSkipsInvalid() {
        val l = listOf("https://a.com", "javascript:alert(1)", "https://a.com", "https://b.com", "https://c.com")
        assertEquals(listOf("https://a.com", "https://b.com"), TabTools.openAllUrls(l, 2))
        assertEquals(listOf("https://a.com", "https://b.com", "https://c.com"), TabTools.openAllUrls(l, 10))
    }
}

class DownloadSortTest {
    @Test fun modes() {
        val a = DownloadLog.Entry(1, "b.pdf", 300L); val b = DownloadLog.Entry(2, "A.zip", 100L); val c = DownloadLog.Entry(3, "c.mp3", 200L)
        val l = listOf(a, b, c)
        assertEquals(l, DownloadLog.sorted(l, 0))
        assertEquals(listOf(b, c, a), DownloadLog.sorted(l, 1))
        assertEquals(listOf(b, a, c), DownloadLog.sorted(l, 2))
    }
}

class TopHostsTest {
    @Test fun countsIgnoresWwwAndMinVisits() {
        val u = listOf("https://www.a.com/1", "https://a.com/2", "https://b.com/x", "https://b.com/y", "https://b.com/z", "https://c.com/q", "notaurl")
        assertEquals(listOf("b.com" to 3, "a.com" to 2), ListTools.topHosts(u, 6))
        assertEquals(listOf("b.com" to 3), ListTools.topHosts(u, 1))
        assertEquals(3, ListTools.topHosts(u, 6, 1).size)
    }
}

class DayBoundsTest {
    @Test fun boundsCoverOneLocalDay() {
        val z = java.time.ZoneId.of("Asia/Kolkata")
        val t = java.time.ZonedDateTime.of(2026, 10, 30, 23, 59, 0, 0, z).toInstant().toEpochMilli()
        val (a, b) = ListTools.dayBounds(t, z)
        assertEquals(86400_000L, b - a)
        assertEquals(true, t >= a && t < b)
        assertEquals(ListTools.dayKey(a, z), ListTools.dayKey(b - 1, z))
        assertEquals(ListTools.dayKey(a, z) + 1, ListTools.dayKey(b, z))
    }
}
