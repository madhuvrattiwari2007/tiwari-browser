package com.tiwari.browser

/**
 * What happens when someone types a chrome:// (or chrome-untrusted://) address. Nothing is loaded in the engine and nothing is run.
 * Open = a TIWARI screen with the real counterpart. Crash, hang, memory-test, kill and restart addresses are NOT implemented: they get the same plain "TIWARI does not have this" notice as any other Chrome-only page, and nothing is executed.
 * Unsupported = a Chrome-only diagnostic page TIWARI does not have: a notice saying so. Only Open counts as working.
 */
object ChromeAddresses {
    sealed class Result {
        data class Open(val page: InternalPages.Page) : Result()
        data class Unsupported(val host: String) : Result()
    }
    private val open: Map<String, InternalPages.Page> = mapOf(
        "flags" to InternalPages.Page.FLAGS, "version" to InternalPages.Page.ABOUT, "credits" to InternalPages.Page.ABOUT,
        "content-settings" to InternalPages.Page.SITES, "settings" to InternalPages.Page.SETTINGS,
        "history" to InternalPages.Page.HISTORY, "downloads" to InternalPages.Page.DOWNLOADS,
        "bookmarks" to InternalPages.Page.BOOKMARKS, "chrome-urls" to InternalPages.Page.LIST,
        "dino" to InternalPages.Page.DINO, "crashes" to InternalPages.Page.CRASHES)   // crashes = the app's own tab restart log only, not an engine crash report list
    /** The chrome:// addresses that open a TIWARI page (for the list page). */
    val openHosts: List<String> get() = open.keys.sorted()
    /** The host part of a chrome:// address, or null when the input is not one. */
    fun hostOf(input: String): String? {
        val t = input.trim().lowercase()
        val rest = when { t.startsWith("chrome://") -> t.removePrefix("chrome://"); t.startsWith("chrome-untrusted://") -> t.removePrefix("chrome-untrusted://"); else -> return null }
        val h = rest.takeWhile { it != '/' && it != '?' && it != '#' }
        return h.takeIf { it.isNotEmpty() && it.all { c -> c.isLetterOrDigit() || c == '-' } }
    }
    fun resolve(input: String): Result? {
        val h = hostOf(input) ?: return null
        val untrusted = input.trim().lowercase().startsWith("chrome-untrusted://")
        return when { !untrusted && h in open -> Result.Open(open.getValue(h)); else -> Result.Unsupported(h) }
    }
}
