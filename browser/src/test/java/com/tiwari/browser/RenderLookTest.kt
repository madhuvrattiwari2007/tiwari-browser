package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class LookEn {
    private val ctx get() = org.robolectric.RuntimeEnvironment.getApplication()
    @Test fun defaultsToFreshAndKeepsClassic() {
        assertTrue(Look.fresh(ctx)); assertEquals("fresh", Look.choice(ctx))
        Look.set(ctx, "classic"); assertFalse(Look.fresh(ctx)); assertEquals(16, Look.radiusDp(ctx)); assertEquals(60, Look.rowMinDp(ctx))
        assertEquals(0xFFF6F7FB.toInt(), Look.screenBg(ctx, false)); assertEquals(0xFF262626.toInt(), Look.cardBg(ctx, true))
        Look.set(ctx, "fresh"); assertEquals(22, Look.radiusDp(ctx)); assertEquals(64, Look.rowMinDp(ctx))
        Look.set(ctx, "junk"); assertTrue(Look.fresh(ctx))
    }
    @Test fun shots() {
        for (l in listOf("fresh", "classic")) {
            Look.set(ctx, l)
            RenderSettings.shotPage("appearance", "look_${l}_appearance")
            RenderSettings.shotMain("en", 0, "look_${l}_main")
            RenderHistory.run("look_$l")
        }
        Look.set(ctx, "fresh")
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class LookHi {
    @Test fun shots() {
        RenderSettings.shotPage("appearance", "look_fresh_appearance_hi")
        RenderHistory.run("look_fresh_hi")
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-night-xxhdpi")
class LookDark {
    @Test fun shots() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        for (l in listOf("fresh", "classic")) {
            Look.set(ctx, l)
            RenderSettings.shotMain("en", 0, "dark_${l}_main")
            RenderHistory.run("dark_$l")
        }
        Look.set(ctx, "fresh")
    }
}
