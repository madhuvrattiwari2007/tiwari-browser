package com.tiwari.browser

import android.content.Context
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RefreshGestureTest {
    @Test fun gateBlocksSidewaysAndZoomOnly() {
        val g = RefreshGate(10f)
        g.down(100f, 100f); g.move(100f, 180f); assertFalse(g.blocked)
        g.down(100f, 100f); g.move(180f, 130f); assertTrue(g.blocked)          // sideways drift
        g.down(100f, 100f); g.move(130f, 200f); assertFalse(g.blocked)         // mostly vertical, slight drift
        g.down(100f, 100f); g.secondFingerDown(150f); g.move(100f, 160f, 152f); assertFalse(g.blocked)   // two fingers pulling, same distance
        g.move(100f, 200f, 190f); assertTrue(g.blocked)                        // fingers moved apart: zoom
        g.move(100f, 260f, 150f); assertTrue("stays locked after the distance returns", g.blocked)
        g.down(0f, 0f); assertFalse(g.blocked)                                 // a new touch starts clean
    }

    private fun layout(): Pair<GestureRefreshLayout, IntArray> {
        val c = ApplicationProvider.getApplicationContext<Context>()
        val l = GestureRefreshLayout(c)
        val host = android.widget.FrameLayout(c); host.addView(l)
        l.addView(View(c))
        l.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY))
        l.layout(0, 0, 1000, 2000)
        val n = intArrayOf(0)
        l.setOnRefreshListener { n[0]++ }
        return l to n
    }
    private fun ev(t0: Long, a: Int, vararg p: Float): MotionEvent {
        val n = p.size / 2
        val props = Array(n) { MotionEvent.PointerProperties().also { pp -> pp.id = it; pp.toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val co = Array(n) { MotionEvent.PointerCoords().also { c -> c.x = p[it * 2]; c.y = p[it * 2 + 1]; c.pressure = 1f; c.size = 1f } }
        return MotionEvent.obtain(t0, SystemClock.uptimeMillis(), a, n, props, co, 0, 0, 1f, 1f, 0, 0, 0, 0)
    }
    private fun run(l: GestureRefreshLayout, evs: List<MotionEvent>) { for (e in evs) { l.dispatchTouchEvent(e); e.recycle() } }

    private val pd = MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
    private fun oneFingerPull(l: GestureRefreshLayout) {
        val t = SystemClock.uptimeMillis()
        run(l, listOf(ev(t, MotionEvent.ACTION_DOWN, 500f, 300f)) + (1..30).map { ev(t, MotionEvent.ACTION_MOVE, 505f, 300f + it * 20f) } + listOf(ev(t, MotionEvent.ACTION_UP, 505f, 900f)))
    }
    @Test fun oneFingerPullFromTopRefreshes() {
        val (l, _) = layout(); oneFingerPull(l)
        assertTrue(l.isRefreshing)
    }
    @Test fun sidewaysSwipeNeverRefreshes() {
        val (l, _) = layout(); val t = SystemClock.uptimeMillis()
        run(l, listOf(ev(t, MotionEvent.ACTION_DOWN, 800f, 300f)) + (1..30).map { ev(t, MotionEvent.ACTION_MOVE, 800f - it * 20f, 300f + it * 12f) } + listOf(ev(t, MotionEvent.ACTION_UP, 200f, 660f)))
        assertFalse(l.isRefreshing)
    }
    @Test fun twoFingerPullRefreshes() {
        val (l, _) = layout(); val t = SystemClock.uptimeMillis()
        val moves = (1..30).map { ev(t, MotionEvent.ACTION_MOVE, 450f, 300f + it * 20f, 600f, 300f + it * 20f) }
        run(l, listOf(ev(t, MotionEvent.ACTION_DOWN, 450f, 300f), ev(t, pd, 450f, 300f, 600f, 300f)) + moves + listOf(ev(t, MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 450f, 900f, 600f, 900f), ev(t, MotionEvent.ACTION_UP, 450f, 900f)))
        assertTrue(l.isRefreshing)
    }
    @Test fun pinchZoomNeverRefreshesAndStaysLockedUntilFingersLeave() {
        val (l, _) = layout(); val t = SystemClock.uptimeMillis()
        // fingers spread apart while drifting down, then move together downwards at a steady distance
        val spread = (1..10).map { ev(t, MotionEvent.ACTION_MOVE, 450f - it * 15f, 300f + it * 10f, 600f + it * 15f, 300f + it * 10f) }
        val steady = (11..40).map { ev(t, MotionEvent.ACTION_MOVE, 300f, 400f + it * 15f, 750f, 400f + it * 15f) }
        run(l, listOf(ev(t, MotionEvent.ACTION_DOWN, 450f, 300f), ev(t, pd, 450f, 300f, 600f, 300f)) + spread + steady + listOf(ev(t, MotionEvent.ACTION_UP, 300f, 1000f)))
        assertFalse(l.isRefreshing)
        assertTrue("layout usable again after the fingers leave", l.isEnabled)
        oneFingerPull(l)
        assertTrue("fresh touch refreshes again", l.isRefreshing)
    }
    @Test fun zoomAfterPullStartedCancelsIt() {
        val (l, _) = layout(); val t = SystemClock.uptimeMillis()
        val first = (1..8).map { ev(t, MotionEvent.ACTION_MOVE, 500f, 300f + it * 20f) }
        val rest = (9..30).map { ev(t, MotionEvent.ACTION_MOVE, 500f - (it - 8) * 20f, 300f + it * 20f, 650f + (it - 8) * 20f, 300f + it * 20f) }
        run(l, listOf(ev(t, MotionEvent.ACTION_DOWN, 500f, 300f)) + first + listOf(ev(t, pd, 500f, 460f, 650f, 460f)) + rest + listOf(ev(t, MotionEvent.ACTION_UP, 500f, 900f)))
        assertFalse(l.isRefreshing)
    }
}
