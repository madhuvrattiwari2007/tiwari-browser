package com.tiwari.browser

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Offline articles: the reader text of a page the user chose to save, in this app's private folder. Text and title only (no images, layout or page code).
 * An index file lists the copies; every change is written to a temporary file first and renamed into place, so a failed write leaves the earlier index and copies as they were.
 * A copy is a snapshot: it never updates by itself, and nothing here touches the network. It is separate from the Read later list.
 */
class OfflineStore(private val dir: File) {
    class Item(val id: String, val url: String, val title: String, val savedAt: Long, val bytes: Int, val gated: Boolean, val file: String)
    enum class Result { SAVED, EXISTS, TOO_BIG, FULL_ITEMS, FULL_TOTAL, UNREADABLE, FAILED, EMPTY }
    class Listing(val items: List<Item>, val unreadable: Boolean)

    companion object {
        const val MAX_ITEMS = 200; const val MAX_ITEM_BYTES = 400_000; const val MAX_TOTAL_BYTES = 20_000_000; const val MAX_URL = 1500; private const val INDEX = "index.json"; private const val INDEX_MAX = 600_000
        fun idOf(url: String): String { val d = java.security.MessageDigest.getInstance("SHA-256").digest(url.trim().toByteArray()); return d.take(8).joinToString("") { "%02x".format(it) } }
    }
    private val index get() = File(dir, INDEX)

