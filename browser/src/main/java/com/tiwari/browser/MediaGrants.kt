package com.tiwari.browser

/** Camera / microphone choices the user made with "Allow" for one tab on one site (scheme + host + port). They stop the same site asking again and again while the user stays on it. Memory only: never stored, never shared with another tab, and dropped when the tab closes or moves to another site. Only the kinds the user allowed are covered (allowing the microphone does not cover the camera). Frames from other origins are never covered. Pure logic. */
class MediaGrants<T : Any> {
    private inner class G(val tab: T, val origin: String, val kinds: MutableSet<String>)
    private val list = mutableListOf<G>()
    fun grant(t: T, topUrl: String?, kinds: Set<String>): Boolean {
        val o = LocGate.origin(topUrl) ?: return false
        if (kinds.isEmpty()) return false
        val g = list.firstOrNull { it.tab === t }
        if (g != null && g.origin == o) g.kinds.addAll(kinds) else { list.removeAll { it.tab === t }; list.add(G(t, o, kinds.toMutableSet())) }
        return true
    }
    fun allows(asking: T?, open: Collection<T>, topUrl: String?, requestOrigin: String?, kinds: Set<String>): Boolean {
        if (asking == null || kinds.isEmpty() || open.none { it === asking }) return false
        val g = list.firstOrNull { it.tab === asking } ?: return false
        val top = LocGate.origin(topUrl)
        if (top == null || top != g.origin) { list.remove(g); return false }
        return requestOrigin == g.origin && g.kinds.containsAll(kinds)
    }
    fun onTabClosed(t: T) { list.removeAll { it.tab === t } }
    fun clear() = list.clear()
}
