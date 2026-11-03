package com.tiwari.browser

/**
 * Counts what the engine's own content blocking reports for the page now showing in one tab. Starts again from 0 when a new page load starts.
 * Counts only blocking events that carry a tracking (anti-tracking) or cookie category. Safe Browsing events are not tracker blocks and are not counted.
 * Blocks by uBlock Origin are not reported by the engine and are never included. The number is for information only.
 */
class BlockCounter {
    @Volatile var count = 0; private set
    fun onPageStart() { count = 0 }
    @Synchronized fun onEvent(antiTrackingCategory: Int, cookieCategory: Int, blocking: Boolean) {
        if (blocking && (antiTrackingCategory != 0 || cookieCategory != 0)) count++
    }
}
