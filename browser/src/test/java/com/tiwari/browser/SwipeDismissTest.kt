package com.tiwari.browser

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class SwipeDismissTest {
    private class Rig(val sv: ScrollView, val card: View, var clicks: Int, var longs: Int, var dismissed: Int)

    private fun rig(): Rig {
        val act = Robolectric.buildActivity(android.app.Activity::class.java).setup().get(); val ctx: android.content.Context = act
        val card = View(ctx).apply { isClickable = true; isFocusable = true }
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        col.addView(card, LinearLayout.LayoutParams(1000, 400))
        col.addView(View(ctx), LinearLayout.LayoutParams(1000, 3000))   // makes the ScrollView scrollable
        val sv = ScrollView(ctx).apply { addView(col) }
        sv.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.EXACTLY))
        act.setContentView(sv, android.view.ViewGroup.LayoutParams(1000, 1600)); sv.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.EXACTLY)); sv.layout(0, 0, 1000, 1600)
        val r = Rig(sv, card, 0, 0, 0)
        card.setOnClickListener { r.clicks++ }
        card.setOnLongClickListener { r.longs++; true }
        SwipeDismiss.attach(card) { r.dismissed++ }
        return r
    }
    private var t0 = 0L
    private fun ev(r: Rig, a: Int, x: Float, y: Float, t: Long) = MotionEvent.obtain(t0, t0 + t, a, x, y, 0).also { r.sv.dispatchTouchEvent(it) }
    private fun drag(r: Rig, dx: Float, dy: Float, ms: Long, up: Boolean = true) {
        t0 = SystemClock.uptimeMillis()
        ev(r, MotionEvent.ACTION_DOWN, 500f, 200f, 0)
        val steps = 10
        for (i in 1..steps) ev(r, MotionEvent.ACTION_MOVE, 500f + dx * i / steps, 200f + dy * i / steps, ms * i / steps)
        if (up) ev(r, MotionEvent.ACTION_UP, 500f + dx, 200f + dy, ms)
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
    }

    @Test fun thresholdLogic() {
        assertTrue(SwipeDismiss.shouldDismiss(500f, 0f, 1000f, 800f))
        assertTrue(SwipeDismiss.shouldDismiss(-500f, 0f, 1000f, 800f))
        assertFalse(SwipeDismiss.shouldDismiss(300f, 0f, 1000f, 800f))
        assertTrue(SwipeDismiss.shouldDismiss(200f, 2000f, 1000f, 800f))      // quick flick right
        assertFalse(SwipeDismiss.shouldDismiss(200f, -2000f, 1000f, 800f))    // flick opposite way: not a dismiss
        assertFalse(SwipeDismiss.shouldDismiss(50f, 5000f, 1000f, 800f))      // tiny move even with speed
    }
    @Test fun tapStillClicks() {
        val r = rig(); drag(r, 0f, 0f, 50)
        assertEquals(1, r.clicks); assertEquals(0, r.dismissed)
    }
    @Test fun farSwipeRightDismissesOnce() {
        val r = rig(); drag(r, 700f, 5f, 600)
        assertEquals(1, r.dismissed); assertEquals(0, r.clicks)
    }
    @Test fun farSwipeLeftDismissesOnce() {
        val r = rig(); drag(r, -700f, -5f, 600)
        assertEquals(1, r.dismissed); assertEquals(0, r.clicks)
    }
    @Test fun shortSlowSwipeSnapsBackNoDismissNoClick() {
        val r = rig(); drag(r, 200f, 0f, 900)
        assertEquals(0, r.dismissed); assertEquals(0, r.clicks)
        assertEquals(0f, r.card.translationX, 0.5f); assertEquals(1f, r.card.alpha, 0.01f)
    }
    @Test fun verticalScrollIsNotASwipe() {
        val r = rig(); drag(r, 10f, 600f, 600)
        assertEquals(0, r.dismissed); assertEquals(0, r.clicks)
        assertEquals(0f, r.card.translationX, 0.5f)
    }
    @Test fun cancelledGestureDoesNotDismiss() {
        val r = rig(); drag(r, 700f, 0f, 600, up = false)
        ev(r, MotionEvent.ACTION_CANCEL, 1200f, 200f, 650)
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        assertEquals(0, r.dismissed); assertEquals(0f, r.card.translationX, 0.5f)
    }
    @Test fun noLongPressAfterDrag() {
        val r = rig(); drag(r, 200f, 0f, 900, up = false)
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(1500))
        assertEquals(0, r.longs)
    }
}
