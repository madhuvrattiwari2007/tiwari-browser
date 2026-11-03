package com.tiwari.browser

import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Real SharedPreferences round trip: switching a row off persists, Reset all really restores every row. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class FlagsPrefsTest {
    @Test fun offThenResetRestoresAll() {
        val c: Context = RuntimeEnvironment.getApplication()
        Flags.ALL.forEach { assertTrue(Flags.on(c, it)) }
        Flags.setPref(c, Flags.READER, false); Flags.setPref(c, Flags.BLOCK, false)
        assertFalse(Flags.on(c, Flags.READER)); assertFalse(Flags.on(c, Flags.BLOCK)); assertTrue(Flags.on(c, Flags.SHOT))
        Flags.setPref(c, Flags.BLOCK, true); assertTrue(Flags.on(c, Flags.BLOCK))
        Flags.setPref(c, Flags.ALOUD, false); Flags.resetPref(c)
        Flags.ALL.forEach { assertTrue(it, Flags.on(c, it)) }
        assertFalse(c.getSharedPreferences("tiwari", Context.MODE_PRIVATE).all.keys.any { it.startsWith("xf_") })
    }
}
