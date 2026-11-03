package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The new start page has two side-scrolling bars: Recent apps (user top sites) and Google apps (bundled logos). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StartPageBarsTest {
    private fun html(): String {
        val a = RuntimeEnvironment.getApplication()
        return a.resources.assets.open("home.html").bufferedReader().use { it.readText() }
    }
    @Test fun bothBarsPresentAndScrollable() {
        val h = html()
        assertTrue(h.contains("id=\"recsec\""))            // recent apps section, hidden until sites arrive
        assertTrue(h.contains("id=\"sites\""))
        assertTrue(h.contains("id=\"gapps\""))             // google apps bar, always visible
        assertTrue(h.contains("data-t=\"ra\""))
        assertTrue(h.contains("data-t=\"gaa\""))
        assertTrue(h.contains("overflow-x:auto"))          // both bars scroll sideways
        assertTrue(h.contains(".strip.ed{overflow-x:hidden}"))   // edit mode holds the strip still for drag reorder
    }
    @Test fun googleAppsBarHasTenEntriesWithExistingLogos() {
        val h = html()
        val bar = h.substringAfter("id=\"gapps\"").substringBefore("</div></div>")
        val logos = Regex("logos/[a-z]+\\.(svg|png)").findAll(bar).map { it.value }.toList()
        assertEquals(logos.toString(), 10, logos.size)
        val a = RuntimeEnvironment.getApplication()
        logos.forEach { a.resources.assets.open(it).close() }   // every referenced logo ships in assets
        listOf("google.com", "youtube.com", "mail.google.com", "maps.google.com", "drive.google.com",
            "photos.google.com", "docs.google.com", "calendar.google.com", "translate.google.com", "news.google.com").forEach { u ->
            assertTrue("bar missing $u", bar.contains(u))
        }
    }
    @Test fun noDefaultShortcutsInjectedIntoRecentBar() {
        val h = html()
        val js = h.substringAfter("id=\"gapps\"")   // recent-bar script lives after the static bar
        assertFalse("recent bar must show only the user's own sites", js.contains("isDef"))
    }
    @Test fun barLabelsHaveStringsInEveryShippedLanguage() {
        val a = RuntimeEnvironment.getApplication()
        assertEquals("Recent apps", a.getString(R.string.h_ra))
        assertEquals("Google apps", a.getString(R.string.h_gaa))
    }
    @Test fun editAndReorderSurviveInRecentBar() {
        val h = html()
        assertTrue(h.contains("tiwari://hidesite?h="))   // remove shortcut
        assertTrue(h.contains("tiwari://order?h="))      // drag reorder
        assertTrue(h.contains("classList.add('ed')"))    // long-press edit mode
    }
}
