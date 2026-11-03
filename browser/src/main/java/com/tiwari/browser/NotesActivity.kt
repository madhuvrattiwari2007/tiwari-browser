package com.tiwari.browser

import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.text.InputFilter
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Notes screen: list, add, edit, delete. Everything is typed by the user and stays on this phone. Copy is an explicit tap. */
class NotesActivity : AppCompatActivity() {
    private val dk get() = Theme.dark(this)
    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()
    private lateinit var col: LinearLayout
    override fun onResume() { super.onResume(); L.ctx = this }
    override fun onCreate(b: Bundle?) {
        Motion.pageIn(this)
        Theme.apply(this); Look.applyAccentTheme(this)
        super.onCreate(b)
        L.ctx = this
        Theme.bars(window, dk)
        val ink = if (dk) 0xFFEDEEF3.toInt() else Color.parseColor("#1B1D2A")
        val sub = if (dk) 0xFFA0A3B1.toInt() else Color.parseColor("#6B6F80")
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Look.screenBg(this@NotesActivity, dk)) }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { v, i ->
            val s = i.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            v.setPadding(s.left, s.top, s.right, s.bottom); androidx.core.view.WindowInsetsCompat.CONSUMED }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(4), 0, px(12), 0); setBackgroundColor(Look.barBg(this@NotesActivity, dk)) }
        bar.addView(TextView(this).apply { text = "\u2190"; textSize = 22f; gravity = Gravity.CENTER; contentDescription = L.t(R.string.s_back)
            layoutParams = LinearLayout.LayoutParams(px(48), px(56)); setOnClickListener { finish() } })
        bar.addView(TextView(this).apply { text = L.t(R.string.s_notes); textSize = 20f; setTypeface(typeface, android.graphics.Typeface.BOLD); layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        bar.addView(TextView(this).apply { text = L.t(R.string.s_note_add); textSize = 15f; setTypeface(typeface, android.graphics.Typeface.BOLD); setTextColor(Look.accent(this@NotesActivity, dk)); setPadding(px(12), px(12), px(12), px(12))
            setOnClickListener { edit(null) } })
        root.addView(bar)
        val sv = android.widget.ScrollView(this)
        col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(12), px(8), px(12), px(24)) }
        sv.addView(col); root.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        render(ink, sub)
    }
    private fun render(ink: Int = if (dk) 0xFFEDEEF3.toInt() else Color.parseColor("#1B1D2A"), sub: Int = if (dk) 0xFFA0A3B1.toInt() else Color.parseColor("#6B6F80")) {
        col.removeAllViews()
        val loaded = Notes.load(this); val items = loaded.notes
        if (loaded.unreadable > 0 || Notes.originals(this).isNotEmpty()) {
            if (loaded.unreadable > 0) col.addView(TextView(this).apply { text = L.f(R.string.sf_notes_unreadable, loaded.unreadable); textSize = 13.5f; setTextColor(Color.parseColor("#C62828")); setPadding(px(8), px(4), px(8), px(4)) })
            col.addView(TextView(this).apply { text = L.t(R.string.s_notes_view_orig); textSize = 14f; setTypeface(typeface, android.graphics.Typeface.BOLD); setTextColor(Look.accent(this@NotesActivity, dk)); setPadding(px(8), px(4), px(8), px(10))
                setOnClickListener { showOriginals() } })
        }
        col.addView(TextView(this).apply { textSize = 13f; setTextColor(sub); setPadding(px(8), px(4), px(8), px(8)); text = L.t(if (items.isEmpty()) R.string.s_notes_empty else R.string.s_notes_info) })
        val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
        items.forEach { n ->
            col.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(px(16), px(12), px(16), px(12)); background = Look.card(this@NotesActivity, dk, px(16))
                addView(TextView(this@NotesActivity).apply { text = n.title(); textSize = 16f; setTextColor(ink); setTypeface(typeface, android.graphics.Typeface.BOLD); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                n.preview().takeIf { it.isNotEmpty() }?.let { p -> addView(TextView(this@NotesActivity).apply { text = p; textSize = 14f; setTextColor(sub); maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(0, px(4), 0, 0) }) }
                addView(TextView(this@NotesActivity).apply { text = fmt.format(Date(n.ts)); textSize = 12f; setTextColor(sub); setPadding(0, px(6), 0, 0) })
                setOnClickListener { edit(n) } }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, px(4), 0, px(4)) })
        }
    }
    private fun edit(n: Notes.Note?) {
        val et = EditText(this).apply { setText(n?.text ?: ""); hint = L.t(R.string.s_note_hint); minLines = 5; gravity = Gravity.TOP; filters = arrayOf(object : InputFilter.LengthFilter(Notes.MAX_CHARS) { override fun filter(s: CharSequence?, st: Int, en: Int, d: android.text.Spanned?, ds: Int, de: Int): CharSequence? =
                super.filter(s, st, en, d, ds, de).also { if (it != null) android.widget.Toast.makeText(this@NotesActivity, L.t(R.string.s_note_too_long), android.widget.Toast.LENGTH_LONG).show() } })
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES; setSelection(text.length) }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(20), px(8), px(20), 0); addView(et, LinearLayout.LayoutParams(-1, -2)) }
        val b = AlertDialog.Builder(this).setTitle(L.t(R.string.s_notes)).setView(box)
            .setPositiveButton(L.t(R.string.s_save)) { _, _ ->
                when (val r = Notes.put(Notes.load(this).notes, n?.id, et.text.toString(), System.currentTimeMillis())) {
                    is Notes.Put.Ok -> { if (Notes.save(this, r.notes)) render() else android.widget.Toast.makeText(this, L.t(if (Notes.restorePending(this)) R.string.s_bk_pending else R.string.s_notes_save_blocked), android.widget.Toast.LENGTH_LONG).show() }
                    Notes.Put.Blank -> if (n != null) android.widget.Toast.makeText(this, L.t(R.string.s_note_empty_kept), android.widget.Toast.LENGTH_LONG).show()
                    Notes.Put.Full -> android.widget.Toast.makeText(this, L.t(R.string.s_notes_full), android.widget.Toast.LENGTH_LONG).show()
                    Notes.Put.TooLong -> android.widget.Toast.makeText(this, L.t(R.string.s_note_too_long), android.widget.Toast.LENGTH_LONG).show()
                } }
            .setNegativeButton(L.t(R.string.s_cancel), null)
        if (n != null) b.setNeutralButton(L.t(R.string.s_delete)) { _, _ ->
            AlertDialog.Builder(this).setMessage(L.t(R.string.s_note_delete_q)).setPositiveButton(L.t(R.string.s_delete)) { _, _ -> if (Notes.save(this, Notes.remove(Notes.load(this).notes, n.id))) render() else android.widget.Toast.makeText(this, L.t(R.string.s_notes_save_blocked), android.widget.Toast.LENGTH_LONG).show() }
                .setNegativeButton(L.t(R.string.s_cancel), null).show() }
        val dlg = b.show()
        // A refused save keeps the editor open with the typed text, so nothing typed is lost.
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val r = Notes.put(Notes.load(this).notes, n?.id, et.text.toString(), System.currentTimeMillis())
            if (r is Notes.Put.Ok) { if (Notes.save(this, r.notes)) { dlg.dismiss(); render() } else android.widget.Toast.makeText(this, L.t(if (Notes.restorePending(this)) R.string.s_bk_pending else R.string.s_notes_save_blocked), android.widget.Toast.LENGTH_LONG).show() }
            else { when (r) { Notes.Put.Blank -> if (n != null) android.widget.Toast.makeText(this, L.t(R.string.s_note_empty_kept), android.widget.Toast.LENGTH_LONG).show(); Notes.Put.Full -> android.widget.Toast.makeText(this, L.t(R.string.s_notes_full), android.widget.Toast.LENGTH_LONG).show(); else -> android.widget.Toast.makeText(this, L.t(R.string.s_note_too_long), android.widget.Toast.LENGTH_LONG).show() }; dlg.dismiss() } }
        if (n != null) box.addView(TextView(this).apply { text = L.t(R.string.s_note_copy); textSize = 14f; setTextColor(Look.accent(this@NotesActivity, dk)); setPadding(px(12), px(12), px(4), px(12))
            setOnClickListener { (getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("note", et.text.toString()))
                android.widget.Toast.makeText(this@NotesActivity, L.t(R.string.s_copied), android.widget.Toast.LENGTH_SHORT).show() } })
    }

    /** Shows the unreadable text exactly as stored. Copy is an explicit tap; nothing is shared or restored automatically. */
    private fun showOriginals() {
        val text = Notes.originals(this).joinToString("\n\n----\n\n")
        OriginalsDialog.show(this, L.t(R.string.s_notes_view_orig), L.t(R.string.s_notes_orig_note), text, L.t(R.string.s_note_copy), {
            (getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("notes", text))
            android.widget.Toast.makeText(this, L.t(R.string.s_copied), android.widget.Toast.LENGTH_SHORT).show() })
    }
}
