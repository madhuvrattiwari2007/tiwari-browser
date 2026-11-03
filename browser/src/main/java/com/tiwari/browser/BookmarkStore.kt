package com.tiwari.browser

import android.content.SharedPreferences

/**
 * Guard for the saved bookmarks and read-later lists.
 * - Entries that cannot be read (damaged text, no valid web address) are never dropped by a rewrite: while any exist, every change is refused
 *   until the user chooses "Repair" in Settings > Data and privacy > Bookmark originals. An exact copy of the stored text is kept first and can be viewed and copied there.
 * - Extra fields stored with a bookmark are carried through every change (see Bookmarks.Entry.extra).
 * - The list never silently loses entries: adding past [Bookmarks.MAX] is refused with a message; existing entries can still be edited.
 * If a needed copy cannot be kept, the stored text is written back unchanged.
 */
object BookmarkStore {
    const val BK = "bm_orig"
    const val NO_COPY = 0; const val UNREADABLE = 1; const val FULL = 2; const val PENDING = 3
    /** Shown when a change was refused (reason above); set by the screens. */
    @Volatile var onBlocked: ((Int) -> Unit)? = null

    fun tagged(key: String, raw: String) = "$key\n$raw"
    fun originals(p: SharedPreferences): List<String> = p.getStringSet(BK, emptySet()).orEmpty().toList().sorted()
    val KEYS = listOf("bookmarks", "readlater")
    fun unreadable(p: SharedPreferences): Int = KEYS.sumOf { Bookmarks.unreadableCount(p.getString(it, null)) }

    /** Keeps an exact copy of unreadable stored text; true when no copy is needed or it is kept. */
    fun ensureCopy(p: SharedPreferences, key: String): Boolean {
        val raw = p.getString(key, null)
        if (Bookmarks.unreadableCount(raw) == 0) return true
        val t = tagged(key, raw!!); val b = p.getStringSet(BK, emptySet()).orEmpty()
        if (t in b) return true
        return p.edit().putStringSet(BK, b + t).commit()
    }

    /** Text to store for [list]; the unchanged stored text when the change is refused. Replaces Bookmarks.encode at the write sites. */
    fun enc(p: SharedPreferences, key: String, list: List<Bookmarks.Entry>): String {
        if (BackupGuard.blocked(p)) { onBlocked?.invoke(PENDING); return p.getString(key, null) ?: Bookmarks.encode(emptyList()) }
        val raw = p.getString(key, null)
        if (Bookmarks.unreadableCount(raw) > 0) { val kept = ensureCopy(p, key); onBlocked?.invoke(if (kept) UNREADABLE else NO_COPY); return raw ?: Bookmarks.encode(list) }
        if (list.size > Bookmarks.MAX && Bookmarks.decode(raw).size < list.size) { onBlocked?.invoke(FULL); return raw ?: Bookmarks.encode(emptyList()) }
        return Bookmarks.encode(list)
    }

    /** Stores [list] and reports whether it was really stored. On refusal the reason is shown at once and nothing changes; callers show success only when this is true. */
    fun put(p: SharedPreferences, key: String, list: List<Bookmarks.Entry>): Boolean {
        if (BackupGuard.blocked(p)) { onBlocked?.invoke(PENDING); return false }
        val raw = p.getString(key, null)
        if (Bookmarks.unreadableCount(raw) > 0) { val kept = ensureCopy(p, key); onBlocked?.invoke(if (kept) UNREADABLE else NO_COPY); return false }
        if (list.size > Bookmarks.MAX && Bookmarks.decode(raw).size < list.size) { onBlocked?.invoke(FULL); return false }
        return p.edit().putString(key, Bookmarks.encode(list)).commit()
    }

    /** The user's explicit repair: keep the readable entries, remove the unreadable ones. The copy is kept first; false (nothing changed) if it cannot be. */
    fun repair(p: SharedPreferences): Boolean {
        for (k in KEYS) if (!ensureCopy(p, k)) return false
        val e = p.edit()
        for (k in KEYS) { val raw = p.getString(k, null); if (Bookmarks.unreadableCount(raw) > 0) e.putString(k, Bookmarks.encode(Bookmarks.decode(raw))) }
        return e.commit()
    }
}
