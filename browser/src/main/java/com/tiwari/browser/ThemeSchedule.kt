package com.tiwari.browser

/** "Dark at night" theme choice: dark between 7 pm and 7 am by the phone's clock, light otherwise. Pure so it can be tested. */
object ThemeSchedule {
    const val START_HOUR = 19
    const val END_HOUR = 7
    fun isNight(hour: Int, start: Int = START_HOUR, end: Int = END_HOUR): Boolean =
        if (start == end) false else if (start < end) hour in start until end else hour >= start || hour < end
    /** Milliseconds from the given clock time until the next hour where night starts or ends (always 1..24h). */
    fun msToNextSwitch(hour: Int, minute: Int, second: Int, start: Int = START_HOUR, end: Int = END_HOUR): Long {
        val now = isNight(hour, start, end)
        for (k in 1..24) if (isNight((hour + k) % 24, start, end) != now) return k * 3600_000L - minute * 60_000L - second * 1000L
        return 24 * 3600_000L
    }
}
