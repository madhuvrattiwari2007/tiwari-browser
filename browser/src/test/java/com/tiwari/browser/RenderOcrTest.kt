package com.tiwari.browser

import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowAlertDialog

abstract class OcrRender(val tag: String) {
    private fun snap(name: String) {
        val v = ShadowAlertDialog.getLatestAlertDialog().window!!.decorView
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(1000, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(1700, android.view.View.MeasureSpec.AT_MOST)); v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        val b = android.graphics.Bitmap.createBitmap(v.measuredWidth, v.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); v.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots").mkdirs(); java.io.File("/tmp/shots/ocr_${name}_$tag.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun go() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = PI.fld("cur").get(a) as MainActivity.Tab
        a.confirmOcr(t); snap("confirm")
        a.showOcrText(OcrText.tidy("Order 4521 confirmed\nTotal due: 2,499.00\n\nआपका ऑर्डर स्वीकार हो गया है।", 88) as OcrText.Shown.Text); snap("result")
    }
}
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-w360dp-h800dp-xxhdpi")
class RenderOcrEn : OcrRender("en") { @org.junit.Test fun r() = go() }
