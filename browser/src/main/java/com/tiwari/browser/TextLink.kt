package com.tiwari.browser

import org.mozilla.geckoview.GeckoSession

/** "Share link to text": builds page address + #:~:text=... for the passage selected on a web page. Pure text work; nothing is sent until the user picks a recipient in Android's share list. */
object TextLink {
    const val MAX_TEXT = 200
    const val MIN_TEXT = 2
    sealed class Plan { data class Link(val url: String) : Plan(); object Hidden : Plan() }

    /** Shown only for one-line selections of http(s) pages, not password/editable/collapsed. Several lines are hidden because the page matches the link text inside one block only. */
    fun plan(text: String?, flags: Int, url: String?): Plan {
        if (flags and (GeckoSession.SelectionActionDelegate.FLAG_IS_PASSWORD or GeckoSession.SelectionActionDelegate.FLAG_IS_EDITABLE or GeckoSession.SelectionActionDelegate.FLAG_IS_COLLAPSED) != 0) return Plan.Hidden
        if (text == null || url == null) return Plan.Hidden
        if (!(url.startsWith("https://") || url.startsWith("http://"))) return Plan.Hidden
        if (text.any { it == '\n' || it == '\r' || it == '\u2028' || it == '\u2029' || (it.isISOControl() && it != '\t') }) return Plan.Hidden
        val t = text.replace(Regex("\\s+"), " ").trim()
        if (t.length < MIN_TEXT || t.length > MAX_TEXT) return Plan.Hidden
        val base = stripDirective(url)
        return Plan.Link(base + (if (base.contains('#')) "" else "#") + ":~:text=" + encode(t))
    }

    /** The address without an old fragment directive. Only text after the first '#' is looked at, so a query or path that happens to hold ":~:" is never cut. */
    fun stripDirective(url: String): String {
        val h = url.indexOf('#'); if (h < 0) return url
        val frag = url.substring(h)
        return url.substring(0, h) + frag.substringBefore(":~:")
    }

    /** Percent-encodes every UTF-8 byte except letters, digits, '.', '_' and '~' (so '-', ',' and '&' are encoded, as the text-fragment syntax needs). */
    fun encode(s: String): String {
        val sb = StringBuilder()
        for (b in s.toByteArray(Charsets.UTF_8)) {
            val c = (b.toInt() and 0xff)
            if ((c in 0x30..0x39) || (c in 0x41..0x5a) || (c in 0x61..0x7a) || c == 0x2e || c == 0x5f || c == 0x7e) sb.append(c.toChar()) else sb.append('%').append("0123456789ABCDEF"[c shr 4]).append("0123456789ABCDEF"[c and 15])
        }
        return sb.toString()
    }
}
