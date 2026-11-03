package com.tiwari.browser

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.Choreographer
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** TIWARI runner: an offline game screen. No sound, no network, no permissions, no saved data. Pauses whenever the screen is left. */
class RunnerActivity : AppCompatActivity() {
    private val game = RunnerGame()
    private lateinit var view: RunnerView
    private lateinit var info: TextView
    private lateinit var hint: TextView
    private lateinit var pauseBtn: Button
    private var paused = false
    private var last = 0L
    private var ticking = false
    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(t: Long) {
            if (!ticking) return
            val dt = if (last == 0L) 0f else (t - last) / 1e9f
            last = t; game.step(dt); refresh()
            Choreographer.getInstance().postFrameCallback(this)
        }
    }
    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(b: Bundle?) {
        Theme.apply(this); Look.applyAccentTheme(this)
        super.onCreate(b)
        L.ctx = this
        val dk = Theme.dark(this)
        Theme.bars(window, dk)
        val ink = if (dk) 0xFFEDEEF3.toInt() else Color.parseColor("#1B1D2A")
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Look.screenBg(this@RunnerActivity, dk)) }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { v, i ->
            val s = i.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            v.setPadding(s.left, s.top, s.right, s.bottom); androidx.core.view.WindowInsetsCompat.CONSUMED }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(4), 0, px(12), 0); setBackgroundColor(Look.barBg(this@RunnerActivity, dk)) }
        bar.addView(TextView(this).apply { text = "\u2190"; textSize = 22f; gravity = Gravity.CENTER; contentDescription = L.t(R.string.s_back)
            layoutParams = LinearLayout.LayoutParams(px(48), px(56)); setOnClickListener { finish() } })
        bar.addView(TextView(this).apply { text = L.t(R.string.s_runner_title); textSize = 20f; setTypeface(typeface, android.graphics.Typeface.BOLD); layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        root.addView(bar)
        info = TextView(this).apply { textSize = 15f; setTextColor(ink); setPadding(px(16), px(10), px(16), px(4)); setTypeface(typeface, android.graphics.Typeface.BOLD) }
        root.addView(info)
        hint = TextView(this).apply { textSize = 13f; setTextColor(if (dk) 0xFFA0A3B1.toInt() else Color.parseColor("#6B6F80")); setPadding(px(16), 0, px(16), px(8)) }
        root.addView(hint)
        view = RunnerView(this, game, dk, Look.accent(this, dk)).apply { setOnClickListener { act() } }
        root.addView(view, LinearLayout.LayoutParams(-1, 0, 1f))
        val row = LinearLayout(this).apply { setPadding(px(12), px(8), px(12), px(12)) }
        row.addView(Button(this).apply { text = L.t(R.string.s_runner_jump); minimumHeight = px(56); setOnClickListener { act() } }, LinearLayout.LayoutParams(0, -2, 2f).apply { rightMargin = px(8) })
        pauseBtn = Button(this).apply { text = L.t(R.string.s_runner_pause); minimumHeight = px(56); setOnClickListener { setPaused(!paused) } }
        row.addView(pauseBtn, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(row)
        setContentView(root)
        refresh()
    }
    private fun act() { if (paused) setPaused(false); game.jump(); refresh() }
    internal fun setPaused(p: Boolean) { paused = p; pauseBtn.text = L.t(if (p) R.string.s_runner_resume else R.string.s_runner_pause); if (p) stop() else start(); refresh() }
    private fun start() { if (!ticking && !paused) { ticking = true; last = 0L; Choreographer.getInstance().postFrameCallback(frame) } }
    private fun stop() { ticking = false; Choreographer.getInstance().removeFrameCallback(frame) }
    internal fun refresh() {
        info.text = L.f(R.string.sf_runner_score, game.score, maxOf(game.best, game.score))
        hint.text = L.t(when { game.state == RunnerGame.State.OVER -> R.string.s_runner_over; paused -> R.string.s_runner_paused; game.state == RunnerGame.State.RUNNING -> R.string.s_runner_hint_run; else -> R.string.s_runner_hint })
        view.invalidate()
    }
    override fun onResume() { super.onResume(); L.ctx = this; start() }
    override fun onPause() { stop(); super.onPause() }   // leaving the screen always stops the loop; the next step is capped so nothing jumps ahead
    internal fun gameForTest() = game
}

class RunnerView(c: Context, private val g: RunnerGame, private val dk: Boolean, private val accent: Int) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { isFocusable = true; contentDescription = L.t(R.string.s_runner_title) }
    override fun onDraw(cv: Canvas) {
        val gy = height * 0.78f; val s = minOf(width / RunnerGame.W, gy / 260f)   // fits wide, narrow and short screens: the whole jump stays visible
        p.color = if (dk) 0xFF6B6F80.toInt() else 0xFF9AA0B4.toInt(); cv.drawRect(0f, gy, width.toFloat(), gy + 3f * resources.displayMetrics.density, p)
        p.color = if (dk) 0xFFEDEEF3.toInt() else 0xFF2B2D3A.toInt()
        for (b in g.blocks) cv.drawRoundRect(RectF(b.x * s, gy - b.h * s, (b.x + b.w) * s, gy), 6f, 6f, p)
        p.color = accent
        val rx = RunnerGame.RUNNER_X * s; val top = gy - (g.y + RunnerGame.RUNNER_H) * s
        cv.drawRoundRect(RectF(rx, top, rx + RunnerGame.RUNNER_W * s, top + RunnerGame.RUNNER_H * s), 10f, 10f, p)
        p.color = Color.WHITE; cv.drawCircle(rx + RunnerGame.RUNNER_W * s * 0.72f, top + RunnerGame.RUNNER_H * s * 0.25f, 4f * resources.displayMetrics.density, p)
    }
}
