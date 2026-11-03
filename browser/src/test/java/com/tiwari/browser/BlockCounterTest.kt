package com.tiwari.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class BlockCounterTest {
    @Test fun countsTrackingAndCookieBlocks() { val c = BlockCounter(); c.onEvent(4, 0, true); c.onEvent(0, 1, true); c.onEvent(2, 0, true); assertEquals(3, c.count) }
    @Test fun ignoresNonBlockingAndEmptyCategories() { val c = BlockCounter(); c.onEvent(4, 0, false); c.onEvent(0, 0, true); assertEquals(0, c.count) }
    @Test fun resetsOnNewPage() { val c = BlockCounter(); c.onEvent(4, 0, true); c.onEvent(4, 0, true); c.onPageStart(); assertEquals(0, c.count); c.onEvent(4, 0, true); assertEquals(1, c.count) }
    @Test fun countKeepsGrowingWithinOnePage() { val c = BlockCounter(); repeat(50) { c.onEvent(4, 0, true) }; assertEquals(50, c.count) }
}
