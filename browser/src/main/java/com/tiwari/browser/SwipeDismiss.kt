package com.tiwari.browser

import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs

/**
 * Swipe a card left or right to dismiss it. Taps and long-presses keep working because the listener
 * returns false until a clearly horizontal drag starts. A mostly vertical move is left to the parent
 * ScrollView. Release past 40% of the width (or a quick flick past 15%) dismisses; otherwise it snaps back.
 */
object SwipeDismiss {
    fun shouldDismiss(dx: Float, vx: Float, width: Float, flickPxPerSec: Float): Boolean {
        if (width <= 0f) return false
        val far = abs(dx) > width * 0.4f
        val flick = abs(vx) > flickPxPerSec && abs(dx) > width * 0.15f && (dx > 0) == (vx > 0)
        return far || flick
    }

    fun attach(v: View, onDismiss: () -> Unit) {
        val slop = ViewConfiguration.get(v.context).scaledTouchSlop.toFloat()
        val flick = 800f * v.resources.displayMetrics.density
        var downX = 0f; var downY = 0f; var dragging = false; var tracker: VelocityTracker? = null
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; dragging = false
                    tracker?.recycle(); tracker = VelocityTracker.obtain(); tracker?.addMovement(e); false
                }
                MotionEvent.ACTION_MOVE -> {
                    tracker?.addMovement(e)
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (!dragging && abs(dx) > slop && abs(dx) > abs(dy) * 1.5f) {
                        dragging = true
                        view.cancelLongPress(); view.isPressed = false
                        view.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    if (dragging) {
                        view.translationX = dx
                        view.alpha = (1f - abs(dx) / (view.width.coerceAtLeast(1) * 1.2f)).coerceIn(0.2f, 1f)
                        true
                    } else false
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val was = dragging; dragging = false
                    var res = false
                    if (was) {
                        tracker?.addMovement(e); tracker?.computeCurrentVelocity(1000)
                        val vx = tracker?.xVelocity ?: 0f
                        val dx = view.translationX
                        val out = e.actionMasked == MotionEvent.ACTION_UP && shouldDismiss(dx, vx, view.width.toFloat(), flick)
                        if (out) {
                            val target = if (dx > 0) view.width.toFloat() * 1.2f else -view.width.toFloat() * 1.2f
                            view.animate().translationX(target).alpha(0f).setDuration(140).withEndAction { onDismiss() }.start()
                        } else {
                            view.animate().translationX(0f).alpha(1f).setDuration(140).start()
                        }
                        res = true
                    }
                    tracker?.recycle(); tracker = null
                    res
                }
                else -> false
            }
        }
    }
}
