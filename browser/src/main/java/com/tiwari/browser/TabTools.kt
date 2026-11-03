package com.tiwari.browser

/** Small pure helpers for tab and bookmark features, kept apart so they can be unit tested. */
object TabTools {
    class Item(val url: String, val pinned: Boolean, val priv: Boolean = false)

    /** Same page for this purpose: the address is identical. Only the scheme and the host name are case-insensitive, and a bare host with no path equals the same host with "/". The path, query, fragment and any trailing slash after a path are compared exactly, because servers can treat them as different pages. Only http and https pages count. */
    fun pageKey(url: String): String? {
        val sch = if (url.startsWith("https://", true)) "https://" else if (url.startsWith("http://", true)) "http://" else return null
        val rest = url.substring(sch.length)
        val hostEnd = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }.let { if (it < 0) rest.length else it }
        val host = rest.substring(0, hostEnd).lowercase()
        var tail = rest.substring(hostEnd)
        if (tail == "/") tail = ""
        return sch + host + tail
    }

    /** Site of a web address for closing tabs together: lower case host with "www." removed, plus ":port" when the address names one, so a different port is a different site. Null for anything that is not http/https. */
    fun hostOf(url: String): String? {
        val k = pageKey(url) ?: return null
        var h = k.substring(k.indexOf("://") + 3)
        h = h.substring(0, h.indexOfFirst { it == '/' || it == '?' || it == '#' }.let { if (it < 0) h.length else it })
        h = h.substringAfter('@').removePrefix("www.")
        return h.ifEmpty { null }
    }

    /** Indexes of every unpinned tab on the same site (same host AND port) and the same side (normal or private) as tab [idx], the tab itself included. Empty when the tab has no web address. */
    fun sameSiteIndexes(items: List<Item>, idx: Int): List<Int> {
        val me = items.getOrNull(idx) ?: return emptyList()
        val h = hostOf(me.url) ?: return emptyList()
        return items.indices.filter { !items[it].pinned && items[it].priv == me.priv && hostOf(items[it].url) == h }
    }

    /** New order of all tab positions after sorting the unpinned tabs on side [priv] by site name (A to Z, tabs without a web address last, equal sites keep their order). Pinned tabs and tabs on the other side stay in their own positions. Result lists the old index that goes into each position. */
    fun sortBySite(items: List<Item>, priv: Boolean): List<Int> {
        val slots = items.indices.filter { !items[it].pinned && items[it].priv == priv }
        val sorted = slots.sortedWith(compareBy<Int>({ hostOf(items[it].url) == null }, { hostOf(items[it].url) ?: "" }))
        val out = items.indices.toMutableList()
        slots.forEachIndexed { k, pos -> out[pos] = sorted[k] }
        return out
    }

    /** Same ordering rules as [sortBySite] but by page title, A to Z ignoring case (empty titles fall back to the address, equal titles keep their order). [titles] lines up with [items]. */
    fun sortByTitle(items: List<Item>, titles: List<String>, priv: Boolean): List<Int> {
        val slots = items.indices.filter { !items[it].pinned && items[it].priv == priv }
        val key = { i: Int -> titles.getOrElse(i) { "" }.trim().ifEmpty { items[i].url }.lowercase() }
        val sorted = slots.sortedWith(compareBy<Int> { key(it) })
        val out = items.indices.toMutableList()
        slots.forEachIndexed { k, pos -> out[pos] = sorted[k] }
        return out
    }

    /** "[title](address)" for pasting into notes. Brackets in the title are escaped, runs of spaces folded; null with no usable title (same rule as [titleAndLink]) or when the address holds a space or round bracket that would break the link. */
    fun markdownLink(title: String?, url: String): String? {
        if (url.any { it == ' ' || it == '(' || it == ')' }) return null
        val t = (title ?: "").replace(Regex("\\s+"), " ").filter { !it.isISOControl() }.trim()
        if (t.isEmpty() || t == url) return null
        return "[" + t.replace("[", "\\[").replace("]", "\\]") + "](" + url + ")"
    }

    /** Selection flipped: every item of [all] that is not in [selected], in the order of [all]. Items in [selected] that are not in [all] are ignored. */
    /** Every item in [all] on the same site (host and port, see hostOf) as any selected item, plus the selected items themselves. Items without a web address are kept only if already selected. */
    fun <T> selectSameSite(all: List<T>, selected: Collection<T>, url: (T) -> String): List<T> {
        val hosts = selected.mapNotNull { hostOf(url(it)) }.toSet()
        return all.filter { it in selected || hostOf(url(it)) in hosts }
    }
    fun <T> invertSelection(all: List<T>, selected: Set<T>): List<T> = all.filter { it !in selected }

    /** Tab grid columns: the saved number kept between 1 and 3, anything else (including a missing value) is 2, the original layout. */
    fun gridColumns(saved: Int): Int = if (saved in 1..3) saved else 2

    /** Text from a page on one line: control characters removed, runs of spaces folded, at most 300 characters; null when nothing is left. */
    fun cleanText(s: String?): String? = (s ?: "").filter { !it.isISOControl() || it == '\n' || it == '\t' }.replace(Regex("\\s+"), " ").trim().take(300).ifEmpty { null }

    /** Page title on one line, then the address on the next. The title has control characters removed and runs of spaces folded to one; null when there is no usable title, so the plain link row is enough. */
    fun titleAndLink(title: String?, url: String): String? {
        val t = (title ?: "").replace(Regex("\\s+"), " ").filter { !it.isISOControl() }.trim()
        return if (t.isEmpty() || t == url) null else t + "\n" + url
    }

    /** Saved pages without repeats: the first entry for each page stays, in its place. Pages count as the same by [pageKey] (same address, host case ignored); anything else is compared as written. */
    fun withoutRepeats(list: List<Bookmarks.Entry>): List<Bookmarks.Entry> {
        val seen = HashSet<String>()
        return list.filter { seen.add(pageKey(it.url) ?: it.url) }
    }

    /** Same as [withoutRepeats] for bookmarks with folders: a repeat is the same page in the same folder; the same page in another folder is a different bookmark and stays. */
    fun withoutRepeatsIn(list: List<Bookmarks.Entry>): List<Bookmarks.Entry> {
        val seen = HashSet<String>()
        return list.filter { seen.add(Bookmarks.key(pageKey(it.url) ?: it.url, it.folder)) }
    }

    /** Indexes of the unpinned tabs on the same side as tab [idx] that come after it ([after] true) or before it. The tab itself is never included. */
    fun closeAround(items: List<Item>, idx: Int, after: Boolean): List<Int> {
        val me = items.getOrNull(idx) ?: return emptyList()
        return items.indices.filter { (if (after) it > idx else it < idx) && !items[it].pinned && items[it].priv == me.priv }
    }

    /** All tab positions with tab [idx] moved to the front or the back of the tabs on its own side. Tabs on the other side keep their positions. Result lists the old index for each position. */
    fun moveTab(items: List<Item>, idx: Int, toEnd: Boolean): List<Int> {
        val me = items.getOrNull(idx) ?: return items.indices.toList()
        val slots = items.indices.filter { items[it].priv == me.priv }
        val order = slots.filter { it != idx }.toMutableList().also { if (toEnd) it.add(idx) else it.add(0, idx) }
        val out = items.indices.toMutableList()
        slots.forEachIndexed { k, pos -> out[pos] = order[k] }
        return out
    }

    /** Moves one saved page from the read-later list to the bookmarks: it is added to the bookmarks (unless that page is already there) and removed from read-later. Returns (new bookmarks, new read-later). */
    fun readLaterToBookmarks(bookmarks: List<Bookmarks.Entry>, later: List<Bookmarks.Entry>, url: String): Pair<List<Bookmarks.Entry>, List<Bookmarks.Entry>> {
        val e = later.firstOrNull { it.url == url } ?: return bookmarks to later
        val has = bookmarks.any { (pageKey(it.url) ?: it.url) == (pageKey(e.url) ?: e.url) }
        return (if (has) bookmarks else Bookmarks.add(bookmarks, e)) to Bookmarks.remove(later, url)
    }

    /** Tab search: [q] must already be trimmed and lower case. A tab matches on its title, and, for normal tabs only, on its address. An empty search matches every tab. Private tab addresses are never searched. */
    fun tabMatches(title: String, url: String, priv: Boolean, q: String): Boolean =
        q.isEmpty() || title.lowercase().contains(q) || (!priv && url.lowercase().contains(q))

    /** The open pages that are not bookmarked yet: web pages only, each page once, in tab order. Pages count as the same by [pageKey]. */
    fun notYetBookmarked(existing: List<Bookmarks.Entry>, open: List<Bookmarks.Entry>): List<Bookmarks.Entry> {
        val seen = existing.mapTo(HashSet()) { pageKey(it.url) ?: it.url }
        return open.filter { Bookmarks.valid(it.url) && seen.add(pageKey(it.url) ?: it.url) }
    }

    /** Sites that have two or more tabs that are not pinned, not in a group and on the same side as [priv]: each as (site, tab indexes in order). Sites come in order of their first tab. Tabs already in a group are left alone. */
    fun siteGroups(items: List<Item>, grouped: List<Boolean>, priv: Boolean): List<Pair<String, List<Int>>> {
        val by = LinkedHashMap<String, MutableList<Int>>()
        items.forEachIndexed { i, t ->
            if (t.pinned || t.priv != priv || grouped.getOrNull(i) == true) return@forEachIndexed
            val h = hostOf(t.url) ?: return@forEachIndexed
            by.getOrPut(h) { ArrayList() }.add(i)
        }
        return by.filter { it.value.size >= 2 }.map { it.key to it.value.toList() }
    }

    /** Indexes of tabs to close so one tab per page stays. A pinned tab is never closed, and it is the one kept when a page is open both pinned and unpinned. */
    fun duplicateVictims(items: List<Item>): List<Int> {
        val keep = HashMap<String, Int>()
        items.forEachIndexed { i, t -> val k = pageKey(t.url) ?: return@forEachIndexed
            val k0 = keep[k]; if (k0 == null || (t.pinned && !items[k0].pinned)) keep[k] = i }
        val out = ArrayList<Int>()
        items.forEachIndexed { i, t -> val k = pageKey(t.url) ?: return@forEachIndexed
            if (keep[k] != i && !t.pinned) out.add(i) }
        return out
    }

    /** Plain text list for sharing: one title and address per bookmark. */
    /** Bare links, one per line, for pasting elsewhere (no titles). Blank and duplicate links are dropped. */
    fun linksOnly(list: List<Bookmarks.Entry>): List<String> = list.map { it.url.trim() }.filter { it.isNotEmpty() }.distinct()
    fun bookmarksText(list: List<Bookmarks.Entry>): String =
        list.joinToString("\n\n") { if (it.title.isBlank() || it.title == it.url) it.url else it.title + "\n" + it.url }
    /** Addresses to open for "open all": only valid web addresses, no repeats, in order, at most max so a huge list cannot flood the phone. */
    fun openAllUrls(urls: List<String>, max: Int): List<String> = urls.filter { Bookmarks.valid(it) }.distinct().take(max)

    /** Web links found in pasted text, for adding bookmarks from the clipboard: every http(s) address, trailing punctuation dropped, the same page once, title taken from the text before the address on its line (else the site name). Addresses that are too long or not web are skipped. At most [max]. */
    fun parseLinks(text: String, max: Int = 100): List<Bookmarks.Entry> {
        val out = ArrayList<Bookmarks.Entry>(); val seen = HashSet<String>()
        val re = Regex("https?://[^\\s<>\"]+", RegexOption.IGNORE_CASE)
        for (line in text.lines()) {
            for (m in re.findAll(line)) {
                val url = m.value.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}', '\'')
                if (!Bookmarks.valid(url)) continue
                val k = pageKey(url) ?: continue
                if (!seen.add(k)) continue
                var title = line.substring(0, m.range.first).trim().trimEnd('-', ':', '|', '\u2013', '\u2014', ' ').trim().trimStart('-', '*', '\u2022', ' ').take(200)
                if (title.isEmpty() || title.contains("://")) title = hostOf(url) ?: url
                out.add(Bookmarks.Entry(title, url))
                if (out.size >= max) return out
            }
        }
        return out
    }

    /** The pasted links worth adding: pages not already bookmarked (compared like pageKey), in pasted order, never more than the bookmark list has room for, so existing bookmarks are never pushed out. */
    fun importable(existing: List<Bookmarks.Entry>, pasted: List<Bookmarks.Entry>, cap: Int = Bookmarks.MAX): List<Bookmarks.Entry> {
        val keys = existing.mapNotNull { pageKey(it.url) }.toHashSet()
        val room = (cap - existing.size).coerceAtLeast(0)
        return pasted.filter { pageKey(it.url) !in keys }.take(room)
    }
}
