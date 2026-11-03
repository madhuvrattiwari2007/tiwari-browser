package com.tiwari.browser

/** Recently closed normal tabs, kept in memory only for this app session (never written to disk). Private tabs are never recorded. */
object ClosedTabs {
    const val MAX = 10
    /** Process-lifetime state, gone when the app process ends. Cleared by every delete-history / delete-browsing-data action. */
    @Volatile var current: List<Entry> = emptyList()
    fun clear() { current = emptyList() }
    data class Entry(val title: String, val url: String)

    /** Newest first. The same URL is kept once. Non-http(s) URLs are ignored. */
    fun push(list: List<Entry>, e: Entry): List<Entry> =
        if (!Bookmarks.valid(e.url)) list else (listOf(Entry(e.title.take(200), e.url)) + list.filter { it.url != e.url }).take(MAX)

    fun removeAt(list: List<Entry>, i: Int): List<Entry> = if (i in list.indices) list.filterIndexed { k, _ -> k != i } else list

    fun pop(list: List<Entry>): Pair<Entry?, List<Entry>> = if (list.isEmpty()) null to list else list.first() to list.drop(1)
}
