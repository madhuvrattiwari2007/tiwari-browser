package com.tiwari.browser

import android.app.Activity
import android.app.AlertDialog

/** Dialog construction for on-device translation. Shared by the app and the offline render tests, so what is drawn is what is built. */
object TranslateUi {
    val langs = listOf("en", "hi", "bn", "gu", "kn", "ml", "mr", "ta", "te")
    val pairs: Set<Pair<String, String>> = langs.filter { it != "en" }.flatMap { listOf(it to "en", "en" to it) }.toSet()
    fun name(c: String) = java.util.Locale(c).let { it.getDisplayName(it).replaceFirstChar { ch -> ch.uppercase() } }

    class Form(val dialog: AlertDialog, val from: android.widget.Spinner, val to: android.widget.Spinner) {
        val fromCode get() = langs[from.selectedItemPosition]
        val toCode get() = langs[to.selectedItemPosition]
    }

    /** Page language + target language. [onOriginal] is the "Show original" button; the Translate button is wired by the caller through [Form.dialog]. */
    fun form(act: Activity, defTo: String, onOriginal: () -> Unit): Form {
        val px = act.resources.displayMetrics.density
        fun d(v: Int) = (v * px).toInt()
        val names = langs.map { name(it) }
        val box = android.widget.LinearLayout(act).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(d(24), d(8), d(24), 0) }
        fun spin(label: String, def: Int): android.widget.Spinner {
            box.addView(android.widget.TextView(act).apply { text = label; textSize = 13f; setPadding(0, d(8), 0, 0) })
            val sp = android.widget.Spinner(act); sp.adapter = android.widget.ArrayAdapter(act, android.R.layout.simple_spinner_dropdown_item, names); sp.setSelection(def); box.addView(sp); return sp }
        val from = spin(L.t(R.string.s_translate_from), 0)
        val to = spin(L.t(R.string.s_translate_to), langs.indexOf(defTo).coerceAtLeast(0))
        val dlg = AlertDialog.Builder(act).setTitle(L.t(R.string.s_translate_local)).setView(android.widget.ScrollView(act).apply { addView(box) })
            .setPositiveButton(L.t(R.string.s_translate_go), null).setNeutralButton(L.t(R.string.s_translate_original)) { _, _ -> onOriginal() }
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
        return Form(dlg, from, to)
    }

    /** Asks before any language file is downloaded. [bytes] is the engine-reported size, 0 or less when unknown. */
    fun confirm(act: Activity, bytes: Long, onDownload: () -> Unit): AlertDialog {
        val size = TranslateTool.formatSize(bytes)
        val msg = if (size.isEmpty()) L.t(R.string.s_translate_download_q_nosize) else L.f(R.string.sf_translate_download_q, size)
        return AlertDialog.Builder(act).setTitle(L.t(R.string.s_translate_local)).setMessage(msg)
            .setPositiveButton(L.t(R.string.s_translate_download)) { _, _ -> onDownload() }
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
    }

    /** Downloaded language data with sizes; empty list shows the "none" message. */
    fun models(act: Activity, have: List<Triple<String, Boolean, Long>>, onDelete: (String) -> Unit): AlertDialog {
        if (have.isEmpty()) return AlertDialog.Builder(act).setTitle(L.t(R.string.s_translate_models)).setMessage(L.t(R.string.s_translate_models_none)).setPositiveButton(L.t(R.string.s_ok), null).show()
        val names = have.map { (c, _, sz) -> name(c) + TranslateTool.formatSize(sz).let { if (it.isEmpty()) "" else " - $it" } }
        return AlertDialog.Builder(act).setTitle(L.t(R.string.s_translate_models)).setItems(names.toTypedArray()) { _, i -> deleteConfirm(act, have[i].first, onDelete) }
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
    }

    fun deleteConfirm(act: Activity, code: String, onDelete: (String) -> Unit): AlertDialog =
        AlertDialog.Builder(act).setMessage(L.f(R.string.sf_translate_delete_q, name(code)))
            .setPositiveButton(L.t(R.string.s_translate_delete)) { _, _ -> onDelete(code) }.setNegativeButton(L.t(R.string.s_cancel), null).show()
}
