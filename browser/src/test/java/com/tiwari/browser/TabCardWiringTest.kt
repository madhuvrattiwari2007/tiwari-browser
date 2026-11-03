package com.tiwari.browser

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** Wiring of the REAL SheetViews.tabCard exactly as MainActivity attaches it: click, long-press, swipe-to-dismiss on the card, plus the close button and select-mode tick. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class TabCardWiringTest {
    private class Rig(val sv: ScrollView, val card: LinearLayout, var clicks: Int = 0, var longs: Int = 0, var dismissed: Int = 0, var closed: Int = 0)

    private fun rig(selecting: Boolean = false, selected: Boolean = false, pinned: Boolean = false): Rig {
        val act = Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        lateinit var r: Rig; L.ctx = act
        val card = SheetViews.tabCard(act, false, false, 0xFFE9EAF0.toInt(), 20, "Example", pinned, false, null, selecting, selected, null, "example.com") { r.closed++ }
        card.apply { isClickable = true; isFocusable = true
            setOnClickListener { r.clicks++ }; setOnLongClickListener { r.longs++; true }
            if (!selecting) SwipeDismiss.attach(this) { r.dismissed++ } }
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        col.addView(card, LinearLayout.LayoutParams(1000, 400))
        col.addView(View(act), LinearLayout.LayoutParams(1000, 3000))
        val sv = ScrollView(act).apply { addView(col) }
        act.setContentView(sv, ViewGroup.LayoutParams(1000, 1600))
        sv.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.EXACTLY)); sv.layout(0, 0, 1000, 1600)
        r = Rig(sv, card); return r
    }
    private var t0 = 0L
    private fun ev(r: Rig, a: Int, x: Float, y: Float, t: Long) = MotionEvent.obtain(t0, t0 + t, a, x, y, 0).also { r.sv.dispatchTouchEvent(it) }
    private fun drag(r: Rig, dx: Float, dy: Float, ms: Long) {
        t0 = SystemClock.uptimeMillis(); ev(r, MotionEvent.ACTION_DOWN, 300f, 250f, 0)
        for (i in 1..10) ev(r, MotionEvent.ACTION_MOVE, 300f + dx * i / 10, 250f + dy * i / 10, ms * i / 10)
        ev(r, MotionEvent.ACTION_UP, 300f + dx, 250f + dy, ms)
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
    }
    private fun find(v: View, desc: String): View? = if (v.contentDescription?.toString() == desc) v else if (v is ViewGroup) (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it), desc) } else null

    @Test fun tapOnCardClicks() { val r = rig(); drag(r, 0f, 0f, 50); assertEquals(1, r.clicks); assertEquals(0, r.dismissed); assertEquals(0, r.closed) }
    @Test fun longPressDispatches() { val r = rig(); assertTrue(r.card.performLongClick()); assertEquals(1, r.longs); assertEquals(0, r.clicks) }
    @Test fun farSwipeDismissesOnce() { val r = rig(); drag(r, 700f, 5f, 600); assertEquals(1, r.dismissed); assertEquals(0, r.clicks); assertEquals(0, r.closed) }
    @Test fun closeButtonCallsOnCloseOnly() {
        val r = rig(); val x = find(r.card, L.t(R.string.s_close_tab)) ?: error("close button missing")
        x.performClick(); assertEquals(1, r.closed); assertEquals(0, r.clicks); assertEquals(0, r.dismissed)
    }
    @Test fun selectModeHasTickNotCloseAndIsNotSwipeable() {
        val r = rig(selecting = true, selected = true)
        assertNull(find(r.card, L.t(R.string.s_close_tab))); assertNotNull(find(r.card, L.t(R.string.s_select_tabs)))
        drag(r, 700f, 5f, 600); assertEquals(0, r.dismissed)
        val before = r.clicks; drag(r, 0f, 0f, 50); assertEquals(before + 1, r.clicks)
    }
    @Test fun pinIconOnlyWhenPinned() {
        assertNull(find(rig(pinned = false).card, L.t(R.string.s_pinned))); assertNotNull(find(rig(pinned = true).card, L.t(R.string.s_pinned)))
    }
    @Test fun titleAndHostLabelShown() {
        val c = rig().card
        fun texts(v: View): List<String> = if (v is TextView) listOf(v.text.toString()) else if (v is ViewGroup) (0 until v.childCount).flatMap { texts(v.getChildAt(it)) } else emptyList()
        assertTrue(texts(c).contains("Example")); assertTrue(texts(c).contains("example.com"))
    }
}
