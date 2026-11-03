package com.tiwari.browser

/** Pure helpers for the per-tab history jump list (long-press Back or Forward). Everything here is plain text from pages: untrusted, shown as text only. Held in memory per tab, never saved, logged or shared. */
object HistJump {
    const val MAX = 100
    class Snap(val base: Int, val idx: Int, val uris: List<String>, val titles: List<String>, val ids: List<String>)
    private fun sha(u: String): String = java.security.MessageDigest.getInstance("SHA-256").digest(u.toByteArray()).joinToString("") { "%02x".format(it) }

    /** Window of at most [MAX] entries around the current one: returns base index (into the engine list). */
    fun base(size: Int, cur: Int): Int = if (size <= MAX) 0 else (cur - MAX / 2).coerceIn(0, size - MAX)

    fun snap(uris: List<String>, titles: List<String>, cur: Int): Snap? {
        if (uris.isEmpty() || cur !in uris.indices || titles.size != uris.size) return null
        val b = base(uris.size, cur); val e = minOf(uris.size, b + MAX)
        val part = uris.subList(b, e)
        return Snap(b, cur - b, part.map { it.take(300) }, titles.subList(b, e).map { it.take(300) }, part.map { sha(it) })   // display text is cut short; identity is a hash of the FULL address
    }
    fun host(uri: String): String = try { java.net.URI(uri).host?.removePrefix("www.") ?: (uri.substringBefore(':') + ":") } catch (e: Exception) { uri.substringBefore(':').take(20) + ":" }
    fun label(title: String, uri: String): String = title.trim().ifBlank { host(uri) }.replace(Regex("[\\r\\n\\t]+"), " ").take(120)

    /** A jump is only allowed when the tab's history is still exactly what the user saw (same entries, same current page). */
    fun same(a: Snap?, b: Snap?): Boolean = a != null && b != null && a.base == b.base && a.idx == b.idx && a.ids == b.ids
    /** The engine index to jump to for row [row], or null for the current row or an out-of-range row. */
    fun target(s: Snap, row: Int): Int? = if (row !in s.uris.indices || row == s.idx) null else s.base + row
}
