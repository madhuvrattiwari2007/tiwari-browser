package com.tiwari.browser

import android.app.Activity
import android.app.AlertDialog
import android.graphics.*
import android.view.View
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** FIXTURE: dialogs rebuilt in the test with the SAME strings as MainActivity (Close unused tabs list, Auto refresh message). Not the real MainActivity dialog. */
object RenderDialogs {
    fun go(tag: String, h: Int = 1600) {
        maxH = h
        File("/tmp/shots").mkdirs()
        val a = Robolectric.buildActivity(Activity::class.java).setup().get(); a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light); L.ctx = a
        val ages = arrayOf(L.t(R.string.s_age_1h), L.t(R.string.s_age_6h), L.t(R.string.s_age_1d))
        val d1 = AlertDialog.Builder(a).setTitle(L.t(R.string.s_close_unused_tabs)).setItems(ages) { _, _ -> }.setNegativeButton(L.t(R.string.s_cancel), null).show()
        shot(d1, "b38_dlg_unused_$tag")
        val d3 = AlertDialog.Builder(a).setTitle(L.t(R.string.s_video_speed)).setItems(SpeedTool.STEPS.map { SpeedTool.label(it) }.toTypedArray()) { _, _ -> }.setNegativeButton(L.t(R.string.s_cancel), null).show()
        shot(d3, "b38_dlg_speed_$tag")
        val px = a.resources.displayMetrics.density; fun d(v: Int) = (v * px).toInt()
        val box = android.widget.LinearLayout(a).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(d(24), d(8), d(24), 0) }
        box.addView(android.widget.TextView(a).apply { text = L.t(R.string.s_auto_refresh_sub); textSize = 13f; setPadding(0, 0, 0, d(4)) })
        val grp = android.widget.RadioGroup(a)
        (listOf(L.t(R.string.s_auto_refresh_off)) + AutoRefresh.CHOICES.map { sec -> if (sec >= 60) L.f(R.string.sf_every_min, sec / 60) else L.f(R.string.sf_every_sec, sec) }).forEachIndexed { idx, lb -> grp.addView(android.widget.RadioButton(a).apply { id = 1000 + idx; text = lb; isChecked = idx == 0; setPadding(d(8), d(6), 0, d(6)) }) }
        box.addView(grp)
        val d2 = AlertDialog.Builder(a).setTitle(L.t(R.string.s_auto_refresh)).setView(android.widget.ScrollView(a).apply { addView(box) }).setNegativeButton(L.t(R.string.s_cancel), null).show()
        shot(d2, "b38_dlg_autorefresh_$tag")
    }
    var maxH = 1600
    private fun shot(d: AlertDialog, n: String) {
        val v = d.window!!.decorView; val w = 900
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST)); v.layout(0, 0, w, v.measuredHeight)
        val bmp = Bitmap.createBitmap(w, v.measuredHeight, Bitmap.Config.ARGB_8888); v.draw(Canvas(bmp))
        File("/tmp/shots/$n.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi")
class RenderDialogsTa { @Test fun go() = RenderDialogs.go("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi")
class RenderDialogsMl { @Test fun go() = RenderDialogs.go("ml") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderDialogsEn { @Test fun go() = RenderDialogs.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h600dp-xxhdpi")
class RenderDialogsShort { @Test fun go() = RenderDialogs.go("ta_short", 1000) }
