package com.tiwari.browser

import org.json.JSONArray

/**
 * Validates Google's ListAccounts answer (as passed on by the account-check extension). Defensive: anything unexpected is Invalid.
 * Only the email (for the initial) and a photo URL on a Google profile-image host are kept. No names. Nothing is stored on disk.
 */
object AccountInfo {
    sealed class Result {
        object None : Result()                       // answer understood, nobody signed in
        object Unknown : Result()                    // the last check could not be read and nothing recent is verified: neither signed in nor signed out
        object Invalid : Result()                    // not the expected shape
        object Several : Result()                    // more than one account: the app can't tell which one is chosen
        data class One(val email: String, val photo: String?) : Result()
    }

    fun parse(raw: String?): Result {
        if (raw == null || raw.length > 8000) return Result.Invalid
        try {
            val top = JSONArray(raw.trim())
            if (top.length() < 2 || top.opt(0) != "gaia.l.a.r") return Result.Invalid
            val list = top.opt(1) as? JSONArray ?: return Result.Invalid
            val found = ArrayList<Result.One>()
            for (i in 0 until list.length()) {
                val e = list.opt(i) as? JSONArray ?: return Result.Invalid
                if (e.length() < 4 || e.opt(0) != "gaia.l.a") return Result.Invalid
                val email = (e.opt(3) as? String)?.trim() ?: return Result.Invalid
                if (!validEmail(email)) return Result.Invalid
                val photo = if (e.length() > 4) safePhoto(e.opt(4) as? String) else null
                found.add(Result.One(email, photo))
            }
            return when (found.size) { 0 -> Result.None; 1 -> found[0]; else -> Result.Several }
        } catch (e: Exception) { return Result.Invalid }
    }

    /** From the extension's minimal message {t:"acct", n:count, e:email, p:photo}. Anything unexpected shows nothing. */
    fun fromMinimal(m: org.json.JSONObject?): Result {
        if (m == null) return Result.Invalid
        if (m.optString("t") != "acct") return Result.Invalid
        val n = m.optInt("n", -1)
        return when {
            n == 0 -> Result.None
            n > 1 -> Result.Several
            n == 1 -> { val e = (m.opt("e") as? String)?.trim() ?: return Result.Invalid
                if (!validEmail(e)) Result.Invalid else Result.One(e, safePhoto(m.opt("p") as? String)) }
            else -> Result.Invalid
        }
    }

    const val CHECK_GAP_MS = 60000L      // at most one account check per minute, always
    const val STALE_MS = 600000L         // an unreadable check keeps the last verified state for at most 10 minutes

    /** An unreadable check is "unknown": it keeps the last verified signed-in state for a short time only, then falls back to the plain Sign in button. A clear answer always wins. */
    fun next(prev: Result, incoming: Result, ageSinceVerifiedMs: Long): Result =
        if (incoming !== Result.Invalid) incoming
        else if ((prev is Result.One || prev === Result.Several) && ageSinceVerifiedMs in 0..STALE_MS) prev
        else if (prev === Result.None && ageSinceVerifiedMs < 0) Result.None   // never verified and still unreadable: keep the plain Sign in button
        else Result.Unknown

    /** Deleting cookies ends the web login, so the remembered avatar must go at once. */
    fun clearsLogin(clearFlags: Long, cookiesFlag: Long): Boolean = (clearFlags and cookiesFlag) != 0L

    /** Google's own sign-out pages: the login is known to be ending. */
    fun isSignOutPage(host: String?, path: String?): Boolean =
        host == "accounts.google.com" && path != null && (path.contains("Logout", true) || path.contains("SignOut", true))

    fun validEmail(s: String): Boolean {
        if (s.length !in 3..254) return false
        if (s.any { it.isWhitespace() || it.isISOControl() || it == '<' || it == '>' || it == '"' || it == '\'' || it == '\\' }) return false
        val at = s.indexOf('@'); return at > 0 && at == s.lastIndexOf('@') && at < s.length - 1
    }

    /** Accepts only https URLs on Google's profile-image host family; protocol-relative "//host/..." is upgraded to https. */
    fun safePhoto(p: String?): String? {
        if (p.isNullOrBlank() || p.length > 600 || p.any { it.isWhitespace() || it.isISOControl() || it == '"' || it == '\'' || it == '<' || it == '>' || it == '\\' }) return null
        val url = if (p.startsWith("//")) "https:$p" else p
        if (!url.startsWith("https://")) return null
        val rest = url.substring(8)
        val host = rest.substringBefore('/').substringBefore('?').lowercase()
        if (host.contains('@') || host.contains(':') || host.isEmpty()) return null
        val ok = host == "googleusercontent.com" || host.endsWith(".googleusercontent.com") || host.endsWith(".ggpht.com")
        return if (ok) url else null
    }

    fun initial(email: String): String = email.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
}
