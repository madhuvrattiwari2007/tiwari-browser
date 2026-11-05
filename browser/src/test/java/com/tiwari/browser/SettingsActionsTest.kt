package com.tiwari.browser

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** Remaining literal settings keys (access.*, autofill.*, notif.sys, sites.*): each key writes the
 *  real preference it names (round-tripped through the Cfg getters the app itself reads), choices
 *  reject out-of-range input, and system-settings buttons fire the right intents. Host-only. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class SettingsActionsTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private val pr get() = c.getSharedPreferences("tiwari", 0)
    private fun act(p: InternalPages.Page, k: String, v: String = "") = InternalDocs.act(c, p, k, v)
    private val saved = HashMap<String, Any?>()

    @Before fun setUp() {
        L.ctx = c
        listOf("textScale", "autoFont", "forceZoom", "doubleTapZoom", "inputAutoZoom", "autofill", "jsOn", "autoplay").forEach { k ->
            saved[k] = pr.all[k]
        }
    }
    @After fun tearDown() {
        InternalDocs.clearDraft()
        val e = pr.edit(); saved.forEach { (k, v) -> when (v) { null -> e.remove(k); is Boolean -> e.putBoolean(k, v); is Int -> e.putInt(k, v); is String -> e.putString(k, v) } }; e.apply()
    }

    @Test fun textScaleChoiceWritesTheNamedScale() {
        val target = Cfg.textScales.first { it != Cfg.textScale(c) }
        assertTrue(act(InternalPages.Page.ACCESS, "access.scale", Cfg.textScales.indexOf(target).toString()))
        assertEquals(target, Cfg.textScale(c))
    }

    @Test fun textScaleRejectsOutOfRangeChoice() {
        val before = Cfg.textScale(c)
        assertTrue(act(InternalPages.Page.ACCESS, "access.scale", "99"))
        assertEquals(before, Cfg.textScale(c))
    }

    @Test fun accessTogglesRoundTrip() {
        assertTrue(act(InternalPages.Page.ACCESS, "access.autofont", "1")); assertTrue(Cfg.autoFont(c))
        assertTrue(act(InternalPages.Page.ACCESS, "access.autofont", "0")); assertFalse(Cfg.autoFont(c))
        assertTrue(act(InternalPages.Page.ACCESS, "access.zoom", "1")); assertTrue(Cfg.forceZoom(c))
        assertTrue(act(InternalPages.Page.ACCESS, "access.dtz", "1")); assertTrue(Cfg.doubleTapZoom(c))
        assertTrue(act(InternalPages.Page.ACCESS, "access.inzoom", "1")); assertFalse(Cfg.inputAutoZoom(c))   // inverted: stop-input-zoom on = autozoom off
        assertTrue(act(InternalPages.Page.ACCESS, "access.inzoom", "0")); assertTrue(Cfg.inputAutoZoom(c))
    }

    @Test fun autofillToggleRoundTrips() {
        assertTrue(act(InternalPages.Page.AUTOFILL, "autofill.on", "0")); assertFalse(Cfg.autofill(c))
        assertTrue(act(InternalPages.Page.AUTOFILL, "autofill.on", "1")); assertTrue(Cfg.autofill(c))
    }

    @Test fun autofillServiceButtonOpensTheSystemPicker() {
        assertTrue(act(InternalPages.Page.AUTOFILL, "autofill.svc"))
        assertEquals(android.provider.Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE, shadowOf(c as Application).nextStartedActivity?.action)
    }

    @Test fun notificationButtonOpensThisAppsSystemSettings() {
        assertTrue(act(InternalPages.Page.NOTIF, "notif.sys"))
        val i = shadowOf(c as Application).nextStartedActivity
        assertEquals(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS, i?.action)
        assertEquals(c.packageName, i?.getStringExtra(android.provider.Settings.EXTRA_APP_PACKAGE))
    }

    @Test fun sitesJsToggleRoundTrips() {
        assertTrue(act(InternalPages.Page.SITES, "sites.js", "0")); assertFalse(Cfg.jsOn(c))
        assertTrue(act(InternalPages.Page.SITES, "sites.js", "1")); assertTrue(Cfg.jsOn(c))
    }

    @Test fun sitesAutoplayChoiceWritesAValidIdAndRejectsBadIndex() {
        assertTrue(act(InternalPages.Page.SITES, "sites.autoplay", "2"))
        assertEquals(Autoplay.IDS[2], pr.getString("autoplay", null))
        assertTrue(act(InternalPages.Page.SITES, "sites.autoplay", "9"))
        assertEquals(Autoplay.IDS[2], pr.getString("autoplay", null))
    }
}
