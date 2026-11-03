package com.tiwari.browser

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** tiwari://app-storage. Read-only totals: how much space this app's own files and cache use, and how many items are in the app's lists. Nothing is cleared or sent from here. */
class StorageActivity : AppCompatActivity() {
    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()
    private lateinit var col: LinearLayout
    private var ink = 0; private var sub = 0
    companion object { /** A test replaces this to measure a fixture folder. */ internal var measure: (java.io.File?) -> StorageInfo.Size = { StorageInfo.measure(it) } }
    override fun onCreate(b: Bundle?) {
        Theme.apply(this); Look.applyAccentTheme(this)
        super.onCreate(b)
        L.ctx = this
        val dk = Theme.dark(this)
        Theme.bars(window, dk)
        ink = if (dk) 0xFFEDEEF3.toInt() else Color.parseColor("#1B1D2A"); sub = if (dk) 0xFFA0A3B1.toInt() else Color.parseColor("#6B6F80")
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Look.screenBg(this@StorageActivity, dk)) }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { v, i ->
            val s = i.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            v.setPadding(s.left, s.top, s.right, s.bottom); androidx.core.view.WindowInsetsCompat.CONSUMED }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(4), 0, px(12), 0); setBackgroundColor(Look.barBg(this@StorageActivity, dk)) }
        bar.addView(TextView(this).apply { text = "\u2190"; textSize = 22f; gravity = Gravity.CENTER; contentDescription = L.t(R.string.s_back); setTextColor(ink)
            layoutParams = LinearLayout.LayoutParams(px(48), px(56)); setOnClickListener { finish() } })
        bar.addView(TextView(this).apply { text = L.t(R.string.s_st_title); textSize = 20f; setTextColor(ink); setTypeface(typeface, android.graphics.Typeface.BOLD); layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        root.addView(bar)
        col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(12), px(16), px(16)) }
        line(L.t(R.string.s_st_intro), 14f, sub, false)
        val loading = line(L.t(R.string.s_st_measuring), 15f, ink, false)
        root.addView(ScrollView(this).apply { addView(col) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        val files = filesDir; val cache = cacheDir
        Thread {
            val f = try { measure(files) } catch (e: Exception) { null }; val c = try { measure(cache) } catch (e: Exception) { null }
            runOnUiThread { if (!isFinishing && !isDestroyed) { col.removeView(loading); show(f, c) } }
        }.start()
    }
    private fun line(t: String, size: Float, color: Int, bold: Boolean): TextView = TextView(this).apply {
        text = t; textSize = size; setTextColor(color); if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(0, px(if (bold) 12 else 4), 0, px(4)); col.addView(this) }
    private fun sized(title: String, s: StorageInfo.Size?) {
        line(title, 16f, ink, true)
        line(if (s == null) L.t(R.string.s_st_unreadable) else L.f(if (s.partial) R.string.sf_st_size_partial else R.string.sf_st_size, StorageInfo.format(s.bytes), s.files), 14f, ink, false)
    }
    private fun show(f: StorageInfo.Size?, c: StorageInfo.Size?) {
        sized(L.t(R.string.s_st_files), f); line(L.t(R.string.s_st_files_note), 13f, sub, false)
        sized(L.t(R.string.s_st_cache), c); line(L.t(R.string.s_st_cache_note), 13f, sub, false)
        val p = getSharedPreferences("tiwari", MODE_PRIVATE)
        line(L.t(R.string.s_st_lists), 16f, ink, true)
        try {
            line(L.f(R.string.sf_st_notes, Notes.load(this).notes.size), 14f, ink, false)
            line(L.f(R.string.sf_st_readlater, Bookmarks.decode(p.getString("readlater", null)).size), 14f, ink, false)
            line(L.f(R.string.sf_st_blocked, BlockSites.decode(p.getString("blocked_sites", null)).size), 14f, ink, false)
            line(L.f(R.string.sf_st_reminders, Reminders.load(this).size), 14f, ink, false)
        } catch (e: Exception) { line(L.t(R.string.s_st_unreadable), 14f, ink, false) }
        line(L.t(R.string.s_st_footer), 13f, sub, false)
    }
}
