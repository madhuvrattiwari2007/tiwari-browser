package com.tiwari.browser
import org.junit.Assert.*
import org.junit.Test

class MuteCtlTest {
    @Test fun pendingThenAppliedWhenMediaStarts() {
        val tab = Any(); val calls = ArrayList<Boolean>()
        assertEquals(MuteCtl.Result.MUTE_PENDING, MuteCtl.toggle(tab)); assertTrue(MuteCtl.isMuted(tab)); assertTrue(calls.isEmpty())
        MuteCtl.activatedWith(tab) { calls.add(it) }; assertEquals(listOf(true), calls)   // applied the moment the tab reports media
        MuteCtl.deactivated(tab); MuteCtl.activatedWith(tab) { calls.add(it) }; assertEquals(listOf(true, true), calls)   // and again for a new media session
    }
    @Test fun mutedNowWhenMediaActive_andUnmute() {
        val tab = Any(); val calls = ArrayList<Boolean>(); MuteCtl.activatedWith(tab) { calls.add(it) }
        assertEquals(MuteCtl.Result.MUTED_NOW, MuteCtl.toggle(tab)); assertEquals(listOf(true), calls)
        assertEquals(MuteCtl.Result.UNMUTED, MuteCtl.toggle(tab)); assertEquals(listOf(true, false), calls); assertFalse(MuteCtl.isMuted(tab))
    }
    @Test fun tabsAreIndependentAndForgetClears() {
        val a = Any(); val b = Any(); val cb = ArrayList<Boolean>()
        MuteCtl.toggle(a); MuteCtl.activatedWith(b) { cb.add(it) }; assertTrue(cb.isEmpty()); assertFalse(MuteCtl.isMuted(b))
        MuteCtl.forget(a); assertFalse(MuteCtl.isMuted(a))
    }
    @Test fun engineFailureIsReportedAsPending() {
        val tab = Any(); MuteCtl.activatedWith(tab) { throw IllegalStateException("x") }
        assertEquals(MuteCtl.Result.MUTE_PENDING, MuteCtl.toggle(tab)); assertTrue(MuteCtl.isMuted(tab))
    }
}
