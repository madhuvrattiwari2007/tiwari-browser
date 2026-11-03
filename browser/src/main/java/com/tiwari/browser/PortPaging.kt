package com.tiwari.browser

import org.json.JSONObject

/** Keeps every secure-Port document reply under a fixed UTF-8 byte budget. A long list is shown as numbered pages with Previous/Next and counts; nothing is silently cut. Text blocks longer than a page are split at whole characters into continuation blocks; any other block that cannot fit is replaced by an explicit notice. Pure logic, host-tested. */
object PortPaging {
    /** Whole reply (document JSON plus the token the bridge adds) stays below this; BridgeGate accepts messages up to 64,000 bytes the other way. */
    const val REPLY_MAX = 62_000
    private const val NAV_RESERVE = 1_400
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
    private fun fit(b: InternalDoc.B, budget: Int): List<InternalDoc.B> {
        if (size(b) <= budget) return listOf(b)
        val room = budget - 400
        return when (b) {
            is InternalDoc.B.T -> chunks(b.x, room).map { InternalDoc.B.T(it, b.warn) }
            is InternalDoc.B.Pre -> chunks(b.x, room).mapIndexed { i, c -> InternalDoc.B.Pre(if (i == 0) b.title else null, c) }
            else -> listOf(InternalDoc.B.T(L.t(R.string.s_pp_toolarge), true))
        }
    }
    fun apply(d: InternalDoc.Doc, wanted: Int): Result {
        val budget = REPLY_MAX - NAV_RESERVE - overhead(d)
        val items = d.blocks.flatMap { fit(it, budget) }
        val sizes = items.map { size(it) }
        val pages = ArrayList<IntRange>(); var start = 0; var acc = 0
        for (i in items.indices) { if (acc + sizes[i] > budget && i > start) { pages.add(start until i); start = i; acc = 0 }; acc += sizes[i] }
        pages.add(start until items.size)
        if (pages.size == 1) return Result(InternalDoc.Doc(d.page, d.addr, d.title, d.dark, items, d.search), 0, 1, items.size)
        val p = wanted.coerceIn(0, pages.size - 1); val r = pages[p]
        val nav = buildList<InternalDoc.B> {
            add(InternalDoc.B.T(L.f(R.string.sf_pp_count, p + 1, pages.size, r.first + 1, r.last + 1, items.size)))
            if (p > 0) add(InternalDoc.B.Bt(PREV, L.t(R.string.s_pp_prev), null))
            if (p < pages.size - 1) add(InternalDoc.B.Bt(NEXT, L.t(R.string.s_pp_next), null))
        }
        return Result(InternalDoc.Doc(d.page, d.addr, d.title, d.dark, nav + items.subList(r.first, r.last + 1) + nav, d.search), p, pages.size, items.size)
    }
}
