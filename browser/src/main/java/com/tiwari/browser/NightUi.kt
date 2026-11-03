package com.tiwari.browser

import android.app.Activity
import android.app.AlertDialog

/** Night-mode choice dialog. Shared by the app and the render fixture. The caveat text sits inside the dialog, above the two choices (a framework dialog with setMessage plus a list can hide the list, so both live in one view). */
object NightUi {
    fun dialog(act: Activity, onPick: (Boolean) -> Unit): AlertDialog {
        val px = act.resources.displayMetrics.density
        fun d(v: Int) = (v * px).toInt()
        val box = android.widget.LinearLayout(act).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(d(24), d(8), d(24), 0) }
        box.addView(android.widget.TextView(act).apply { text = L.t(R.string.s_night_caveat); textSize = 13f; setPadding(0, 0, 0, d(8)) })
        var dlg: AlertDialog? = null
        listOf(true to L.t(R.string.s_night_on), false to L.t(R.string.s_night_off)).forEach { (on, label) ->
            box.addView(android.widget.TextView(act).apply { text = label; textSize = 16f; minHeight = d(48); gravity = android.view.Gravity.CENTER_VERTICAL
                val tc = android.util.TypedValue(); if (act.theme.resolveAttribute(android.R.attr.textColorPrimary, tc, true)) setTextColor(act.resources.getColorStateList(tc.resourceId, act.theme))
                val tv = android.util.TypedValue(); if (act.theme.resolveAttribute(android.R.attr.selectableItemBackground, tv, true)) setBackgroundResource(tv.resourceId)
                setOnClickListener { dlg?.dismiss(); onPick(on) } })
        }
        dlg = AlertDialog.Builder(act).setTitle(L.t(R.string.s_night_mode)).setView(android.widget.ScrollView(act).apply { addView(box) })
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
        return dlg
    }
}
