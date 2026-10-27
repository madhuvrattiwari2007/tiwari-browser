package com.tiwari.browser

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat

// Settings screen. It only changes local preferences or asks MainActivity (via result) to run an action.
// Actions: consent (OFF->ON must show the consent dialog), off, delete, clear.
class SettingsActivity : AppCompatActivity() {
    private val prefs by lazy { getSharedPreferences("tiwari", Context.MODE_PRIVATE) }
    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun done(action: String) { setResult(RESULT_OK, Intent().putExtra("action", action)); finish() }

    private val page by lazy { intent.getStringExtra("page") ?: "" }
    private val sub = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringExtra("action")?.let { done(it) } }
    private fun open(p: String) = sub.launch(Intent(this, SettingsActivity::class.java).putExtra("page", p))

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#F6F7FB")) }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { v, i ->
            val s = i.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            v.setPadding(s.left, s.top, s.right, s.bottom); androidx.core.view.WindowInsetsCompat.CONSUMED }
        // top bar: back, title, overflow with clearly named sharing actions
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(4), 0, px(4), 0); setBackgroundColor(Color.WHITE) }
        fun icon(t: String, desc: String, tap: () -> Unit) = TextView(this).apply {
            text = t; textSize = 22f; gravity = Gravity.CENTER; contentDescription = desc; setTextColor(Color.parseColor("#1B1D2A"))
            layoutParams = LinearLayout.LayoutParams(px(48), px(56)); setOnClickListener { tap() } }
        bar.addView(icon("\u2190", "Back") { finish() })
        bar.addView(TextView(this).apply { text = when (page) { "privacy" -> "Privacy and sharing"; "browsing" -> "Browsing"; "about" -> "About"; else -> "Settings" }; textSize = 20f; setTextColor(Color.parseColor("#1B1D2A"))
            setTypeface(typeface, android.graphics.Typeface.BOLD); layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        if (page == "privacy") bar.addView(icon("\u22EE", "More sharing options") {
            AlertDialog.Builder(this).setTitle("Sharing with Tiwari Ji")
                .setItems(arrayOf("Turn sharing off", "Delete shared data")) { _, w -> if (w == 0) done("off") else confirmDelete() }.show() })
        root.addView(bar)
        val sv = android.widget.ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(12), px(8), px(12), px(24)) }
        sv.addView(col); root.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))

        fun section(t: String) = col.addView(TextView(this).apply { text = t; textSize = 13f; setTextColor(Color.parseColor("#4F46E5"))
            setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(px(8), px(18), px(8), px(6)) })
        fun card(vararg rows: View) {
            val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = px(16).toFloat() } }
            rows.forEach { c.addView(it) }; col.addView(c)
        }
        fun row(title: String, sub: String?, trailing: View?, tap: () -> Unit, danger: Boolean = false): View {
            val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(16), px(12), px(16), px(12)); minimumHeight = px(60)
                isClickable = true; isFocusable = true; setOnClickListener { tap() } }
            val tx = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
            tx.addView(TextView(this).apply { text = title; textSize = 16f; setTextColor(if (danger) Color.parseColor("#C62828") else Color.parseColor("#1B1D2A")) })
            if (sub != null) tx.addView(TextView(this).apply { text = sub; textSize = 13f; setTextColor(Color.parseColor("#6B6F80")) })
            r.addView(tx); if (trailing != null) r.addView(trailing); return r
        }
        fun sw(on: Boolean) = SwitchCompat(this).apply { isChecked = on; isClickable = false; isFocusable = false }

        val sharing = prefs.getBoolean("share", false)
        fun cat(t: String, sub: String, p: String) = row(t, sub, TextView(this).apply { text = "\u203A"; textSize = 24f; setTextColor(Color.parseColor("#6B6F80")) }, { open(p) })
        when (page) {
            "privacy" -> {
        card(
            row("Private tabs", "Not shared with Tiwari Ji", null, {}),
            row("Your name", (prefs.getString("name", "")?.takeIf { it.isNotBlank() } ?: "Not set") + ". A label only. Shared only if you allow sharing.", null, { done("name") }),
            row("History on this phone", "View or clear. Separate from shared data.", null, { done("history") }),
            row("Clear browsing data", "Cookies, cache and site data on this phone. Open tabs stay.", null, {
                AlertDialog.Builder(this).setTitle("Clear browsing data?").setMessage("You will be signed out of websites. Shared history is not touched.")
                    .setPositiveButton("Clear") { _, _ -> done("clear") }.setNegativeButton("Cancel", null).show() }),
            row("Share with Tiwari Ji", if (sharing) "On. Tap to turn off." else "Off. Tap to read what is shared and choose.", sw(sharing),
                { done(if (sharing) "off" else "consent") }),
            row("Delete shared data", "Removes everything shared and turns sharing off", null, { confirmDelete() }, true))
            }
            "browsing" -> {
        val dd = sw(prefs.getBoolean("desktopDefault", false))
        card(row("Desktop site for new tabs", "Applies to tabs you open from now on", dd, {
                val n = !prefs.getBoolean("desktopDefault", false); prefs.edit().putBoolean("desktopDefault", n).apply(); dd.isChecked = n }))
            }
            "about" -> {
        card(row("TIWARI browser", "Test build, debug-signed. Version " + (try { packageManager.getPackageInfo(packageName, 0).versionName } catch (e: Exception) { "?" }), null, {}),
            row("What is shared", "Only if you allow it: your Google searches' words and a short list of public page links. Never private tabs.", null, {}))
            }
            else -> {
                card(
                    cat("Privacy and sharing", if (sharing) "Sharing with Tiwari Ji: On" else "Sharing with Tiwari Ji: Off", "privacy"),
                    cat("Browsing", if (prefs.getBoolean("desktopDefault", false)) "Desktop site for new tabs: On" else "Desktop site for new tabs: Off", "browsing"),
                    row("Downloads", "Opens this phone's downloads list", null, {
                        try { startActivity(Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        catch (e: Exception) { android.widget.Toast.makeText(this, "No downloads app found", android.widget.Toast.LENGTH_SHORT).show() } }))
                section("Advanced")
                card(cat("About", "Version and what is shared", "about"))
            }
        }
        setContentView(root)
    }

    private fun confirmDelete() = AlertDialog.Builder(this).setTitle("Delete shared data?")
        .setMessage("This removes everything shared with Tiwari Ji and turns sharing off.")
        .setPositiveButton("Delete") { _, _ -> done("delete") }.setNegativeButton("Cancel", null).show()
}
