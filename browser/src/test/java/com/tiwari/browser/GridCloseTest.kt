package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

/** Pins the tab-grid close wiring decision: after a card is closed (swipe or X, same path), the grid must DISMISS when no tab of the shown kind remains - so the tab closeTab switched to (last-used normal tab after the last private tab closes) is actually revealed instead of an empty grid staying on screen. */
class GridCloseTest {
    @Test fun lastPrivateClosed_gridMustDismiss() {
        assertTrue(gridEmptyAfterClose(listOf(false, false), true))
    }
    @Test fun otherPrivateRemain_gridStays() {
        assertFalse(gridEmptyAfterClose(listOf(false, true), true))
    }
    @Test fun lastNormalClosed_gridMustDismiss() {
        assertTrue(gridEmptyAfterClose(listOf(true), false))
    }
    @Test fun otherNormalRemain_gridStays() {
        assertFalse(gridEmptyAfterClose(listOf(false, true), false))
    }
    @Test fun emptyKindAlwaysDismisses() {
        assertTrue(gridEmptyAfterClose(emptyList(), true))
        assertTrue(gridEmptyAfterClose(emptyList(), false))
    }
    @Test fun privateSegmentHiddenWhenNoPrivateTabs() {
        assertFalse(privateSegmentVisible(0))
    }
    @Test fun privateSegmentShownOncePrivateExists() {
        assertTrue(privateSegmentVisible(1))
        assertTrue(privateSegmentVisible(4))
    }
}
