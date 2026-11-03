package com.tiwari.browser

import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CfgPrivacyTest {
    private val c: Context get() = RuntimeEnvironment.getApplication()
    @Test fun defaultsAndRoundTrip() {
        val p = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE); p.edit().clear().apply()
        assertFalse(Cfg.stripParams(c)); assertFalse(Cfg.socialBlock(c)); assertTrue(Cfg.webFonts(c))
        assertFalse(p.contains("stripParams")); assertFalse(p.contains("socialBlock")); assertFalse(p.contains("webFonts"))   // untouched phones keep engine defaults
        assertFalse(Cfg.fingerprint(c)); assertTrue(Cfg.doubleTapZoom(c)); assertTrue(Cfg.inputAutoZoom(c))
        Cfg.setFingerprint(c, true); Cfg.setDoubleTapZoom(c, false); Cfg.setInputAutoZoom(c, false)
        assertTrue(Cfg.fingerprint(c)); assertFalse(Cfg.doubleTapZoom(c)); assertFalse(Cfg.inputAutoZoom(c))
        Cfg.setStripParams(c, true); Cfg.setSocialBlock(c, true); Cfg.setWebFonts(c, false)
        assertTrue(Cfg.stripParams(c)); assertTrue(Cfg.socialBlock(c)); assertFalse(Cfg.webFonts(c))
        assertTrue(p.contains("stripParams") && p.contains("socialBlock") && p.contains("webFonts"))
    }
    /** The bundled engine (GeckoView 158) really exposes the exact calls Cfg.apply makes, with boolean arguments. */
    @Test fun engineBindingsExist() {
        val cb = org.mozilla.geckoview.ContentBlocking.Settings::class.java
        for (n in listOf("setQueryParameterStrippingEnabled", "setQueryParameterStrippingPrivateBrowsingEnabled", "setStrictSocialTrackingProtection"))
            assertNotNull(n, cb.getMethod(n, Boolean::class.javaPrimitiveType))
        for (n in listOf("setWebFontsEnabled", "setFingerprintingProtection", "setFingerprintingProtectionPrivateBrowsing", "setDoubleTapZoomingEnabled", "setInputAutoZoomEnabled"))
            assertNotNull(n, org.mozilla.geckoview.GeckoRuntimeSettings::class.java.getMethod(n, Boolean::class.javaPrimitiveType))
    }
}
