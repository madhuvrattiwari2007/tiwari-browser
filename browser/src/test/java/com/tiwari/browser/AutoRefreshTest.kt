package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class AutoRefreshTest {
    private val a = Any(); private val b = Any()
    @Test fun notDueBeforeIntervalThenOnce() { val r = AutoRefresh<Any>(); assertTrue(r.start(a, "https://x.com/p", 5, 0))
        assertFalse(r.due(a, listOf(a), "https://x.com/p", true, 4_999)); assertTrue(r.due(a, listOf(a), "https://x.com/p", true, 5_000)); assertFalse(r.due(a, listOf(a), "https://x.com/p", true, 5_001)) }
    @Test fun lateTickReloadsOnlyOnce() { val r = AutoRefresh<Any>(); r.start(a, "https://x.com/", 5, 0)
        assertTrue(r.due(a, listOf(a), "https://x.com/", true, 60_000)); assertFalse(r.due(a, listOf(a), "https://x.com/", true, 60_100)) }
    @Test fun notWhenHiddenOrOtherTab() { val r = AutoRefresh<Any>(); r.start(a, "https://x.com/", 5, 0)
        assertFalse(r.due(a, listOf(a), "https://x.com/", false, 9_000)); assertFalse(r.due(b, listOf(a, b), "https://x.com/", true, 9_000)); assertTrue(r.due(a, listOf(a, b), "https://x.com/", true, 9_000)) }
    @Test fun leavingTheSiteCancelsForGood() { val r = AutoRefresh<Any>(); r.start(a, "https://x.com/", 5, 0)
        assertFalse(r.due(a, listOf(a), "https://y.com/", true, 9_000)); assertNull(r.seconds(a)); assertFalse(r.due(a, listOf(a), "https://x.com/", true, 99_000)) }
    @Test fun closedTabCancels() { val r = AutoRefresh<Any>(); r.start(a, "https://x.com/", 5, 0); assertFalse(r.due(b, listOf(b), "https://x.com/", true, 9_000)); assertNull(r.seconds(a))
        val r2 = AutoRefresh<Any>(); r2.start(a, "https://x.com/", 5, 0); r2.onTabClosed(a); assertFalse(r2.due(a, listOf(a), "https://x.com/", true, 9_000)) }
    @Test fun badInputRejected() { val r = AutoRefresh<Any>(); assertFalse(r.start(a, "about:blank", 5, 0)); assertFalse(r.start(a, "https://x.com/", 1, 0)); assertFalse(r.start(a, "https://x.com/", 7, 0)) }
    @Test fun replaceAndStop() { val r = AutoRefresh<Any>(); r.start(a, "https://x.com/", 5, 0); r.start(b, "https://z.com/", 30, 0); assertNull(r.seconds(a)); assertEquals(30, r.seconds(b)); r.stop(); assertNull(r.seconds(b)) }
}
