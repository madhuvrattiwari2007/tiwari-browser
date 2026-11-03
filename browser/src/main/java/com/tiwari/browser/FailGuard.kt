package com.tiwari.browser

/**
 * A load that the engine reports as failed or blocked must not stay in history as a visited page. The engine may report the new address before or after the error,
 * so both orders are handled: the address is remembered when it is added, and an error for that address either removes that entry or stops it being added.
 * Per tab, normal tabs only. Times are passed in so the rules can be tested.
 */
class FailGuard {
    private var failUrl: String? = null; private var failAt = 0L
    private var histUrl: String? = null; private var histAt = 0L
    companion object { const val WINDOW_MS = 15_000L }

    /** Called before history is added for [url]. False = the engine already reported this address as failed/blocked, so do not add it. */
    @Synchronized fun allowAdd(url: String, now: Long): Boolean {
        if (failUrl == url && now - failAt in 0..WINDOW_MS) return false
        histUrl = url; histAt = now; return true
    }
    /** Called when the engine reports an error for [uri]. Returns the time to match for removing the entry that was just added for it, or null if nothing was added. */
    @Synchronized fun onError(uri: String?, now: Long): Long? {
        failUrl = uri; failAt = now
        val h = histUrl
        if (uri != null && h == uri && now - histAt in 0..WINDOW_MS) { val t = histAt; histUrl = null; return t }
        return null
    }
    /** A page finished loading fine: forget the failure so a successful retry is recorded. */
    @Synchronized fun onSuccess() { failUrl = null }
}
