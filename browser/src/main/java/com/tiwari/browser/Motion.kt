package com.tiwari.browser

import android.animation.LayoutTransition
import android.content.Context
import android.view.View

/**
 * One place for UI motion: short, standard animators only. Everything is gated on the system
 * animator-duration scale, so users who turn animations off (or down) in Android settings keep
 * an instant UI. Nothing here touches web content or GeckoView surfaces.
 */
object Motion {
    const val D_SHORT = 150L
    const val D_MED = 220L

    fun enabled(ctx: Context): Boolean = try {
        android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    } catch (e: Exception) { true }

    /** Layout change animations for a container whose children get rebuilt (tab grid). Null when motion is off. */
    fun gridTransition(ctx: Context): LayoutTransition? = if (!enabled(ctx)) null else LayoutTransition().apply {
        setDuration(D_MED)
        enableTransitionType(LayoutTransition.CHANGING)
        enableTransitionType(LayoutTransition.APPEARING)
        enableTransitionType(LayoutTransition.DISAPPEARING)
        enableTransitionType(LayoutTransition.CHANGE_APPEARING)
        enableTransitionType(LayoutTransition.CHANGE_DISAPPEARING)
    }

    /** Fade a view in from transparent; instant when motion is off. */
    fun fadeIn(v: View) {
        if (!enabled(v.context)) { v.alpha = 1f; return }
        v.alpha = 0f; v.animate().alpha(1f).setDuration(D_SHORT).start()
    }

    /** Fade a view out, then detach it; instant detach when motion is off. */
    fun fadeOutRemove(v: View) {
        val parent = v.parent as? android.view.ViewGroup
        if (!enabled(v.context)) { parent?.removeView(v); return }
        v.animate().alpha(0f).setDuration(D_SHORT).withEndAction { parent?.removeView(v) }.start()
    }

    /** Grid transition only when the search box is empty: while typing, the grid is rebuilt per
     *  keystroke, and animating those mass removals/additions janks on low-end phones. Search
     *  reflow stays instant; structural changes (close, collapse) still animate. */
    fun gridTransitionForSearch(ctx: Context, hasQuery: Boolean): LayoutTransition? =
        if (hasQuery) null else gridTransition(ctx)

    /** Press feedback: slight shrink while held, spring back on release/cancel. Click and long-click behaviour unchanged. */
    fun press(v: View) {
        v.setOnTouchListener { vw, ev ->
            if (!enabled(vw.context)) return@setOnTouchListener false
            when (ev.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> vw.animate().scaleX(0.97f).scaleY(0.97f).setDuration(D_SHORT).start()
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> vw.animate().scaleX(1f).scaleY(1f).setDuration(D_SHORT).start()
            }
            false
        }
    }

    /** Show/hide with a quick fade instead of a hard cut. */
    fun fade(v: View, show: Boolean) {
        if (!enabled(v.context)) { v.visibility = if (show) View.VISIBLE else View.GONE; return }
        if (show) {
            if (v.visibility == View.VISIBLE && v.alpha == 1f) return
            v.alpha = 0f; v.visibility = View.VISIBLE
            v.animate().alpha(1f).setDuration(D_SHORT).start()
        } else {
            if (v.visibility != View.VISIBLE) return
            v.animate().alpha(0f).setDuration(D_SHORT).withEndAction { v.visibility = View.GONE; v.alpha = 1f }.start()
        }
    }

    /** Screen enter/exit for the History and Settings screens: a short slide and fade, skipped when system animations are off. Call pageIn from onCreate and pageOut after finish(). */
    @Suppress("DEPRECATION")
    fun pageIn(a: android.app.Activity) { if (enabled(a)) a.overridePendingTransition(R.anim.page_in, R.anim.page_stay) }
    @Suppress("DEPRECATION")
    fun pageOut(a: android.app.Activity) { if (enabled(a)) a.overridePendingTransition(R.anim.page_stay, R.anim.page_back_out) }

    /** Rows of a freshly opened sheet rise and fade in one after another (first 8 rows, 24 ms apart, 10 dp). Instant when motion is off.
     *  Call staggerPrep before the sheet shows, then stagger once it is up; if it never shows, staggerReset puts every row back. */
    fun staggerPrep(card: android.view.ViewGroup) {
        if (!enabled(card.context)) return
        val rise = 10f * card.resources.displayMetrics.density
        for (i in 0 until minOf(card.childCount, 8)) { val c = card.getChildAt(i); c.alpha = 0f; c.translationY = rise }
    }
    fun stagger(card: android.view.ViewGroup) {
        if (!enabled(card.context)) return
        for (i in 0 until minOf(card.childCount, 8)) {
            card.getChildAt(i).animate().alpha(1f).translationY(0f).setStartDelay(i * 24L).setDuration(D_MED).setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        }
    }
    fun staggerReset(card: android.view.ViewGroup) {
        for (i in 0 until minOf(card.childCount, 8)) { val c = card.getChildAt(i); c.animate().cancel(); c.alpha = 1f; c.translationY = 0f }
    }
}
