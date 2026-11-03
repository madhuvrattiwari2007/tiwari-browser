package com.tiwari.browser

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** FIXTURE: real SettingsActivity Browsing page offline in Robolectric (360dp). Not the phone. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h1400dp-xxhdpi") class RenderMediaRowEn { @Test fun go() = RenderSettings.shotPage("browsing", "media_browsing_en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h1400dp-xxhdpi") class RenderMediaRowTa { @Test fun go() = RenderSettings.shotPage("browsing", "media_browsing_ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h1400dp-xxhdpi") class RenderMediaRowMl { @Test fun go() = RenderSettings.shotPage("browsing", "media_browsing_ml") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderHomeBgEn { @Test fun go() = RenderSettings.shotPage("home", "homebg_en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderHomeBgTa { @Test fun go() = RenderSettings.shotPage("home", "homebg_ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderHomeBgMl { @Test fun go() = RenderSettings.shotPage("home", "homebg_ml") }
