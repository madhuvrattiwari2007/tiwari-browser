package com.tiwari.browser

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.LinearLayout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws the REAL collapsed group card (SheetViews.groupCard, same call MainActivity makes) on the REAL tab-grid dialog backgrounds (light 0xFFF8F8FC / dark 0xFF171724 from buildTabGrid), plus the REAL ungroup confirmation dialog (SheetViews.confirmUngroup) with the shipped strings. Fixture data: 4 tabs, solid-colour stand-in previews for 2, host-name labels for the rest; no live tabs. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class RenderGroupEn { @Test fun shots() = RenderGroup.run("en") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class RenderGroupHi { @Test fun shots() = RenderGroup.run("hi") }

object RenderGroup {
    private fun draw(v: View, w: Int, name: String) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        val bmp = Bitmap.createBitmap(v.measuredWidth, v.measuredHeight, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun solid(c: Int) = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).apply { eraseColor(c) }
    fun run(tag: String) {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        L.ctx = a
        val previews = listOf(solid(0xFFF59E0B.toInt()), solid(0xFF0E9F6E.toInt()), null, null)
        val labels = listOf("", "", "github.com", "oraclecloud.com")
        for (dark in listOf(false, true)) {
            val card = SheetViews.groupCard(a, dark, false, "Work", 0xFF4F46E5.toInt(), 4, previews, labels, {}, {})
            card.contentDescription = L.f(R.string.sf_group_desc, "Work", 4, L.t(R.string.s_collapsed))
            val frame = LinearLayout(a).apply {
                setBackgroundColor(if (dark) 0xFF171724.toInt() else 0xFFF8F8FC.toInt())   // real grid dialog backgrounds
                setPadding(24, 24, 24, 24); addView(card)
            }
            draw(frame, 1080, "group_card_" + (if (dark) "dark" else "light") + "_" + tag)
        }
        val dlg = SheetViews.confirmUngroup(a, "Work") {}
        dlg.show()
        draw(dlg.window!!.decorView, 1080, "ungroup_dialog_$tag")
        // the real New-tab-group dialog: title prefilled from s_one_tab, MainActivity's 6-colour group palette (kept in sync), Done
        val ng = SheetViews.newGroupDialog(a, false, L.t(R.string.s_one_tab), intArrayOf(0xFF4F46E5.toInt(), 0xFFE53935.toInt(), 0xFF2E7D32.toInt(), 0xFFF9A825.toInt(), 0xFF00897B.toInt(), 0xFF8E24AA.toInt())) { _, _ -> }
        ng.show()
        draw(ng.window!!.decorView, 1080, "newgroup_dialog_$tag")
    }
}
