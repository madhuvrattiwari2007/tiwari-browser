package com.tiwari.browser

/** Location is blocked for every page unless the user picks "Use location on this site" in the page menu. That opens a 60 s window for that ONE tab and ONE origin (scheme + host + port); memory only. The caller also ends it on any page start in that tab and when the tab closes. Pure logic, times in one monotonic clock. */
object LocGate {
    const val WINDOW_MS = 60_000L
    /** "scheme://host:port" for http and https addresses only (default ports filled in, host lower case). Null for anything else, including opaque or unparsable origins. */
    fun origin(url: String?): String? {
        if (url.isNullOrEmpty()) return null
        return try {
            val u = java.net.URI(url.trim()); val sch = u.scheme?.lowercase() ?: return null
            if (sch != "http" && sch != "https") return null
            val h = u.host?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
            val port = if (u.port >= 0) u.port else if (sch == "https") 443 else 80
            "$sch://$h:$port"
        } catch (e: Exception) { null }
    }
    /** Open only when the granted origin, the page's top-level origin and the asking origin are all the same non-null origin, inside the window. */
    fun open(grantOrigin: String?, grantUntil: Long, topOrigin: String?, requestOrigin: String?, now: Long): Boolean =
        !grantOrigin.isNullOrEmpty() && grantOrigin == topOrigin && grantOrigin == requestOrigin && now < grantUntil && grantUntil - now <= WINDOW_MS
}

/** State of the one open location window: which tab, which origin, until when. Pure and generic so the tab rules can be tested without the activity. Ended by a page start in that tab, by that tab closing, or by time. */
class LocWindow<T : Any> {
    private var tab: T? = null
    private var origin: String? = null
    private var until = 0L
    fun grant(t: T, url: String?, now: Long): Boolean { val o = LocGate.origin(url) ?: return false; tab = t; origin = o; until = now + LocGate.WINDOW_MS; return true }
    fun onPageStart(t: T) { if (tab === t) clear() }
    fun clear() { tab = null; origin = null; until = 0L }
    /** [asking] is the tab whose session made the request; [open] are the tabs that still exist; [topUrl] is that tab's current address. */
    fun allows(asking: T?, open: Collection<T>, topUrl: String?, requestOrigin: String?, now: Long): Boolean {
        val t = tab ?: return false
        return asking === t && open.any { it === t } && LocGate.open(origin, until, LocGate.origin(topUrl), requestOrigin, now)
    }
}
