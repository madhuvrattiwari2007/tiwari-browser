package com.tiwari.browser

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** History as a CSV file the user saves to a place they pick (time, title, address). Cells that a spreadsheet could read as a formula are prefixed with an apostrophe. */
object HistoryExport {
    const val HEADER = "time,title,address"
    fun cell(s: String): String {
        val t = s.replace("\r", " ").replace("\n", " ")
        val lead = t.trimStart { it.isWhitespace() || it.isISOControl() }
        val safe = if (t.isNotEmpty() && (t[0].isISOControl() || (lead.isNotEmpty() && lead[0] in "=+-@"))) "'$t" else t
        return if (safe.any { it == ',' || it == '"' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }
    fun csv(items: List<LocalHistory.Item>, tz: TimeZone = TimeZone.getDefault()): String {
        val f = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply { timeZone = tz }
        val sb = StringBuilder(HEADER).append("\r\n")
        for (i in items) sb.append(f.format(Date(i.ts))).append(',').append(cell(i.title)).append(',').append(cell(i.url)).append("\r\n")
        return sb.toString()
    }
}
