package com.tiwari.browser

import android.content.Context

/** Optional history retention: delete history older than N days. Off by default. Runs when the app starts and from the auto-clean page. */
object HistoryTidy {
    val DAYS = listOf(0, 7, 30, 90, 180)
    const val KEY = "hist_keep_days"
    fun valid(d: Int): Int = if (d in DAYS) d else 0
    fun cutoff(now: Long, days: Int): Long = if (days <= 0) Long.MIN_VALUE else now - days * 86_400_000L
    private fun prefs(c: Context) = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE)
    fun days(c: Context): Int = valid(prefs(c).getInt(KEY, 0))
    fun setDays(c: Context, d: Int) { prefs(c).edit().putInt(KEY, valid(d)).apply() }
    /** Entries that [days] would remove now (0 when off). */
    fun countOlder(c: Context, days: Int, now: Long = System.currentTimeMillis()): Int = if (days <= 0) 0 else { val cut = cutoff(now, days); LocalHistory.all(c).count { it.ts < cut } }
    const val START_HIST = "cos_hist"; const val START_DL = "cos_dl"
    fun startHistory(c: Context) = prefs(c).getBoolean(START_HIST, false)
    fun startDownloads(c: Context) = prefs(c).getBoolean(START_DL, false)
    fun setStartHistory(c: Context, on: Boolean) { prefs(c).edit().putBoolean(START_HIST, on).apply() }
    fun setStartDownloads(c: Context, on: Boolean) { prefs(c).edit().putBoolean(START_DL, on).apply() }
    /** Removes what the saved settings call for: all history when "clear on start" is on, otherwise entries older than the chosen days; the download list (not the files) when that switch is on. Returns history entries removed (0 when off). */
    fun run(c: Context, now: Long = System.currentTimeMillis()): Int {
        if (startDownloads(c)) prefs(c).edit().remove("dl_log").apply()
        if (startHistory(c)) { val n = LocalHistory.all(c).size; LocalHistory.clear(c); return n }
        val d = days(c); return if (d <= 0) 0 else LocalHistory.removeOlderThan(c, cutoff(now, d))
    }
}
