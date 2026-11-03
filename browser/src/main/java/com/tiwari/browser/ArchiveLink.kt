package com.tiwari.browser

/**
 * "Find archived copy": builds the address that is sent to archive.org after the user confirms. Pure parsing, no network.
 * The address is cut down to scheme + host + path. When it cannot be cut down safely the answer is null (refuse) rather than a guess.
 * This is NOT a privacy detector: the host and path that remain can still contain private information, and the confirm says so.
 */
object ArchiveLink {
    private val BAD_SUFFIX = listOf(".local", ".localhost", ".internal", ".lan", ".home", ".corp", ".intranet", ".private", ".test", ".invalid", ".example", ".onion")
    private val SENSITIVE = Regex("(token|passw|passcode|secret|session|reset|invite|verify|magic|signin|login|auth|otp|unsubscribe)", RegexOption.IGNORE_CASE)
    const val BASE = "https://web.archive.org/web/"

    /** Cleaned public page address, or null when it must be refused. */
    fun clean(url: String?): String? {
        if (url == null || url.length > 2000 || url.any { it.isISOControl() || it == ' ' || it == '\\' }) return null
        val u = try { java.net.URI(url) } catch (_: Exception) { return null }
        val scheme = u.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        val auth = u.rawAuthority ?: return null
        if (auth.contains('@') || auth.contains("%40", true) || auth.contains('[') || u.port != -1 || auth.contains(':')) return null
        val h0 = u.host ?: u.authority ?: return null   // non-ASCII hosts parse as an authority only; the checks above already refused @ [ : and ports
        val host = try { java.net.IDN.toASCII(h0.trimEnd('.'), java.net.IDN.USE_STD3_ASCII_RULES).lowercase() } catch (_: Exception) { return null }
        if (host.isEmpty() || host.length > 253 || !host.contains('.')) return null
        if (BAD_SUFFIX.any { host.endsWith(it) }) return null
        val labels = host.split('.')
        if (labels.any { it.isEmpty() }) return null
        if (labels.all { l -> l.all { it.isDigit() } } || labels.last().all { it.isDigit() }) return null   // IPv4 literal or numeric tld
        if (labels.last().length < 2) return null
        val path = u.rawPath.orEmpty().ifEmpty { "/" }
        if (path.contains('@') || path.contains("%40", true)) return null
        for (seg in path.split('/')) {
            if (seg.length >= 24 && seg.any { it.isDigit() } && seg.any { it.isLetter() }) return null   // looks like an id or token
            if (SENSITIVE.containsMatchIn(seg)) return null
        }
        return "$scheme://$host$path"
    }

    fun target(cleaned: String): String = BASE + cleaned
}