    fun list(): Listing {
        val f = index
        if (!f.exists()) return Listing(emptyList(), false)
        if (f.length() > INDEX_MAX) return Listing(emptyList(), true)
        val out = ArrayList<Item>()
        try {
            val a = JSONArray(f.readText())
            val seen = HashSet<String>()
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: return Listing(emptyList(), true)
                val id = o.optString("id"); val url = o.optString("u"); val file = o.optString("f")
                if (!Regex("[0-9a-f]{16}").matches(id) || url.isEmpty() || !Regex("[0-9a-f]{16}-[0-9]{1,13}\\.txt").matches(file) || !seen.add(id)) return Listing(emptyList(), true)
                out.add(Item(id, url, o.optString("t"), o.optLong("s"), o.optInt("b"), o.optBoolean("g"), file))
            }
        } catch (e: Exception) { return Listing(emptyList(), true) }
        return Listing(out, false)
    }
    fun totalBytes(items: List<Item>) = items.sumOf { it.bytes.toLong() }

    fun find(url: String): Item? { val l = list(); return if (l.unreadable) null else l.items.firstOrNull { it.id == idOf(url) } }

    fun readText(item: Item): String? = try { val f = File(dir, item.file); if (f.exists() && f.length() <= MAX_ITEM_BYTES * 2L) f.readText() else null } catch (e: Exception) { null }

    /** Saves [text] for [url]. When a copy of the same address exists and [replace] is false, nothing changes and EXISTS is returned. Caps refuse the whole save. */
    fun save(url: String, title: String, text: String, gated: Boolean, replace: Boolean, now: Long): Result {
        if (text.isBlank()) return Result.EMPTY
        val bytes = text.toByteArray().size
        if (bytes > MAX_ITEM_BYTES || url.length > MAX_URL) return Result.TOO_BIG
        val l = list(); if (l.unreadable) return Result.UNREADABLE
        val id = idOf(url); val old = l.items.firstOrNull { it.id == id }
        if (old != null && !replace) return Result.EXISTS
        if (old == null && l.items.size >= MAX_ITEMS) return Result.FULL_ITEMS
        if (diskBytes() - (if (old != null && File(dir, old.file).isFile) File(dir, old.file).length() else 0L) + bytes + INDEX_MAX > MAX_TOTAL_BYTES) return Result.FULL_TOTAL   // stored-bytes budget; the index may grow, so its maximum size is reserved
        try {
            if (!dir.exists() && !dir.mkdirs()) return Result.FAILED
            val name = "$id-$now.txt"; val f = File(dir, name); val tmp = File(dir, "$name.tmp")
            if (f.exists()) return Result.FAILED
            tmp.writeText(text)
            if (tmp.length() != bytes.toLong() || !tmp.renameTo(f)) { tmp.delete(); return Result.FAILED }
            val item = Item(id, url, title.take(200), now, bytes, gated, name)
            val next = (if (old != null) l.items.map { if (it.id == id) item else it } else listOf(item) + l.items)
            if (!writeIndex(next)) { f.delete(); return Result.FAILED }
            if (old != null && old.file != name) File(dir, old.file).delete()      // only after the new index is in place
            return Result.SAVED
        } catch (e: Exception) { return Result.FAILED }
    }

    /** Removes one copy: index first (atomically), then its file. False when the index could not be written (nothing was removed). */
    fun delete(id: String): Boolean {
        val l = list(); if (l.unreadable) return false
        val it = l.items.firstOrNull { x -> x.id == id } ?: return true
        if (!writeIndex(l.items.filter { x -> x.id != id })) return false
        val gone = try { val f = File(dir, it.file); !f.exists() || f.delete() } catch (e: Exception) { false }
        return gone     // false = taken off the list but the file is still there; it then shows up as a leftover file
    }

    private val owned = Regex("[0-9a-f]{16}-[0-9]{1,13}\\.txt(\\.tmp)?")
    private fun ownedFiles(): List<File> = try { dir.listFiles()?.filter { it.isFile && (owned.matches(it.name) || it.name == INDEX || it.name == "$INDEX.tmp") } ?: emptyList() } catch (e: Exception) { emptyList() }
    /** Real bytes of every file this store owns (articles, leftovers, temp files, the index). This is what the total cap counts. */
    fun diskBytes(): Long = ownedFiles().sumOf { it.length() }
    /** Article files or temp files that the (readable) index does not list. Never deleted automatically. */
    fun leftovers(): List<Pair<String, Long>> {
        val l = list(); if (l.unreadable) return emptyList()
        val listed = l.items.map { it.file }.toSet()
        return ownedFiles().filter { it.name != INDEX && it.name !in listed }.sortedBy { it.name }.map { it.name to it.length() }
    }
    /** Deletes exactly the leftover files (after the user confirms). Returns how many files are still there. */
    fun deleteLeftovers(): Int { for ((n, _) in leftovers()) try { File(dir, n).delete() } catch (e: Exception) { }; return leftovers().size }

    class Recovery(val indexText: String, val files: List<Pair<String, Long>>, val indexTmp: Long = -1L)
    /** Read-only view for an unreadable index: the raw index text (capped) and the article files that exist. Deletes nothing. */
    fun recovery(): Recovery {
        val raw = try { if (index.exists()) index.readText().take(20_000) else "" } catch (e: Exception) { "" }
        val fs = try { dir.listFiles()?.filter { it.isFile && Regex("[0-9a-f]{16}-[0-9]{1,13}\\.txt(\\.tmp)?").matches(it.name) }?.sortedBy { it.name }?.map { it.name to it.length() } ?: emptyList() } catch (e: Exception) { emptyList() }
        val itmp = File(dir, "$INDEX.tmp"); val tl = try { if (itmp.isFile) itmp.length() else -1L } catch (e: Exception) { -1L }
        return Recovery(raw, fs, tl)
    }

    /** Text of one article file for the recovery view. Strict name pattern (no path parts), regular file inside this folder, size-capped. Null otherwise. */
    fun readRecovered(name: String): String? = try {
        if (name == "$INDEX.tmp") { val f = File(dir, name); if (f.isFile && f.parentFile?.canonicalPath == dir.canonicalPath) f.readText().take(20_000) else null }
        else if (!Regex("[0-9a-f]{16}-[0-9]{1,13}\\.txt(\\.tmp)?").matches(name)) null else {
            val f = File(dir, name); if (f.isFile && f.parentFile?.canonicalPath == dir.canonicalPath && f.length() <= MAX_ITEM_BYTES * 2L) f.readText() else null
        }
    } catch (e: Exception) { null }

    /** Explicit "delete all" and the reset for an unreadable index. Removes only this store's own files. */
    fun clear(): Boolean = try {
        dir.listFiles()?.filter { it.name == INDEX || it.name == "$INDEX.tmp" || Regex("[0-9a-f]{16}-[0-9]{1,13}\\.txt(\\.tmp)?").matches(it.name) }?.forEach { it.delete() }
        ownedFiles().isEmpty()
    } catch (e: Exception) { false }

    private fun writeIndex(items: List<Item>): Boolean = try {
        val a = JSONArray(); for (i in items) a.put(JSONObject().put("id", i.id).put("u", i.url).put("t", i.title).put("s", i.savedAt).put("b", i.bytes).put("g", i.gated).put("f", i.file))
        val s = a.toString(); if (s.length > INDEX_MAX) false else {
            val tmp = File(dir, "$INDEX.tmp"); tmp.writeText(s)
            if (tmp.length() != s.toByteArray().size.toLong()) { tmp.delete(); false } else { val ok = tmp.renameTo(index); if (!ok) tmp.delete(); ok }
        }
    } catch (e: Exception) { false }
}
