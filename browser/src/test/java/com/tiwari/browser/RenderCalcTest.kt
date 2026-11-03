package com.tiwari.browser

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class CalcEn { @Test fun shots() = RenderCalc.run("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi")
class CalcTa { @Test fun shots() = RenderCalc.run("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-night-xxhdpi")
class CalcMl { @Test fun shots() = RenderCalc.run("ml") }

/** REAL SheetViews.suggestionList with the calculator row on top (the real Calc.eval result), next to one fixture history hit. */
object RenderCalc {
    private fun all(v: View): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    fun run(tag: String) {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light); L.ctx = a
        val dark = Theme.dark(a)
        val typed = "(12+8)*3.5"
        val res = Calc.eval(typed)!!; assertEquals("70", res)
        val hits = Suggest.match("12", emptyList(), listOf(Suggest.Src("12 things to know", "https://example.org/12")), 3)
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(if (dark) 0xFF101010.toInt() else 0xFFF2F1FA.toInt()); setPadding(24, 24, 24, 24) }
        var copied: String? = null
        Look.set(a, "fresh")
        var sw = -1
        val list = SheetViews.suggestionList(a, false, hits, typed to res, { copied = it }, listOf(Suggest.TabSrc("Wikipedia, the free encyclopedia", "https://www.wikipedia.org/", 3)), { sw = it }) { }
        col.addView(list)
        all(list).filter { it.isClickable }.let { rows -> rows[0].performClick(); assertEquals("70", copied); rows[1].performClick(); assertEquals(3, sw) }
        val w = 1080
        col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); col.layout(0, 0, w, col.measuredHeight)
        val bmp = Bitmap.createBitmap(w, col.measuredHeight, Bitmap.Config.ARGB_8888); col.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs(); File("/tmp/shots/calc_tabs_$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
