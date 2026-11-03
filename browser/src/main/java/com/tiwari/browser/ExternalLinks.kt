package com.tiwari.browser

/** Links the web engine does not open itself and that belong to other apps: UPI and payment apps, phone, mail, SMS, and Android "intent://" links. Pure logic: it only decides what may be handed to another app. The activity opens it, and only after a tap. */
object ExternalLinks {
    class Target(val uri: String, val pkg: String?, val fallback: String?)

    /** Pages and engine-internal schemes are never handed to another app. */
    private val never = setOf("http", "https", "about", "resource", "tiwari", "data", "blob", "javascript", "file", "content", "ws", "wss", "ftp", "view-source", "moz-extension", "chrome", "jar", "android-app", "intent")
    private val schemeRe = Regex("[a-z][a-z0-9+.-]{0,30}")
    private val pkgRe = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
    const val MAX = 4000

    private fun safe(s: String) = s.length in 1..MAX && s.none { it.code < 0x20 || it == ' ' || it.code == 0x7f }

    private fun decode(s: String): String? = try { java.net.URLDecoder.decode(s, "UTF-8") } catch (e: Exception) { null }

    fun parse(raw: String): Target? {
        val r = raw.trim()
        if (!safe(r)) return null
        val colon = r.indexOf(':'); if (colon <= 0) return null
        val scheme = r.substring(0, colon).lowercase()
        if (scheme == "intent") return parseIntent(r)
        if (scheme in never || !schemeRe.matches(scheme)) return null
        return Target(r, null, null)
    }

    /** intent://host/path#Intent;scheme=upi;package=com.app;S.browser_fallback_url=https%3A%2F%2F...;end  becomes upi://host/path with that package. Only scheme, package and the web fallback are read. Component, selector, action and extras are ignored, so a page cannot aim the link at a particular screen of an app. */
    private fun parseIntent(r: String): Target? {
        val hash = r.indexOf("#Intent;"); if (hash < 0 || !r.startsWith("intent://")) return null
        val body = r.substring("intent://".length, hash)
        var scheme: String? = null; var pkg: String? = null; var fb: String? = null
        for (p in r.substring(hash + "#Intent;".length).split(';')) {
            if (p == "end") break
            val i = p.indexOf('='); if (i < 0) continue
            when (p.substring(0, i)) {
                "scheme" -> scheme = p.substring(i + 1).lowercase()
                "package" -> pkg = p.substring(i + 1)
                "S.browser_fallback_url" -> fb = decode(p.substring(i + 1))
            }
        }
        val s = scheme ?: return null
        if (s in never || !schemeRe.matches(s)) return null
        val f = fb?.takeIf { (it.startsWith("https://") || it.startsWith("http://")) && it.length <= 2000 && safe(it) }
        val data = "$s://$body"; if (!safe(data)) return null
        return Target(data, pkg?.takeIf { pkgRe.matches(it) }, f)
    }
}
