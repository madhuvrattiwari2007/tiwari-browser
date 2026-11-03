package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class ThemeScheduleTest {
    @Test fun nightWrapsMidnight() {
        for (h in listOf(19, 20, 23, 0, 3, 6)) assertTrue("hour $h", ThemeSchedule.isNight(h))
        for (h in listOf(7, 8, 12, 18)) assertFalse("hour $h", ThemeSchedule.isNight(h))
    }
    @Test fun sameDayWindow() { assertTrue(ThemeSchedule.isNight(13, 12, 14)); assertFalse(ThemeSchedule.isNight(14, 12, 14)); assertFalse(ThemeSchedule.isNight(11, 12, 14)) }
    @Test fun emptyWindowIsNeverNight() { for (h in 0..23) assertFalse(ThemeSchedule.isNight(h, 5, 5)) }
    @Test fun nextSwitch() {
        assertEquals(3600_000L, ThemeSchedule.msToNextSwitch(18, 0, 0))
        assertEquals(60_000L, ThemeSchedule.msToNextSwitch(18, 59, 0))
        assertEquals(8 * 3600_000L, ThemeSchedule.msToNextSwitch(23, 0, 0))
        assertEquals(12 * 3600_000L - 1000L, ThemeSchedule.msToNextSwitch(7, 0, 1))
    }
}
