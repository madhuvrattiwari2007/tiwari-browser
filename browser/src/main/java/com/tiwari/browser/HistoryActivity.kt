package com.tiwari.browser

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Local history screen: pages opened in normal tabs on this phone. Clearing here does not touch anything shared with Tiwari Ji. */
class HistoryActivity : AppCompatActivity() {
    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#F6F7FB")) }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { v, i ->
            val s = i.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            v.setPadding(s.left, s.top, s.right, s.bottom); androidx.core.view.WindowInsetsCompat.CONSUMED }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(4), 0, px(12), 0); setBackgroundColor(Color.WHITE) }
        bar.addView(TextView(this).apply { text = "\u2190"; textSize = 22f; gravity = Gravity.CENTER; contentDescription = "Back"
            layoutParams = LinearLayout.LayoutParams(px(48), px(56)); setOnClickListener { finish() } })
        bar.addView(TextView(this).apply { text = "History"; textSize = 20f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        bar.addView(TextView(this).apply { text = "Clear"; textSize = 15f; setTextColor(Color.parseColor("#C62828")); setPadding(px(12), px(12), px(12), px(12))
            contentDescription = "Clear browsing history"
            setOnClickListener {
                AlertDialog.Builder(this@HistoryActivity).setTitle("Clear browsing history?")
                    .setMessage("This removes the history list on this phone only. Anything already shared with Tiwari Ji is not deleted by this; use Settings > Privacy and sharing > Delete shared data for that.")
                    .setPositiveButton("Clear") { _, _ -> LocalHistory.clear(this@HistoryActivity); recreate() }
                    .setNegativeButton("Cancel", null).show() } })
        root.addView(bar)
        val sv = android.widget.ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(12), px(8), px(12), px(24)) }
        sv.addView(col); root.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))
        val items = LocalHistory.all(this)
        col.addView(TextView(this).apply { textSize = 13f; setTextColor(Color.parseColor("#6B6F80")); setPadding(px(8), px(4), px(8), px(8))
            text = if (items.isEmpty()) "No history on this phone. Private tabs are never listed." else "Stored on this phone only. Private tabs are never listed. Last 500 pages." })
        val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
        items.forEach { it ->
            val r = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(10), px(16), px(10)); isClickable = true; isFocusable = true
                background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = px(12).toFloat() }
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = px(6) }
                setOnClickListener { setResult(RESULT_OK, Intent().putExtra("action", "open").putExtra("url", it.url)); finish() } }
            r.addView(TextView(this).apply { text = if (it.title.isBlank()) it.url else it.title; textSize = 15f; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setTextColor(Color.parseColor("#1B1D2A")) })
            r.addView(TextView(this).apply { text = fmt.format(Date(it.ts)) + "  " + it.url; textSize = 12f; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setTextColor(Color.parseColor("#6B6F80")) })
            col.addView(r)
        }
        setContentView(root)
    }
}
