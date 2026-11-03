package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class FailGuardTest {
    private val U = "https://blocked.example/p"
    @Test fun errorAfterLocationRemovesTheEntryJustAdded() {
        val g = FailGuard(); assertTrue(g.allowAdd(U, 1000)); assertEquals(1000L, g.onError(U, 1400))
        assertNull(g.onError(U, 1500))                       // nothing left to remove
    }
    @Test fun errorBeforeLocationStopsTheAdd() {
        val g = FailGuard(); assertNull(g.onError(U, 1000)); assertFalse(g.allowAdd(U, 1200))
    }
    @Test fun otherAddressesAndLaterVisitsAreUnaffected() {
        val g = FailGuard(); g.onError(U, 1000)
        assertTrue(g.allowAdd("https://ok.example/", 1100)); assertTrue(g.allowAdd(U, 1000 + FailGuard.WINDOW_MS + 1))
    }
    @Test fun errorForAnotherAddressDoesNotRemoveThisEntry() {
        val g = FailGuard(); g.allowAdd("https://ok.example/", 1000); assertNull(g.onError(U, 1100)); assertTrue(g.allowAdd("https://ok2.example/", 1200))
    }
    @Test fun oldEntryIsNotRemoved() { val g = FailGuard(); g.allowAdd(U, 1000); assertNull(g.onError(U, 1000 + FailGuard.WINDOW_MS + 5)) }
    @Test fun nullUriIsHarmless() { val g = FailGuard(); g.allowAdd(U, 1); assertNull(g.onError(null, 2)); assertTrue(g.allowAdd(U, 3)) }
}
