package com.tiwari.browser

import java.util.Calendar
import java.util.Locale

/** Plain logic for the page's own form pop-ups (select lists, date/time fields, colour fields, window.prompt). Page text is only ever shown as plain text; the page decides nothing about the dialog beyond its labels. */
object FormPrompts {
    const val MAX_ROWS = 1000
    const val MAX_LABEL = 200
    const val MAX_TEXT = 2000
    const val MAX_TEXT_HARD = 20000
    data class Row(val id: String?, val label: String, val header: Boolean, val enabled: Boolean, val selected: Boolean)

    private fun cut(s: String?, n: Int = MAX_LABEL): String { val t = (s ?: "").replace(Regex("[\\u0000-\\u001f]"), " ").trim(); return if (t.length > n) t.take(n - 1) + "\u2026" else t }

    /** Flattens option groups into one list: a group is a header row you cannot pick; its items follow. Separators are dropped. Null when there are more than [MAX_ROWS] rows, so a half list is never shown. */
    fun flatten(choices: List<Choice>?): List<Row>? {
        val out = ArrayList<Row>()
        fun walk(l: List<Choice>, inDisabledGroup: Boolean) {
            for (c in l) {
                if (c.separator) continue
                val kids = c.items
                if (kids != null) { out.add(Row(null, cut(c.label), true, false, false)); walk(kids, inDisabledGroup || c.disabled) }
                else out.add(Row(c.id, cut(c.label), false, !(c.disabled || inDisabledGroup) && c.id != null, c.selected))
                if (out.size > MAX_ROWS) return
            }
        }
        walk(choices.orEmpty(), false)
        return if (out.size > MAX_ROWS) null else out
    }
    /** The engine's choice, reduced to what is used. */
    data class Choice(val id: String?, val label: String?, val disabled: Boolean, val separator: Boolean, val selected: Boolean, val items: List<Choice>?)

    fun hex(s: String?): String? {
        val t = s?.trim()?.lowercase(Locale.US) ?: return null
        if (Regex("#[0-9a-f]{6}").matches(t)) return t
        if (Regex("#[0-9a-f]{3}").matches(t)) return "#" + t.substring(1).map { "$it$it" }.joinToString("")
        return null
    }
    /** Longest text the field takes: the usual limit, or the page's own default when that is longer (never cut), up to a hard limit. Null = refuse. */
    fun textLimit(default: String?): Int? { val n = (default ?: "").length; return if (n > MAX_TEXT_HARD) null else maxOf(MAX_TEXT, n) }

    fun date(y: Int, m: Int, d: Int) = String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
    fun month(y: Int, m: Int) = String.format(Locale.US, "%04d-%02d", y, m)
    fun time(h: Int, mi: Int) = String.format(Locale.US, "%02d:%02d", h, mi)
    /** ISO week as the page expects it: yyyy-Www. */
    fun week(y: Int, m: Int, d: Int): String {
        val ld = java.time.LocalDate.of(y, m, d); val f = java.time.temporal.IsoFields.WEEK_BASED_YEAR; val w = java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR
        return String.format(Locale.US, "%04d-W%02d", ld.get(f), ld.get(w))
    }
    /** Parses the leading yyyy-MM-dd of a page value into (y, m, d); month-only values give day 1, weeks give the Monday. Null if it is not a real date. */
    fun parseDate(s: String?): Triple<Int, Int, Int>? {
        val t = s?.trim() ?: return null
        try {
            Regex("(\\d{4})-(\\d{2})-(\\d{2}).*").matchEntire(t)?.let { return java.time.LocalDate.of(it.groupValues[1].toInt(), it.groupValues[2].toInt(), it.groupValues[3].toInt()).let { d -> Triple(d.year, d.monthValue, d.dayOfMonth) } }
            Regex("(\\d{4})-(\\d{2})").matchEntire(t)?.let { return java.time.LocalDate.of(it.groupValues[1].toInt(), it.groupValues[2].toInt(), 1).let { d -> Triple(d.year, d.monthValue, d.dayOfMonth) } }
            Regex("(\\d{4})-W(\\d{2})").matchEntire(t)?.let { val d = java.time.LocalDate.of(it.groupValues[1].toInt(), 6, 1).with(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR, it.groupValues[2].toLong()).with(java.time.DayOfWeek.MONDAY); return Triple(d.year, d.monthValue, d.dayOfMonth) }
        } catch (e: Exception) { }
        return null
    }
    fun parseTime(s: String?): Pair<Int, Int>? {
        val m = Regex(".*?(?:T|^)(\\d{2}):(\\d{2}).*").matchEntire(s?.trim() ?: return null) ?: return null
        val h = m.groupValues[1].toInt(); val mi = m.groupValues[2].toInt(); return if (h in 0..23 && mi in 0..59) h to mi else null
    }
    fun millis(d: Triple<Int, Int, Int>?): Long? = d?.let { Calendar.getInstance().apply { clear(); set(it.first, it.second - 1, it.third) }.timeInMillis }
    /** True when [v] is inside the page's min/max (same-format strings compare in order). A bound that is missing or unreadable is not applied. */
    fun inRange(v: String, min: String?, max: String?): Boolean {
        val lo = min?.trim()?.takeIf { it.isNotEmpty() }; val hi = max?.trim()?.takeIf { it.isNotEmpty() }
        if (lo != null && hi != null && lo.length == 5 && hi.length == 5 && lo[2] == ':' && lo > hi) return v >= lo || v <= hi   // a time range that wraps past midnight
        return (lo == null || v >= lo) && (hi == null || v <= hi)
    }
    /** Latest day the date picker should allow for a page max: a month max allows its last day, a week max its Sunday. */
    fun pickerMax(max: String?): Triple<Int, Int, Int>? {
        val t = max?.trim() ?: return null; val d = parseDate(t) ?: return null; val ld = java.time.LocalDate.of(d.first, d.second, d.third)
        val e = when { Regex("\\d{4}-\\d{2}").matches(t) -> ld.withDayOfMonth(ld.lengthOfMonth()); Regex("\\d{4}-W\\d{2}").matches(t) -> ld.plusDays(6); else -> ld }
        return Triple(e.year, e.monthValue, e.dayOfMonth)
    }
}
