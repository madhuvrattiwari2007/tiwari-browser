package com.tiwari.browser

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog
import java.io.File

/** FIXTURE: taps the real "Start page background" row in SettingsActivity (Robolectric) and draws the real dialog. Not the phone. */
object RenderBgDialog {
    private fun find(v: View, text: String): View? {
        if (v is TextView && v.text.toString() == text) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i), text)?.let { return it }
        return null
    }
    fun go(tag: String) {
        val a = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "home")).setup().get()
        var t = find(a.findViewById(android.R.id.content), L.t(R.string.s_start_bg)); assertNotNull(t)
        var p = t!!; while (!p.isClickable && p.parent is View) p = p.parent as View
        p.performClick()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val d = ShadowAlertDialog.getLatestAlertDialog(); assertNotNull(d)
        val root = d.window!!.decorView; val w = 900
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1800, View.MeasureSpec.AT_MOST)); root.layout(0, 0, w, root.measuredHeight)
        val bmp = Bitmap.createBitmap(w, root.measuredHeight, Bitmap.Config.ARGB_8888); bmp.eraseColor(0xFF888888.toInt()); root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs(); File("/tmp/shots/bgdlg_$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderBgDlgEn { @Test fun go() = RenderBgDialog.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderBgDlgTa { @Test fun go() = RenderBgDialog.go("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderBgDlgMl { @Test fun go() = RenderBgDialog.go("ml") }
