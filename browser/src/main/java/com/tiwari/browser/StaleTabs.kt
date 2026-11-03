package com.tiwari.browser

/** Picks normal tabs that have not been opened for a while. The pinned tabs, private tabs and the tab on screen are never picked. Times are from this run of the app only (they start again when TIWARI restarts). */
object StaleTabs {
    class Item(val lastUsed: Long, val pinned: Boolean, val priv: Boolean, val current: Boolean)
    val AGES_MS = longArrayOf(3_600_000L, 6 * 3_600_000L, 24 * 3_600_000L)
    /** Indexes of the tabs to close. A tab used exactly [ageMs] ago counts. */
    fun pick(items: List<Item>, now: Long, ageMs: Long): List<Int> =
        if (ageMs <= 0) emptyList() else items.indices.filter { val t = items[it]; !t.pinned && !t.priv && !t.current && now - t.lastUsed >= ageMs }
}
