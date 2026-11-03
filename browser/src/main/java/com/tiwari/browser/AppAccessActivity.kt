package com.tiwari.browser

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** tiwari://app-access. Read-only list of the permissions this app declares and Android's current setting for each. Nothing is requested or changed here. */
class AppAccessActivity : AppCompatActivity() {
    companion object { /** A test replaces this to supply rows; the app always reads Android. */ internal var source: ((android.content.Context) -> List<AppAccess.Row>?) = { AppAccess.read(it) } }
    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()
    override fun onCreate(b: Bundle?) {
        Theme.apply(this); Look.applyAccentTheme(this)
        super.onCreate(b)
        L.ctx = this
        val dk = Theme.dark(this)
        Theme.bars(window, dk)
        ink = if (dk) 0xFFEDEEF3.toInt() else Color.parseColor("#1B1D2A")
        sub = if (dk) 0xFFA0A3B1.toInt() else Color.parseColor("#6B6F80")
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Look.screenBg(this@AppAccessActivity, dk)) }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { v, i ->
            val s = i.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            v.setPadding(s.left, s.top, s.right, s.bottom); androidx.core.view.WindowInsetsCompat.CONSUMED }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(4), 0, px(12), 0); setBackgroundColor(Look.barBg(this@AppAccessActivity, dk)) }
        bar.addView(TextView(this).apply { text = "\u2190"; textSize = 22f; gravity = Gravity.CENTER; contentDescription = L.t(R.string.s_back); setTextColor(ink)
            layoutParams = LinearLayout.LayoutParams(px(48), px(56)); setOnClickListener { finish() } })
        bar.addView(TextView(this).apply { text = L.t(R.string.s_aa_title); textSize = 20f; setTextColor(ink); setTypeface(typeface, android.graphics.Typeface.BOLD); layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        root.addView(bar)
        col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(12), px(16), px(16)) }
        root.addView(ScrollView(this).apply { addView(col) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        fill()
    }
    private lateinit var col: LinearLayout
    private var ink = 0; private var sub = 0
    /** Reads Android again every time the screen comes back, so the statuses are current after a visit to Android settings. */
    override fun onResume() { super.onResume(); if (::col.isInitialized) fill() }
    internal fun fill() {
        col.removeAllViews()
        col.addView(TextView(this).apply { text = L.t(R.string.s_aa_intro); textSize = 14f; setTextColor(sub); setPadding(0, 0, 0, px(12)) })
        val rows = source(this)
        if (rows == null) col.addView(TextView(this).apply { text = L.t(R.string.s_aa_unreadable); textSize = 15f; setTextColor(ink) })
        else rows.forEach { r ->
            col.addView(TextView(this).apply { text = AppAccess.short(r.name); textSize = 16f; setTextColor(ink); setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(0, px(10), 0, 0) })
            col.addView(TextView(this).apply { text = L.t(AppAccess.stateText(r.state)); textSize = 14f; setTextColor(ink) })
            AppAccess.purpose(r.name)?.let { w -> col.addView(TextView(this).apply { text = L.t(w); textSize = 13f; setTextColor(sub) }) }
        }
        col.addView(Button(this).apply { text = L.t(R.string.s_aa_open_android); minimumHeight = px(56); setOnClickListener { openAndroid() } },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(20) })
    }
    internal fun openAndroid() {
        try { startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", packageName, null))) }
        catch (e: Exception) { android.widget.Toast.makeText(this, L.t(R.string.s_aa_no_settings), android.widget.Toast.LENGTH_LONG).show() }
    }
}
