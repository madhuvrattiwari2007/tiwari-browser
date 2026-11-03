package com.tiwari.browser

import org.mozilla.geckoview.GeckoSession.ProgressDelegate.SecurityInformation as SI

/**
 * What the engine reported about the connection of the last page security change, kept in memory per tab only.
 * Shown in page info only while it still matches the host of the address shown. It is what the engine reported, not an independent check.
 */
class CertInfo(val host: String?, val origin: String?, val subject: String?, val issuer: String?, val notAfter: Long?, val mixedActive: Boolean, val mixedPassive: Boolean) {
    companion object {
        /** Common name from an RFC 2253 style name, else the organisation, else null. Handles escaped commas. */
        fun name(dn: String?): String? {
            if (dn.isNullOrBlank()) return null
            val parts = ArrayList<String>(); val sb = StringBuilder(); var esc = false
            for (ch in dn) { if (esc) { sb.append(ch); esc = false } else if (ch == '\\') esc = true else if (ch == ',') { parts.add(sb.toString()); sb.setLength(0) } else sb.append(ch) }
            parts.add(sb.toString())
            fun get(k: String) = parts.map { it.trim() }.firstOrNull { it.startsWith("$k=", true) }?.substring(k.length + 1)?.trim()?.filter { !it.isISOControl() }?.take(120)?.ifEmpty { null }
            return get("CN") ?: get("O")
        }
        fun from(i: SI): CertInfo {
            val c = try { i.certificate } catch (_: Throwable) { null }
            return CertInfo(i.host, try { i.origin } catch (_: Throwable) { null }, name(try { c?.subjectX500Principal?.name } catch (_: Throwable) { null }), name(try { c?.issuerX500Principal?.name } catch (_: Throwable) { null }),
                try { c?.notAfter?.time } catch (_: Throwable) { null }, i.mixedModeActive == SI.CONTENT_LOADED, i.mixedModePassive == SI.CONTENT_LOADED)
        }
        /** Same scheme and host: a same-document change (fragment, pushState) keeps the engine's report for the same origin. */
        private fun port(u: java.net.URI) = if (u.port != -1) u.port else when (u.scheme?.lowercase()) { "https" -> 443; "http" -> 80; else -> -1 }
        fun sameOrigin(a: String?, b: String?): Boolean = try {
            val x = java.net.URI(a ?: return false); val y = java.net.URI(b ?: return false)
            x.host != null && x.scheme != null && x.scheme.equals(y.scheme, true) && x.host.equals(y.host, true) && port(x) == port(y)
        } catch (_: Exception) { false }
        fun hostOf(url: String?): String? = try { java.net.URI(url ?: return null).host?.lowercase() } catch (_: Exception) { null }
    }
    /** Only use this for the page shown now: same host, and the engine said the connection is secure. */
    fun applies(url: String?, secure: Boolean?): Boolean = secure == true && host != null && host.equals(hostOf(url), true)
    /** Mixed-content flags are tied to the origin the engine named, which it sets even when the connection is reported broken (no host or certificate then). */
    fun mixedApplies(url: String?): Boolean = sameOrigin(origin, url)
    fun hasCert() = subject != null || issuer != null || notAfter != null
}
