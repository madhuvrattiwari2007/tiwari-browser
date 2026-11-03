package com.tiwari.browser

import java.security.MessageDigest

/** Manual "has this password been in a leak" check using the free Pwned Passwords range service (k-anonymity): the password is hashed with SHA-1 on this phone and only the first 5 characters of the hash are ever sent. The rest of the hash is matched here. Nothing is stored or logged. */
object PwnedCheck {
    const val HOST = "https://api.pwnedpasswords.com/range/"

    fun sha1Hex(password: String): String =
        MessageDigest.getInstance("SHA-1").digest(password.toByteArray(Charsets.UTF_8)).joinToString("") { "%02X".format(it.toInt() and 0xFF) }

    fun prefix(hash: String) = hash.substring(0, 5)
    fun suffix(hash: String) = hash.substring(5)

    /** Times the hash suffix appears in the response ("SUFFIX:COUNT" per line). 0 when absent. Padding rows (count 0) and malformed lines count as absent. */
    fun countIn(response: String, suffix: String): Long {
        for (line in response.lineSequence()) {
            val i = line.indexOf(':'); if (i < 0) continue
            if (line.substring(0, i).trim().equals(suffix, ignoreCase = true)) return line.substring(i + 1).trim().toLongOrNull()?.coerceAtLeast(0) ?: 0
        }
        return 0
    }

    /** Result: count >= 0, or -1 when the service could not be reached. Network call: run off the main thread. Sends only the 5-character prefix, asks for padded replies, and follows no redirects. */
    fun check(password: String): Long {
        if (password.isEmpty()) return -1
        val h = sha1Hex(password)
        return try {
            val c = java.net.URL(HOST + prefix(h)).openConnection() as javax.net.ssl.HttpsURLConnection
            c.connectTimeout = 10000; c.readTimeout = 10000; c.instanceFollowRedirects = false
            c.setRequestProperty("Add-Padding", "true"); c.setRequestProperty("User-Agent", "TIWARI-Browser-password-check")
            if (c.responseCode != 200) { c.disconnect(); return -1 }
            val body = c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            c.disconnect(); countIn(body, suffix(h))
        } catch (e: Exception) { -1 }
    }
}
