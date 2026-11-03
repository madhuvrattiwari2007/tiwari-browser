package com.tiwari.browser

import androidx.appcompat.app.AppCompatDelegate
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Theme choice "auto" (dark 7 pm to 7 am by the clock): stored, labelled, and mapped to a fixed night mode when applied. No activity is started. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class ThemeAutoTest {
    @Test fun autoChoiceIsStoredLabelledAndApplied() {
        val app = RuntimeEnvironment.getApplication(); L.ctx = app
        Theme.set(app, "auto")
        assertEquals("auto", Theme.choice(app))
        assertEquals(L.t(R.string.s_dark_at_night), Theme.label(app))
        val mode = AppCompatDelegate.getDefaultNightMode()
        assertTrue(mode == AppCompatDelegate.MODE_NIGHT_YES || mode == AppCompatDelegate.MODE_NIGHT_NO)
        Theme.set(app, "system"); assertEquals(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, AppCompatDelegate.getDefaultNightMode())
        Theme.set(app, "light"); assertEquals(AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.getDefaultNightMode())
        Theme.set(app, "dark"); assertEquals(AppCompatDelegate.MODE_NIGHT_YES, AppCompatDelegate.getDefaultNightMode())
        Theme.set(app, "system")
    }
}
