package com.tiwari.browser

import android.content.Context
import android.graphics.drawable.GradientDrawable

/**
 * The app's visual look. "fresh" (default) is the newer look: tinted screen background, rounder outlined cards, flat top bars, bolder section titles.
 * "classic" is exactly the previous look. Only colours, radii and sizes differ; no content, setting or data changes with the look.
 */
object Look {
    fun choice(c: Context): String = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE).getString("look", "fresh") ?: "fresh"
    fun fresh(c: Context) = choice(c) != "classic"
    fun set(c: Context, v: String) { c.getSharedPreferences("tiwari", Context.MODE_PRIVATE).edit().putString("look", if (v == "classic") "classic" else "fresh").apply() }
    fun label(c: Context) = if (fresh(c)) L.t(R.string.s_look_fresh) else L.t(R.string.s_look_classic)

    fun screenBg(c: Context, dk: Boolean): Int = if (fresh(c)) (if (dk) 0xFF0B0B0B.toInt() else 0xFFF2F1FA.toInt()) else (if (dk) 0xFF101010.toInt() else 0xFFF6F7FB.toInt())
    fun barBg(c: Context, dk: Boolean): Int = if (fresh(c)) screenBg(c, dk) else (if (dk) 0xFF1A1A1A.toInt() else 0xFFFFFFFF.toInt())
    fun cardBg(c: Context, dk: Boolean): Int = if (fresh(c)) (if (dk) 0xFF1E1E1E.toInt() else 0xFFFFFFFF.toInt()) else (if (dk) 0xFF262626.toInt() else 0xFFFFFFFF.toInt())
    /** Accent colours: key, colour on light screens (also used as a fill), colour on dark screens. "indigo" is the original accent. */
    val ACCENTS: List<Triple<String, Int, Int>> = listOf(
        Triple("indigo", 0xFF4F46E5.toInt(), 0xFF9C95FF.toInt()), Triple("teal", 0xFF00796B.toInt(), 0xFF4DD0C4.toInt()),
        Triple("rose", 0xFFC2185B.toInt(), 0xFFFF80AB.toInt()), Triple("orange", 0xFFD84315.toInt(), 0xFFFFAB91.toInt()),
        Triple("green", 0xFF2E7D32.toInt(), 0xFF81C784.toInt()))
    /** The saved key when it is one of [ACCENTS], otherwise "indigo". */
    fun accentKey(v: String?): String = ACCENTS.firstOrNull { it.first == v }?.first ?: "indigo"
    fun accentChoice(c: Context): String = accentKey(c.getSharedPreferences("tiwari", Context.MODE_PRIVATE).getString("accent", "indigo"))
    fun setAccent(c: Context, key: String) { c.getSharedPreferences("tiwari", Context.MODE_PRIVATE).edit().putString("accent", accentKey(key)).apply() }
    /** Accent for text and icons: light-screen colour, or the lighter one on dark screens. */
    fun accent(c: Context, dk: Boolean): Int = ACCENTS.first { it.first == accentChoice(c) }.let { if (dk) it.third else it.second }
    /** Accent for filled shapes and strokes (the light-screen colour in both modes). */
    /** True when the background an AlertDialog really gets from this activity's theme is dark (not the app's own dark flag), so the accent variant is chosen for the actual dialog surface. */
    fun dialogBgDark(a: android.app.Activity): Boolean {
        val tv = android.util.TypedValue()
        val dlgTheme = if (a.theme.resolveAttribute(android.R.attr.alertDialogTheme, tv, true) && tv.resourceId != 0) tv.resourceId else 0
        val w = if (dlgTheme != 0) android.view.ContextThemeWrapper(a, dlgTheme) else a
        val t2 = android.util.TypedValue()
        if (!w.theme.resolveAttribute(android.R.attr.colorBackground, t2, true) || t2.type < android.util.TypedValue.TYPE_FIRST_COLOR_INT || t2.type > android.util.TypedValue.TYPE_LAST_COLOR_INT) return Theme.dark(a)
        return androidx.core.graphics.ColorUtils.calculateLuminance(t2.data) < 0.4
    }

    /** Puts the chosen accent on the activity theme, so every dialog button, checkbox and radio button opened from it follows the accent. Call in onCreate before the content is built. Indigo (default) changes nothing. */
    fun applyAccentTheme(a: android.app.Activity) {
        val d = dialogBgDark(a)
        val id = when (accentChoice(a)) {
            "teal" -> if (d) R.style.AccentTealDark else R.style.AccentTeal
            "rose" -> if (d) R.style.AccentRoseDark else R.style.AccentRose
            "orange" -> if (d) R.style.AccentOrangeDark else R.style.AccentOrange
            "green" -> if (d) R.style.AccentGreenDark else R.style.AccentGreen
            else -> return
        }
        a.theme.applyStyle(id, true)
    }
    /** Colours the switch in the chosen accent. The default accent (indigo) leaves the theme's own switch colour alone, so nothing changes until the user picks another accent. */
    fun tintSwitch(c: Context, sw: androidx.appcompat.widget.SwitchCompat, dk: Boolean) {
        if (accentChoice(c) == "indigo") return
        val on = accent(c, dk); val off = if (dk) 0xFF8A8D9C.toInt() else 0xFFB4B7C4.toInt()
        val st = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        sw.thumbTintList = android.content.res.ColorStateList(st, intArrayOf(on, off))
        sw.trackTintList = android.content.res.ColorStateList(st, intArrayOf((on and 0x00FFFFFF) or 0x66000000, (off and 0x00FFFFFF) or 0x55000000))
    }
    fun accentFill(c: Context): Int = accent(c, false)
    fun radiusDp(c: Context) = if (fresh(c)) 22 else 16
    fun rowMinDp(c: Context) = if (fresh(c)) 64 else 60
    fun sectionSizeSp(c: Context) = if (fresh(c)) 14f else 13f

    /** Rounded card background; the fresh look adds a hairline outline so cards read on the tinted screen. */
    fun card(c: Context, dk: Boolean, radiusPx: Int? = null): GradientDrawable {
        val d = c.resources.displayMetrics.density
        return GradientDrawable().apply {
            setColor(cardBg(c, dk)); cornerRadius = (radiusPx ?: (radiusDp(c) * d).toInt()).toFloat()
            if (fresh(c)) setStroke(maxOf(1, d.toInt()), if (dk) 0x1FFFFFFF else 0x1A3C406E)
        }
    }
}
