package com.tiwari.browser

import android.app.Activity
import android.graphics.*
import android.view.View
import android.widget.LinearLayout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** FIXTURE: the real SheetViews.tabCard (current tab, selected tab, pinned tab) drawn offline once per accent colour, light and dark. Not the activity. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderAccentTest {
    @Test fun go() {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get(); a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        File("/tmp/shots").mkdirs()
        for (dark in listOf(false, true)) for (k in Look.ACCENTS.map { it.first }) {
            Look.setAccent(a, k)
            val row = LinearLayout(a); row.orientation = LinearLayout.HORIZONTAL; row.setBackgroundColor(if (dark) 0xFF0B0B0B.toInt() else 0xFFF2F1FA.toInt()); row.setPadding(12, 12, 12, 12)
            val bg = if (dark) 0xFF1E1E1E.toInt() else 0xFFFFFFFF.toInt()
            listOf(Triple(false, true, false), Triple(true, false, true), Triple(false, false, false)).forEach { (pin, cur, sel) ->
                val c = SheetViews.tabCard(a, dark, false, bg, 20, k, pin, cur, null, sel, sel, null, "example.com") {}
                row.addView(c, LinearLayout.LayoutParams(330, 330).apply { setMargins(8, 8, 8, 8) })
            }
            row.measure(View.MeasureSpec.makeMeasureSpec(1100, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.AT_MOST)); row.layout(0, 0, 1100, row.measuredHeight)
            val bmp = Bitmap.createBitmap(1100, row.measuredHeight, Bitmap.Config.ARGB_8888); row.draw(Canvas(bmp))
            File("/tmp/shots/b38_accent_${if (dark) "d" else "l"}_$k.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        Look.setAccent(a, "indigo")
    }
}
