package com.tiwari.browser

/** Bookmarks as a standard browser bookmarks file (the "Netscape" HTML format that Chrome, Firefox and Edge export and import). Pure logic: no storage access. */
object BookmarkFile {
    const val MAX_BYTES = 5_000_000

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun unesc(s: String): String {
        val named = s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&#39;", "'")
        val num = Regex("&#(x?)([0-9a-fA-F]{1,6});").replace(named) { m ->
            val cp = m.groupValues[2].toIntOrNull(if (m.groupValues[1].isEmpty()) 10 else 16)
            if (cp != null && cp in 1..0x10FFFF && cp !in 0xD800..0xDFFF) String(Character.toChars(cp)) else m.value
        }
        return num.replace("&amp;", "&")
    }

    /** Folders are written as nested <H3>/<DL> blocks, so Chrome, Firefox and Edge show the same folders. Only title, address and folder travel in this format; other stored fields are not exported. */
    fun export(list: List<Bookmarks.Entry>): String {
        val sb = StringBuilder()
        sb.append("<!DOCTYPE NETSCAPE-Bookmark-file-1>\n<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">\n<TITLE>Bookmarks</TITLE>\n<H1>Bookmarks</H1>\n<DL><p>\n")
        fun link(e: Bookmarks.Entry, ind: String) = sb.append(ind).append("<DT><A HREF=\"").append(esc(e.url)).append("\">").append(esc(e.title.ifBlank { e.url })).append("</A>\n")
        fun block(path: String?, depth: Int) {
            val ind = "    ".repeat(depth + 1)
            for (e in Bookmarks.directIn(list, path)) link(e, ind)
            val kids = LinkedHashMap<String, Unit>()
            for (e in list) { val f = e.folder; if (f.isEmpty()) continue; val rest = if (path == null) f else if (f.startsWith("$path / ")) f.substring(path.length + 3) else continue; kids[(if (path == null) "" else "$path / ") + rest.substringBefore(" / ")] = Unit }
            for (k in kids.keys) {
                sb.append(ind).append("<DT><H3>").append(esc(k.substringAfterLast(" / "))).append("</H3>\n").append(ind).append("<DL><p>\n")
                block(k, depth + 1)
                sb.append(ind).append("</DL><p>\n")
            }
        }
        block(null, 0)
        sb.append("</DL><p>\n")
        return sb.toString()
    }

    /** Entries from a parsed file that are not already saved in the same place (same page AND same folder). */
    fun fresh(existing: List<Bookmarks.Entry>, found: List<Bookmarks.Entry>): List<Bookmarks.Entry> {
        val have = existing.mapNotNull { e -> TabTools.pageKey(e.url)?.let { it + "\u0000" + e.folder } }.toHashSet()
        return found.filter { e -> (TabTools.pageKey(e.url)?.let { it + "\u0000" + e.folder }) !in have }
    }
    const val MAX_RECORDS = 5000
    /** Every http(s) link in the file, in file order, each page once (same page test as clipboard import), with the folder it sat in ("A / B" for nested folders; "/" inside a folder name becomes "-"). Titles lose any inner tags and get entities decoded. */
    fun parse(html: String, max: Int = Bookmarks.MAX): List<Bookmarks.Entry> {
        val out = ArrayList<Bookmarks.Entry>(); val seen = HashSet<String>()
        val href = Regex("href\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')", RegexOption.IGNORE_CASE)
        val stack = ArrayList<String?>(); var pending: String? = null
        fun path() = stack.filterNotNull().joinToString(" / ")
        // A single left-to-right scan with cached search positions, so hostile files (unclosed tags, endless "<a ") cost time in proportion to their size, never more.
        var i = 0; var gt = -1; var noA = false; var noH = false
        val n = html.length
        while (i < n) {
            i = html.indexOf('<', i); if (i < 0) break
            if (gt < i) { gt = html.indexOf('>', i); if (gt < 0) break }
            if (gt - i > 8000) { i++; continue }
            val tag = html.substring(i + 1, gt); val low = tag.take(3).lowercase()
            if (low.startsWith("h3") && (tag.length == 2 || !tag[2].isLetterOrDigit())) {
                if (noH) { i = gt + 1; continue }
                val c = html.indexOf("</h3", gt, ignoreCase = true); if (c < 0) { noH = true; i = gt + 1; continue }
                if (c - gt > 1000) { i++; continue }
                pending = Bookmarks.cleanFolder(unesc(html.substring(gt + 1, c).replace(Regex("<[^>]*>"), "")).replace("/", "-")).ifEmpty { null }
                val e = html.indexOf('>', c); i = if (e < 0) n else e + 1; continue
            }
            if (low.startsWith("dl") && (tag.length == 2 || !tag[2].isLetterOrDigit())) { stack.add(pending); pending = null; i = gt + 1; continue }
            if (low.startsWith("/dl")) { if (stack.isNotEmpty()) stack.removeAt(stack.size - 1); i = gt + 1; continue }
            if (low.length >= 2 && low[0].lowercaseChar() == 'a' && low[1].isWhitespace()) {
                if (noA) { i = gt + 1; continue }
                val c = html.indexOf("</a", gt, ignoreCase = true); if (c < 0) { noA = true; i = gt + 1; continue }
                if (c - gt > 4000) { i++; continue }
                val body = html.substring(gt + 1, c); val e = html.indexOf('>', c); i = if (e < 0) n else e + 1
                if (out.size >= max) break
                val h = href.find(tag) ?: continue
                val url = unesc((h.groups[1]?.value ?: h.groups[2]?.value ?: "").trim())
                if (!Bookmarks.valid(url)) continue
                val k = TabTools.pageKey(url) ?: continue
                if (!seen.add(k + "\u0000" + path().take(Bookmarks.MAX_FOLDER))) continue   // same page in the same folder once; the same page in another folder is a separate placement
                val title = unesc(body.replace(Regex("<[^>]*>"), "")).replace(Regex("\\s+"), " ").trim()
                out.add(Bookmarks.Entry(title.ifBlank { url }.take(200), url).withFolder(path().take(Bookmarks.MAX_FOLDER)))
                continue
            }
            i = gt + 1
        }
        return out
    }
}
