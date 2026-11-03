package com.tiwari.browser

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** REAL privacy page offline in Robolectric (no engine runtime there, so the row shows the "unknown" state). Not the phone. */
object RenderSb {
    fun texts(v: View, out: MutableList<String>) { if (v is TextView) out.add(v.text.toString()); if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out) }
    fun go(tag: String) {
        val a = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "privacy")).setup().get()
        val all = ArrayList<String>(); texts(a.findViewById(android.R.id.content), all)
        assertTrue(all.any { it == a.getString(R.string.s_safe_browsing) })
        assertTrue(all.any { it.contains(a.getString(R.string.s_sb_unverified)) })
        assertFalse(all.any { it.contains("Needs a Google Safe Browsing key") })
        val root = a.findViewById<View>(android.R.id.content); val w = 1080
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); root.layout(0, 0, w, root.measuredHeight)
        fun find(v: View): TextView? = if (v is TextView && v.text.toString() == a.getString(R.string.s_safe_browsing)) v else if (v is ViewGroup) (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) } else null
        val t = find(root)!!; var y = 0; var q: View = t; while (q !== root) { y += q.top; q = q.parent as View }
        val h = root.measuredHeight; val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(bmp))
        val top = maxOf(0, y - 250); val ht = minOf(900, h - top)
        java.io.File("/tmp/shots").mkdirs()
        java.io.File("/tmp/shots/sbcrop_$tag.png").outputStream().use { android.graphics.Bitmap.createBitmap(bmp, 0, top, w, ht).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderSbEn { @Test fun go() = RenderSb.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderSbTa { @Test fun go() = RenderSb.go("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderSbMl { @Test fun go() = RenderSb.go("ml") }
