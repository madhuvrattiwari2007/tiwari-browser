package com.tiwari.browser
import android.view.View
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** REAL OfflineActivity layout over a store with FIXTURE articles (not real pages). */
object RenderOffline {
    fun go(tag: String) {
        val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val st = OfflineStore(java.io.File(c.filesDir, "offline")); st.clear()
        st.save("https://www.example.org/fixture-1", "Fixture article one: a long title that wraps onto a second line to check clipping", "fixture text ".repeat(300), false, false, 1_730_000_000_000L)
        st.save("https://news.example.com/fixture-2", "Fixture two", "short fixture", true, false, 1_730_500_000_000L)
        if (tag.endsWith("L")) { java.io.File(c.filesDir, "offline/0123456789abcdef-5.txt").writeText("x".repeat(30000)); java.io.File(c.filesDir, "offline/0123456789abcdee-5.txt.tmp").writeText("half") }
        val a = Robolectric.buildActivity(OfflineActivity::class.java).setup().get()
        val v = a.findViewById<View>(android.R.id.content); val w = 1080
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.AT_MOST)); v.layout(0, 0, w, v.measuredHeight)
        val b = android.graphics.Bitmap.createBitmap(w, v.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); b.eraseColor(0xFFFFFFFF.toInt()); v.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots/off_$tag.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderOfflineEnL { @Test fun go() = RenderOffline.go("enL") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderOfflineTaL { @Test fun go() = RenderOffline.go("taL") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderOfflineEn { @Test fun go() = RenderOffline.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderOfflineTa { @Test fun go() = RenderOffline.go("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderOfflineMl { @Test fun go() = RenderOffline.go("ml") }
