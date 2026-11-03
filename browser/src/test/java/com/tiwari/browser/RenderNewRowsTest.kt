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

/** FIXTURE (not the phone): the new page-menu rows built with the real SheetViews.row and the real strings, and the real ReaderView screen, at 360dp. */
object RenderNewRows {
    private fun shot(v: View, w: Int, h: Int, name: String) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.AT_MOST)); v.layout(0, 0, w, v.measuredHeight)
        val b = Bitmap.createBitmap(w, v.measuredHeight, Bitmap.Config.ARGB_8888); v.draw(Canvas(b))
        File("/tmp/shots").mkdirs(); File("/tmp/shots/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun go(tag: String, dark: Boolean) {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get(); a.setTheme(androidx.appcompat.R.style.Theme_AppCompat); L.ctx = a
        val bg = if (dark) 0xFF1E1E1E.toInt() else 0xFFFFFFFF.toInt()
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg) }
        col.addView(SheetViews.row(a, false, "@ic_speaker", L.t(R.string.s_read_aloud), null, {}))
        col.addView(SheetViews.row(a, false, "@ic_speaker", L.t(R.string.s_stop_reading), null, {}))
        col.addView(SheetViews.row(a, false, "@ic_up", L.t(R.string.s_go_top), null, {}))
        col.addView(SheetViews.row(a, false, "@ic_down", L.t(R.string.s_go_bottom), null, {}))
        col.addView(SheetViews.row(a, false, "@ic_speed", L.t(R.string.s_video_speed), L.t(R.string.s_video_speed_sub), {}))
        col.addView(SheetViews.row(a, false, "@ic_reader", L.t(R.string.s_reader_view), L.t(R.string.s_reader_view_sub), {}))
        col.addView(SheetViews.row(a, false, "@ic_camera", L.t(R.string.s_fullpage_shot), L.t(R.string.s_fullpage_shot_sub), {}))
        col.addView(SheetViews.row(a, false, "@ic_close", L.t(R.string.s_block_this_site), "www.example.com", {}))
        shot(col, 1080, 3000, "b38_rows_$tag")
        val paras = listOf("Example article text that is long enough to wrap over more than one line on a narrow phone screen, to see line spacing and margins.", "A second paragraph. It is selectable plain text.")
        shot(ReaderView.build(a, "Example article title that wraps", paras, true, dark, 1f), 1080, 1800, "b38_reader_$tag")
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderNewRowsEn { @Test fun go() = RenderNewRows.go("en_l", false) }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-night-xxhdpi")
class RenderNewRowsHi { @Test fun go() = RenderNewRows.go("hi_d", true) }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi")
class RenderNewRowsTa { @Test fun go() = RenderNewRows.go("ta_l", false) }
