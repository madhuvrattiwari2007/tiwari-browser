package com.tiwari.browser

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Small pure helpers for the History screen, kept apart so they can be unit tested. */
object ListTools {
    /** Whole calendar days between ts and now in the given zone: 0 = today, 1 = yesterday. Never negative for a future time (treated as today). */
    fun dayDiff(ts: Long, now: Long, zone: ZoneId): Long {
        val d = ChronoUnit.DAYS.between(Instant.ofEpochMilli(ts).atZone(zone).toLocalDate(), Instant.ofEpochMilli(now).atZone(zone).toLocalDate())
        return if (d < 0) 0 else d
    }
    /** Calendar day (epoch day in the zone) of a time, the grouping key for day headers. */
    fun dayKey(ts: Long, zone: ZoneId): Long = Instant.ofEpochMilli(ts).atZone(zone).toLocalDate().toEpochDay()
    /** Hosts seen at least minVisits times, most visited first (ties by name), at most n. www is ignored. Entries without a host are skipped. */
    fun topHosts(urls: List<String>, n: Int, minVisits: Int = 2): List<Pair<String, Int>> =
        urls.mapNotNull { LocalHistory.hostOf(it) }.groupingBy { it }.eachCount().filter { it.value >= minVisits }
            .toList().sortedWith(compareBy({ -it.second }, { it.first })).take(n)
    /** Pages and different sites for one calendar day ([dayKey] value [key]) among (time, address) pairs. Sites ignore www; addresses without a host add a page but no site. */
    fun dayStats(items: List<Pair<Long, String>>, key: Long, zone: ZoneId): Pair<Int, Int> {
        val day = items.filter { dayKey(it.first, zone) == key }
        return day.size to day.mapNotNull { LocalHistory.hostOf(it.second) }.distinct().size
    }
    /** Start (inclusive) and end (exclusive) of the calendar day containing ts, in epoch ms for the zone. */
    fun dayBounds(ts: Long, zone: ZoneId): Pair<Long, Long> {
        val d = Instant.ofEpochMilli(ts).atZone(zone).toLocalDate()
        return d.atStartOfDay(zone).toInstant().toEpochMilli() to d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    }
}
