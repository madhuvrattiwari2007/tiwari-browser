package com.tiwari.browser

import org.json.JSONObject

/** Keeps every secure-Port document reply under a fixed UTF-8 byte budget. A long list is shown as numbered pages with Previous/Next and counts; nothing is silently cut. Text blocks longer than a page are split at whole characters into continuation blocks; any other block that cannot fit is replaced by an explicit notice. Pure logic, host-tested. */
object PortPaging {
    /** Whole reply (document JSON plus the token the bridge adds) stays below this; BridgeGate accepts messages up to 64,000 bytes the other way. */
    const val REPLY_MAX = 62_000
    private const val NAV_RESERVE = 1_400
    /** Usable page length: no more than this many blocks per page, so Previous/Next and the counts are reachable without scrolling through hundreds of rows. The byte budget still applies on top. */
    const val MAX_BLOCKS = 40
    const val PREV = "_pp.prev"; const val NEXT = "_pp.next"
    class Result(val doc: InternalDoc.Doc, val page: Int, val pages: Int, val total: Int)
    fun bytes(s: String) = s.toByteArray(Charsets.UTF_8).size
    private fun size(b: InternalDoc.B): Int = bytes(InternalDoc.json(InternalDoc.Doc("", "", "", false, listOf(b))).getJSONArray("b").getJSONObject(0).toString()) + 1
    private fun overhead(d: InternalDoc.Doc): Int = bytes(InternalDoc.json(InternalDoc.Doc(d.page, d.addr, d.title, d.dark, emptyList(), d.search)).toString()) + 120   // 120: token field + separators
    /** Split text into pieces of at most [max] UTF-8 bytes, only between whole code points. */
    fun chunks(t: String, max: Int): List<String> {
        val out = ArrayList<String>(); val sb = StringBuilder(); var n = 0; var i = 0
        while (i < t.length) { val cp = t.codePointAt(i); val len = Character.charCount(cp); val by = bytes(t.substring(i, i + len))
            if (n + by > max && sb.isNotEmpty()) { out.add(sb.toString()); sb.setLength(0); n = 0 }
            sb.append(t, i, i + len); n += by; i += len }
        if (sb.isNotEmpty()) out.add(sb.toString()); return out
    }
    private fun clip(t: String, maxBytes: Int): String = if (bytes(t) <= maxBytes) t else (chunks(t, maxBytes - 3).first() + "\u2026")
    private fun fit(b: InternalDoc.B, budget: Int): List<InternalDoc.B> {
        if (size(b) <= budget) return listOf(b)
        val room = budget - 400
        return when (b) {
            is InternalDoc.B.T -> chunks(b.x, room).map { InternalDoc.B.T(it, b.warn) }
            is InternalDoc.B.Pre -> chunks(b.x, room).mapIndexed { i, c -> InternalDoc.B.Pre(if (i == 0) b.title else null, c) }
            is InternalDoc.B.Tc -> {   // tab cards: split into several card blocks that each fit; a card whose thumbnail alone is too big loses only the thumbnail (the tab, title and host stay)
                val out = ArrayList<InternalDoc.B>(); var cur = ArrayList<InternalDoc.B.Tc.Card>()
                for (c0 in b.cards) { var c = if (size(InternalDoc.B.Tc(listOf(c0), b.cols)) > room) c0.copy(thumb = "") else c0
                    if (size(InternalDoc.B.Tc(listOf(c), b.cols)) > room) c = c.copy(title = clip(c.title, 600), host = clip(c.host, 300), gname = clip(c.gname, 300))   // giant text: shortened with an ellipsis, the card and its key stay
                    if (size(InternalDoc.B.Tc(listOf(c), b.cols)) > room) { out.add(InternalDoc.B.T(L.t(R.string.s_pp_toolarge), true)); continue }   // still too big (giant key): explicit notice, never silent
                    if (cur.isNotEmpty() && size(InternalDoc.B.Tc(cur + c, b.cols)) > room) { out.add(InternalDoc.B.Tc(cur, b.cols)); cur = ArrayList() }
                    cur.add(c) }
                if (cur.isNotEmpty()) out.add(InternalDoc.B.Tc(cur, b.cols)); out }
            else -> listOf(InternalDoc.B.T(L.t(R.string.s_pp_toolarge), true))
        }
    }
    /** Each page holds whole logical items. MAX_BLOCKS counts blocks, not items. A group that alone exceeds the byte budget or MAX_BLOCKS is split block by block; its pieces keep the same item number in the counts (they are continuations, not new items). */
    fun apply(d: InternalDoc.Doc, wanted: Int): Result {
        val budget = REPLY_MAX - NAV_RESERVE - overhead(d)
        // Logical items come from the builders' explicit B.Gs/B.Ge markers; every unmarked block is its own item. No guessing from control keys.
        val items = ArrayList<InternalDoc.B>(); val gid = ArrayList<Int>(); var open = -1; var nextGid = 0; val markedG = HashSet<Int>()
        for (blk in d.blocks) { when {
            blk === InternalDoc.B.Gs -> { open = nextGid++; markedG.add(open) }
            blk === InternalDoc.B.Ge -> { open = -1 }
            else -> { val g = if (open >= 0) open else nextGid++; fit(blk, budget).forEach { items.add(it); gid.add(g) } } } }
        val sizes = items.map { size(it) }
        val units = ArrayList<IntRange>(); val itemOf = ArrayList<Int>(); var itemNo = 0   // itemOf: entry number of the unit (-1 for a control that is not an entry); pieces of one split group share it
        val countAll = markedG.isEmpty()   // no markers: every block is an item. With markers: only marked entries are counted, toolbar/header controls are not.
        val groups = ArrayList<IntRange>(); run { var s0 = 0; for (i in 1..items.size) { if (i == items.size || gid[i] != gid[i - 1]) { if (i > s0) groups.add(s0 until i); s0 = i } } }
        for (g in groups) { val counted = countAll || gid[g.first] in markedG; val no = if (counted) itemNo else -1
            if (g.count() <= MAX_BLOCKS && g.sumOf { sizes[it] } <= budget) { units.add(g); itemOf.add(no) } else g.forEach { units.add(it..it); itemOf.add(no) }; if (counted) itemNo++ }
        val pages = ArrayList<IntRange>(); var start = 0; var acc = 0; var blocks = 0   // pages are ranges of unit indexes
        for (u in units.indices) { val n = units[u].count(); val by = units[u].sumOf { sizes[it] }
            if ((acc + by > budget || blocks + n > MAX_BLOCKS) && u > start) { pages.add(start until u); start = u; acc = 0; blocks = 0 }; acc += by; blocks += n }
        pages.add(start until units.size)
        fun blocksOf(r: IntRange) = items.subList(units[r.first].first, units[r.last].last + 1)
        if (pages.size == 1) return Result(InternalDoc.Doc(d.page, d.addr, d.title, d.dark, items, d.search), 0, 1, itemNo)
        val p = wanted.coerceIn(0, pages.size - 1); val r = pages[p]
        val nav = buildList<InternalDoc.B> {
            val ent = r.map { itemOf[it] }.filter { it >= 0 }
            add(InternalDoc.B.T(if (ent.isEmpty()) L.f(R.string.sf_pp_page, p + 1, pages.size) else L.f(R.string.sf_pp_count, p + 1, pages.size, ent.first() + 1, ent.last() + 1, itemNo)))
            if (p > 0) add(InternalDoc.B.Bt(PREV, L.t(R.string.s_pp_prev), null))
            if (p < pages.size - 1) add(InternalDoc.B.Bt(NEXT, L.t(R.string.s_pp_next), null))
        }
        return Result(InternalDoc.Doc(d.page, d.addr, d.title, d.dark, nav + blocksOf(r) + nav, d.search), p, pages.size, itemNo)
    }
}
