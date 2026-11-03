package com.tiwari.browser

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class QrLight { @Test fun shots() = RenderQr.run("light") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-night-xxhdpi")
class QrDarkHi { @Test fun shots() = RenderQr.run("dark_hi") }

/** Draws the REAL SheetViews.qrView and decodes the bitmap the ImageView actually holds with ZXing (test-only), so the picture on screen is proven to scan. The address is a FIXTURE. */
object RenderQr {
    private fun all(v: View): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    fun run(tag: String) {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light); L.ctx = a
        val url = "https://example.com/some/page?id=12345&ref=tiwari"
        val v = SheetViews.qrView(a, false, url)!!
        val bmp = (all(v).filterIsInstance<ImageView>().first().drawable as android.graphics.drawable.BitmapDrawable).bitmap
        val px = IntArray(bmp.width * bmp.height); bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        val txt = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bmp.width, bmp.height, px)))).text
        assertEquals(url, txt)
        assertNull(SheetViews.qrView(a, false, "https://x.com/" + "a".repeat(700)))
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(if (Theme.dark(a)) 0xFF262638.toInt() else 0xFFFAF9FF.toInt()); setPadding(40, 40, 40, 40); addView(v, LinearLayout.LayoutParams(-1, -2)) }
        val w = 1080
        col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); col.layout(0, 0, w, col.measuredHeight)
        val out = Bitmap.createBitmap(w, col.measuredHeight, Bitmap.Config.ARGB_8888); col.draw(Canvas(out))
        File("/tmp/shots").mkdirs(); File("/tmp/shots/qr_$tag.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
