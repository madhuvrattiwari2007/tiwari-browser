package com.tiwari.browser

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog

/** REAL MainActivity page-menu sheet (contentView drawn offscreen) and the REAL confirm dialog the row opens. Robolectric, not the phone. */
object RenderAM {
    private fun find(v: View, pred: (String) -> Boolean): TextView? = if (v is TextView && pred(v.text.toString())) v else if (v is ViewGroup) (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it), pred) } else null
    private fun rowOf(t: View): View { var p: View = t; while (!p.hasOnClickListeners() && p.parent is View) p = p.parent as View; return p }
    private fun shot(root: View, w: Int, name: String) {
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(8000, View.MeasureSpec.AT_MOST)); root.layout(0, 0, w, root.measuredHeight)
        val b = android.graphics.Bitmap.createBitmap(w, root.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots").mkdirs(); java.io.File("/tmp/shots/$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun go(tag: String) {
        val a = Robolectric.buildActivity(MainActivity::class.java).create().get()
        fun fld(n: String) = MainActivity::class.java.getDeclaredField(n).apply { isAccessible = true }
        (fld("cur").get(a) as MainActivity.Tab).url = "https://news.site.org/a/story.html?id=77#x"
        MainActivity::class.java.getDeclaredMethod("showMoreMenu").apply { isAccessible = true }.invoke(a); shadowOf(android.os.Looper.getMainLooper()).idle()
        val r = (fld("sheet").get(a) as android.widget.PopupWindow).contentView
        shot(r, 1000, "am_menu_$tag")
        rowOf(find(r) { it == a.getString(R.string.s_archive_row) }!!).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
        shot(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, 1000, "am_dlg_$tag")
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderAMEn { @Test fun go() = RenderAM.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderAMTa { @Test fun go() = RenderAM.go("ta") }
