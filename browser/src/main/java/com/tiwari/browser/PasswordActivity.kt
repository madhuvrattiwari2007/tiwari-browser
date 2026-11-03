package com.tiwari.browser

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

/**
 * tiwari://password-generator. A local screen, not page content. The password lives only in this screen's memory: it is not saved, not part of any saved
 * instance state, not logged, not sent, and is dropped when the screen leaves the foreground. The window asks Android to block screenshots and the recent-apps preview.
 * Copy happens only on tap (marked sensitive on Android 13+); the clipboard is never cleared automatically, because that could erase something newer.
 */
class PasswordActivity : AppCompatActivity() {
    private val dk get() = Theme.dark(this)
    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()
    private var current: String? = null
    private lateinit var out: TextView; private lateinit var lenText: TextView; private lateinit var seek: SeekBar
    private var copyBtn: Button? = null
    internal fun copyButton() = copyBtn!!
    private fun sync() { copyBtn?.isEnabled = current != null; copyBtn?.alpha = if (current != null) 1f else 0.4f }
    private lateinit var sw: List<CompoundButton>; private lateinit var noAmb: CompoundButton
    internal fun outView() = out
    override fun onResume() { super.onResume(); L.ctx = this; if (current == null) regenerate() }
    override fun onStop() { super.onStop(); current = null; if (::out.isInitialized) out.text = ""; sync() }
    override fun onSaveInstanceState(s: Bundle) { /* nothing from this screen is kept */ }
    override fun onCreate(b: Bundle?) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        Motion.pageIn(this)
        Theme.apply(this); Look.applyAccentTheme(this)
        super.onCreate(null)
        L.ctx = this
        Theme.bars(window, dk)
        val ink = if (dk) 0xFFEDEEF3.toInt() else Color.parseColor("#1B1D2A")
        val sub = if (dk) 0xFFA0A3B1.toInt() else Color.parseColor("#6B6F80")
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Look.screenBg(this@PasswordActivity, dk)) }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { v, i ->
            val s = i.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            v.setPadding(s.left, s.top, s.right, s.bottom); androidx.core.view.WindowInsetsCompat.CONSUMED }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(4), 0, px(12), 0); setBackgroundColor(Look.barBg(this@PasswordActivity, dk)) }
        bar.addView(TextView(this).apply { text = "\u2190"; textSize = 22f; gravity = Gravity.CENTER; setTextColor(ink); contentDescription = L.t(R.string.s_back)
            layoutParams = LinearLayout.LayoutParams(px(48), px(56)); setOnClickListener { finish() } })
        bar.addView(TextView(this).apply { text = L.t(R.string.s_pg_title); textSize = 20f; setTextColor(ink); setTypeface(typeface, Typeface.BOLD) })
        root.addView(bar)
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(20), px(16), px(20), px(16)) }
        root.addView(ScrollView(this).apply { addView(body) }, LinearLayout.LayoutParams(-1, 0, 1f))
        out = TextView(this).apply { textSize = 20f; typeface = Typeface.MONOSPACE; setTextColor(ink); setTextIsSelectable(false); setPadding(px(14), px(14), px(14), px(14)); minHeight = px(72); gravity = Gravity.CENTER_VERTICAL
            background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = px(12).toFloat(); setColor(if (dk) 0xFF23252F.toInt() else 0xFFEEF0F6.toInt()) }; contentDescription = null }
        body.addView(out, LinearLayout.LayoutParams(-1, -2))
        val btns = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, px(10), 0, px(10)) }
        fun btn(label: String, tap: () -> Unit) = Button(this).apply { text = label; isAllCaps = false; setOnClickListener { tap() } }.also { btns.addView(it, LinearLayout.LayoutParams(0, -2, 1f)) }
        btn(L.t(R.string.s_pg_gen)) { regenerate() }; copyBtn = btn(L.t(R.string.s_pg_copy)) { copy() }
        body.addView(btns)
        lenText = TextView(this).apply { textSize = 15f; setTextColor(ink) }; body.addView(lenText)
        seek = SeekBar(this).apply { max = PasswordGen.MAX - PasswordGen.MIN; progress = 16 - PasswordGen.MIN
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { lenText.text = L.f(R.string.sf_pg_len, p + PasswordGen.MIN); if (u) regenerate() }
                override fun onStartTrackingTouch(s: SeekBar?) {}; override fun onStopTrackingTouch(s: SeekBar?) {} }) }
        lenText.text = L.f(R.string.sf_pg_len, 16); body.addView(seek)
        fun addSw(id: Int, on: Boolean) = SwitchCompatRow(id, on, ink).also { body.addView(it.first) }.second
        sw = listOf(addSw(R.string.s_pg_lower, true), addSw(R.string.s_pg_upper, true), addSw(R.string.s_pg_digits, true), addSw(R.string.s_pg_symbols, true))
        noAmb = addSw(R.string.s_pg_noamb, false)
        (sw + noAmb).forEach { it.setOnCheckedChangeListener { _, _ -> regenerate() } }
        body.addView(TextView(this).apply { text = L.t(R.string.s_pg_note); textSize = 13f; setTextColor(sub); setPadding(0, px(16), 0, 0) })
        setContentView(root)
    }
    private fun SwitchCompatRow(id: Int, on: Boolean, ink: Int): Pair<LinearLayout, CompoundButton> {
        val s = androidx.appcompat.widget.SwitchCompat(this).apply { isChecked = on }
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, px(8), 0, px(8)) }
        row.addView(TextView(this).apply { text = L.t(id); textSize = 16f; setTextColor(ink) }, LinearLayout.LayoutParams(0, -2, 1f)); row.addView(s)
        row.setOnClickListener { s.toggle() }
        return row to s
    }
    internal fun regenerate() {
        val pools = PasswordGen.pools(sw[0].isChecked, sw[1].isChecked, sw[2].isChecked, sw[3].isChecked, noAmb.isChecked)
        if (pools.isEmpty()) { current = null; out.text = L.t(R.string.s_pg_e_none); sync(); return }
        val p = PasswordGen.make(seek.progress + PasswordGen.MIN, pools, PasswordGen.secure)
        current = p; out.text = p ?: L.t(R.string.s_pg_e_fail); sync()
    }
    internal fun copy() {
        val p = current ?: return   // nothing valid on screen: never copy blank or old text
        val clip = android.content.ClipData.newPlainText("", p)
        if (android.os.Build.VERSION.SDK_INT >= 33) clip.description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
        (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(clip)
        Toast.makeText(this, L.t(R.string.s_pg_copied), Toast.LENGTH_SHORT).show()
    }
}
