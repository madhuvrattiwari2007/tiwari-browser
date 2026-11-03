package com.tiwari.browser

import android.content.Context
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.File

class LocalHistoryTest {
    private lateinit var ctx: Context
    @Before fun setUp() {
        val dir = java.nio.file.Files.createTempDirectory("lh").toFile()
        LocalHistory.dirOverride = dir
        val f = sun.misc.Unsafe::class.java.getDeclaredField("theUnsafe"); f.isAccessible = true
        ctx = (f.get(null) as sun.misc.Unsafe).allocateInstance(android.content.ContextWrapper::class.java) as Context
        LocalHistory.clear(ctx)
    }
    @Test fun orderIsPreservedAndDuplicatesSkipped() {
        for (i in 1..50) LocalHistory.add(ctx, "https://a.example/$i", "")
        LocalHistory.add(ctx, "https://a.example/50", "")
        LocalHistory.drain()
        val all = LocalHistory.all(ctx)
        assertEquals(50, all.size)
        assertEquals("https://a.example/50", all.first().url)
        assertEquals("https://a.example/1", all.last().url)
    }
    @Test fun dropFailedRemovesOnlyTheNewestMatchingEntry() {
        LocalHistory.add(ctx, "https://old.example/", ""); LocalHistory.drain(); val t0 = System.currentTimeMillis()
        LocalHistory.add(ctx, "https://bad.example/", ""); LocalHistory.drain()
        LocalHistory.dropFailed(ctx, "https://other.example/", t0 - 1000); LocalHistory.drain(); assertEquals(2, LocalHistory.all(ctx).size)
        LocalHistory.dropFailed(ctx, "https://bad.example/", t0 + 60_000); LocalHistory.drain(); assertEquals(2, LocalHistory.all(ctx).size)   // older than notBefore: stays
        LocalHistory.dropFailed(ctx, "https://bad.example/", t0 - 1000); LocalHistory.drain()
        assertEquals(listOf("https://old.example/"), LocalHistory.all(ctx).map { it.url })
    }
    @Test fun titleAppliesToLastEntry() {
        LocalHistory.add(ctx, "https://t.example/", ""); LocalHistory.setTitle(ctx, "https://t.example/", "T"); LocalHistory.drain()
        assertEquals("T", LocalHistory.all(ctx).first().title)
    }
    @Test fun nonWebUrlsAreIgnored() {
        LocalHistory.add(ctx, "resource://android/assets/home.html", ""); LocalHistory.add(ctx, "tiwari://history", ""); LocalHistory.drain()
        assertEquals(0, LocalHistory.all(ctx).size)
    }
    @Test fun queuedWritesBeforeClearDoNotRefill() {
        // block the writer thread so adds are still queued when clear() runs
        val gate = java.util.concurrent.CountDownLatch(1)
        val ioField = LocalHistory::class.java.getDeclaredField("io"); ioField.isAccessible = true
        val io = ioField.get(LocalHistory) as java.util.concurrent.ExecutorService
        io.execute { gate.await() }
        for (i in 1..20) LocalHistory.add(ctx, "https://q.example/$i", "")
        LocalHistory.clear(ctx)
        LocalHistory.add(ctx, "https://after.example/", "")   // after the clear: must be kept
        gate.countDown(); LocalHistory.drain()
        val all = LocalHistory.all(ctx)
        assertEquals(1, all.size); assertEquals("https://after.example/", all[0].url)
    }
    @Test fun topSitesCacheTracksWrites() {
        LocalHistory.add(ctx, "https://c1.example/", ""); LocalHistory.drain()
        val first = LocalHistory.topSites(ctx, 4)
        assertEquals(listOf("c1.example" to "https://c1.example/"), first)
        assertEquals(first, LocalHistory.topSites(ctx, 4))   // cached path: same answer
        LocalHistory.add(ctx, "https://c2.example/x", ""); LocalHistory.add(ctx, "https://c2.example/y", ""); LocalHistory.drain()
        assertEquals("c2.example", LocalHistory.topSites(ctx, 4).first().first)   // fresh data after writes, never a stale cache
        LocalHistory.clear(ctx)
        assertTrue(LocalHistory.topSites(ctx, 4).isEmpty())
    }
    @Test fun filterMatchesTitleAndUrlCaseInsensitive() {
        val items = listOf(LocalHistory.Item("https://a.example/x", "News Today", 1L), LocalHistory.Item("https://b.example/y", "Other", 2L))
        assertEquals(2, LocalHistory.filter(items, " ").size)
        assertEquals(1, LocalHistory.filter(items, "news").size)
        assertEquals(1, LocalHistory.filter(items, "B.EXAMPLE").size)
        assertEquals(0, LocalHistory.filter(items, "zzz").size)
    }
    @Test fun customSiteOrderWinsOverVisitCounts() {
        for (i in 1..5) LocalHistory.add(ctx, "https://www.one.example/$i", "")
        for (i in 1..3) LocalHistory.add(ctx, "https://two.example/$i", "")
        for (i in 1..1) LocalHistory.add(ctx, "https://three.example/$i", "")
        LocalHistory.drain()
        assertEquals(listOf("one.example", "two.example", "three.example"), LocalHistory.topSites(ctx, 4).map { it.first })
        LocalHistory.setSiteOrder(ctx, listOf("three.example", "one.example"))
        assertEquals(listOf("three.example", "one.example", "two.example"), LocalHistory.topSites(ctx, 4).map { it.first })
        // www prefixes and invalid hosts are cleaned; clearing history clears the order too
        LocalHistory.setSiteOrder(ctx, listOf("www.two.example", "bad host!", "one.example"))
        assertEquals(listOf("two.example", "one.example", "three.example"), LocalHistory.topSites(ctx, 4).map { it.first })
        LocalHistory.clear(ctx)
        assertEquals(emptyList<String>(), LocalHistory.siteOrder(ctx))
    }
    @Test fun hiddenSitesAreExcludedFromTopSites() {
        for (i in 1..5) LocalHistory.add(ctx, "https://www.one.example/$i", "")
        for (i in 1..3) LocalHistory.add(ctx, "https://two.example/$i", "")
        for (i in 1..1) LocalHistory.add(ctx, "https://three.example/$i", "")
        LocalHistory.drain()
        var top = LocalHistory.topSites(ctx, 4)
        assertEquals(listOf("one.example", "two.example", "three.example"), top.map { it.first })
        LocalHistory.hideSite(ctx, "one.example")
        top = LocalHistory.topSites(ctx, 4)
        assertEquals(listOf("two.example", "three.example"), top.map { it.first })
        // hiding is stored with the www. prefix removed either way
        LocalHistory.hideSite(ctx, "www.two.example")
        top = LocalHistory.topSites(ctx, 4)
        assertEquals(listOf("three.example"), top.map { it.first })
        // clearing history also restores hidden shortcuts
        LocalHistory.clear(ctx)
        assertTrue(LocalHistory.hiddenSites(ctx).isEmpty())
    }
    @Test fun hideSiteRejectsBlankAndOverlong() {
        LocalHistory.hideSite(ctx, "")
        LocalHistory.hideSite(ctx, "a".repeat(101))
        assertTrue(LocalHistory.hiddenSites(ctx).isEmpty())
    }
    @Test fun cappedAt500KeepingNewest() {
        for (i in 1..520) LocalHistory.add(ctx, "https://c.example/$i", "")
        LocalHistory.drain()
        val all = LocalHistory.all(ctx)
        assertEquals(500, all.size); assertEquals("https://c.example/520", all.first().url); assertEquals("https://c.example/21", all.last().url)
    }
    @Test fun removeEntryDeletesOnlyThatEntry() {
        LocalHistory.add(ctx, "https://a.example/1", ""); LocalHistory.add(ctx, "https://a.example/2", ""); LocalHistory.add(ctx, "https://a.example/3", ""); LocalHistory.drain()
        val mid = LocalHistory.all(ctx).first { it.url.endsWith("/2") }
        LocalHistory.removeEntry(ctx, mid.url, mid.ts)
        assertEquals(listOf("https://a.example/3", "https://a.example/1"), LocalHistory.all(ctx).map { it.url })
        LocalHistory.removeEntry(ctx, "https://nope.example/", 1L)
        assertEquals(2, LocalHistory.all(ctx).size)
    }
    @Test fun clearSinceRemovesOnlyRecent() {
        LocalHistory.add(ctx, "https://a.example/1", ""); LocalHistory.drain()
        val cut = System.currentTimeMillis() + 5
        Thread.sleep(15)
        LocalHistory.add(ctx, "https://a.example/2", ""); LocalHistory.drain()
        assertEquals(1, LocalHistory.clearSince(ctx, cut))
        assertEquals(listOf("https://a.example/1"), LocalHistory.all(ctx).map { it.url })
        assertEquals(1, LocalHistory.clearSince(ctx, 0L))
        assertTrue(LocalHistory.all(ctx).isEmpty())
    }
    @Test fun clearByRangeUsesRealTimestamps() {
        val now = System.currentTimeMillis()
        val ages = listOf(25 * 3600_000L, 2 * 3600_000L, 30 * 60_000L, 5 * 60_000L)   // oldest first
        val arr = org.json.JSONArray(); ages.forEachIndexed { i, a -> arr.put(org.json.JSONObject().put("u", "https://a.example/$i").put("t", "").put("ts", now - a)) }
        fun seed() { File(LocalHistory.dirOverride!!, "local_history.json").writeText(arr.toString()) }
        ClosedTabs.current = ClosedTabs.push(emptyList(), ClosedTabs.Entry("a", "https://a.example/"))
        seed(); assertEquals(2, LocalHistory.clearSince(ctx, now - 3600_000L))
        assertTrue(ClosedTabs.current.isEmpty())   // last hour: only the 30 min and 5 min entries
        assertEquals(listOf("https://a.example/1", "https://a.example/0"), LocalHistory.all(ctx).map { it.url })
        seed(); assertEquals(3, LocalHistory.clearSince(ctx, now - 86_400_000L))   // last 24h: the 25h-old entry survives
        assertEquals(listOf("https://a.example/0"), LocalHistory.all(ctx).map { it.url })
    }
    @Test fun removeBetweenRemovesOnlyThatDay() {
        val z = java.time.ZoneId.systemDefault(); val now = System.currentTimeMillis()
        val (from, to) = ListTools.dayBounds(now, z)
        val arr = org.json.JSONArray()
        listOf(from - 1, from, to - 1, to).forEachIndexed { i, t -> arr.put(org.json.JSONObject().put("u", "https://a.example/$i").put("t", "").put("ts", t)) }
        File(LocalHistory.dirOverride!!, "local_history.json").writeText(arr.toString())
        assertEquals(2, LocalHistory.removeBetween(ctx, from, to))
        assertEquals(listOf("https://a.example/3", "https://a.example/0"), LocalHistory.all(ctx).map { it.url })
    }
    @Test fun removeOlderThanKeepsNewerAndBoundary() {
        val cut = 1_000_000L
        val arr = org.json.JSONArray()
        listOf(0L, cut - 1, cut, cut + 1).forEachIndexed { i, ts -> arr.put(org.json.JSONObject().put("u", "https://a.example/$i").put("t", "").put("ts", ts)) }
        File(LocalHistory.dirOverride!!, "local_history.json").writeText(arr.toString())
        assertEquals(2, LocalHistory.removeOlderThan(ctx, cut))
        assertEquals(listOf("https://a.example/3", "https://a.example/2"), LocalHistory.all(ctx).map { it.url })
        assertEquals(0, LocalHistory.removeOlderThan(ctx, cut))
    }
    @Test fun removeHostRemovesOnlyThatSiteAndIgnoresWww() {
        for (u in listOf("https://a.example/1", "https://www.a.example/2", "https://b.example/1", "https://a.example.evil/1", "https://xa.example/1")) LocalHistory.add(ctx, u, "")
        LocalHistory.drain()
        assertEquals(2, LocalHistory.countHost(ctx, "a.example"))
        ClosedTabs.current = ClosedTabs.push(emptyList(), ClosedTabs.Entry("a", "https://a.example/"))
        assertEquals(2, LocalHistory.removeHost(ctx, "a.example"))
        assertTrue(ClosedTabs.current.isEmpty())
        assertEquals(setOf("https://b.example/1", "https://a.example.evil/1", "https://xa.example/1"), LocalHistory.all(ctx).map { it.url }.toSet())
    }
}
