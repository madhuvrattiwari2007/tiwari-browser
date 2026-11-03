package com.tiwari.browser

import android.content.Context
import kotlin.math.*

/** Sunrise and sunset worked out on the phone (NOAA solar position formulas). No network, no clock guess: needs a real location. */
object SolarTheme {
    class State(val dark: Boolean, val nextChangeMs: Long?)
    /** Sunrise and sunset instants (UTC ms) for the UTC calendar day starting at [dayStartMs], or null for polar day/night. Second value of the pair: true = sun stays up all day, false = down all day, when no events. */
    private fun events(lat: Double, lon: Double, dayStartMs: Long): Pair<List<Pair<Long, Boolean>>, Boolean> {
        val jd = (dayStartMs + 12 * 3600_000L) / 86400000.0 + 2440587.5
        val t = (jd - 2451545.0) / 36525.0
        fun rad(d: Double): Double = Math.toRadians(d)
        fun deg(r: Double): Double = Math.toDegrees(r)
        val l0 = (280.46646 + t * (36000.76983 + t * 0.0003032)).mod(360.0)
        val m = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        val c = sin(rad(m)) * (1.914602 - t * (0.004817 + 0.000014 * t)) + sin(rad(2 * m)) * (0.019993 - 0.000101 * t) + sin(rad(3 * m)) * 0.000289
        val omega = 125.04 - 1934.136 * t
        val lambda = l0 + c - 0.00569 - 0.00478 * sin(rad(omega))
        val e0 = 23.0 + (26.0 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60.0) / 60.0
        val corr = e0 + 0.00256 * cos(rad(omega))
        val decl = asin(sin(rad(corr)) * sin(rad(lambda)))
        val y = tan(rad(corr) / 2).pow(2)
        val eq = 4 * deg(y * sin(2 * rad(l0)) - 2 * e * sin(rad(m)) + 4 * e * y * sin(rad(m)) * cos(2 * rad(l0)) - 0.5 * y * y * sin(4 * rad(l0)) - 1.25 * e * e * sin(2 * rad(m)))
        val arg = cos(rad(90.833)) / (cos(rad(lat)) * cos(decl)) - tan(rad(lat)) * tan(decl)
        if (arg > 1.0) return Pair(emptyList(), false)
        if (arg < -1.0) return Pair(emptyList(), true)
        val ha = deg(acos(arg))
        val noon = 720.0 - 4.0 * lon - eq
        val rise = dayStartMs + ((noon - 4.0 * ha) * 60000.0).toLong(); val set = dayStartMs + ((noon + 4.0 * ha) * 60000.0).toLong()
        return Pair(listOf(Pair(rise, true), Pair(set, false)), false)
    }
    fun sunrise(lat: Double, lon: Double, dayStartMs: Long): Long? = events(lat, lon, dayStartMs).first.firstOrNull { it.second }?.first
    fun sunset(lat: Double, lon: Double, dayStartMs: Long): Long? = events(lat, lon, dayStartMs).first.firstOrNull { !it.second }?.first
    fun utcDayStart(ms: Long) = Math.floorDiv(ms, 86400000L) * 86400000L
    /** Is it dark at [nowMs] at this place, and when does that next change. */
    fun state(lat: Double, lon: Double, nowMs: Long): State {
        val d = utcDayStart(nowMs)
        val all = (-1..1).flatMap { events(lat, lon, d + it * 86400000L).first }.sortedBy { it.first }
        if (all.isEmpty()) { val up = events(lat, lon, d).second; return State(!up, null) }
        val last = all.lastOrNull { it.first <= nowMs }
        val next = all.firstOrNull { it.first > nowMs }
        return State(last?.second != true, next?.first)
    }
}

/** The approximate place used for sunrise and sunset. Only a FRESH fix counts (under 15 minutes old); it is obtained while the app is open and only if location was allowed. Kept on this phone. */
object SolarLocation {
    const val MAX_AGE_MS = 15L * 60_000L
    private fun p(c: Context) = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE)
    fun granted(c: Context): Boolean = c.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED || c.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
    /** Get a fresh fix: a system fix younger than 15 minutes, else one single-shot request while the app is open. No background work, no repeating updates. [done] runs on the main thread with true when a fresh fix was stored. */
    fun acquire(c: Context, done: (Boolean) -> Unit) {
        if (!granted(c)) { done(false); return }
        try {
            val lm = c.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
            val now = System.currentTimeMillis()
            val known = lm.getProviders(true).mapNotNull { try { lm.getLastKnownLocation(it) } catch (e: SecurityException) { null } }.maxByOrNull { it.time }
            if (known != null && now - known.time <= MAX_AGE_MS && known.time <= now + 60_000L) { store(c, known.latitude, known.longitude, known.time); done(true); return }
            val fine = c.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
            val prov = when { lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER) -> android.location.LocationManager.NETWORK_PROVIDER; fine && lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) -> android.location.LocationManager.GPS_PROVIDER; else -> null }
            if (prov == null) { done(false); return }
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                lm.getCurrentLocation(prov, null, c.mainExecutor) { loc -> if (loc != null) { store(c, loc.latitude, loc.longitude, if (loc.time > 0) loc.time else System.currentTimeMillis()); done(true) } else done(false) }
            } else {
                @Suppress("DEPRECATION")
                lm.requestSingleUpdate(prov, object : android.location.LocationListener {
                    override fun onLocationChanged(loc: android.location.Location) { store(c, loc.latitude, loc.longitude, if (loc.time > 0) loc.time else System.currentTimeMillis()); done(true) }
                    @Deprecated("old callback") override fun onStatusChanged(p: String?, s: Int, e: android.os.Bundle?) {}
                    override fun onProviderEnabled(p: String) {}
                    override fun onProviderDisabled(p: String) { done(false) }
                }, android.os.Looper.getMainLooper())
            }
        } catch (e: Exception) { done(false) }
    }
    fun store(c: Context, lat: Double, lon: Double, t: Long) { p(c).edit().putFloat("solar_lat", (Math.round(lat * 100) / 100.0).toFloat()).putFloat("solar_lon", (Math.round(lon * 100) / 100.0).toFloat()).putLong("solar_t", t).apply() }
    /** (lat, lon, fix time) only when a fresh fix exists and location is still allowed; otherwise null (the theme then stays off). */
    fun current(c: Context, nowMs: Long = System.currentTimeMillis()): Triple<Double, Double, Long>? {
        val t = p(c).getLong("solar_t", 0L); if (t == 0L || nowMs - t > MAX_AGE_MS || t > nowMs + 60_000L || !granted(c)) return null
        return Triple(p(c).getFloat("solar_lat", 0f).toDouble(), p(c).getFloat("solar_lon", 0f).toDouble(), t)
    }
    fun tzId(c: Context): String = p(c).getString("solar_tz", "") ?: ""
    fun setTz(c: Context, id: String) { p(c).edit().putString("solar_tz", if (id.isEmpty() || java.util.TimeZone.getAvailableIDs().contains(id)) id else "").apply() }
    fun zone(c: Context): java.util.TimeZone = tzId(c).let { if (it.isEmpty()) java.util.TimeZone.getDefault() else java.util.TimeZone.getTimeZone(it) }
}
