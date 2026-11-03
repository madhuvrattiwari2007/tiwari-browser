package com.tiwari.browser

import org.json.JSONArray
import org.json.JSONObject

/** Bookmarks saved on this phone only (never uploaded, never synced). Only normal tabs can add one. */
object Bookmarks {
    const val MAX = 500
    /** [extra] holds any other fields stored with the bookmark (JSON object text), written back unchanged so nothing a newer or older version saved is lost. */
    data class Entry(val title: String, val url: String, val extra: String = "") {
        /** Folder path ("Work" or "Work / News"), or "" for the top level. Stored as the "f" field; every other field in [extra] is left alone. */
        val folder: String get() = try { (JSONObject(extra).opt("f") as? String).orEmpty() } catch (e: Exception) { "" }
        fun withFolder(path: String): Entry {
            val o = try { if (extra.isEmpty()) JSONObject() else JSONObject(extra) } catch (e: Exception) { JSONObject() }
            if (path.isEmpty()) o.remove("f") else o.put("f", path)
            return copy(extra = if (o.length() == 0) "" else o.toString())
        }
    }

    fun valid(url: String) = (url.startsWith("https://") || url.startsWith("http://")) && url.length <= 2000

    private val KNOWN = setOf("t", "u")
    /** Entries that cannot be read: damaged text (1), or elements that are not objects, have no valid web address or a non-text title. */
    fun unreadableCount(json: String?): Int {
        if (json.isNullOrBlank()) return 0
        return try {
            val a = JSONArray(json); var n = 0
            for (i in 0 until a.length()) { val o = a.optJSONObject(i); if (o == null || !valid(o.opt("u") as? String ?: "") || (o.has("t") && o.opt("t") !is String)) n++ }
            n
        } catch (e: Exception) { 1 }
    }

