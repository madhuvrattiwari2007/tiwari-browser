package com.tiwari.browser

import org.json.JSONArray
import org.json.JSONObject

/** Local record of downloads that TIWARI itself started (DownloadManager ids only). Nothing is scanned from the phone; removing a record never deletes a file. */
object DownloadLog {
    const val MAX = 200
    data class Entry(val id: Long, val name: String, val time: Long)

    fun decode(json: String?): List<Entry> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val a = JSONArray(json)
            (0 until a.length()).mapNotNull { i ->
                val o = a.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optLong("i", -1); val n = o.optString("n", "")
                if (id < 0 || n.isBlank()) null else Entry(id, n.take(200), o.optLong("t", 0))
            }
        } catch (e: Exception) { emptyList() }
    }

    fun encode(list: List<Entry>): String {
        val a = JSONArray()
        list.take(MAX).forEach { a.put(JSONObject().put("i", it.id).put("n", it.name).put("t", it.time)) }
        return a.toString()
    }

    /** Newest first, no duplicate ids, capped. */
    fun add(list: List<Entry>, e: Entry): List<Entry> = (listOf(e) + list.filter { it.id != e.id }).take(MAX)
    fun remove(list: List<Entry>, id: Long): List<Entry> = list.filter { it.id != id }
    /** Display order: 0 newest first (stored order), 1 oldest first, 2 name A-Z. The stored list is not changed. */
    fun sorted(list: List<Entry>, mode: Int): List<Entry> = when (mode) {
        1 -> list.sortedBy { it.time }
        2 -> list.sortedWith(compareBy({ it.name.lowercase() }, { it.id }))
        else -> list
    }
    /** Case-insensitive name match; a blank query keeps everything. */
    fun filter(list: List<Entry>, q: String): List<Entry> { val n = q.trim(); return if (n.isEmpty()) list else list.filter { it.name.contains(n, true) } }
    /** The list without these ids (list only; files are never touched). */
    /** File kinds for the type filter: 0 all, 1 images, 2 videos, 3 audio, 4 documents, 5 archives and apps. Decided by the file name's ending only. */
    fun kindOf(name: String): Int {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "svg" -> 1
            "mp4", "mkv", "webm", "3gp", "mov", "avi" -> 2
            "mp3", "m4a", "aac", "wav", "ogg", "opus", "flac" -> 3
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "epub", "odt" -> 4
            "zip", "rar", "7z", "tar", "gz", "apk" -> 5
            else -> 0
        }
    }
    fun byKind(list: List<Entry>, kind: Int): List<Entry> = if (kind == 0) list else list.filter { kindOf(it.name) == kind }

    fun dropIds(list: List<Entry>, ids: Set<Long>): List<Entry> = list.filter { it.id !in ids }
    /** The list after deleting a real file: only when Android's DownloadManager reports that it removed something (removed > 0). Otherwise null, the entry stays and nothing is reported as deleted. */
    fun afterDelete(list: List<Entry>, id: Long, removed: Int): List<Entry>? = if (removed > 0) remove(list, id) else null
}
