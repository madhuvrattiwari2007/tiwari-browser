package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

/** Pins the background-restart rule from the user's 12:35 screenshot: a dead session is reopened NOW only when its tab is on screen AND the app is visible. Reopening while the app is behind other apps fed the kill-reopen loop and pushed "Tab restarted" toasts over WhatsApp. */
class RestartDeferTest {
    @Test fun currentTabForeground_reopensNow() { assertTrue(reopenNow(true, true)) }
    @Test fun currentTabBackgroundApp_defers() { assertFalse(reopenNow(true, false)) }
    @Test fun backgroundTabForegroundApp_defers() { assertFalse(reopenNow(false, true)) }
    @Test fun backgroundTabBackgroundApp_defers() { assertFalse(reopenNow(false, false)) }
}
