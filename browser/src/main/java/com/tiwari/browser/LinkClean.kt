package com.tiwari.browser

/** A copy of a web address without well-known tracking tags (utm_*, fbclid, gclid ...). Pure text work on the address as written: nothing else in it is changed or re-encoded, so a link never breaks because of how it was cleaned. */
object LinkClean {
    private val exact = setOf("fbclid", "gclid", "dclid", "gbraid", "wbraid", "msclkid", "yclid", "twclid", "ttclid", "igshid", "mc_eid", "mc_cid", "_hsenc", "_hsmi", "vero_id", "ref_src", "ref_url", "oly_enc_id", "oly_anon_id", "mkt_tok", "s_cid")
    /** "si" is a share-tracking tag only on these hosts; elsewhere it can be a real parameter. */
    private val siHosts = setOf("youtu.be", "youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com", "open.spotify.com")

    private fun isTracker(key: String, host: String): Boolean {
        val k = key.lowercase()
        return k.startsWith("utm_") || k in exact || (k == "si" && host in siHosts)
    }

    private fun hostOf(url: String): String = url.substringAfter("://", "").substringBefore('/').substringBefore('?').substringBefore('#').substringAfter('@').substringBefore(':').lowercase()

    /** The address with tracking tags removed, or the same text when it has none (or is not an http/https address). */
    fun clean(url: String): String {
        if (!(url.startsWith("https://") || url.startsWith("http://"))) return url
        val q = url.indexOf('?'); if (q < 0) return url
        val h = url.indexOf('#').let { if (it in 0 until q) return url else it }
        val end = if (h >= 0) h else url.length
        val host = hostOf(url)
        val parts = url.substring(q + 1, end).split('&')
        if (parts.none { isTracker(it.substringBefore('='), host) }) return url   // nothing to remove: the address stays exactly as written
        val kept = parts.filter { it.isNotEmpty() && !isTracker(it.substringBefore('='), host) }
        val head = url.substring(0, q)
        return head + (if (kept.isEmpty()) "" else "?" + kept.joinToString("&")) + (if (h >= 0) url.substring(h) else "")
    }

    /** Names of the query parameters [clean] removes, in order (empty when none). */
    fun removed(url: String): List<String> {
        val c = clean(url); if (c == url) return emptyList()
        fun keys(u: String): List<String> { val q = u.indexOf('?'); if (q < 0) return emptyList(); val h = u.indexOf('#', q).let { if (it < 0) u.length else it }; return u.substring(q + 1, h).split('&').filter { it.isNotEmpty() }.map { it.substringBefore('=') } }
        val left = keys(c).toMutableList(); val out = ArrayList<String>()
        for (k in keys(url)) { val i = left.indexOf(k); if (i >= 0) left.removeAt(i) else out.add(k) }
        return out
    }
    fun hasTrackers(url: String) = clean(url) != url
}
