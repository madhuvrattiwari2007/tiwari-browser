package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class BounceTest {
    private fun prefs(c: android.content.Context) = c.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE)
    @Test fun untouchedShowsEngineDefault() {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        assertFalse(Cfg.bounce(c))
        prefs(c).edit().putInt("btpEngine", 1).commit(); assertTrue(Cfg.bounce(c))
        prefs(c).edit().putInt("btpEngine", 2).commit(); assertFalse(Cfg.bounce(c))   // standby is not purging
    }
    @Test fun userChoiceWinsOverEngineCache() {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        prefs(c).edit().putInt("btpEngine", 1).commit()
        Cfg.setBounce(c, false); assertFalse(Cfg.bounce(c)); Cfg.setBounce(c, true); assertTrue(Cfg.bounce(c))
    }
}
