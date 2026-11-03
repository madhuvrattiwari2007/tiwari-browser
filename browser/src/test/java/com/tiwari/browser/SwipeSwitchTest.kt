package com.tiwari.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Top-bar fling filter and the private-mode "back to normal" target. */
class SwipeSwitchTest {
    private val minD = 48; private val minV = 600
    @Test fun cleanHorizontalFlingPasses() {
        assertTrue(swipeSwitchOk(dx = 200f, dy = 20f, vx = 1500f, minDistPx = minD, minVelPx = minV))
        assertTrue(swipeSwitchOk(dx = -200f, dy = -10f, vx = -900f, minDistPx = minD, minVelPx = minV))
    }
    @Test fun slowDragDoesNotSwitch() {
        assertFalse(swipeSwitchOk(dx = 300f, dy = 10f, vx = 500f, minDistPx = minD, minVelPx = minV))
    }
    @Test fun shortFlingDoesNotSwitch() {
        assertFalse(swipeSwitchOk(dx = 30f, dy = 5f, vx = 2000f, minDistPx = minD, minVelPx = minV))
    }
    @Test fun mostlyVerticalFlingDoesNotSwitch() {
        assertFalse(swipeSwitchOk(dx = 100f, dy = 80f, vx = 1500f, minDistPx = minD, minVelPx = minV))
    }
    @Test fun returnToNormalPrefersLastActiveNormal() {
        // N0, N1, N2 open; he last used N1 before private
        assertEquals(1, pickReturnNormal(privs = listOf(false, false, false, true), lastNormalIndex = 1))
    }
    @Test fun returnToNormalFallsToLatestCreatedWhenUnknownOrStale() {
        assertEquals(2, pickReturnNormal(privs = listOf(false, false, false, true), lastNormalIndex = -1))
        assertEquals(2, pickReturnNormal(privs = listOf(false, false, false, true), lastNormalIndex = 9))
    }
    @Test fun returnToNormalSkipsAPrivateReference() {
        // lastNormalTab must never point at a private tab even if state got crossed
        assertEquals(1, pickReturnNormal(privs = listOf(false, false, true), lastNormalIndex = 2))
    }
    @Test fun returnToNormalWithNoNormalsIsMinusOne() {
        assertEquals(-1, pickReturnNormal(privs = listOf(true, true), lastNormalIndex = -1))
    }
}
