package com.tiwari.browser

import org.mozilla.geckoview.WebRequestError

/**
 * The page shown when the engine reports a load error. Plain text only: no script, no link, no button, nothing that continues to the blocked address.
 * Safe Browsing wording says what the engine REPORTED; it does not claim to be a full protection check. The engine's category is the only input; the address is shown as a host name only.
 */
object ErrorPage {
    enum class Kind { SB_MALWARE, SB_PHISH, SB_UNWANTED, SB_HARMFUL, SB_OTHER, NETWORK, HTTPS_ONLY, SECURITY, OTHER }
    /** Null = leave the old behaviour (no page) for a category we do not describe. */
    fun kind(category: Int, code: Int): Kind? = when (category) {
        WebRequestError.ERROR_CATEGORY_SAFEBROWSING -> when (code) {
            WebRequestError.ERROR_SAFEBROWSING_MALWARE_URI -> Kind.SB_MALWARE
            WebRequestError.ERROR_SAFEBROWSING_PHISHING_URI -> Kind.SB_PHISH
            WebRequestError.ERROR_SAFEBROWSING_UNWANTED_URI -> Kind.SB_UNWANTED
            WebRequestError.ERROR_SAFEBROWSING_HARMFUL_URI -> Kind.SB_HARMFUL
            else -> Kind.SB_OTHER
        }
        WebRequestError.ERROR_CATEGORY_NETWORK, WebRequestError.ERROR_CATEGORY_PROXY -> if (code == WebRequestError.ERROR_HTTPS_ONLY) Kind.HTTPS_ONLY else Kind.NETWORK
        WebRequestError.ERROR_CATEGORY_SECURITY -> Kind.SECURITY
        WebRequestError.ERROR_CATEGORY_CONTENT, WebRequestError.ERROR_CATEGORY_URI -> Kind.OTHER
        else -> null
    }
    fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")
    fun hostOf(u: String?): String? = try { java.net.URI(u ?: return null).host?.take(120) } catch (e: Exception) { null }
    private fun texts(k: Kind, t: (Int) -> String): Pair<String, String> = when (k) {
        Kind.SB_MALWARE -> t(R.string.s_err_sb_head) to t(R.string.s_err_sb_malware)
        Kind.SB_PHISH -> t(R.string.s_err_sb_head) to t(R.string.s_err_sb_phish)
        Kind.SB_UNWANTED -> t(R.string.s_err_sb_head) to t(R.string.s_err_sb_unwanted)
        Kind.SB_HARMFUL, Kind.SB_OTHER -> t(R.string.s_err_sb_head) to t(R.string.s_err_sb_harmful)
        Kind.NETWORK -> t(R.string.s_err_net_head) to t(R.string.s_err_net_body)
        Kind.HTTPS_ONLY -> t(R.string.s_err_https_head) to t(R.string.s_err_https_body)
        Kind.SECURITY -> t(R.string.s_err_sec_head) to t(R.string.s_err_sec_body)
        Kind.OTHER -> t(R.string.s_err_other_head) to t(R.string.s_err_other_body)
    }
    fun html(k: Kind, host: String?, t: (Int) -> String, f: (Int, String) -> String): String {
        val (head, body) = texts(k, t)
        val sb = k.name.startsWith("SB_")
        val accent = if (sb) "#C62828" else "#4A4FB5"
        val note = if (sb) "<p class=n>" + esc(t(R.string.s_err_sb_note)) + "</p>" else ""
        val h = if (host.isNullOrBlank()) "" else "<p class=h>" + esc(f(R.string.sf_err_host, host)) + "</p>"
        return "<!doctype html><html><head><meta charset=utf-8><meta name=viewport content=\"width=device-width,initial-scale=1\"><title>" + esc(head) + "</title><style>" +
            "body{margin:0;padding:28px 22px;font:17px/1.5 sans-serif;background:#fff;color:#1b1d2a}h1{font-size:24px;margin:0 0 14px;color:$accent}p{margin:0 0 14px}.h{color:#6b6f80;word-break:break-all;font-size:15px}.n{font-weight:bold}" +
            "@media(prefers-color-scheme:dark){body{background:#171724;color:#edeef3}.h{color:#a0a3b1}}</style></head><body><h1>" + esc(head) + "</h1><p>" + esc(body) + "</p>" + note + h + "</body></html>"
    }
    /** The data address handed to the engine. Never http/https (the engine refuses those for error pages). */
    fun dataUri(html: String): String = "data:text/html;charset=utf-8," + android.net.Uri.encode(html)
    fun forError(error: WebRequestError, uri: String?, t: (Int) -> String, f: (Int, String) -> String): String? {
        val k = kind(error.category, error.code) ?: return null
        return dataUri(html(k, hostOf(uri), t, f))
    }
}
