package com.tiwari.browser

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real SettingsActivity pages drawn offline (not a phone). */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderFlagsEn { @Test fun flags() = RenderSettings.shotPage("flags", "flags_en"); @Test fun sites() = RenderSettings.shotPage("sites", "sites_en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi")
class RenderFlagsTa { @Test fun flags() = RenderSettings.shotPage("flags", "flags_ta"); @Test fun sites() = RenderSettings.shotPage("sites", "sites_ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-night-xxhdpi")
class RenderFlagsHiDark { @Test fun flags() = RenderSettings.shotPage("flags", "flags_hi_dark") }
