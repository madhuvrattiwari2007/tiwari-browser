package com.tiwari.browser

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.text.InputFilter
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.util.Calendar
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession.PromptDelegate as PD
import org.mozilla.geckoview.GeckoSession.PromptDelegate.PromptResponse as PR

/** The page's own form pop-ups as normal Android dialogs. Each prompt is answered at most once; if the engine closes it first (navigation, tab gone) the dialog just goes away without answering. */
class FormPromptUi(private val a: Activity) {
    private class Once(val p: PD.BasePrompt, val r: GeckoResult<PR>) {
        var done = false; var dlg: AlertDialog? = null; var onUpdate: ((PD.BasePrompt) -> Unit)? = null
        fun finish(make: () -> PR) { if (done || p.isComplete) return; done = true; r.complete(make()) }
        init { p.delegate = object : PD.PromptInstanceDelegate {
            override fun onPromptDismiss(prompt: PD.BasePrompt) { done = true; a0?.runOnUiThread { dlg?.dismiss() } }
            override fun onPromptUpdate(prompt: PD.BasePrompt) { a0?.runOnUiThread { if (!done) onUpdate?.invoke(prompt) } }
        } }
        var a0: Activity? = null
    }
    private fun once(p: PD.BasePrompt): Once = Once(p, GeckoResult<PR>()).also { it.a0 = a }
    private fun title(p: PD.BasePrompt, fallback: Int) = p.title?.takeIf { it.isNotBlank() }?.take(120) ?: L.t(fallback)
    private fun cancelHook(o: Once, b: AlertDialog.Builder): AlertDialog.Builder = b.setOnCancelListener { o.finish { o.p.dismiss() } }
    private fun show(o: Once, b: AlertDialog.Builder): GeckoResult<PR> { a.runOnUiThread { o.dlg = cancelHook(o, b).show() }; return o.r }

    fun text(p: PD.TextPrompt): GeckoResult<PR> {
        val o = once(p)
        val lim = FormPrompts.textLimit(p.defaultValue)
        if (lim == null) { a.runOnUiThread { Toast.makeText(a, L.t(R.string.s_form_text_too_long), Toast.LENGTH_LONG).show() }; return GeckoResult.fromValue(p.dismiss()) }
        val et = EditText(a).apply { setText(p.defaultValue ?: ""); setSingleLine(true); filters = arrayOf(InputFilter.LengthFilter(lim)); setSelection(text.length) }
        val msg = (p.message?.take(500)?.let { it + "\n" } ?: "") + L.f(R.string.sf_form_text_limit, lim)
        return show(o, AlertDialog.Builder(a).setTitle(title(p, R.string.s_message_from_page)).setMessage(msg).setView(et)
            .setPositiveButton(L.t(R.string.s_ok)) { _, _ -> o.finish { p.confirm(et.text.toString()) } }.setNegativeButton(L.t(R.string.s_cancel)) { _, _ -> o.finish { p.dismiss() } })
    }

    private fun toChoices(l: Array<PD.ChoicePrompt.Choice>?): List<FormPrompts.Choice> = l.orEmpty().map { FormPrompts.Choice(it.id, it.label, it.disabled, it.separator, it.selected, it.items?.let { k -> toChoices(k) }) }

    fun choice(p: PD.ChoicePrompt): GeckoResult<PR> {
        val o = once(p); var rows = FormPrompts.flatten(toChoices(p.choices))
        if (rows == null) { a.runOnUiThread { Toast.makeText(a, L.t(R.string.s_form_too_many), Toast.LENGTH_LONG).show() }; return GeckoResult.fromValue(p.dismiss()) }
        val multi = p.type == PD.ChoicePrompt.Type.MULTIPLE
        val lv = ListView(a)
        fun labels(r: List<FormPrompts.Row>) = r.map { it.label }
        class Ad(var r: List<FormPrompts.Row>) : ArrayAdapter<String>(a, if (multi) android.R.layout.simple_list_item_multiple_choice else android.R.layout.simple_list_item_single_choice, labels(r).toMutableList()) {
            override fun isEnabled(position: Int) = r[position].enabled
            override fun areAllItemsEnabled() = false
            override fun getView(position: Int, v: View?, g: ViewGroup): View = super.getView(position, v, g).also { x -> val row = r[position]; (x as? CheckedTextView)?.apply { isEnabled = row.enabled; if (tag == null) tag = checkMarkDrawable; if (row.header) setCheckMarkDrawable(null) else if (checkMarkDrawable == null) checkMarkDrawable = tag as? android.graphics.drawable.Drawable; setTypeface(null, if (row.header) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL); } ; x.alpha = if (row.enabled || row.header) 1f else 0.45f }
        }
        val ad = Ad(rows)
        lv.adapter = ad; lv.choiceMode = if (multi) AbsListView.CHOICE_MODE_MULTIPLE else AbsListView.CHOICE_MODE_SINGLE
        fun applyChecks(r: List<FormPrompts.Row>, keep: Set<String>?) { lv.clearChoices(); r.forEachIndexed { i, x -> if (x.enabled && (keep?.contains(x.id) ?: x.selected)) lv.setItemChecked(i, true) } }
        applyChecks(rows, null)
        fun checkedIds(): List<String> = rows!!.indices.filter { lv.isItemChecked(it) && rows!![it].enabled }.mapNotNull { rows!![it].id }
        o.onUpdate = { np -> val nb = np as? PD.ChoicePrompt; val nr = nb?.let { FormPrompts.flatten(toChoices(it.choices)) }
            if (nr == null) { Toast.makeText(a, L.t(R.string.s_form_too_many), Toast.LENGTH_LONG).show(); o.finish { p.dismiss() }; o.dlg?.dismiss() } else { rows = nr; ad.r = nr; ad.clear(); ad.addAll(labels(nr)); ad.notifyDataSetChanged(); applyChecks(nr, null) } }
        // ids can be renumbered by the engine, so the engine's own checked state is the only one trusted
        val b = AlertDialog.Builder(a).setTitle(p.message?.takeIf { it.isNotBlank() }?.take(120) ?: title(p, R.string.s_form_choose)).setView(lv)
            .setNegativeButton(L.t(R.string.s_cancel)) { _, _ -> o.finish { p.dismiss() } }
        if (multi) b.setPositiveButton(L.t(R.string.s_ok)) { _, _ -> o.finish { p.confirm(checkedIds().toTypedArray()) } }
        else lv.setOnItemClickListener { _, _, i, _ -> val id = rows!!.getOrNull(i)?.takeIf { it.enabled }?.id; if (id != null) { o.finish { p.confirm(id) }; o.dlg?.dismiss() } }
        return show(o, b)
    }

