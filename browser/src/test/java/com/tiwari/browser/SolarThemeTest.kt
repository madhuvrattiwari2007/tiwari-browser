package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class SolarThemeTest {
    private val ist = 19800_000L
    private fun utc(y: Int, m: Int, d: Int) = java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("UTC")).apply { clear(); set(y, m - 1, d) }.timeInMillis
    private fun minOfDay(ms: Long, off: Long) = (((ms + off) % 86400000L + 86400000L) % 86400000L) / 60000
    @Test fun equatorEquinox() {
        val d = utc(2026, 3, 20); val r = minOfDay(SolarTheme.sunrise(0.0, 0.0, d)!!, 0); val s = minOfDay(SolarTheme.sunset(0.0, 0.0, d)!!, 0)
        assertTrue("rise $r", r in 350..370); assertTrue("set $s", s in 1070..1090)
    }
    @Test fun jaipurNovemberIsAboutSixThirtyToFivePM() {
        val d = SolarTheme.utcDayStart(utc(2026, 11, 2)); val r = minOfDay(SolarTheme.sunrise(26.91, 75.79, d)!!, ist); val s = minOfDay(SolarTheme.sunset(26.91, 75.79, d)!!, ist)
        assertTrue("rise $r", r in 6 * 60 + 15..7 * 60 + 5); assertTrue("set $s", s in 17 * 60 + 10..18 * 60 + 5)
    }
    @Test fun darkAfterSunsetLightAfterSunrise() {
        val d = utc(2026, 11, 2); val rise = SolarTheme.sunrise(26.91, 75.79, d)!!; val set = SolarTheme.sunset(26.91, 75.79, d)!!
        assertFalse(SolarTheme.state(26.91, 75.79, rise + 60000).dark); assertTrue(SolarTheme.state(26.91, 75.79, rise - 60000).dark)
        assertTrue(SolarTheme.state(26.91, 75.79, set + 60000).dark); assertFalse(SolarTheme.state(26.91, 75.79, set - 60000).dark)
        assertEquals(set, SolarTheme.state(26.91, 75.79, set - 60000).nextChangeMs)
    }
    @Test fun differsByPlaceAndDay() {
        val d = utc(2026, 11, 2); assertTrue(SolarTheme.sunset(26.91, 75.79, d)!! != SolarTheme.sunset(51.5, -0.12, d)!!)
        assertTrue(SolarTheme.sunset(26.91, 75.79, d)!! != SolarTheme.sunset(26.91, 75.79, d + 30 * 86400000L)!! - 30 * 86400000L)
    }
    @Test fun polarNightAndMidnightSun() {
        assertTrue(SolarTheme.state(78.0, 15.0, utc(2026, 12, 21) + 12 * 3600000L).dark)
        assertFalse(SolarTheme.state(78.0, 15.0, utc(2026, 6, 21) + 3600000L).dark)
        assertNull(SolarTheme.state(78.0, 15.0, utc(2026, 12, 21)).nextChangeMs)
    }
    /** Reference values from the US Naval Observatory sunrise/sunset API (aa.usno.navy.mil/api/rstt/oneday), fetched 2 Nov 2026; they are rounded to the minute. */
    @Test fun matchesUsnoReferenceTimes() {
        class Ref(val y: Int, val m: Int, val d: Int, val lat: Double, val lon: Double, val tzMin: Int, val rise: String, val set: String)
        listOf(Ref(2026, 11, 2, 26.91, 75.79, 330, "06:37", "17:43"), Ref(2026, 6, 21, 51.5, -0.12, 60, "04:43", "21:21"), Ref(2026, 12, 21, -33.87, 151.21, 660, "05:41", "20:05"),
            Ref(2026, 3, 20, 0.0, 0.0, 0, "06:04", "18:11"), Ref(2026, 9, 10, 40.71, -74.01, -240, "06:32", "19:13")).forEach { r ->
            val day = utc(r.y, r.m, r.d); val off = r.tzMin * 60000L
            fun mins(x: String) = x.substring(0, 2).toInt() * 60 + x.substring(3).toInt()
            val rise = minOfDay(SolarTheme.sunrise(r.lat, r.lon, day)!!, off).toInt(); val set = minOfDay(SolarTheme.sunset(r.lat, r.lon, day)!!, off).toInt()
            assertTrue("rise ${r.lat}: got $rise want ${mins(r.rise)}", Math.abs(rise - mins(r.rise)) <= 3)
            assertTrue("set ${r.lat}: got $set want ${mins(r.set)}", Math.abs(set - mins(r.set)) <= 3)
        }
    }
    /** Second source (timeanddate.com almanac, minute-rounded): Singapore, Sydney (DST date), Tromso short day, Tromso polar night / midnight sun. */
    @Test fun matchesAlmanacFixturesAndPolar() {
        fun mins(x: String) = x.substring(0, 2).toInt() * 60 + x.substring(3).toInt()
        listOf<Array<Any>>(arrayOf(2026, 11, 2, 1.35, 103.82, 480, "06:46", "18:50"), arrayOf(2026, 12, 21, -33.87, 151.21, 660, "05:40", "20:05"), arrayOf(2026, 1, 21, 69.65, 18.96, 60, "10:28", "13:23")).forEach { a ->
            val day = utc(a[0] as Int, a[1] as Int, a[2] as Int); val off = (a[5] as Int) * 60000L
            val r = minOfDay(SolarTheme.sunrise(a[3] as Double, a[4] as Double, day)!!, off).toInt(); val z = minOfDay(SolarTheme.sunset(a[3] as Double, a[4] as Double, day)!!, off).toInt()
            assertTrue("rise ${a[3]} got $r", Math.abs(r - mins(a[6] as String)) <= 3); assertTrue("set ${a[3]} got $z", Math.abs(z - mins(a[7] as String)) <= 3)
        }
        assertNull(SolarTheme.sunrise(69.65, 18.96, utc(2026, 12, 21))); assertNull(SolarTheme.sunset(69.65, 18.96, utc(2026, 12, 21)))
        assertNull(SolarTheme.sunrise(69.65, 18.96, utc(2026, 6, 21)))
    }
}
