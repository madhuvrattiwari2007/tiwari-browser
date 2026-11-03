package com.tiwari.browser

import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** tiwari://offline: the saved reader-text copies. Reading is native (no web fetch). Opening the original page is a separate tap. Nothing updates by itself. */
class OfflineActivity : AppCompatActivity() {
    private val dk get() = Theme.dark(this)
    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()
    private lateinit var col: LinearLayout
    private lateinit var store: OfflineStore
    private lateinit var searchBox: android.widget.EditText
    internal var hits: List<OfflineSearch.Hit>? = null
    private var shortNote = false
    private val token = java.util.concurrent.atomic.AtomicInteger()
    /** Searches the saved text in the background. A newer search or an edit to empty drops the older result. Nothing is read from the network. */
    internal fun runSearch(q: String, sync: Boolean = false) {
        if (OfflineSearch.clean(q).length < OfflineSearch.MIN) { token.incrementAndGet(); hits = null; shortNote = true; render(); return }
        shortNote = false
        val my = token.incrementAndGet(); val l = store.list(); if (l.unreadable) return
        val work = { val r = OfflineSearch.run(l.items, { store.readText(it) }, q, { token.get() != my }); val post = { if (token.get() == my) { hits = r; render() } }; if (sync) post() else runOnUiThread(post) }
        if (sync) work() else Thread(work).start()
    }
    override fun onDestroy() { token.incrementAndGet(); super.onDestroy() }   // a search still running for a closed screen stops and its result is dropped
    override fun onResume() { super.onResume(); L.ctx = this; render() }
    override fun onCreate(b: Bundle?) {
        Motion.pageIn(this)
        Theme.apply(this); Look.applyAccentTheme(this)
        super.onCreate(b)
        L.ctx = this; store = OfflineStore(java.io.File(filesDir, "offline"))
        Theme.bars(window, dk)
        val ink = if (dk) 0xFFEDEEF3.toInt() else Color.parseColor("#1B1D2A")
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Look.screenBg(this@OfflineActivity, dk)) }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { v, i ->
            val s = i.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            v.setPadding(s.left, s.top, s.right, s.bottom); androidx.core.view.WindowInsetsCompat.CONSUMED }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(4), 0, px(12), 0); setBackgroundColor(Look.barBg(this@OfflineActivity, dk)) }
        bar.addView(TextView(this).apply { text = "\u2190"; textSize = 22f; gravity = Gravity.CENTER; setTextColor(ink); contentDescription = L.t(R.string.s_back)
            layoutParams = LinearLayout.LayoutParams(px(48), px(56)); setOnClickListener { finish() } })
        bar.addView(TextView(this).apply { text = L.t(R.string.s_off_title); textSize = 20f; setTextColor(ink); setTypeface(typeface, android.graphics.Typeface.BOLD) })
        root.addView(bar)
        col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(20), px(12), px(20), px(24)) }
        searchBox = android.widget.EditText(this).apply {
            hint = L.t(R.string.s_off_search_hint); setHintTextColor(Color.parseColor("#6B6F80")); setTextColor(ink); textSize = 15f; isSingleLine = true; imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            background = Look.card(this@OfflineActivity, dk, px(24)); setPadding(px(16), 0, px(16), 0)
            setOnEditorActionListener { _, a, _ -> if (a == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) { runSearch(text.toString()); true } else false }
            addTextChangedListener(object : android.text.TextWatcher { override fun afterTextChanged(e: android.text.Editable?) { if (e.isNullOrBlank() && hits != null) { token.incrementAndGet(); hits = null; shortNote = false; render() } }
                override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}; override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {} }) }
        root.addView(searchBox, LinearLayout.LayoutParams(-1, px(48)).apply { setMargins(px(12), px(8), px(12), 0) })
        root.addView(ScrollView(this).apply { addView(col) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }
    internal fun render() {
        val ink = if (dk) 0xFFEDEEF3.toInt() else Color.parseColor("#1B1D2A")
        val sub = if (dk) 0xFFA0A3B1.toInt() else Color.parseColor("#6B6F80")
        col.removeAllViews()
        fun tv(t: String, size: Float, c: Int, pad: Int = 6) = TextView(this).apply { text = t; textSize = size; setTextColor(c); setPadding(0, px(pad), 0, px(pad)) }
        val l = store.list()
        if (l.unreadable) {
            col.addView(tv(L.t(R.string.s_off_unreadable), 14f, 0xFFC62828.toInt()))
            col.addView(tv(L.t(R.string.s_off_recover), 16f, Look.accent(this, dk), 14).apply { setTypeface(typeface, android.graphics.Typeface.BOLD); setOnClickListener { showRecovery() } })
            col.addView(tv(L.t(R.string.s_off_reset), 16f, Look.accent(this, dk), 14).apply { setTypeface(typeface, android.graphics.Typeface.BOLD); setOnClickListener { confirmClear(-1) } })
            return
        }
        col.addView(tv(L.t(R.string.s_off_sub), 13f, sub))
        col.addView(tv(L.f(R.string.sf_off_stats, l.items.size, fmtBytes(store.diskBytes()), fmtBytes(OfflineStore.MAX_TOTAL_BYTES.toLong())), 13f, sub))
        val left = store.leftovers()
        if (left.isNotEmpty()) {
            col.addView(tv(L.f(R.string.sf_off_leftover, left.size, fmtBytes(left.sumOf { it.second })), 13f, 0xFFC62828.toInt()).apply { setOnClickListener { showRecovery() } })
            col.addView(tv(L.t(R.string.s_off_leftover_delete), 15f, Look.accent(this, dk), 8).apply { setTypeface(typeface, android.graphics.Typeface.BOLD); setOnClickListener {
                AlertDialog.Builder(this@OfflineActivity).setMessage(L.f(R.string.sf_off_leftover_q, left.size)).setPositiveButton(L.t(R.string.s_delete)) { _, _ -> if (store.deleteLeftovers() == 0) Toast.makeText(this@OfflineActivity, L.t(R.string.s_off_deleted), Toast.LENGTH_SHORT).show() else Toast.makeText(this@OfflineActivity, L.t(R.string.s_off_failed), Toast.LENGTH_LONG).show(); render() }.setNegativeButton(L.t(R.string.s_cancel), null).show() } })
        }
        if (shortNote) col.addView(tv(L.t(R.string.s_off_search_short), 13f, sub))
        val hs = hits?.filter { h -> l.items.any { it.id == h.item.id } }
        if (hs != null) col.addView(tv(if (hs.isEmpty()) L.t(R.string.s_off_search_none) else L.f(R.string.sf_off_search_n, hs.size), 13f, sub))
        if (hs == null && l.items.isEmpty()) col.addView(tv(L.t(R.string.s_off_none), 15f, ink, 16))
        val df = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
        (hs?.map { it.item } ?: l.items).forEachIndexed { idx, it0 ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, px(10), 0, px(10)); isClickable = true; setOnClickListener { read(it0) } }
            row.addView(tv(it0.title.ifBlank { hostOf(it0.url) }, 16f, ink, 0))
            row.addView(tv(hostOf(it0.url) + "  \u2022  " + df.format(Date(it0.savedAt)) + "  \u2022  " + fmtBytes(it0.bytes.toLong()), 12.5f, sub, 2))
            hs?.get(idx)?.snippet?.takeIf { it.isNotBlank() }?.let { row.addView(tv(it, 13f, ink, 2)) }
            col.addView(row)
        }
        if (hs == null && l.items.isNotEmpty()) col.addView(tv(L.t(R.string.s_off_delete_all), 15f, 0xFFC62828.toInt(), 18).apply { setTypeface(typeface, android.graphics.Typeface.BOLD); setOnClickListener { confirmClear(l.items.size) } })
    }
    internal fun showRecovery() {
        val r = store.recovery()
        val names = listOf("index.json") + (if (r.indexTmp >= 0) listOf("index.json.tmp") else emptyList()) + r.files.map { it.first }
        val sizes = r.files.toMap()
        val head = L.f(R.string.sf_off_recover_head, r.indexText.length, r.files.size, fmtBytes(r.files.sumOf { it.second }))
        val dlgBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(20), px(8), px(20), 0) }
        dlgBox.addView(TextView(this).apply { text = head; textSize = 14f; setPadding(0, 0, 0, px(8)) })
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        lateinit var dlg: AlertDialog
        names.forEachIndexed { i, n ->
            list.addView(TextView(this).apply { text = if (i == 0) n else if (n == "index.json.tmp") n + "  (" + r.indexTmp + " B)" else n + "  (" + sizes[n] + " B)"; textSize = 14f; typeface = android.graphics.Typeface.MONOSPACE; setTextColor(Look.accent(this@OfflineActivity, dk)); setPadding(0, px(10), 0, px(10))
                setOnClickListener { showRecovered(n, if (i == 0) r.indexText else store.readRecovered(n)) } })
        }
        dlgBox.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(-1, -2))
        dlg = AlertDialog.Builder(this).setTitle(L.t(R.string.s_off_recover)).setView(dlgBox).setNegativeButton(L.t(R.string.s_close), null).show()
    }
    internal fun showRecovered(name: String, text: String?) {
        if (text == null) { Toast.makeText(this, L.t(R.string.s_off_gone), Toast.LENGTH_LONG).show(); return }
        OriginalsDialog.show(this, name, L.t(R.string.s_off_unreadable) + (if (name.endsWith(".tmp")) "\n" + L.t(R.string.s_off_tmp_note) else ""), text, L.t(R.string.s_note_copy), {
            (getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("offline", text))
            Toast.makeText(this, L.t(R.string.s_copied), Toast.LENGTH_SHORT).show() })
    }
    private fun hostOf(u: String) = try { java.net.URI(u).host?.removePrefix("www.") ?: u } catch (e: Exception) { u }
    private fun fmtBytes(b: Long) = if (b >= 1_000_000) String.format(Locale.getDefault(), "%.1f MB", b / 1_000_000.0) else String.format(Locale.getDefault(), "%d KB", (b + 999) / 1000)
    private fun confirmClear(n: Int) {
        AlertDialog.Builder(this).setMessage(if (n < 0) L.t(R.string.s_off_reset_warn) else L.f(R.string.sf_off_delete_all_q, n))
            .setPositiveButton(L.t(R.string.s_delete)) { _, _ -> if (store.clear()) { Toast.makeText(this, L.t(R.string.s_off_deleted), Toast.LENGTH_SHORT).show(); render() } else Toast.makeText(this, L.t(R.string.s_off_failed), Toast.LENGTH_LONG).show() }
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
    }
    internal fun read(item: OfflineStore.Item) {
        val body = store.readText(item)
        if (body.isNullOrBlank()) { Toast.makeText(this, L.t(R.string.s_off_gone), Toast.LENGTH_LONG).show(); return }
        val dlg = android.app.Dialog(this, android.R.style.Theme_Material_NoActionBar_Fullscreen)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(if (dk) 0xFF171724.toInt() else 0xFFF8F8FC.toInt()) }
        val ink = if (dk) 0xFFA0A3B1.toInt() else Color.parseColor("#6B6F80")
        box.addView(TextView(this).apply { this.text = L.f(R.string.sf_off_saved_on, SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(item.savedAt))); textSize = 13f; setTextColor(ink); setPadding(px(20), px(14), px(20), 0) })
        val sv = ReaderView.build(this, ReaderTool.pickTitle(item.title, item.url), ReaderTool.paragraphs(body), item.gated, dk, Cfg.textScale(this) / 100f)
        sv.descendantFocusability = android.view.ViewGroup.FOCUS_BEFORE_DESCENDANTS; sv.isFocusable = true; sv.isFocusableInTouchMode = true; sv.requestFocus(); sv.viewTreeObserver.addOnGlobalLayoutListener(object : android.view.ViewTreeObserver.OnGlobalLayoutListener { var n = 0; override fun onGlobalLayout() { if (n++ < 3) sv.scrollTo(0, 0) } })           // start at the title and the note, not at the first paragraph
        box.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))
        val btns = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(px(4), px(4), px(4), px(8)) }
        fun b(label: String, tap: () -> Unit) = TextView(this).apply { this.text = label; textSize = 14f; gravity = Gravity.CENTER; setTextColor(Look.accent(this@OfflineActivity, dk)); setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(px(6), px(12), px(6), px(12)); setOnClickListener { tap() } }.also { btns.addView(it, LinearLayout.LayoutParams(0, -2, 1f)) }
        b(L.t(R.string.s_off_open_orig)) { dlg.dismiss(); if (item.url.startsWith("https://") || item.url.startsWith("http://")) try { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(item.url)).setClass(this, MainActivity::class.java)) } catch (e: Exception) { } }
        b(L.t(R.string.s_delete)) { AlertDialog.Builder(this).setMessage(L.t(R.string.s_off_delete_q))
            .setPositiveButton(L.t(R.string.s_delete)) { _, _ ->
                if (store.delete(item.id)) { dlg.dismiss(); Toast.makeText(this, L.t(R.string.s_off_deleted), Toast.LENGTH_SHORT).show(); render() }
                else if (store.find(item.url) == null) { dlg.dismiss(); Toast.makeText(this, L.t(R.string.s_off_delete_partial), Toast.LENGTH_LONG).show(); render() }   // off the list, file still on disk: say so
                else Toast.makeText(this, L.t(R.string.s_off_failed), Toast.LENGTH_LONG).show() }
            .setNegativeButton(L.t(R.string.s_cancel), null).show() }
        b(L.t(R.string.s_close)) { dlg.dismiss() }
        box.addView(btns)
        dlg.setContentView(box); dlg.setCanceledOnTouchOutside(false); dlg.show()
    }
}