    fun color(p: PD.ColorPrompt): GeckoResult<PR> {
        val o = once(p)
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 16, 48, 0) }
        val et = EditText(a).apply { hint = L.t(R.string.s_form_color_hex); setSingleLine(true); filters = arrayOf(InputFilter.LengthFilter(7)); setText(FormPrompts.hex(p.defaultValue) ?: "#000000") }
        val sw = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }
        p.predefinedValues.orEmpty().mapNotNull { FormPrompts.hex(it) }.distinct().take(8).forEach { h ->
            sw.addView(View(a).apply { setBackgroundColor(Color.parseColor(h)); contentDescription = h; setOnClickListener { et.setText(h) } }, LinearLayout.LayoutParams(96, 96).apply { rightMargin = 16; topMargin = 16 })
        }
        col.addView(et); col.addView(sw)
        val b = AlertDialog.Builder(a).setTitle(title(p, R.string.s_form_choose)).setView(col)
            .setPositiveButton(L.t(R.string.s_ok), null).setNegativeButton(L.t(R.string.s_cancel)) { _, _ -> o.finish { p.dismiss() } }
        a.runOnUiThread { val d = cancelHook(o, b).create(); o.dlg = d; d.show()
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { val h = FormPrompts.hex(et.text.toString()); if (h == null) Toast.makeText(a, L.t(R.string.s_form_color_bad), Toast.LENGTH_SHORT).show() else { o.finish { p.confirm(h) }; d.dismiss() } } }
        return o.r
    }

    /** Date/time fields. A value outside the page's min/max is never sent: the picker reopens on the user's pick with a message. step is not applied (a step-invalid value is still sent as typed by the picker). */
    fun dateTime(p: PD.DateTimePrompt): GeckoResult<PR> {
        val o = once(p);
        val type = p.type
        a.runOnUiThread {
            val now = Calendar.getInstance()
            var d0 = FormPrompts.parseDate(p.defaultValue) ?: Triple(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH))
            var t0 = FormPrompts.parseTime(p.defaultValue) ?: (now.get(Calendar.HOUR_OF_DAY) to now.get(Calendar.MINUTE))
            fun bad() = Toast.makeText(a, L.t(R.string.s_form_out_of_range), Toast.LENGTH_LONG).show()
            lateinit var pickDate: () -> Unit
            fun pickTime(prefix: String?) {
                val td = android.app.TimePickerDialog(a, { _, h, m ->
                    val v = (prefix?.let { "${it}T" } ?: "") + FormPrompts.time(h, m)
                    if (FormPrompts.inRange(v, p.minValue, p.maxValue)) o.finish { p.confirm(v) } else { bad(); t0 = h to m; if (prefix == null) pickTime(null) else pickDate() }
                }, t0.first, t0.second, android.text.format.DateFormat.is24HourFormat(a))
                td.setOnCancelListener { o.finish { p.dismiss() } }; o.dlg = null; td.show()
            }
            pickDate = {
                var picked = false
                val dd = android.app.DatePickerDialog(a, { _, y, m, d ->
                    picked = true; d0 = Triple(y, m + 1, d)
                    when (type) {
                        PD.DateTimePrompt.Type.TIME -> {}
                        PD.DateTimePrompt.Type.DATETIME_LOCAL -> pickTime(FormPrompts.date(y, m + 1, d))
                        else -> { val v = when (type) { PD.DateTimePrompt.Type.MONTH -> FormPrompts.month(y, m + 1); PD.DateTimePrompt.Type.WEEK -> FormPrompts.week(y, m + 1, d); else -> FormPrompts.date(y, m + 1, d) }
                            if (FormPrompts.inRange(v, p.minValue, p.maxValue)) o.finish { p.confirm(v) } else { bad(); pickDate() } }
                    }
                }, d0.first, d0.second - 1, d0.third)
                FormPrompts.millis(FormPrompts.parseDate(p.minValue))?.let { dd.datePicker.minDate = it }; FormPrompts.millis(FormPrompts.pickerMax(p.maxValue))?.let { dd.datePicker.maxDate = it }
                dd.setOnCancelListener { o.finish { p.dismiss() } }; dd.setOnDismissListener { if (!picked) o.finish { p.dismiss() } }
                dd.show()
            }
            if (type == PD.DateTimePrompt.Type.TIME) pickTime(null) else pickDate()
        }
        return o.r
    }
}
