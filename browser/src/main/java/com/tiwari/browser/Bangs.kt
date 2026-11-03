package com.tiwari.browser

import java.net.URLEncoder

/**
 * Address-bar shortcuts: "!yt lofi music" opens that site's own search for the words. The words go straight to the site the user named,
 * the same as typing them on that site; nothing goes through any other service. The list is small, built in and is not downloaded.
 */
object Bangs {
    class Bang(val key: String, val name: String, val template: String)
    val list = listOf(
        Bang("yt", "YouTube", "https://www.youtube.com/results?search_query=%s"),
        Bang("w", "Wikipedia (English)", "https://en.wikipedia.org/w/index.php?search=%s"),
        Bang("wh", "Wikipedia (Hindi)", "https://hi.wikipedia.org/w/index.php?search=%s"),
        Bang("maps", "Google Maps", "https://www.google.com/maps/search/%s"),
        Bang("gh", "GitHub", "https://github.com/search?q=%s"),
        Bang("so", "Stack Overflow", "https://stackoverflow.com/search?q=%s"),
        Bang("r", "Reddit", "https://www.reddit.com/search/?q=%s"),
        Bang("a", "Amazon India", "https://www.amazon.in/s?k=%s"),
        Bang("ddg", "DuckDuckGo", "https://duckduckgo.com/?q=%s"),
        Bang("br", "Brave Search", "https://search.brave.com/search?q=%s"),
        Bang("g", "Google", "https://www.google.com/search?q=%s"),
        Bang("bing", "Bing", "https://www.bing.com/search?q=%s"))

    /** Returns the destination URL when the text is "!key words" with a known key and at least one word; otherwise null (normal handling). */
    fun resolve(input: String, custom: List<CustomBangs.Entry> = emptyList()): String? {
        val t = input.trim()
        if (!t.startsWith("!")) return null
        val sp = t.indexOf(' ')
        if (sp < 2) return null
        val key = t.substring(1, sp).lowercase()
        val q = t.substring(sp + 1).trim()
        if (q.isEmpty()) return null
        val tpl = list.firstOrNull { it.key == key }?.template ?: custom.firstOrNull { it.key == key }?.template ?: return null   // built-in keys always win
        return tpl.replace("%s", URLEncoder.encode(q, "UTF-8"))
    }
}
