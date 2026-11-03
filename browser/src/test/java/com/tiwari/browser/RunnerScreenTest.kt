package com.tiwari.browser

import android.widget.Button
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** REAL RunnerActivity: the Jump and Pause buttons, lifecycle, and the address wiring. No engine is involved. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class RunnerScreenTest {
    private fun buttons(v: android.view.View, out: MutableList<Button> = ArrayList()): List<Button> { if (v is Button) out.add(v); if (v is android.view.ViewGroup) for (i in 0 until v.childCount) buttons(v.getChildAt(i), out); return out }
    @Test fun addressesOpenTheRunnerAndRestartLog() {
        assertEquals(ChromeAddresses.Result.Open(InternalPages.Page.DINO), ChromeAddresses.resolve("chrome://dino")); assertEquals(InternalPages.Page.DINO, InternalPages.resolve("tiwari://dino"))
        assertEquals("restarts", InternalPages.Page.CRASHES.dialog); assertEquals("aboutapp", InternalPages.Page.CRASHES.settingsPage); assertNull(InternalPages.resolve("tiwari://crashes"))
        assertTrue(InternalPages.listed.any { it.first == "tiwari://dino" })
    }
    @Test fun jumpStartsTheGameAndPauseTogglesTheLoop() {
        val c = Robolectric.buildActivity(RunnerActivity::class.java).create().start().resume(); val a = c.get(); val root = a.window.decorView
        val b = buttons(root); assertEquals(2, b.size)
        val jump = b[0]; val pause = b[1]
        assertEquals(a.getString(R.string.s_runner_jump), jump.text.toString()); assertEquals(a.getString(R.string.s_runner_pause), pause.text.toString())
        assertEquals(RunnerGame.State.READY, a.gameForTest().state)
        jump.performClick(); assertEquals(RunnerGame.State.RUNNING, a.gameForTest().state)
        pause.performClick(); assertEquals(a.getString(R.string.s_runner_resume), pause.text.toString())
        val d = a.gameForTest().dist; shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(500)); assertEquals("paused: nothing moves", d, a.gameForTest().dist, 0f)
        pause.performClick(); assertEquals(a.getString(R.string.s_runner_pause), pause.text.toString())
        c.pause(); val d2 = a.gameForTest().dist; shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(500)); assertEquals("screen left: loop stopped", d2, a.gameForTest().dist, 0f)
        c.destroy()
    }
}
object RunShots {
    fun shot(name: String, w: Int, h: Int, state: String) {
        val c = Robolectric.buildActivity(RunnerActivity::class.java).create().start(); val a = c.get(); val g = a.gameForTest()
        when (state) {
            "ready" -> {}
            "run" -> { g.jump(); repeat(40) { g.step(0.02f) } }
            "paused" -> { g.jump(); repeat(40) { g.step(0.02f) }; a.setPaused(true) }
            "over" -> { g.jump(); var n = 0; while (g.state == RunnerGame.State.RUNNING && n++ < 2000) g.step(0.02f) }
        }
        a.refresh()
        val root = a.window.decorView
        root.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY)); root.layout(0, 0, w, h)
        val b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots").mkdirs(); java.io.File("/tmp/shots/$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi")
class RenderRunnerTa { @Test fun go() { RunShots.shot("run_ta", 1080, 2400, "run"); RunShots.shot("over_ta", 1080, 2400, "over") } }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderRunnerEn { @Test fun go() { RunShots.shot("run_en", 1080, 2400, "run"); RunShots.shot("over_en", 1080, 2400, "over"); RunShots.shot("paused_en", 1080, 2400, "paused") } }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w800dp-h360dp-land-xxhdpi")
class RenderRunnerLand { @Test fun go() { RunShots.shot("land_en", 2400, 1080, "run") } }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w280dp-h480dp-xxhdpi")
class RenderRunnerNarrow { @Test fun go() { RunShots.shot("narrow_ta", 840, 1440, "over") } }
