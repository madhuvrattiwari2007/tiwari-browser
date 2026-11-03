package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class StartPageStyleTest {
    @Test fun startPagePredicateCoversBothFilesAndHashes() {
        assertTrue(isStartPageUrl("resource://android/assets/home.html"))
        assertTrue(isStartPageUrl("resource://android/assets/home.html#d=1&t=x"))
        assertTrue(isStartPageUrl("resource://android/assets/home_old.html#d=0"))
        assertFalse(isStartPageUrl("resource://android/assets/home_private.html#t=x"))
        assertFalse(isStartPageUrl("https://example.com/home.html"))
        assertFalse(isStartPageUrl(null))
        assertFalse(isStartPageUrl(""))
    }
    @Test fun privateStartPagePredicateIsSeparate() {
        assertTrue(isPrivStartUrl("resource://android/assets/home_private.html#t=x"))
        assertFalse(isPrivStartUrl("resource://android/assets/home.html"))
        assertFalse(isPrivStartUrl(null))
    }
    @Test fun styleChoicePicksAssetFile() {
        assertEquals("home.html", startPageFile(""))
        assertEquals("home_old.html", startPageFile("old"))
        assertEquals("home.html", startPageFile("anything-else"))   // unknown stored values fall back to the new page
    }
    @Test fun stylePersistsRoundTrip() {
        val c = RuntimeEnvironment.getApplication()
        Cfg.setHomeStyle(c, "old")
        assertEquals("old", Cfg.homeStyle(c))
        assertEquals("home_old.html", startPageFile(Cfg.homeStyle(c)))
        Cfg.setHomeStyle(c, "")
        assertEquals("", Cfg.homeStyle(c))
        assertEquals("home.html", startPageFile(Cfg.homeStyle(c)))
    }
    @Test fun styleMatchPicksOnlyChosenFile() {
        assertTrue(startPageMatchesStyle("resource://android/assets/home.html#d=1", ""))
        assertFalse(startPageMatchesStyle("resource://android/assets/home_old.html#d=1", ""))
        assertTrue(startPageMatchesStyle("resource://android/assets/home_old.html#d=0", "old"))
        assertFalse(startPageMatchesStyle("resource://android/assets/home.html", "old"))
        assertFalse(startPageMatchesStyle(null, "old"))
    }
}
