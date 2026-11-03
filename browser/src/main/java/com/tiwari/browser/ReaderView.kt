package com.tiwari.browser

import android.content.Context
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** The native reader screen: title, optional "may be incomplete" note, then the paragraphs as selectable plain text. Never page HTML. */
object ReaderView {
    fun build(ctx: Context, title: String, paras: List<String>, gated: Boolean, dark: Boolean, sc: Float): ScrollView {
        val ink = if (dark) 0xFFEDEDF5.toInt() else 0xFF1B1C22.toInt()
        val bg = if (dark) 0xFF171724.toInt() else 0xFFF8F8FC.toInt()
        val dp = ctx.resources.displayMetrics.density
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding((20 * dp).toInt(), (18 * dp).toInt(), (20 * dp).toInt(), (40 * dp).toInt()) }
        col.addView(TextView(ctx).apply { text = title; setTextColor(ink); textSize = 24f * sc; typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(0, 0, 0, (14 * dp).toInt()) })
        if (gated) col.addView(TextView(ctx).apply { text = L.t(R.string.s_reader_gated_note); setTextColor(Look.accent(ctx, dark)); textSize = 13f * sc; setPadding(0, 0, 0, (12 * dp).toInt()) })
        for (p in paras) col.addView(TextView(ctx).apply { text = p; setTextColor(ink); textSize = 18f * sc; setLineSpacing(0f, 1.3f); setTextIsSelectable(true); setPadding(0, 0, 0, (14 * dp).toInt()) })
        return ScrollView(ctx).apply { setBackgroundColor(bg); addView(col) }
    }
}
