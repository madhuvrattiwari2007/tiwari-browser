package com.tiwari.browser

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.LinearLayout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws the REAL SheetViews components (menu card, rows, dividers, site card, bookmarks sheet pieces) in both looks. Row set mirrors the menu; not the live MainActivity. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class LookSheetsLight { @Test fun shots() = RenderLookSheets.run("light") }

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "w360dp-h800dp-night-xxhdpi")
class LookSheetsDark { @Test fun shots() = RenderLookSheets.run("dark") }

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class LookSheetsHi { @Test fun shots() = RenderLookSheets.run("hi") }

object RenderLookSheets {
    private fun save(a: Activity, card: View, name: String, bg: Int) {
        val w = 1080
        val frame = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg); setPadding(0, 40, 0, 0); addView(card, LinearLayout.LayoutParams(-1, -2)) }
        frame.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val h = frame.measuredHeight; frame.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); frame.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs(); File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun run(tag: String) {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        val dk = Theme.dark(a)
        for (look in listOf("fresh", "original")) {
            Look.set(a, if (look == "original") "classic" else "fresh")
            fun r(card: LinearLayout, icon: String, label: Int, sub: Int? = null) = card.addView(SheetViews.row(a, false, icon, a.getString(label), sub?.let { a.getString(it) }, {}))
            val menu = SheetViews.card(a, false, false)
            r(menu, "@ic_plus", R.string.s_new_tab); r(menu, "@ic_tabs", R.string.s_tabs, R.string.s_switch_or_close_tabs); r(menu, "@ic_history", R.string.s_history, R.string.s_pages_opened_on_this_phone)
            menu.addView(SheetViews.divider(a, false))
            r(menu, "@ic_download", R.string.s_downloads, R.string.s_normaltab_downloads_made_in_tiwari_brows); r(menu, "@ic_settings", R.string.s_settings, R.string.s_data_and_privacy_browsing)
            menu.addView(SheetViews.divider(a, false))
            r(menu, "@ic_bookmark", R.string.s_bookmarks, R.string.s_saved_on_this_phone_only)
            menu.addView(SheetViews.row(a, false, "@ic_delete", a.getString(R.string.s_clear_browsing_history), a.getString(R.string.s_history_and_start_page_shortcuts), {}, null, true))
            save(a, menu, "lk_menu_${look}_$tag", if (dk) 0xFF000000.toInt() else 0xFFDDDDE3.toInt())
            val bm = SheetViews.card(a, false, false)
            bm.addView(SheetViews.text(a, a.getString(R.string.s_bookmarks), 20f, if (dk) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt(), true))
            bm.addView(SheetViews.row(a, false, "@ic_share", a.getString(R.string.s_copy_all_links), null, {}))
            bm.addView(SheetViews.row(a, false, "@ic_history", "Cricket News", "https://a.example/x", {}))
            save(a, bm, "lk_bm_${look}_$tag", if (dk) 0xFF000000.toInt() else 0xFFDDDDE3.toInt())
        }
        Look.set(a, "fresh")
    }
}
