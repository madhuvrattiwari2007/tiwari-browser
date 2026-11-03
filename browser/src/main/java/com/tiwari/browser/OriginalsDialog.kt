package com.tiwari.browser

import android.app.Activity
import android.app.AlertDialog
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Dialog that shows preserved original data: a scrolling, selectable text with the action buttons below it, always visible
 * (stacked full width, so long labels in any language fit) and never pushed off the screen by the text.
 */
object OriginalsDialog {
    fun show(a: Activity, title: String, note: String, text: String, copyLabel: String, onCopy: () -> Unit, extraLabel: String? = null, onExtra: (() -> Unit)? = null): AlertDialog {
        val d = a.resources.displayMetrics.density
        val px = { v: Int -> (v * d).toInt() }
        // The dialog is bounded to the window: a fixed-height column whose text part scrolls and whose buttons stay below it.
        val h = (a.resources.displayMetrics.heightPixels * 0.62f).toInt().coerceAtMost(px(480))
        val root = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; layoutParams = android.view.ViewGroup.LayoutParams(-1, h) }
        val body = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        body.addView(TextView(a).apply { this.text = note; textSize = 13f; setPadding(px(20), px(4), px(20), px(8)) })
        body.addView(TextView(a).apply { this.text = text; textSize = 12f; setTextIsSelectable(true); typeface = android.graphics.Typeface.MONOSPACE; setPadding(px(20), px(8), px(20), px(8)) })
        root.addView(ScrollView(a).apply { addView(body) }, LinearLayout.LayoutParams(-1, 0, 1f))
        lateinit var dlg: AlertDialog
        fun btn(label: String, tap: () -> Unit) = TextView(a).apply {
            this.text = label; textSize = 15f; gravity = Gravity.CENTER_VERTICAL or Gravity.END; setTextColor(0xFF00796B.toInt()); setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(px(20), px(12), px(20), px(12)); isClickable = true; setOnClickListener { tap() } }
        root.addView(btn(copyLabel) { onCopy() }, LinearLayout.LayoutParams(-1, -2))
        if (extraLabel != null && onExtra != null) root.addView(btn(extraLabel) { dlg.dismiss(); onExtra() }, LinearLayout.LayoutParams(-1, -2))
        root.addView(btn(L.t(R.string.s_close)) { dlg.dismiss() }, LinearLayout.LayoutParams(-1, -2))
        dlg = AlertDialog.Builder(a).setTitle(title).setView(root).create()
        dlg.show()
        return dlg
    }
}
