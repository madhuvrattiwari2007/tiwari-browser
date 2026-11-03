package com.tiwari.browser

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate

/** Browser UI theme only (not websites, not the launcher icon). Choice "system" | "light" | "dark" is stored on this phone. */
object Theme {
    fun choice(c: Context): String = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE).getString("theme", "system") ?: "system"
    fun label(c: Context) = when (choice(c)) { "light" -> L.t(R.string.s_light); "dark" -> L.t(R.string.s_dark); "auto" -> L.t(R.string.s_dark_at_night); "solar" -> L.t(R.string.s_theme_solar); else -> L.t(R.string.s_system_default) }
    fun apply(c: Context) = AppCompatDelegate.setDefaultNightMode(when (choice(c)) {
        "light" -> AppCompatDelegate.MODE_NIGHT_NO; "dark" -> AppCompatDelegate.MODE_NIGHT_YES
        "auto" -> if (ThemeSchedule.isNight(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        "solar" -> SolarLocation.current(c)?.let { if (SolarTheme.state(it.first, it.second, System.currentTimeMillis()).dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO } ?: AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM   // no usable location: the day/night switching stays off
        else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM })
    fun set(c: Context, v: String) { c.getSharedPreferences("tiwari", Context.MODE_PRIVATE).edit().putString("theme", v).apply(); apply(c) }
    /** True when this context currently renders in night mode (reflects the explicit choice or the phone's setting). */
    fun dark(c: Context) = (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    // Private tabs keep their own bluish-purple dark surfaces; normal tabs in dark UI use neutral greys so the two stay distinguishable.
    private val neutral = mapOf(0xFF1F1F2E.toInt() to 0xFF1A1A1A.toInt(), 0xFF262638.toInt() to 0xFF262626.toInt(), 0xFF171724.toInt() to 0xFF101010.toInt(),
        0xFF34344A.toInt() to 0xFF333333.toInt(), 0xFF3A3A52.toInt() to 0xFF3D3D3D.toInt(), 0xFF55556B.toInt() to 0xFF5A5A5A.toInt())
    /** Status/navigation bar icons: dark icons on light surfaces, light icons on dark surfaces. */
    fun bars(w: android.view.Window?, darkSurface: Boolean) { if (w == null) return
        val c = androidx.core.view.WindowCompat.getInsetsController(w, w.decorView)
        c.isAppearanceLightStatusBars = !darkSurface; c.isAppearanceLightNavigationBars = !darkSurface }
    fun pc(priv: Boolean, c: Int) = if (priv) c else (neutral[c] ?: c)
}
