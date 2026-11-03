package com.tiwari.browser

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws the REAL tab-grid three-dot overflow button (SheetViews.tabOverflowButton, same call MainActivity makes; its popup holds Reopen closed tab / Close other tabs / Close all tabs) and the REAL close-all confirmation dialog (SheetViews.confirmCloseAll) with the shipped strings. Fixture count n=3; no live tabs involved. The header strip is a labelled fixture frame around the real button. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class RenderCloseAllEn { @Test fun shots() = RenderCloseAll.run("en") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class RenderCloseAllHi { @Test fun shots() = RenderCloseAll.run("hi") }

object RenderCloseAll {
    private fun draw(v: View, w: Int, name: String) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        val bmp = Bitmap.createBitmap(v.measuredWidth, v.measuredHeight, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun run(tag: String) {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        L.ctx = a
        val d = resources_density(a)
        val strip = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL or Gravity.END
            setBackgroundColor(0xFFF6F7FB.toInt())   // fixture frame standing in for the grid header bar
            addView(SheetViews.tabOverflowButton(a, false, false, true) {}, LinearLayout.LayoutParams((64 * d).toInt(), (56 * d).toInt()))
        }
        draw(strip, 1080, "sheet_taboverflow_button_$tag")
        // fixture: composite the real selection bar on the REAL dialog backgrounds from buildTabGrid
        // (light 0xFFF8F8FC / dark 0xFF171724) so the PNG shows the contrast the app actually has;
        // the bare view has no background of its own because the dialog supplies it.
        val sbL = SheetViews.selectionBar(a, false, false) {}
        sbL.count.text = L.f(R.string.sf_selected_n, 2)   // fixture count; real component + real strings
        val frL = LinearLayout(a).apply { setBackgroundColor(0xFFF8F8FC.toInt()); addView(sbL.view) }
        draw(frL, 1080, "sheet_selection_bar_light_$tag")
        val sbD = SheetViews.selectionBar(a, true, false) {}
        sbD.count.text = L.f(R.string.sf_selected_n, 2)
        val frD = LinearLayout(a).apply { setBackgroundColor(0xFF171724.toInt()); addView(sbD.view) }
        draw(frD, 1080, "sheet_selection_bar_dark_$tag")
        val dlg = SheetViews.confirmCloseAll(a, false, 3) {}
        draw(dlg!!.window!!.decorView, 1080, "sheet_closeall_dialog_$tag")
        val dd = SheetViews.confirmCloseDuplicates(a, 3) {}
        draw(dd.window!!.decorView, 1080, "sheet_closedupes_dialog_$tag")
        // fixture: the tabs "..." popup entries (real strings, in menu order); the live popup uses Android's own PopupMenu styling, which Robolectric cannot draw
        val pop = SheetViews.card(a, false, false)
        listOf(R.string.s_new_tab, R.string.s_new_private_tab, R.string.s_new_group_with_this_tab, R.string.s_select_tabs, R.string.s_reopen_closed_tab, R.string.s_close_all_tabs, R.string.s_close_duplicate_tabs, R.string.s_clear_browsing_history, R.string.s_settings)
            .forEach { pop.addView(SheetViews.text(a, a.getString(it), 16f, 0xFF1B1C22.toInt(), false)) }
        draw(pop, 1080, "tabs_popup_fixture_$tag")
    }
    private fun resources_density(a: Activity) = a.resources.displayMetrics.density
}
