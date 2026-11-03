package com.tiwari.browser

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** FIXTURE: real SettingsActivity pages (Appearance, Site settings) offline in Robolectric, light/dark, indigo and rose accents. Not the phone. */
object RenderAccentSettings {
    fun go(night: Boolean) {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        for (acc in listOf("indigo", "rose")) for (pg in listOf("appearance", "sites")) {
            Look.setAccent(ctx, acc)
            RenderSettings.shotPage(pg, "acc_${if (night) "d" else "l"}_${acc}_$pg")
        }
        Look.setAccent(ctx, "indigo")
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderAccentSettingsLight { @Test fun go() = RenderAccentSettings.go(false) }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-night-xxhdpi")
class RenderAccentSettingsDark { @Test fun go() = RenderAccentSettings.go(true) }
