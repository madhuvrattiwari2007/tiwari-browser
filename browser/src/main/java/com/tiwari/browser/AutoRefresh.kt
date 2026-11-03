package com.tiwari.browser

/** Reload a tab on a timer, only for the tab and site the user chose it on. Pure state: the caller supplies the time (monotonic ms) and asks [due]. A reload is due only when the tab is on screen; the setting ends when the tab leaves the chosen site (scheme + host + port) or closes. Nothing is stored. */
class AutoRefresh<T : Any> {
    private class S<T>(val tab: T, val origin: String, val everyMs: Long, var next: Long)
    private var s: S<T>? = null
    companion object {
        /** Choices in seconds; the shortest is 5 s so a page is never hammered. */
        val CHOICES = intArrayOf(5, 15, 30, 60, 300)
    }
    /** Starts (or replaces) auto refresh for [t] on its current site. False for non-web pages or a choice that is not offered. */
    fun start(t: T, url: String?, seconds: Int, now: Long): Boolean {
        val o = LocGate.origin(url) ?: return false
        if (seconds !in CHOICES) return false
        s = S(t, o, seconds * 1000L, now + seconds * 1000L); return true
    }
    fun stop() { s = null }
    fun seconds(t: T?): Int? { val x = s ?: return null; return if (t != null && x.tab === t) (x.everyMs / 1000).toInt() else null }
    fun onTabClosed(t: T) { if (s?.tab === t) s = null }
    /** True when a reload should happen now. [visible] = the chosen tab is the one on screen and the app is in front. Moving to another site cancels it for good. A late tick reloads once, not several times. */
    fun due(current: T?, open: Collection<T>, currentUrl: String?, visible: Boolean, now: Long): Boolean {
        val x = s ?: return false
        if (open.none { it === x.tab }) { s = null; return false }
        if (current !== x.tab) return false
        if (LocGate.origin(currentUrl) != x.origin) { s = null; return false }
        if (!visible || now < x.next) return false
        x.next = now + x.everyMs; return true
    }
}
