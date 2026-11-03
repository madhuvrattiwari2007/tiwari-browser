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

/** Local history screen: pages opened in normal tabs on this phone. */
class HistoryActivity : AppCompatActivity() {
    private val dk get() = Theme.dark(this)
    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()
    override fun onResume() { super.onResume(); L.ctx = this
        BookmarkStore.onBlocked = { r -> run { android.widget.Toast.makeText(this, L.t(when (r) { BookmarkStore.UNREADABLE -> R.string.s_bm_unreadable_blocked; BookmarkStore.FULL -> R.string.s_bm_full; BookmarkStore.PENDING -> R.string.s_bk_pending; else -> R.string.s_bm_save_blocked }), android.widget.Toast.LENGTH_LONG).show() } }   // shown at once; callers only show success after BookmarkStore.put returns true
    }
    /** Saves the history list as a CSV to a place the user picks. Nothing is written until they pick one. */
    private val exportCsv = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            val items = LocalHistory.all(this)
            Thread {
                val ok = try { contentResolver.openOutputStream(uri)?.use { it.write(HistoryExport.csv(items).toByteArray(Charsets.UTF_8)) } != null } catch (e: Exception) { false }
                runOnUiThread { android.widget.Toast.makeText(this, if (ok) L.f(R.string.sf_history_exported, items.size) else L.t(R.string.s_history_export_failed), android.widget.Toast.LENGTH_SHORT).show() }
            }.start()
        }
    }
    override fun onCreate(b: Bundle?) {
        Motion.pageIn(this)
        Theme.apply(this); Look.applyAccentTheme(this)
        super.onCreate(b)
        L.ctx = this
        Theme.bars(window, dk)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Look.screenBg(this@HistoryActivity, dk)) }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { v, i ->
            val s = i.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            v.setPadding(s.left, s.top, s.right, s.bottom); androidx.core.view.WindowInsetsCompat.CONSUMED }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(4), 0, px(12), 0); setBackgroundColor(Look.barBg(this@HistoryActivity, dk)) }
        bar.addView(TextView(this).apply { text = "\u2190"; textSize = 22f; gravity = Gravity.CENTER; contentDescription = L.t(R.string.s_back)
            layoutParams = LinearLayout.LayoutParams(px(48), px(56)); setOnClickListener { finish() } })
        bar.addView(TextView(this).apply { text = L.t(R.string.s_history); textSize = 20f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        bar.addView(TextView(this).apply { text = L.t(R.string.s_history_export); textSize = 15f; setTextColor(if (dk) 0xFFEDEEF3.toInt() else Color.parseColor("#1B1D2A")); setPadding(px(12), px(12), px(12), px(12))
            contentDescription = L.t(R.string.s_history_export_desc)
            setOnClickListener { try { exportCsv.launch("tiwari-history.csv") } catch (e: Exception) { android.widget.Toast.makeText(this@HistoryActivity, L.t(R.string.s_history_export_failed), android.widget.Toast.LENGTH_SHORT).show() } } })
        bar.addView(TextView(this).apply { text = L.t(R.string.s_clear); textSize = 15f; setTextColor(Color.parseColor("#C62828")); setPadding(px(12), px(12), px(12), px(12))
            contentDescription = L.t(R.string.s_clear_browsing_history)
            setOnClickListener {
                val labels = arrayOf(L.t(R.string.s_clear_last_hour), L.t(R.string.s_clear_last_day), L.t(R.string.s_clear_older_30), L.t(R.string.s_clear_everything))
                var pick = -1
                val dlg = AlertDialog.Builder(this@HistoryActivity).setTitle(L.t(R.string.s_clear_browsing_history_6926))
                    .setSingleChoiceItems(labels, -1) { dd, w -> pick = w; (dd as AlertDialog).getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = true }
                    .setPositiveButton(L.t(R.string.s_clear)) { _, _ ->
                        when (pick) {
                            0 -> LocalHistory.clearSince(this@HistoryActivity, System.currentTimeMillis() - 3600_000L)
                            1 -> LocalHistory.clearSince(this@HistoryActivity, System.currentTimeMillis() - 86_400_000L)
                            2 -> LocalHistory.removeOlderThan(this@HistoryActivity, System.currentTimeMillis() - 30L * 86_400_000L)
                            3 -> LocalHistory.clear(this@HistoryActivity)
                        }
                        if (pick >= 0) recreate() }
                    .setNegativeButton(L.t(R.string.s_cancel), null).show()
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false } })
        root.addView(bar)
        val inkCol = if (dk) 0xFFEDEEF3.toInt() else Color.parseColor("#1B1D2A")
        val subCol = if (dk) 0xFFA0A3B1.toInt() else Color.parseColor("#6B6F80")
        val search = android.widget.EditText(this).apply {
            hint = L.t(R.string.s_search_history); setHintTextColor(subCol); setTextColor(inkCol); textSize = 15f; isSingleLine = true
            background = Look.card(this@HistoryActivity, dk, px(24))
            setPadding(px(16), 0, px(16), 0) }
        root.addView(search, LinearLayout.LayoutParams(-1, px(48)).apply { setMargins(px(12), px(8), px(12), 0) })
        val sv = android.widget.ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(12), px(8), px(12), px(24)) }
        sv.addView(col); root.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))
        var items = LocalHistory.all(this)
        val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
        fun renderList(q: String) {
            col.removeAllViews()
            col.addView(TextView(this).apply { textSize = 13f; setTextColor(subCol); setPadding(px(8), px(4), px(8), px(8))
                text = if (items.isEmpty()) L.t(R.string.s_no_history_on_this_phone_private) else L.t(R.string.s_stored_on_this_phone_only_private) })
            val top = if (q.isBlank()) ListTools.topHosts(items.map { it.url }, 6) else emptyList()
            if (top.isNotEmpty()) {
                col.addView(TextView(this).apply { text = L.t(R.string.s_most_visited); textSize = 13f; setTypeface(typeface, android.graphics.Typeface.BOLD); setTextColor(subCol); setPadding(px(8), px(6), px(8), px(4)) })
                val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(px(4), 0, px(4), px(6)) }
                top.forEach { (host, cnt) -> chips.addView(TextView(this).apply { text = host + " \u00b7 " + cnt; textSize = 13f; setTextColor(if (Theme.dark(this@HistoryActivity)) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()); setPadding(px(14), px(8), px(14), px(8))
                    background = android.graphics.drawable.GradientDrawable().apply { setColor(if (Theme.dark(this@HistoryActivity)) 0xFF2A2C3A.toInt() else 0xFFFFFFFF.toInt()); cornerRadius = px(18).toFloat() }
                    contentDescription = L.f(R.string.sf_filter_by_site, host)
                    setOnClickListener { search.setText(host); search.setSelection(host.length) } }, LinearLayout.LayoutParams(-2, -2).apply { setMargins(px(4), 0, px(4), 0) }) }
                col.addView(android.widget.HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(chips) })
            }
            val shown = LocalHistory.filter(items, q)
            if (items.isNotEmpty() && shown.isEmpty()) col.addView(TextView(this).apply { text = L.t(R.string.s_no_matches); textSize = 14f; setTextColor(subCol); setPadding(px(8), px(8), px(8), px(8)) })
            if (q.isNotBlank() && shown.isNotEmpty()) {
                val urls = TabTools.openAllUrls(shown.map { it.url }, Int.MAX_VALUE)
                col.addView(LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(8), px(4), px(8), px(4))
                    addView(TextView(this@HistoryActivity).apply { text = L.f(R.string.sf_pages_found, shown.size); textSize = 13f; setTextColor(subCol); layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
                    addView(TextView(this@HistoryActivity).apply { text = L.t(R.string.s_copy_these_links); textSize = 13f; setTextColor(Look.accent(this@HistoryActivity, dk)); setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(px(10), px(10), px(4), px(10))
                        setOnClickListener {
                            (getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("links", urls.joinToString("\n")))
                            android.widget.Toast.makeText(this@HistoryActivity, L.f(R.string.sf_links_copied, urls.size), android.widget.Toast.LENGTH_SHORT).show() } }) })
            }
            var lastDay = Long.MIN_VALUE
            val zone = java.time.ZoneId.systemDefault(); val nowMs = System.currentTimeMillis()
            val dayFmt = SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault())
            shown.forEach { h ->
            val dk0 = ListTools.dayKey(h.ts, zone)
            if (dk0 != lastDay) { lastDay = dk0
                val dd0 = ListTools.dayDiff(h.ts, nowMs, zone)
                val st0 = ListTools.dayStats(shown.map { it.ts to it.url }, dk0, zone)
                col.addView(TextView(this).apply { text = (if (dd0 == 0L) L.t(R.string.s_today) else if (dd0 == 1L) L.t(R.string.s_yesterday) else dayFmt.format(Date(h.ts))) + "  \u00B7  " + L.f(R.string.sf_day_stats, st0.first, st0.second); textSize = 13f; setTypeface(typeface, android.graphics.Typeface.BOLD); setTextColor(subCol); setPadding(px(8), px(10), px(8), px(4))
                    val dayTs = h.ts; val dayName = text.toString().substringBefore("  \u00B7  ")
                    contentDescription = dayName + ", " + L.t(R.string.s_delete_this_day)
                    setOnLongClickListener {
                        val (from, to) = ListTools.dayBounds(dayTs, zone)
                        val cnt = items.count { it.ts >= from && it.ts < to }
                        val dayUrls = TabTools.openAllUrls(items.filter { it.ts >= from && it.ts < to }.map { it.url }, Int.MAX_VALUE)
                        AlertDialog.Builder(this@HistoryActivity).setTitle(dayName).setItems(arrayOf(L.t(R.string.s_copy_these_links) + " (" + dayUrls.size + ")", L.t(R.string.s_delete_this_day))) { _, w ->
                          if (w == 0) {
                            (getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("links", dayUrls.joinToString("\n")))
                            android.widget.Toast.makeText(this@HistoryActivity, L.f(R.string.sf_links_copied, dayUrls.size), android.widget.Toast.LENGTH_SHORT).show()
                          } else
                        AlertDialog.Builder(this@HistoryActivity).setTitle(L.t(R.string.s_delete_this_day)).setMessage(L.f(R.string.sf_delete_day_q, cnt, dayName))
                            .setPositiveButton(L.t(R.string.s_delete)) { _, _ -> LocalHistory.removeBetween(this@HistoryActivity, from, to); items = LocalHistory.all(this@HistoryActivity); renderList(search.text.toString()) }
                            .setNegativeButton(L.t(R.string.s_cancel), null).show() }.show(); true } }) }
            val outer = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL
                background = Look.card(this@HistoryActivity, dk, px(if (Look.fresh(this@HistoryActivity)) 18 else 12))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = px(6) } }
            val r = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(10), px(8), px(10)); isClickable = true; isFocusable = true
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                setOnClickListener { setResult(RESULT_OK, Intent().putExtra("action", "open").putExtra("url", h.url)); finish() }
                setOnLongClickListener {
                    AlertDialog.Builder(this@HistoryActivity).setTitle(if (h.title.isBlank()) h.url else h.title)
                        .setItems(arrayOf(L.t(R.string.s_open_in_new_tab), L.t(R.string.s_copy_link), L.t(R.string.s_share_link), L.t(R.string.s_add_bookmark), L.t(R.string.s_save_link_later), L.t(R.string.s_open_in_private_tab), L.f(R.string.sf_delete_site_history, LocalHistory.hostOf(h.url) ?: h.url))) { _, w ->
                            if (w == 0) { setResult(RESULT_OK, Intent().putExtra("action", "newtab").putExtra("url", h.url)); finish() }
                            else if (w == 1) { (getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("link", h.url)); android.widget.Toast.makeText(this@HistoryActivity, L.t(R.string.s_link_copied), android.widget.Toast.LENGTH_SHORT).show() }
                            else if (w == 2) { try { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, h.url), null)) } catch (e: Exception) { } }
                            else if (w == 3) { val bp = getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE)
                                val bmOk = BookmarkStore.put(bp, "bookmarks", Bookmarks.add(Bookmarks.decode(bp.getString("bookmarks", null)), Bookmarks.Entry(h.title, h.url)))
                                if (bmOk) android.widget.Toast.makeText(this@HistoryActivity, L.t(R.string.s_bookmark_saved), android.widget.Toast.LENGTH_SHORT).show() }
                            else if (w == 4) { val bp = getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE)
                                val bmOk = BookmarkStore.put(bp, "readlater", Bookmarks.add(Bookmarks.decode(bp.getString("readlater", null)), Bookmarks.Entry(h.title, h.url)))
                                if (bmOk) android.widget.Toast.makeText(this@HistoryActivity, L.t(R.string.s_read_later_saved), android.widget.Toast.LENGTH_SHORT).show() }
                            else if (w == 5) { setResult(RESULT_OK, Intent().putExtra("action", "newprivtab").putExtra("url", h.url)); finish() }
                            else { val host = LocalHistory.hostOf(h.url)
                                if (host != null) AlertDialog.Builder(this@HistoryActivity).setTitle(L.f(R.string.sf_delete_site_history, host))
                                    .setMessage(L.f(R.string.sf_delete_site_history_q, LocalHistory.countHost(this@HistoryActivity, host), host))
                                    .setPositiveButton(L.t(R.string.s_delete)) { _, _ -> LocalHistory.removeHost(this@HistoryActivity, host); items = LocalHistory.all(this@HistoryActivity); renderList(search.text.toString()) }
                                    .setNegativeButton(L.t(R.string.s_cancel), null).show() } }.show()
                    true } }
            r.addView(TextView(this).apply { text = if (h.title.isBlank()) h.url else h.title; textSize = 15f; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setTextColor((if (dk) 0xFFEDEEF3.toInt() else Color.parseColor("#1B1D2A"))) })
            r.addView(TextView(this).apply { text = fmt.format(Date(h.ts)) + "  " + h.url; textSize = 12f; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setTextColor(subCol) })
            Motion.press(r)
            outer.addView(r)
            outer.addView(TextView(this).apply { text = "\u2715"; textSize = 16f; setTextColor(subCol); setPadding(px(14), px(12), px(14), px(12)); contentDescription = L.t(R.string.s_history_remove_entry)
                setOnClickListener { LocalHistory.removeEntry(this@HistoryActivity, h.url, h.ts); items = LocalHistory.all(this@HistoryActivity); renderList(search.text.toString()) } })
            col.addView(outer)
            }
        }
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) { renderList(s?.toString() ?: "") }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        renderList("")
        setContentView(root)
    }
    override fun finish() { super.finish(); Motion.pageOut(this) }
}
