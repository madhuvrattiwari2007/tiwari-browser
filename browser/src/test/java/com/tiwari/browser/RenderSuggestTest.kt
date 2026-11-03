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

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class SuggestLight { @Test fun shots() = RenderSuggest.run("light") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "w360dp-h800dp-night-xxhdpi")
class SuggestDark { @Test fun shots() = RenderSuggest.run("dark") }

/** Draws the REAL SheetViews.suggestionList (what the address bar dropdown shows), Fresh and Original. Titles and addresses are FIXTURES; matching uses the real Suggest.match. */
object RenderSuggest {
    private fun all(v: View): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    fun run(tag: String) {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light); L.ctx = a
        val dark = Theme.dark(a)
        val bms = listOf(Suggest.Src("Wikipedia, the free encyclopedia", "https://www.wikipedia.org/"))
        val hist = listOf(Suggest.Src("Wiki Fandom - a very long page title that must not push the layout wider than the card allows", "https://wiki.fandom.example.com/some/very/long/path/that/keeps/going/and/going"),
            Suggest.Src("My wiki notes", "https://notes.example.org/wiki"), Suggest.Src("Wikimedia Commons", "https://commons.wikimedia.org/"))
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(if (dark) 0xFF101010.toInt() else 0xFFF2F1FA.toInt()); setPadding(24, 24, 24, 24) }
        var picked: String? = null
        for (look in listOf("fresh", "classic")) {
            Look.set(a, look)
            val hits = Suggest.match("wiki", bms, hist, 5)
            val list = SheetViews.suggestionList(a, false, hits) { picked = it }
            col.addView(list, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 24 })
            if (look == "fresh") { all(list).first { it.isClickable && it.contentDescription?.toString()?.contains("wikipedia.org") == true }.performClick(); assertEquals("https://www.wikipedia.org/", picked) }
        }
        Look.set(a, "fresh")
        val w = 1080
        col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); col.layout(0, 0, w, col.measuredHeight)
        val bmp = Bitmap.createBitmap(w, col.measuredHeight, Bitmap.Config.ARGB_8888); col.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs(); File("/tmp/shots/sug_$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
