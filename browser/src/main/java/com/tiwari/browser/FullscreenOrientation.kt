package com.tiwari.browser

import android.content.pm.ActivityInfo

/** Orientation while a page video is fullscreen. Entering fullscreen turns the screen to landscape (either landscape side, following the sensor) unless the page already asked for an orientation itself. Leaving fullscreen goes back to what was set before. Pure logic so it can be tested without a phone. */
class FullscreenOrientation(private val read: () -> Int, private val write: (Int) -> Unit) {
    private var before: Int? = null
    private var pageLocked = false
    val active get() = before != null
    fun enter() {
        if (before != null) return
        before = read()
        if (!pageLocked) write(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
    }
    /** The page asked for an orientation (screen.orientation.lock): its request wins over the default. */
    fun pageLock(o: Int) { pageLocked = true; write(o) }
    fun pageUnlock() { pageLocked = false; write(if (before != null) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) }
    fun exit() { val b = before ?: return; before = null; pageLocked = false; write(b) }
}
