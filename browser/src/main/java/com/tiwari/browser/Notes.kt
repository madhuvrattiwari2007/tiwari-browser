package com.tiwari.browser

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Plain notes the user types, kept on this phone only (app-private preferences, no sync, no network, never read from pages). */
object Notes {
    const val MAX_NOTES = 500
    const val MAX_CHARS = 20000
    data class Note(val id: Long, val text: String, val ts: Long) {
        /** First non-blank line, shortened for the list. */
        fun title(): String = text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }?.let { if (it.length > 60) it.take(59) + "\u2026" else it } ?: ""
        /** Text after the title line, shortened for the list. */
        fun preview(): String { val l = text.lines().map { it.trim() }.filter { it.isNotEmpty() }.drop(1).joinToString(" "); return if (l.length > 120) l.take(119) + "\u2026" else l }
    }
    fun encode(l: List<Note>): String { val a = JSONArray(); l.forEach { a.put(JSONObject().put("i", it.id).put("t", it.text).put("d", it.ts)) }; return a.toString() }
    /** Notes read from stored text, plus how many stored entries could not be read (bad JSON counts as one). Nothing is cut: long text stays whole. */
    data class Loaded(val notes: List<Note>, val unreadable: Int)
    fun decode(s: String?): List<Note> = decodeStrict(s).notes
    fun decodeStrict(s: String?): Loaded {
        if (s == null) return Loaded(emptyList(), 0)
        return try {
            val a = JSONArray(s); var bad = 0; val out = ArrayList<Note>()
            for (i in 0 until a.length()) { val o = a.optJSONObject(i); val t = o?.optString("t", "").orEmpty()
                if (o == null || t.isBlank() || !o.has("i") || !o.has("d")) bad++ else out.add(Note(o.optLong("i"), t, o.optLong("d"))) }
            Loaded(out, bad)
        } catch (e: Exception) { Loaded(emptyList(), 1) }
    }
    /** Newest edit first. */
    fun sorted(l: List<Note>) = l.sortedByDescending { it.ts }
    sealed class Put { data class Ok(val notes: List<Note>) : Put(); object Full : Put(); object Blank : Put(); object TooLong : Put() }
    /** Adds a new note or replaces the one with this id. Never deletes and never drops anything: a blank text, a text over the limit, or a full list is refused and the list is left as it was. */
    fun put(l: List<Note>, id: Long?, text: String, now: Long): Put {
        val t = text.trim()
        if (t.isEmpty()) return Put.Blank
        if (t.length > MAX_CHARS) return Put.TooLong
        if (id == null && l.size >= MAX_NOTES) return Put.Full
        val rest = if (id == null) l else l.filter { it.id != id }
        val nid = id ?: (l.maxOfOrNull { it.id } ?: 0L) + 1
        return Put.Ok(sorted(rest + Note(nid, t, now)))
    }
    fun remove(l: List<Note>, id: Long) = l.filter { it.id != id }
    private fun prefs(c: Context) = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE)
    private const val BK = "notes_unreadable"
    /** True when it is safe to write over the stored text: it is all readable, or an untouched copy of it is already kept (made now if needed). */
    fun saveGuard(raw: String?, backups: Set<String>, tryBackup: (Set<String>) -> Boolean): Boolean {
        if (raw == null || decodeStrict(raw).unreadable == 0 || raw in backups) return true
        return tryBackup(backups + raw)
    }
    /** Unreadable originals kept on this phone, oldest first as stored. */
    fun originals(c: Context): List<String> = prefs(c).getStringSet(BK, emptySet()).orEmpty().toList().sorted()
    /** Loads the notes. Loading never writes the notes themselves; an unreadable original is copied aside first. */
    fun load(c: Context): Loaded {
        val raw = prefs(c).getString("notes", null); val r = decodeStrict(raw)
        if (r.unreadable > 0) saveGuard(raw, prefs(c).getStringSet(BK, emptySet()).orEmpty()) { prefs(c).edit().putStringSet(BK, it).commit() }
        return Loaded(sorted(r.notes), r.unreadable)
    }
    /** Writes the notes. Refused (false, nothing changed) if stored text is unreadable and its copy could not be kept. */
    /** True when a cut-off restore is waiting, so saving is refused until the main screen settles it. */
    fun restorePending(c: Context): Boolean = BackupGuard.blocked(prefs(c))
    fun save(c: Context, l: List<Note>): Boolean {
        if (BackupGuard.blocked(prefs(c))) return false
        val raw = prefs(c).getString("notes", null)
        if (!saveGuard(raw, prefs(c).getStringSet(BK, emptySet()).orEmpty()) { prefs(c).edit().putStringSet(BK, it).commit() }) return false
        prefs(c).edit().putString("notes", encode(l)).apply(); return true
    }
}
