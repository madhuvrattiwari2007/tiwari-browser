package com.tiwari.browser

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import kotlin.math.abs
import kotlin.math.hypot

/** Decides, per touch gesture, whether pull-to-refresh may be used. Pure logic so it can be unit tested.
 *  Blocked when the gesture is mostly sideways, or when two fingers start zooming (their distance changes).
 *  A zoom locks refresh until every finger has left the screen and a new touch starts. */
class RefreshGate(private val slop: Float) {
    var zoomed = false; private set
    var horizontal = false; private set
    private var latched = false
    private var sx = 0f; private var sy = 0f
    private var baseDist = -1f
    fun down(x: Float, y: Float) { zoomed = false; horizontal = false; latched = false; sx = x; sy = y; baseDist = -1f }
    /** dist = distance between the first two fingers; call when a second finger lands. */
    fun secondFingerDown(dist: Float, cx: Float = sx, cy: Float = sy) { baseDist = dist; if (!latched) { sx = cx; sy = cy } }
    /** x,y = centre of the fingers; dist = distance between the first two fingers, or -1 with one finger. */
    fun move(x: Float, y: Float, dist: Float = -1f) {
        if (dist >= 0f && baseDist >= 0f && abs(dist - baseDist) > slop * 2f) zoomed = true
        if (!latched) {
            val dx = abs(x - sx); val dy = abs(y - sy)
            if (maxOf(dx, dy) > slop) { latched = true; horizontal = dx * 1.5f > dy }
        }
    }
    val blocked: Boolean get() = zoomed || horizontal
}

/** Pull-to-refresh that keeps one- and two-finger downward pulls, but ignores sideways swipes (for example the Google apps bar) and any gesture where a pinch zoom has started. */
class GestureRefreshLayout(c: Context, a: AttributeSet? = null) : SwipeRefreshLayout(c, a) {
    val gate = RefreshGate(ViewConfiguration.get(c).scaledTouchSlop.toFloat())
    private var weDisabled = false
    private fun dist(ev: MotionEvent) = if (ev.pointerCount >= 2) hypot(ev.getX(1) - ev.getX(0), ev.getY(1) - ev.getY(0)) else -1f
    private fun cx(ev: MotionEvent) = (0 until ev.pointerCount).map { ev.getX(it) }.average().toFloat()
    private fun cy(ev: MotionEvent) = (0 until ev.pointerCount).map { ev.getY(it) }.average().toFloat()
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> gate.down(ev.x, ev.y)
            MotionEvent.ACTION_POINTER_DOWN -> if (ev.pointerCount == 2) gate.secondFingerDown(dist(ev), cx(ev), cy(ev))
            MotionEvent.ACTION_MOVE -> gate.move(cx(ev), cy(ev), dist(ev))
        }
        // Once blocked, switch the layout off for the rest of the gesture. Disabling also clears a pull that had already begun.
        if (gate.blocked && isEnabled) { weDisabled = true; isEnabled = false }
        val r = super.dispatchTouchEvent(ev)
        if ((ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) && weDisabled) { weDisabled = false; isEnabled = true }
        return r
    }
    override fun canChildScrollUp(): Boolean = gate.blocked || super.canChildScrollUp()
}
