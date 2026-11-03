package com.tiwari.browser

/**
 * Blocked sites: pure list and matching helpers, kept apart so they can be unit tested.
 * The Activity half is two lines: in the existing navigationDelegate.onLoadRequest, deny when
 * BlockSites.isBlocked(request.uri, list) and show a toast; add/remove from Settings and from a
 * page-menu row. Nothing is downloaded and no list leaves the phone; the user types every entry.
 */
object BlockSites {

    /** Keeps the prefs string small and the match loop fast. */
    const val MAX_ENTRIES = 200

    /** Normalises a typed entry or URL to a bare host: lowercase, no scheme/path/port, no leading "www.". Returns null when there is no host. */
    fun hostOf(input: String): String? {
        var s = input.trim().lowercase()
        if (s.isEmpty()) return null
        if (!s.contains("://")) s = "https://$s"
        val h = try { java.net.URI(s).host } catch (e: Exception) { null } ?: return null
        return h.removePrefix("www.").takeIf { it.isNotEmpty() }
    }

    /** True when [url]'s host is [blocked] itself or a subdomain of it. Blocking example.com also blocks m.example.com; it never blocks notexample.com. */
    private fun hostMatches(host: String, blocked: String): Boolean = host == blocked || host.endsWith(".$blocked")

    /** True when [url] should be blocked under [list] (as produced by [encode]/[decode]). */
    fun isBlocked(url: String?, list: List<String>): Boolean {
        val h = hostOf(url ?: return false) ?: return false
        return list.any { hostMatches(h, it) }
    }

    /** Adds [entry] (a typed host or pasted URL). Returns the new list, or null when the entry is invalid, already listed, or the list is full. */
    fun add(list: List<String>, entry: String): List<String>? {
        val h = hostOf(entry) ?: return null
        if (list.contains(h)) return null
        if (list.size >= MAX_ENTRIES) return null
        return list + h
    }

    /** Removes [entry]; returns the new list, or null when it was not listed. */
    fun remove(list: List<String>, entry: String): List<String>? {
        val h = hostOf(entry) ?: return null
        return if (list.contains(h)) list - h else null
    }

    /** Prefs encoding: one host per line, same style as the app's other local lists. */
    fun encode(list: List<String>): String = list.joinToString("\n")
    fun decode(raw: String?): List<String> =
        raw?.lineSequence()?.map { it.trim().lowercase() }?.filter { it.isNotEmpty() }?.distinct()?.toList() ?: emptyList()
}
