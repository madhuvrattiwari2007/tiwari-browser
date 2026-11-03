package com.tiwari.browser

import android.app.Activity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class DialogBgDarkTest {
    private fun act(theme: Int) = Robolectric.buildActivity(Activity::class.java).setup().get().also { it.setTheme(theme) }
    @Test fun lightSurfaceIsNotDark() = assertFalse(Look.dialogBgDark(act(androidx.appcompat.R.style.Theme_AppCompat_Light)))
    @Test fun darkSurfaceIsDark() = assertTrue(Look.dialogBgDark(act(androidx.appcompat.R.style.Theme_AppCompat)))
}