    fun decode(json: String?): List<Entry> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val a = JSONArray(json)
            (0 until a.length()).mapNotNull { i ->
                val o = a.optJSONObject(i) ?: return@mapNotNull null
                val u = o.opt("u") as? String ?: ""
                if (!valid(u) || (o.has("t") && o.opt("t") !is String)) null else {
                    val x = JSONObject(); o.keys().forEach { k -> if (k !in KNOWN) x.put(k, o.get(k)) }
                    Entry(o.optString("t", "").ifBlank { u }, u, if (x.length() == 0) "" else x.toString())
                }
            }
        } catch (e: Exception) { emptyList() }
    }

    /** Writes every entry (no cut-off: the limit is enforced where entries are added) with its extra fields restored. */
    fun encode(list: List<Entry>): String {
        val a = JSONArray()
        list.forEach { e ->
            val o = try { if (e.extra.isEmpty()) JSONObject() else JSONObject(e.extra) } catch (x: Exception) { JSONObject() }
            a.put(o.put("t", e.title).put("u", e.url))
        }
        return a.toString()
    }

    /** Sort modes for showing the list: 0 newest first (stored order), 1 oldest first, 2 title A-Z (case-insensitive, then address), 3 site A-Z (www ignored, then title). The stored order never changes. */
    fun sorted(list: List<Entry>, mode: Int): List<Entry> = when (mode) {
        1 -> list.asReversed().toList()
        2 -> list.sortedWith(compareBy({ it.title.lowercase() }, { it.url }))
        3 -> list.sortedWith(compareBy({ TabTools.hostOf(it.url) == null }, { TabTools.hostOf(it.url) ?: "" }, { it.title.lowercase() }, { it.url }))
        else -> list
    }
    /** Saved pages on one site (www ignored, other ports are other sites): how many, and the list without them. */
    fun countHost(list: List<Entry>, host: String) = list.count { TabTools.hostOf(it.url) == host }
    fun removeHost(list: List<Entry>, host: String) = list.filter { TabTools.hostOf(it.url) != host }
    /** The list without the entries whose address is in [urls] (exact address match; everything else stays in place). */
    fun removeUrls(list: List<Entry>, urls: Set<String>) = list.filter { it.url !in urls }
    /** The list with the saved page [old] pointing at [new] (trimmed), in the same place with the same title. Null when [new] is not a valid web address, or is already saved as another entry; unchanged when it equals [old]. */
    fun retarget(list: List<Entry>, old: String, new: String): List<Entry>? {
        val n = new.trim()
        if (n == old) return list
        if (!valid(n) || list.any { it.url == n }) return null
        return list.map { if (it.url == old) Entry(it.title, n, it.extra) else it }
    }
    /** Pinned bookmarks first (keeping the given order inside each part), then the rest. [pins] holds addresses; addresses not in the list are ignored. */
    fun pinnedFirst(list: List<Entry>, pins: Set<String>): List<Entry> = if (pins.isEmpty()) list else list.filter { pinKey(it) in pins } + list.filter { pinKey(it) !in pins }
    fun decodePins(s: String?): Set<String> = (s ?: "").split('\n').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    fun encodePins(p: Set<String>): String = p.sorted().joinToString("\n")
    fun has(list: List<Entry>, url: String) = list.any { it.url == url }
    /** Newest first. Adding a URL that is already saved moves it to the top and updates its title. Invalid URLs are ignored. */
    fun add(list: List<Entry>, e: Entry): List<Entry> =
        if (!valid(e.url)) list else {
            val i = list.indexOfFirst { it.url == e.url }   // only the first same-address record is replaced (its extra fields carry over); any other record with that address stays
            val old = list.getOrNull(i)
            listOf(Entry(e.title.ifBlank { e.url }.take(200), e.url, old?.extra ?: e.extra)) + list.filterIndexed { k, _ -> k != i }
        }
    /** Case-insensitive match on title or address. A blank query keeps everything. */
    fun filter(list: List<Entry>, q: String): List<Entry> { val n = q.trim(); return if (n.isEmpty()) list else list.filter { it.title.contains(n, true) || it.url.contains(n, true) } }
    fun remove(list: List<Entry>, url: String) = list.filter { it.url != url }
    /** New title for the bookmark with this address. A blank title is ignored; the address and the order never change. */
    fun rename(list: List<Entry>, url: String, title: String): List<Entry> { val t = title.trim().take(200); return if (t.isEmpty()) list else list.map { if (it.url == url) Entry(t, it.url, it.extra) else it } }

    // ---- Folders. A folder is a path stored on each bookmark ("Work / News" is the folder News inside Work); a folder with no bookmarks does not exist. ----
    const val MAX_FOLDER = 100
    /** A typed folder name as a path: "/" separates levels, each level trimmed, control characters and empty levels dropped. Empty result = not a folder. */
    fun cleanFolder(raw: String): String = raw.split('/').map { seg -> seg.filter { !it.isISOControl() }.trim() }.filter { it.isNotEmpty() }.joinToString(" / ").take(MAX_FOLDER).trim().trimEnd('/').trim()
    private fun inside(f: String, parent: String) = f == parent || f.startsWith("$parent / ")
    /** Folders directly inside [parent] (null = top level): path and how many bookmarks they hold, including those in deeper folders. A to Z. */
    fun childFolders(list: List<Entry>, parent: String?): List<Pair<String, Int>> {
        val counts = LinkedHashMap<String, Int>()
        for (e in list) {
            val f = e.folder; if (f.isEmpty()) continue
            val rest = if (parent == null) f else if (f.startsWith("$parent / ")) f.substring(parent.length + 3) else continue
            val first = rest.substringBefore(" / ")
            val path = if (parent == null) first else "$parent / $first"
            counts[path] = (counts[path] ?: 0) + 1
        }
        return counts.entries.map { it.key to it.value }.sortedBy { it.first.lowercase() }
    }
    fun directIn(list: List<Entry>, folder: String?) = list.filter { it.folder == (folder ?: "") }
    /** A bookmark is one placement: an address in one folder. The same address in two folders is two bookmarks, and every row action acts on exactly one of them. */
    fun key(url: String, folder: String) = url + "\u0000" + folder
    private fun same(e: Entry, url: String, folder: String) = e.url == url && e.folder == folder
    /** Moves only the placement [url] in [from] to [to] ("" = top level), keeping its title and every other field. Null when [to] already holds that address (nothing is merged or lost). */
    fun moveAt(list: List<Entry>, url: String, from: String, to: String): List<Entry>? {
        if (from == to) return list
        if (list.any { same(it, url, to) }) return null
        return list.map { if (same(it, url, from)) it.withFolder(to) else it }
    }
    fun removeAt(list: List<Entry>, url: String, folder: String) = list.filter { !same(it, url, folder) }
    fun removePlacements(list: List<Entry>, keys: Set<String>) = list.filter { key(it.url, it.folder) !in keys }
    fun renameAt(list: List<Entry>, url: String, folder: String, title: String): List<Entry> { val t = title.trim().take(200); return if (t.isEmpty()) list else list.map { if (same(it, url, folder)) Entry(t, it.url, it.extra) else it } }
    /** New address for one placement. Null when [new] is not a web address or that folder already holds it; the same address saved in another folder is fine. */
    fun retargetAt(list: List<Entry>, old: String, folder: String, new: String): List<Entry>? {
        val n = new.trim()
        if (n == old) return list
        if (!valid(n) || list.any { same(it, n, folder) }) return null
        return list.map { if (same(it, old, folder)) Entry(it.title, n, it.extra) else it }
    }
    /** Pin identity of one placement: the plain address at the top level (as older pins were stored), address + tab + folder inside a folder. */
    fun pinKey(e: Entry) = if (e.folder.isEmpty()) e.url else e.url + "\t" + e.folder
    /** Renames a folder and everything inside it. Null when [new] is empty, or when a bookmark would land on the same address in a folder that already holds it (nothing changes). */
    fun renameFolder(list: List<Entry>, old: String, new: String): List<Entry>? {
        val n = cleanFolder(new); if (n.isEmpty()) return null
        val out = list.map { if (inside(it.folder, old)) it.withFolder(n + it.folder.substring(old.length)) else it }
        return if (out.map { key(it.url, it.folder) }.toSet().size < list.map { key(it.url, it.folder) }.toSet().size) null else out
    }
    /** Removes the folder and its subfolders only: every bookmark in them moves to the top level and none is deleted. Null when one would land on the same address already at the top level. */
    fun removeFolderOnly(list: List<Entry>, path: String): List<Entry>? {
        val out = list.map { if (inside(it.folder, path)) it.withFolder("") else it }
        return if (out.map { key(it.url, it.folder) }.toSet().size < list.map { key(it.url, it.folder) }.toSet().size) null else out
    }
    fun countIn(list: List<Entry>, path: String) = list.count { inside(it.folder, path) }
    /** Every folder path in use, with the folders that contain them, A to Z. */
    fun allFolders(list: List<Entry>): List<String> {
        val out = HashSet<String>()
        for (e in list) { var f = e.folder; while (f.isNotEmpty()) { out.add(f); f = if (" / " in f) f.substringBeforeLast(" / ") else "" } }
        return out.sortedBy { it.lowercase() }
    }
}
