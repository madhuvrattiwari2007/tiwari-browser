package com.tiwari.browser

import org.json.JSONArray
import org.json.JSONObject

/** One plain JSON file holding five of the user's own lists: notes, saved-for-later pages, blocked sites, custom ! shortcuts and saved tab sessions. Not encrypted, not signed: a checksum would only catch accidental damage, not tampering, so there is none. Restore only ADDS what is missing; it never deletes or overwrites anything already on the phone, and a file with any bad part is refused whole. */
object BackupFile {
    const val APP = "tiwari-backup"
    const val VERSION = 1
    const val MAX_BYTES = 3_000_000

    class Lists(val notes: List<Notes.Note>, val later: List<Bookmarks.Entry>, val blocked: List<String>, val bangs: List<CustomBangs.Entry>, val sessions: List<TabSessions.Session>)

    fun build(l: Lists, now: Long): String {
        val o = JSONObject().put("app", APP).put("v", VERSION).put("created", now)
        o.put("notes", JSONArray().also { a -> l.notes.forEach { a.put(JSONObject().put("t", it.text).put("d", it.ts)) } })
        o.put("later", JSONArray().also { a -> l.later.forEach { a.put(JSONObject().put("title", it.title).put("url", it.url)) } })
        o.put("blocked", JSONArray(l.blocked))
        o.put("bangs", JSONArray().also { a -> l.bangs.forEach { a.put(JSONObject().put("k", it.key).put("n", it.name).put("t", it.template)) } })
        o.put("sessions", JSONArray().also { a -> l.sessions.forEach { a.put(JSONObject().put("n", it.name).put("t", it.time).put("u", JSONArray(it.urls))) } })
        return o.toString()
    }

    sealed class Parsed { class Ok(val lists: Lists) : Parsed(); class Refused(val reason: Reason) : Parsed() }
    enum class Reason { TOO_BIG, NOT_A_BACKUP, NEWER_VERSION, DAMAGED, TOO_MANY }

    /** Reads a backup strictly. Any entry that is not acceptable refuses the whole file (nothing is skipped quietly). */
    fun parse(text: String): Parsed {
        if (text.length > MAX_BYTES) return Parsed.Refused(Reason.TOO_BIG)
        val o = try { JSONObject(text) } catch (e: Exception) { return Parsed.Refused(Reason.NOT_A_BACKUP) }
        if (o.opt("app") != APP) return Parsed.Refused(Reason.NOT_A_BACKUP)
        val v = o.opt("v") as? Int ?: return Parsed.Refused(Reason.DAMAGED)
        if (v > VERSION) return Parsed.Refused(Reason.NEWER_VERSION)
        if (v != VERSION) return Parsed.Refused(Reason.DAMAGED)
        try {
            fun arr(k: String): JSONArray { if (!o.has(k)) return JSONArray(); return o.get(k) as? JSONArray ?: throw IllegalStateException(k) }
            val na = arr("notes"); val la = arr("later"); val ba = arr("blocked"); val ga = arr("bangs"); val sa = arr("sessions")
            if (na.length() > Notes.MAX_NOTES || la.length() > Bookmarks.MAX || ba.length() > BlockSites.MAX_ENTRIES || ga.length() > CustomBangs.MAX || sa.length() > TabSessions.MAX_SESSIONS) return Parsed.Refused(Reason.TOO_MANY)
            val notes = ArrayList<Notes.Note>(); for (i in 0 until na.length()) { val e = na.getJSONObject(i); val t = e.get("t") as? String ?: throw IllegalStateException(); if (t.isBlank() || t.trim().length > Notes.MAX_CHARS) throw IllegalStateException(); notes.add(Notes.Note(i + 1L, t.trim(), e.optLong("d", 0L))) }
            val later = ArrayList<Bookmarks.Entry>(); for (i in 0 until la.length()) { val e = la.getJSONObject(i); val u = e.get("url") as? String ?: throw IllegalStateException(); if (!Bookmarks.valid(u)) throw IllegalStateException(); later.add(Bookmarks.Entry((e.opt("title") as? String ?: "").take(300), u)) }
            val blocked = ArrayList<String>(); for (i in 0 until ba.length()) { val h = ba.get(i) as? String ?: throw IllegalStateException(); val n = BlockSites.hostOf(h) ?: throw IllegalStateException(); if (n != h || n in blocked) throw IllegalStateException(); blocked.add(n) }
            val bangs = ArrayList<CustomBangs.Entry>(); for (i in 0 until ga.length()) { val e = ga.getJSONObject(i); val k = e.get("k") as? String; val n = e.get("n") as? String; val t = e.get("t") as? String; if (k == null || n == null || t == null || CustomBangs.check(k, n, t, bangs) != null) throw IllegalStateException(); bangs.add(CustomBangs.Entry(k, n.trim(), t.trim())) }
            val sessions = ArrayList<TabSessions.Session>(); for (i in 0 until sa.length()) { val e = sa.getJSONObject(i); val n = (e.get("n") as? String ?: throw IllegalStateException()).trim(); val ua = e.getJSONArray("u"); if (n.isEmpty() || n.length > 30 || ua.length() == 0 || ua.length() > TabSessions.MAX_URLS) throw IllegalStateException()
                val urls = (0 until ua.length()).map { ua.get(it) as? String ?: throw IllegalStateException() }; if (urls.any { !Bookmarks.valid(it) }) throw IllegalStateException(); sessions.add(TabSessions.Session(n, e.optLong("t", 0L), urls)) }
            return Parsed.Ok(Lists(notes, later, blocked, bangs, sessions))
        } catch (e: Exception) { return Parsed.Refused(Reason.DAMAGED) }
    }

