package com.tiwari.browser

import org.json.JSONArray
import org.json.JSONObject

/**
 * An internal address (tiwari://privacy, chrome://flags, ...) shown as a page INSIDE the tab. The app describes the page as blocks; assets/internal.html draws them.
 * The page text and values are put in the URL #hash (like the start page). Controls are links back to the app: tiwari://do?k=KEY&v=VALUE. The app accepts those only when the tab
 * itself is showing one of these pages, and only for keys InternalDocs knows for that page. Pure data: no Android types here, so it can be tested on the host.
 */
object InternalDoc {
    const val BASE = "resource://android/assets/internal.html"
    const val LICENSE_BASE = "resource://android/assets/licenses/"
    sealed class B {
        /** Paging markers: everything between Gs and Ge is one logical item. Never rendered, never sent. */
        object Gs : B()
        object Ge : B()
        data class H(val x: String) : B()
        data class T(val x: String, val warn: Boolean = false) : B()
        data class Li(val label: String, val addr: String) : B()
        data class Row(val label: String, val sub: String?, val addr: String?) : B()
        data class Tg(val key: String, val label: String, val sub: String?, val on: Boolean) : B()
        data class Ch(val key: String, val label: String, val sub: String?, val opts: List<String>, val cur: Int) : B()
        data class Bt(val key: String, val label: String, val sub: String?, val danger: Boolean = false) : B()
        /** Reader: title and plain paragraphs, drawn larger and with the saved text scale (percent), like the Android reader. */
        data class Rd(val title: String, val paras: List<String>, val scale: Int) : B()
        data class Pre(val title: String?, val x: String) : B()
        /** Several labeled text fields and one button; the control value is the fields joined by U+0001. */
        /** A multi-line text box with its own button, for long user text (notes). The text is carried whole, never cut. */
        data class Ta(val key: String, val label: String, val value: String, val btn: String) : B()
        data class Fm(val key: String, val label: String, val fields: List<Triple<String, String, String>>, val btn: String) : B()
        data class In(val key: String, val label: String, val hint: String, val value: String, val btn: String) : B()
        /** The runner game drawn and run inside the page (its rules are a JS port of RunnerGame). Only fixed label text is carried; nothing is stored. [l] = score format, ready/run/over/paused hints, jump, pause, resume. */
        data class Game(val l: List<String>) : B()
        /** Tab cards (tabs page). Each card: control key, title, host, thumbnail data address (memory only, secure page only), current, pinned, group colour (0 = none), group name. */
        data class Tc(val cards: List<Card>, val cols: Int = 2) : B() { data class Card(val key: String, val title: String, val host: String, val thumb: String, val cur: Boolean, val pin: Boolean, val gcol: Int, val gname: String, val sel: Boolean = false) }
        data class Photo(val src: String, val alt: String) : B()
        /** A QR code picture (SVG data address built on the phone from a link). Drawn square on white so scanners can read it in dark mode too. */
        data class QrImg(val src: String, val alt: String) : B()
    }
    class Doc(val page: String, val addr: String, val title: String, val dark: Boolean, val blocks: List<B>, val search: String? = null)

