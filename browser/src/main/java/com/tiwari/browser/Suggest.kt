package com.tiwari.browser

/** Address-bar suggestions from the user's own bookmarks and history on this phone. Pure logic, no storage access; callers pass the lists (normal tabs only). */
object Suggest {
    class Hit(val title: String, val url: String, val bookmark: Boolean)
    class Src(val title: String, val url: String)

    /** Address without scheme, "www." and a lone trailing slash, lower case: two addresses that differ only in these count as one page. */
    fun key(url: String): String {
        var k = url.trim().lowercase()
        k = k.removePrefix("https://").removePrefix("http://").removePrefix("www.")
        return if (k.endsWith("/") && k.indexOf('/') == k.length - 1) k.dropLast(1) else k
    }

    private fun host(k: String) = k.substringBefore('/').substringBefore('?').substringBefore('#')

    /** 0 = no match. Higher is better: typed text starts the host (4), starts the address (3), starts a word of the title (2), appears in the title or address (1). */
    internal fun score(q: String, title: String, url: String): Int {
        val k = key(url); val t = title.lowercase()
        return when {
            host(k).startsWith(q) -> 4
            k.startsWith(q) -> 3
            t.startsWith(q) || t.split(' ', '-', '|', '.', ',').any { it.isNotEmpty() && it.startsWith(q) } -> 2
            k.contains(q) || t.contains(q) -> 1
            else -> 0
        }
    }

    /** Best [limit] matches for what was typed. Bookmarks win ties over history, then newer history first (history is given newest first). Same page is shown once. Empty input, input with a space-only or longer than 100 characters gives nothing; so does text that already is a full address with a scheme that exactly matches the top hit. */
    fun match(typed: String, bookmarks: List<Src>, history: List<Src>, limit: Int = 5): List<Hit> {
        val q = typed.trim().lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.")
        if (q.isEmpty() || q.length > 100 || limit <= 0) return emptyList()
        class C(val hit: Hit, val score: Int, val order: Int)
        val seen = HashSet<String>(); val out = ArrayList<C>(); var n = 0
        for (b in bookmarks) { if (!Bookmarks.valid(b.url)) continue; val s = score(q, b.title, b.url); if (s > 0 && seen.add(key(b.url))) out.add(C(Hit(b.title.ifBlank { b.url }, b.url, true), s, n++)) }
        for (h in history) { if (!Bookmarks.valid(h.url)) continue; val s = score(q, h.title, h.url); if (s > 0 && seen.add(key(h.url))) out.add(C(Hit(h.title.ifBlank { h.url }, h.url, false), s, n++)) }
        val sorted = out.sortedWith(compareByDescending<C> { it.score }.thenByDescending { it.hit.bookmark }.thenBy { it.order }).take(limit).map { it.hit }
        return if (sorted.size == 1 && key(sorted[0].url) == key(typed)) emptyList() else sorted
    }

    class TabSrc(val title: String, val url: String, val index: Int)

    /** Open normal tabs that match what was typed ("switch to this tab" rows). Only web pages, never the tab showing now ([current] is its index), best match first, at most [limit]. The caller passes normal tabs only, so private tabs are never offered. Needs at least 2 typed characters. */
    fun tabMatches(typed: String, tabs: List<TabSrc>, current: Int, limit: Int = 2): List<TabSrc> {
        val q = typed.trim().lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.")
        if (q.length < 2 || q.length > 100 || limit <= 0) return emptyList()
        val seen = HashSet<String>(); tabs.firstOrNull { it.index == current }?.let { seen.add(key(it.url)) }   // a tab showing the same page as the current one is not offered either
        return tabs.filter { it.index != current && Bookmarks.valid(it.url) && score(q, it.title, it.url) > 0 && seen.add(key(it.url)) }
            .sortedWith(compareByDescending<TabSrc> { score(q, it.title, it.url) }.thenBy { it.index }).take(limit)
    }
}