    /** What restoring would add, worked out against what is on the phone now. [over] names a list that would pass its limit; then nothing is restored. */
    class Plan(val notes: List<Notes.Note>, val later: List<Bookmarks.Entry>, val blocked: List<String>, val bangs: List<CustomBangs.Entry>, val sessions: List<TabSessions.Session>, val skipped: Int, val over: String?) {
        fun total() = notes.size + later.size + blocked.size + bangs.size + sessions.size
    }
    fun plan(file: Lists, now: Lists): Plan {
        val nTexts = now.notes.map { it.text.trim() }.toSet(); val addN = file.notes.filter { it.text.trim() !in nTexts }.distinctBy { it.text.trim() }
        val lUrls = now.later.map { it.url }.toSet(); val addL = file.later.filter { it.url !in lUrls }.distinctBy { it.url }
        val addB = file.blocked.filter { it !in now.blocked }
        val addG = ArrayList<CustomBangs.Entry>(); var clash = 0; val cur = ArrayList(now.bangs)
        for (g in file.bangs) { if (cur.any { it.key == g.key }) { if (cur.first { it.key == g.key }.let { it.template != g.template || it.name != g.name }) clash++; continue }; if (CustomBangs.check(g.key, g.name, g.template, cur) != null) { clash++; continue }; cur.add(g); addG.add(g) }
        val sNames = now.sessions.map { it.name.lowercase() }.toSet(); val addS = file.sessions.filter { it.name.lowercase() !in sNames }.distinctBy { it.name.lowercase() }
        val skipped = (file.notes.size - addN.size) + (file.later.size - addL.size) + (file.blocked.size - addB.size) + (file.bangs.size - addG.size) + (file.sessions.size - addS.size)
        val over = when {
            now.notes.size + addN.size > Notes.MAX_NOTES -> "notes"
            now.later.size + addL.size > Bookmarks.MAX -> "later"
            now.blocked.size + addB.size > BlockSites.MAX_ENTRIES -> "blocked"
            now.bangs.size + addG.size > CustomBangs.MAX -> "bangs"
            now.sessions.size + addS.size > TabSessions.MAX_SESSIONS -> "sessions"
            else -> null }
        return Plan(addN, addL, addB, addG, addS, skipped, over)
    }

    /** The lists as they would be after the plan's additions. */
    fun applied(now: Lists, p: Plan): Lists {
        var id = now.notes.maxOfOrNull { it.id } ?: 0L
        var later = now.later; p.later.forEach { later = Bookmarks.add(later, it) }
        return Lists(Notes.sorted(now.notes + p.notes.map { id++; Notes.Note(id, it.text, it.ts) }), later, now.blocked + p.blocked, now.bangs + p.bangs, (now.sessions + p.sessions))
    }
    /** What was added by restores, kept so they can be taken back: the added items only, in the same file format. */
    fun addedRecord(p: Plan, before: Lists?): Lists = Lists((before?.notes ?: emptyList()) + p.notes, (before?.later ?: emptyList()) + p.later, (before?.blocked ?: emptyList()) + p.blocked, (before?.bangs ?: emptyList()) + p.bangs, (before?.sessions ?: emptyList()) + p.sessions)
    fun recordSize(r: Lists) = r.notes.size + r.later.size + r.blocked.size + r.bangs.size + r.sessions.size
    /** Takes back exactly the items in [rec], matched by content (a note by its text, a page by its address, a blocked site by its host, a shortcut by key and address, a session by name and pages). Anything else, including things added since, stays. */
    fun withoutRecord(now: Lists, rec: Lists): Lists {
        val nt = rec.notes.map { it.text.trim() }.toMutableList(); val keepN = now.notes.filter { n -> val i = nt.indexOf(n.text.trim()); if (i >= 0) { nt.removeAt(i); false } else true }
        val lu = rec.later.map { it.url }.toSet(); val bl = rec.blocked.toSet()
        val keepG = now.bangs.filter { g -> rec.bangs.none { it.key == g.key && it.template == g.template } }
        val keepS = now.sessions.filter { s -> rec.sessions.none { it.name.equals(s.name, true) && it.urls == s.urls } }
        return Lists(keepN, now.later.filter { it.url !in lu }, now.blocked.filter { it !in bl }, keepG, keepS)
    }
}
