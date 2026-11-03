package com.tiwari.browser
import android.view.View
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowLooper

/** REAL history-jump dialog with FIXTURE entries (a hostile-looking title included). */
object RenderJump {
    fun go(tag: String) {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val t = MainActivity::class.java.getDeclaredField("cur").apply { isAccessible = true }.get(a) as MainActivity.Tab
        val u = (0 until 30).map { "https://www.site$it.example.org/page" }; val ti = (0 until 30).map { when (it) { 3 -> "Fixture title\nwith a newline and a very long text ".repeat(6); 5 -> ""; else -> "Fixture page $it" } }
        t.hist = HistJump.snap(u, ti, 12)
        a.showHistoryJump(); ShadowLooper.idleMainLooper()
        val v = ShadowAlertDialog.getLatestAlertDialog().window!!.decorView; val w = 1080
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2160, View.MeasureSpec.AT_MOST)); v.layout(0, 0, w, v.measuredHeight)
        val b = android.graphics.Bitmap.createBitmap(w, v.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); b.eraseColor(0xFFCCCCCC.toInt()); v.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots/hj_$tag.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderJumpEn { @Test fun go() = RenderJump.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderJumpTa { @Test fun go() = RenderJump.go("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderJumpMl { @Test fun go() = RenderJump.go("ml") }
