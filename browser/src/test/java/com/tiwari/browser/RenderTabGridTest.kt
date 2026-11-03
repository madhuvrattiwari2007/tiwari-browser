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

/** Draws the REAL SheetViews.tabCard (the card MainActivity's tab grid uses) in both looks. Backgrounds and colours mirror buildTabGrid; previews are FIXTURE bitmaps (solid colour), titles are fixture text. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class TabGridLight { @Test fun shots() = RenderTabGrid.run("light") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "w360dp-h800dp-night-xxhdpi")
class TabGridDark { @Test fun shots() = RenderTabGrid.run("dark") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class TabGridHi { @Test fun shots() = RenderTabGrid.run("hi") }

object RenderTabGrid {
    fun run(tag: String) {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        val dark = Theme.dark(a)
        fun thumb(c: Int) = Bitmap.createBitmap(200, 300, Bitmap.Config.ARGB_8888).also { Canvas(it).drawColor(c) }
        for (look in listOf("fresh", "original")) {
            Look.set(a, if (look == "original") "classic" else "fresh")
            val fresh = Look.fresh(a)
            val bg = if (dark) 0xFF101010.toInt() else if (fresh) 0xFFF2F1FA.toInt() else 0xFFF8F8FC.toInt()
            val cardBg = if (dark) 0xFF262626.toInt() else if (fresh) 0xFFE6E4F7.toInt() else 0xFFE9EAF0.toInt()
            val rad = if (fresh) 26 else 20
            fun card(title: String, pinned: Boolean, cur: Boolean, g: Int?, sel: Boolean, selected: Boolean, th: Bitmap?, host: String) =
                SheetViews.tabCard(a, dark, false, cardBg, rad, title, pinned, cur, g, sel, selected, th, host) {}
            val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg); setPadding(24, 24, 24, 24) }
            fun row(x: View, y: View) = col.addView(LinearLayout(a).apply { addView(x, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(12, 12, 12, 12) }); addView(y, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(12, 12, 12, 12) }) })
            row(card("Example News", false, true, null, false, false, thumb(0xFF9FB4E8.toInt()), "news.example.com"), card("Example Blog Post", true, false, null, false, false, thumb(0xFFE8C99F.toInt()), "blog.example.com"))
            row(card("Grouped tab", false, false, 0xFFE91E63.toInt(), false, false, null, "shop.example.com"), card("New tab", false, false, null, false, false, null, a.getString(R.string.s_start_page)))
            row(card("Selected", false, false, null, true, true, thumb(0xFFB9E8A7.toInt()), "x"), card("Not selected", false, false, null, true, false, thumb(0xFFE8A7B9.toInt()), "y"))
            val w = 1080
            col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            val h = col.measuredHeight; col.layout(0, 0, w, h)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); col.draw(Canvas(bmp))
            File("/tmp/shots").mkdirs(); File("/tmp/shots/tg_${look}_$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        Look.set(a, "fresh")
    }
}
