package com.tiwari.browser

import java.util.Locale

/** Local search over the saved offline articles: title, address and the saved text. Runs only on this phone, only when the user presses search. */
object OfflineSearch {
    const val MIN = 2
    const val MAX = 100
    class Hit(val item: OfflineStore.Item, val snippet: String)
    fun clean(q: String): String = q.map { if (it.isWhitespace() || it.isISOControl()) ' ' else it }.joinToString("").replace(Regex(" {2,}"), " ").trim().take(MAX)
    private fun fold(s: String) = s.lowercase(Locale.ROOT)
    private fun snippet(text: String, at: Int, len: Int): String {
        var from = maxOf(0, at - 40); var to = minOf(text.length, at + len + 80)
        if (from > 0) { val sp = text.indexOf(' ', from); if (sp in from until at) from = sp + 1 }
        if (to < text.length) { val sp = text.lastIndexOf(' ', to); if (sp > at + len) to = sp }
        val s = text.substring(from, to).map { if (it.isWhitespace() || it.isISOControl()) ' ' else it }.joinToString("").replace(Regex(" {2,}"), " ").trim()
        return (if (from > 0) "\u2026" else "") + s + (if (to < text.length) "\u2026" else "")
    }
    /** Items whose title, address or saved text contain every word of the query (any order). Unreadable files are skipped, never fatal. [cancelled] is checked between items. */
    fun run(items: List<OfflineStore.Item>, readText: (OfflineStore.Item) -> String?, query: String, cancelled: () -> Boolean = { false }): List<Hit> {
        val q = clean(query); if (q.length < MIN) return emptyList()
        val words = fold(q).split(' ').filter { it.isNotEmpty() }
        val out = ArrayList<Hit>()
        for (it0 in items) {
            if (cancelled()) return out
            val head = fold(it0.title + " " + it0.url)
            val body = try { readText(it0) } catch (e: Exception) { null }
            val lb = if (body == null) "" else fold(body)
            if (words.all { w -> head.contains(w) || lb.contains(w) }) {
                val w0 = words.first(); val at = lb.indexOf(w0)
                out.add(Hit(it0, if (body != null && at >= 0 && at + w0.length <= body.length && lb.length == body.length) snippet(body, at, w0.length) else ""))
            }
        }
        return out
    }
}
