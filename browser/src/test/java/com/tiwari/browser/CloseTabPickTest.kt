package com.tiwari.browser

import org.junit.Assert.assertEquals
import org.junit.Test

/** The tab to land on after closing the current one: only the LAST private tab's close jumps to the normal tab last shown; other private closes stay in private. */
class CloseTabPickTest {
    @Test fun closingPrivateWhileOthersRemainStaysPrivate() {
        // remaining: N, N, P  -> land on the remaining private, not the normal created just before
        assertEquals(2, pickAfterClose(privs = listOf(false, false, true), closedIndex = 2, closedPriv = true, lastNormalIndex = 1))
    }
    @Test fun closingLastPrivateLandsOnLastActiveNormal() {
        // remaining: N0, N1, N2; he was using N1 before going private
        assertEquals(1, pickAfterClose(privs = listOf(false, false, false), closedIndex = 3, closedPriv = true, lastNormalIndex = 1))
    }
    @Test fun closingLastPrivateWithUnknownLastNormalFallsToLatestNormal() {
        assertEquals(2, pickAfterClose(privs = listOf(false, false, false), closedIndex = 3, closedPriv = true, lastNormalIndex = -1))
    }
    @Test fun staleLastNormalIndexFallsToLatestNormal() {
        // last-normal reference outlived its tab (restored session, tab closed since)
        assertEquals(1, pickAfterClose(privs = listOf(false, false), closedIndex = 2, closedPriv = true, lastNormalIndex = 9))
    }
    @Test fun closingNormalKeepsPreviouslyCreatedRule() {
        assertEquals(1, pickAfterClose(privs = listOf(false, true), closedIndex = 2, closedPriv = false, lastNormalIndex = -1))
        assertEquals(0, pickAfterClose(privs = listOf(false, false), closedIndex = 0, closedPriv = false, lastNormalIndex = 0))
    }
    @Test fun closeAllPrivateSequenceEndsOnLastActiveNormal() {
        // N0 P1 P2 P3, cur = P1; confirm-close-all removes every private in creation order, closeTab logic each time
        val privs = mutableListOf(false, true, true, true)
        var cur = 1   // index of cur within privs
        val lastNormal = 0
        while (privs.any { it }) {
            val closedIndex = privs.indexOf(true)   // creation order
            privs.removeAt(closedIndex)
            if (privs.isEmpty()) break   // caller opens a blank normal tab
            if (closedIndex == cur) cur = pickAfterClose(privs, closedIndex, true, lastNormal)
            else if (closedIndex < cur) cur--
        }
        assertEquals(0, cur)   // lands on N0, the normal he last used
    }
}