    fun json(d: Doc): JSONObject {
        val a = JSONArray()
        d.blocks.forEach { b ->
            if (b === B.Gs || b === B.Ge) return@forEach
            a.put(when (b) {
                B.Gs, B.Ge -> JSONObject()
                is B.H -> JSONObject().put("k", "h").put("x", b.x)
                is B.T -> JSONObject().put("k", "t").put("x", b.x).put("w", b.warn)
                is B.Li -> JSONObject().put("k", "l").put("x", b.label).put("a", b.addr)
                is B.Row -> JSONObject().put("k", "r").put("x", b.label).put("s", b.sub ?: "").put("a", b.addr ?: "")
                is B.Tg -> JSONObject().put("k", "g").put("q", b.key).put("x", b.label).put("s", b.sub ?: "").put("on", b.on)
                is B.Ch -> JSONObject().put("k", "c").put("q", b.key).put("x", b.label).put("s", b.sub ?: "").put("o", JSONArray(b.opts)).put("i", b.cur)
                is B.Bt -> JSONObject().put("k", "b").put("q", b.key).put("x", b.label).put("s", b.sub ?: "").put("d", b.danger)
                is B.Rd -> JSONObject().put("k", "rd").put("x", b.title).put("y", JSONArray(b.paras)).put("n", b.scale)
                is B.Pre -> JSONObject().put("k", "p").put("x", b.title ?: "").put("y", b.x)
                is B.Fm -> JSONObject().put("k", "n").put("q", b.key).put("x", b.label).put("s", b.btn).put("m", org.json.JSONArray().also { a -> b.fields.forEach { f -> a.put(JSONObject().put("x", f.first).put("h", f.second).put("v", f.third)) } })
                is B.Ta -> JSONObject().put("k", "ta").put("q", b.key).put("x", b.label).put("v", b.value).put("s", b.btn)
                is B.In -> JSONObject().put("k", "n").put("q", b.key).put("x", b.label).put("h", b.hint).put("v", b.value).put("s", b.btn)
                is B.Game -> JSONObject().put("k", "gm").put("l", JSONArray(b.l))
                is B.Tc -> JSONObject().put("k", "tc").put("n", b.cols).put("c", JSONArray().also { a2 -> b.cards.forEach { c -> a2.put(JSONObject().put("q", c.key).put("x", c.title).put("s", c.host).put("t", c.thumb).put("u", c.cur).put("p", c.pin).put("g", c.gcol).put("n", c.gname).put("e", c.sel)) } })
                is B.Photo -> JSONObject().put("k", "i").put("x", b.alt).put("a", b.src)
                is B.QrImg -> JSONObject().put("k", "q").put("x", b.alt).put("a", b.src)
            })
        }
        return JSONObject().put("p", d.page).put("a", d.addr).put("t", d.title).put("d", d.dark).put("b", a).apply { if (d.search != null) put("f", d.search); if (Cfg.TEST_BUILD) put("dbg", 1) }
    }
    private fun enc(s: String) = android.util.Base64.encodeToString(s.toByteArray(Charsets.UTF_8), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)
    private fun dec(s: String) = String(android.util.Base64.decode(s, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING), Charsets.UTF_8)
    fun url(d: Doc): String = BASE + "#j=" + enc(json(d).toString())
    fun isDocUrl(u: String?): Boolean = u != null && (u == BASE || u.startsWith("$BASE#") || u.startsWith("$BASE?"))
    fun parse(url: String?): JSONObject? {
        if (!isDocUrl(url)) return null
        val h = url!!.substringAfter('#', ""); val m = Regex("(?:^|&)j=([A-Za-z0-9_-]+)").find(h) ?: return null
        return try { JSONObject(dec(m.groupValues[1])) } catch (e: Exception) { null }
    }
    /** The address to show in the address bar for a tab that is on one of these pages (or on a licence text opened from About). */
    fun addressOf(url: String?): String? {
        if (url == null) return null
        if (url.startsWith(LICENSE_BASE)) { val n = url.removePrefix(LICENSE_BASE); return if (n.matches(Regex("[A-Za-z0-9._-]{1,80}"))) "tiwari://license/$n" else null }
        return parse(url)?.optString("a")?.takeIf { it.isNotEmpty() }
    }
    fun pageOf(url: String?): String? = parse(url)?.optString("p")?.takeIf { it.isNotEmpty() }

    /** A control tap: tiwari://do?k=KEY&v=VALUE. Null for anything else. */
    data class Act(val key: String, val value: String)
    fun actOf(uri: String): Act? {
        if (!uri.startsWith("tiwari://do?")) return null
        val u = android.net.Uri.parse(uri); val k = u.getQueryParameter("k") ?: return null
        if (k.length > 600 || !k.matches(Regex("[A-Za-z0-9._-]+"))) return null
        val v = u.getQueryParameter("v") ?: ""; if (v.length > (if (k.startsWith("note.")) 20_100 else 800)) return null
        return Act(k, v)
    }
}
