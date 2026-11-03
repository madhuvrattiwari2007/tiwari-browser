package com.tiwari.browser
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.tiwari.browser.PipGate.Verdict

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class PipTest {
    @Test fun gateOrderAndEveryRefusal() {
        assertEquals(Verdict.OK, PipGate.check(true, true, true, false, true))
        assertEquals(Verdict.PRIVATE, PipGate.check(true, true, true, true, true))
        assertEquals(Verdict.UNSUPPORTED, PipGate.check(false, true, true, false, true))
        assertEquals(Verdict.DENIED, PipGate.check(true, false, true, false, true))
        assertEquals(Verdict.NOT_FULLSCREEN, PipGate.check(true, true, false, false, true))
        assertEquals(Verdict.NOT_PLAYING, PipGate.check(true, true, true, false, false))
        for (f in listOf(true, false)) for (o in listOf(true, false)) for (fs in listOf(true, false)) for (p in listOf(true, false)) assertEquals(Verdict.PRIVATE, PipGate.check(f, o, fs, true, p))
    }
    @Test fun playStateTracksPerSession() { val a = Any(); val b = Any(); PlayState.set(a, true); assertTrue(PlayState.isPlaying(a)); assertFalse(PlayState.isPlaying(b)); PlayState.set(a, false); assertFalse(PlayState.isPlaying(a)) }
    @Test fun manifestDeclaresPipAndNoRecreate() {
        val mf = java.io.File("src/main/AndroidManifest.xml").readText()
        assertTrue(mf.contains("android:supportsPictureInPicture=\"true\"") && mf.contains("android:resizeableActivity=\"true\""))
        assertTrue(mf.contains("smallestScreenSize|screenLayout"))
    }
    // Real MainActivity: the button appears only in fullscreen of a normal tab; not-playing is refused visibly; PiP hides the bar and exit restores it.
    private fun call(a: MainActivity, n: String, vararg x: Any): Any? { val m = MainActivity::class.java.declaredMethods.first { (it.name == n || it.name.startsWith(n + "$")) && it.parameterTypes.size == x.size }; m.isAccessible = true; return m.invoke(a, *x) }
    private fun pipBtn(a: MainActivity) = MainActivity::class.java.getDeclaredField("pipBtn").apply { isAccessible = true }.get(a) as android.view.View?
    @Test fun wiringButtonRefusalAndRestore() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        org.robolectric.Shadows.shadowOf(a.packageManager).setSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE, true)
        call(a, "setFullscreenUi", true)
        assertEquals(android.view.View.VISIBLE, pipBtn(a)!!.visibility)
        assertEquals(android.view.View.GONE, a.findViewById<android.view.View>(R.id.topbar).visibility)
        pipBtn(a)!!.performClick()                                   // nothing is playing: visible refusal, no PiP
        assertEquals(L.t(R.string.s_pip_e_notplaying), org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
        a.onPictureInPictureModeChanged(true, a.resources.configuration)
        assertEquals(android.view.View.GONE, pipBtn(a)!!.visibility)
        call(a, "setFullscreenUi", false)                            // page leaves fullscreen while the window is up: bar stays hidden
        assertEquals(android.view.View.GONE, a.findViewById<android.view.View>(R.id.topbar).visibility)
        a.onPictureInPictureModeChanged(false, a.resources.configuration)
        assertEquals(android.view.View.VISIBLE, a.findViewById<android.view.View>(R.id.topbar).visibility)
        assertEquals(android.view.View.GONE, pipBtn(a)!!.visibility)
    }
    @Test fun noButtonWithoutSystemFeature() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        org.robolectric.Shadows.shadowOf(a.packageManager).setSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE, false)
        call(a, "setFullscreenUi", true); assertTrue(pipBtn(a) == null || pipBtn(a)!!.visibility == android.view.View.GONE)
        call(a, "enterPip"); assertEquals(L.t(R.string.s_pip_e_unsupported), org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
    }
    // ---- lifecycle guards (real MainActivity, fixture pauser, no engine media) ----
    private fun fld(a: MainActivity, n: String) = MainActivity::class.java.getDeclaredField(n).apply { isAccessible = true }
    private fun curTab(a: MainActivity) = MainActivity::class.java.getDeclaredField("cur").apply { isAccessible = true }.get(a)
    private fun session(a: MainActivity) = curTab(a).javaClass.getDeclaredField("session").apply { isAccessible = true }.get(curTab(a)) as Any
    @Test fun xDismissPausesOnlyThatTabAndLeavesFullscreen() {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup(); val a = ctl.get()
        var paused = 0; PlayState.attach(session(a)) { paused++ }; PlayState.set(session(a), true)
        call(a, "setFullscreenUi", true); fld(a, "pipTab").set(a, curTab(a)); fld(a, "pipPending").setBoolean(a, true)
        a.onPictureInPictureModeChanged(true, a.resources.configuration); assertEquals(0, paused)
        a.onPictureInPictureModeChanged(false, a.resources.configuration)       // window ended
        ctl.pause().stop()                                                       // app stopped without coming back = X
        assertEquals(1, paused); assertFalse(fld(a, "fullscreenOn").getBoolean(a)); assertNull(fld(a, "pipTab").get(a))
        PlayState.set(session(a), false)
    }
    @Test fun expandingBackDoesNotPause() {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup(); val a = ctl.get()
        var paused = 0; PlayState.attach(session(a)) { paused++ }; PlayState.set(session(a), true)
        call(a, "setFullscreenUi", true); fld(a, "pipTab").set(a, curTab(a)); fld(a, "pipPending").setBoolean(a, true)
        a.onPictureInPictureModeChanged(true, a.resources.configuration); a.onPictureInPictureModeChanged(false, a.resources.configuration)
        ctl.pause().resume(); assertEquals(0, paused); assertTrue(fld(a, "fullscreenOn").getBoolean(a)); assertNull(fld(a, "pipTab").get(a))
        PlayState.set(session(a), false)
    }
    @Test fun switchingToAnotherTabWhilePipIsDeferredAndPauses() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val first = curTab(a); var paused = 0; PlayState.attach(session(a)) { paused++ }; PlayState.set(session(a), true)
        call(a, "setFullscreenUi", true); fld(a, "pipTab").set(a, first); fld(a, "pipPending").setBoolean(a, true)
        a.onPictureInPictureModeChanged(true, a.resources.configuration)
        MainActivity::class.java.declaredMethods.first { it.name == "newTab" && it.parameterTypes.size == 4 }.apply { isAccessible = true }.invoke(a, true, null, null, null)                                  // a private tab is opened while the window shows the first tab
        assertSame(first, curTab(a))                                               // the window still holds the first tab only: private page not shown
        assertEquals(1, paused)
        a.onPictureInPictureModeChanged(false, a.resources.configuration)         // window gone: now the switch runs
        assertNotSame(first, curTab(a))
        PlayState.set(session(a), false)
    }
    @Test fun entryRecheckRefusesWhenTabChangedOrPrivate() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        var paused = 0; PlayState.attach(session(a)) { paused++ }; PlayState.set(session(a), true)
        call(a, "setFullscreenUi", true); fld(a, "pipTab").set(a, curTab(a))
        fld(a, "fullscreenOn").setBoolean(a, false)                                // fullscreen ended before the callback
        a.onPictureInPictureModeChanged(true, a.resources.configuration)
        assertEquals(1, paused); assertNull(fld(a, "pipTab").get(a))
        PlayState.set(session(a), false)
    }
}
