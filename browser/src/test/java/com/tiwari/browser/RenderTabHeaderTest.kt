package com.tiwari.browser

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class HdrEn { @Test fun shots() = RenderTabHeader.run("en360", 1f) }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "w320dp-h700dp-xxhdpi")
class HdrEnNarrowBig { @Test fun shots() = RenderTabHeader.run("en320_f13", 1.3f) }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-rIN-w320dp-h700dp-xxhdpi")
class HdrHiNarrowBig { @Test fun shots() = RenderTabHeader.run("hi320_f13", 1.3f) }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w320dp-h700dp-xxhdpi")
class HdrMlNarrowBig { @Test fun shots() = RenderTabHeader.run("ml320_f13", 1.3f) }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w320dp-h700dp-xxhdpi")
class HdrTaNarrowBig { @Test fun shots() = RenderTabHeader.run("ta320_f13", 1.3f) }

/** Draws the REAL SheetViews.tabHeader (what buildTabGrid uses) at narrow width / large font / 2-digit counts, light + dark, Tabs and Private selected, and with the Private segment hidden. Labels come from the real locale strings. */
object RenderTabHeader {
    fun run(tag: String, fontScale: Float) {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        L.ctx = a
        a.resources.displayMetrics.scaledDensity = a.resources.displayMetrics.density * fontScale
        val w = a.resources.displayMetrics.widthPixels
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        var clicks = intArrayOf(0, 0, 0)
        for (dark in listOf(false, true)) for ((n1, n2, showPriv, hidePriv) in listOf(Quad(12, 12, false, false), Quad(99, 99, true, false), Quad(3, 0, false, true))) {
            val bg = if (dark) 0xFF171724.toInt() else 0xFFF2F1FA.toInt(); val cardBg = if (dark) 0xFF262638.toInt() else 0xFFE6E4F7.toInt(); val ink = if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()
            val h = SheetViews.tabHeader(a, ink, cardBg, showPriv, a.getString(R.string.s_new_tab), a.getString(R.string.sf_tabs_n, n1), if (hidePriv) null else a.getString(R.string.sf_private_n, n2),
                SheetViews.tabOverflowButton(a, dark, false, true) {}, { clicks[0]++ }, { clicks[1]++ }, { clicks[2]++ })
            h.setBackgroundColor(bg); col.addView(h)
            // no segment label may be clipped: every TextView must show its whole text at its final size
            h.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); h.layout(0, 0, w, h.measuredHeight)
            fun tvs(v: View): List<TextView> = if (v is TextView) listOf(v) else if (v is ViewGroup) (0 until v.childCount).flatMap { tvs(v.getChildAt(it)) } else emptyList()
            for (t in tvs(h)) { val lay = t.layout ?: continue; for (i in 0 until lay.lineCount) assertEquals("$tag ellipsized '${t.text}' line $i", 0, lay.getEllipsisCount(i))
                assertTrue("$tag too tall '${t.text}' text=${lay.height} box=${t.height}", lay.height <= t.height) }
        }
        col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        col.layout(0, 0, w, col.measuredHeight)
        val bmp = Bitmap.createBitmap(w, col.measuredHeight, Bitmap.Config.ARGB_8888); col.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs(); File("/tmp/shots/hdr_$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    data class Quad(val a: Int, val b: Int, val c: Boolean, val d: Boolean)
}
