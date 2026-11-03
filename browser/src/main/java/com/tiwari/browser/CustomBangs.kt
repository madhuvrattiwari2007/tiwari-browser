package com.tiwari.browser

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * The user's own "!key words" shortcuts. A shortcut sends the typed words only to the one site the user wrote in its address template,
 * and only when the user types that key. Built-in keys are reserved and always win. Nothing is downloaded or shared.
 */
object CustomBangs {
    class Entry(val key: String, val name: String, val template: String)
    enum class Err { KEY, NAME, TEMPLATE, FULL }
    const val MAX = 30; const val KEY_MAX = 12; const val NAME_MAX = 40; const val TPL_MAX = 500; const val PREF = "bangs_custom"; private const val TEXT_MAX = 100_000

    fun cleanKey(raw: String) = raw.trim().removePrefix("!").lowercase()
    private fun keyOk(k: String) = k.length in 1..KEY_MAX && k.all { it in 'a'..'z' || it in '0'..'9' }

    /** The site (host) the template sends words to, or null when the template is not acceptable: https only, exactly one %s, %s not in the site part, no username or password, no port, a real site name (not an IP address, not "localhost"). */
    fun hostOf(t: String): String? {
        if (t.length > TPL_MAX || !t.startsWith("https://") || t.count { it == '%' } < 1) return null
        if (Regex("%s").findAll(t).count() != 1) return null
        val rest = t.removePrefix("https://")
        val auth = rest.takeWhile { it != '/' && it != '?' && it != '#' }
        if (auth.isEmpty() || "%" in auth || "@" in auth || ":" in auth || auth.any { it.isWhitespace() }) return null
        val host = auth.lowercase()
        if (!host.all { it in 'a'..'z' || it in '0'..'9' || it == '-' || it == '.' } || host.startsWith(".") || host.endsWith(".") || ".." in host || '.' !in host) return null
        if (host.all { it in '0'..'9' || it == '.' } || host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local")) return null
        return try { val u = java.net.URI(t.replace("%s", "q")); if (u.scheme != "https" || u.userInfo != null || u.port != -1 || u.host?.lowercase() != host) null else host } catch (e: Exception) { null }
    }

    /** Null when the entry may be saved next to [others] (the shortcut being edited is left out of [others]). */
    fun check(key: String, name: String, template: String, others: List<Entry>): Err? {
        if (!keyOk(key) || Bangs.list.any { it.key == key } || others.any { it.key == key }) return Err.KEY
        if (name.isBlank() || name.trim().length > NAME_MAX || name.any { it.isISOControl() }) return Err.NAME
        if (hostOf(template.trim()) == null) return Err.TEMPLATE
        if (others.size >= MAX) return Err.FULL
        return null
    }

    class Decoded(val list: List<Entry>, val unreadable: Boolean)
    /** Every entry that is complete and acceptable. [Decoded.unreadable] is true when anything stored was damaged, unacceptable or repeated, so callers refuse to rewrite instead of dropping it. */
    fun decode(text: String?): Decoded {
        if (text.isNullOrBlank()) return Decoded(emptyList(), false)
        if (text.length > TEXT_MAX) return Decoded(emptyList(), true)
        val out = ArrayList<Entry>(); var bad = false
        try {
            val a = JSONArray(text)
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i); val k = o?.opt("k") as? String; val n = o?.opt("n") as? String; val t = o?.opt("t") as? String
                if (k == null || n == null || t == null || check(k, n, t, out) != null || o.length() != 3) { bad = true; continue }
                out.add(Entry(k, n.trim(), t.trim()))
            }
            if (a.length() > MAX) bad = true
        } catch (e: Exception) { return Decoded(emptyList(), true) }
        return Decoded(out, bad)
    }
    fun encode(list: List<Entry>): String { val a = JSONArray(); for (e in list) a.put(JSONObject().put("k", e.key).put("n", e.name).put("t", e.template)); return a.toString() }

    fun load(p: SharedPreferences): List<Entry> = decode(p.getString(PREF, null)).list
    /** Saves [list] only when what is stored can be read in full (nothing is ever dropped silently). True only when the write was committed. */
    fun put(p: SharedPreferences, list: List<Entry>): Boolean {
        if (BackupGuard.blocked(p) || decode(p.getString(PREF, null)).unreadable) return false
        return try { p.edit().putString(PREF, encode(list)).commit() } catch (e: Exception) { false }
    }
    /** Explicit user choice only: empties the list, including unreadable stored text. */
    fun clear(p: SharedPreferences): Boolean = try { if (BackupGuard.blocked(p)) false else p.edit().remove(PREF).commit() } catch (e: Exception) { false }
}
