package com.tiwari.browser

import android.app.Activity
import android.graphics.*
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** FIXTURE: real SheetViews components (tab header, selection bar, menu rows with icons) per accent colour, drawn offline in light and dark. Not the activity. */
object RenderAccentUi {
    fun go(dark: Boolean) {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get(); a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        File("/tmp/shots").mkdirs(); L.ctx = a
        for (k in listOf("indigo", "teal", "rose")) {
            Look.setAccent(a, k)
            val ink = if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()
            val col = LinearLayout(a); col.orientation = LinearLayout.VERTICAL; col.setBackgroundColor(if (dark) 0xFF0B0B0B.toInt() else 0xFFF2F1FA.toInt()); col.setPadding(16, 16, 16, 16)
            col.addView(SheetViews.tabHeader(a, ink, if (dark) 0xFF1E1E1E.toInt() else 0xFFFFFFFF.toInt(), false, "New tab", "Tabs", "Private", TextView(a).apply { text = "\u22EE"; setTextColor(ink) }, {}, {}, {}))
            var done = 0
            val sb = SheetViews.selectionBar(a, dark, false) { done++ }; sb.count.text = "2 selected"; col.addView(sb.view)
            col.addView(SheetViews.row(a, false, "@ic_bookmark", "Bookmarks", "Saved on this phone only", {}))
            col.addView(SheetViews.row(a, false, "@ic_share", "Share link", null, {}))
            col.addView(SheetViews.row(a, false, "@ic_pin", "Use location on this site", "www.google.com", {}))
            col.addView(TextView(a).apply { text = "Sort by: Site A-Z"; textSize = 13f; setTextColor(Look.accent(a, dark)); setPadding(16, 16, 16, 16) })
            val w = 1000
            col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(3000, View.MeasureSpec.AT_MOST)); col.layout(0, 0, w, col.measuredHeight)
            val doneV = (sb.view.getChildAt(1) as TextView)
            println("DONEDBG l=${doneV.left} t=${doneV.top} w=${doneV.width} h=${doneV.height} vis=${doneV.visibility} txt=${doneV.text} color=${Integer.toHexString(doneV.currentTextColor)} barw=${sb.view.width}"); check(doneV.width > 0 && doneV.height > 0) { "Done has no size: ${doneV.width}x${doneV.height}" }
            doneV.performClick(); check(done == 1) { "Done callback did not fire" }
            check(Theme.dark(a) == dark) { "fixture theme mismatch: dark=$dark actual=${Theme.dark(a)}" }
            val bmp = Bitmap.createBitmap(w, col.measuredHeight, Bitmap.Config.ARGB_8888); col.draw(Canvas(bmp))
            File("/tmp/shots/b38_ui_${if (dark) "d" else "l"}_$k.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        Look.setAccent(a, "indigo")
    }
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderAccentUiLight { @Test fun go() = RenderAccentUi.go(false) }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-night-xxhdpi")
class RenderAccentUiDark { @Test fun go() = RenderAccentUi.go(true) }
