package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class StaleTabsTest {
    private val h = 3_600_000L
    private fun t(used: Long, pin: Boolean = false, priv: Boolean = false, cur: Boolean = false) = StaleTabs.Item(used, pin, priv, cur)
    @Test fun picksOnlyOldNormalUnpinnedNotCurrent() {
        val now = 10 * h
        val items = listOf(t(0), t(0, pin = true), t(0, priv = true), t(0, cur = true), t(now - 30 * 60_000L), t(now - h))
        assertEquals(listOf(0, 5), StaleTabs.pick(items, now, h)) }
    @Test fun boundaryIsInclusive() { assertEquals(listOf(0), StaleTabs.pick(listOf(t(0)), h, h)); assertTrue(StaleTabs.pick(listOf(t(1)), h, h).isEmpty()) }
    @Test fun badAgePicksNothing() { assertTrue(StaleTabs.pick(listOf(t(0)), 99 * h, 0).isEmpty()); assertTrue(StaleTabs.pick(listOf(t(0)), 99 * h, -5).isEmpty()) }
    @Test fun noTabs() { assertTrue(StaleTabs.pick(emptyList(), 5, h).isEmpty()) }
    @Test fun agesAreAscending() { assertTrue(StaleTabs.AGES_MS.toList() == StaleTabs.AGES_MS.sorted()); assertEquals(3, StaleTabs.AGES_MS.size) }
}
