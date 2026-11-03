package com.tiwari.browser
import android.view.View
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** REAL PasswordActivity layout. The output field is overwritten with a fixed placeholder before drawing: no generated password is ever drawn or saved. */
object RenderPass {
    fun go(tag: String) {
        val a = Robolectric.buildActivity(PasswordActivity::class.java).setup().get()
        a.outView().text = if (tag.endsWith("64")) "FIXTURE".repeat(9) + "-not-a-pw-0123456789-0123456789-0123456789-01234" else "FIXTURE-not-a-password"
        val v = a.findViewById<View>(android.R.id.content); val w = 1080
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.AT_MOST)); v.layout(0, 0, w, v.measuredHeight)
        val b = android.graphics.Bitmap.createBitmap(w, v.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); b.eraseColor(0xFFFFFFFF.toInt()); v.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots/pg_$tag.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderPassEn { @Test fun go() = RenderPass.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderPassTa { @Test fun go() = RenderPass.go("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderPassMl { @Test fun go() = RenderPass.go("ml") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderPass64 { @Test fun go() = RenderPass.go("en64") }
