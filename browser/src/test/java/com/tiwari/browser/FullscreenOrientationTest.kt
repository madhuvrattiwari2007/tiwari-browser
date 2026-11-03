package com.tiwari.browser

import android.content.pm.ActivityInfo.*
import org.junit.Assert.*
import org.junit.Test

class FullscreenOrientationTest {
    private var cur = SCREEN_ORIENTATION_UNSPECIFIED
    private fun f() = FullscreenOrientation({ cur }, { cur = it })
    @Test fun fullscreenGoesLandscapeAndExitRestores() { val f = f(); f.enter(); assertEquals(SCREEN_ORIENTATION_SENSOR_LANDSCAPE, cur); f.exit(); assertEquals(SCREEN_ORIENTATION_UNSPECIFIED, cur) }
    @Test fun exitRestoresAnEarlierExplicitSetting() { cur = SCREEN_ORIENTATION_PORTRAIT; val f = f(); f.enter(); f.exit(); assertEquals(SCREEN_ORIENTATION_PORTRAIT, cur) }
    @Test fun pageLockAfterEnterWinsAndExitStillRestores() { val f = f(); f.enter(); f.pageLock(SCREEN_ORIENTATION_PORTRAIT); assertEquals(SCREEN_ORIENTATION_PORTRAIT, cur); f.exit(); assertEquals(SCREEN_ORIENTATION_UNSPECIFIED, cur) }
    @Test fun pageLockBeforeEnterIsNotOverridden() { val f = f(); f.pageLock(SCREEN_ORIENTATION_PORTRAIT); f.enter(); assertEquals(SCREEN_ORIENTATION_PORTRAIT, cur); f.exit(); assertEquals(SCREEN_ORIENTATION_PORTRAIT, cur) }
    @Test fun unlockInsideFullscreenFallsBackToLandscape() { val f = f(); f.enter(); f.pageLock(SCREEN_ORIENTATION_PORTRAIT); f.pageUnlock(); assertEquals(SCREEN_ORIENTATION_SENSOR_LANDSCAPE, cur) }
    @Test fun exitWithoutEnterDoesNothing() { cur = SCREEN_ORIENTATION_PORTRAIT; f().exit(); assertEquals(SCREEN_ORIENTATION_PORTRAIT, cur) }
}
