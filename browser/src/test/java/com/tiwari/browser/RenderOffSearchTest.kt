package com.tiwari.browser

import android.view.View
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** REAL offline-pages screen in Robolectric: the query is typed into the real box and submitted with the IME search action (the soft keyboard itself is not drawn). Not the phone. */
object RenderOffS {
    fun go(tag: String, q: String = "light") {
        val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val st = OfflineStore(java.io.File(c.filesDir, "offline")); st.clear()
        st.save("https://bio.example/p", "Photosynthesis notes", "Plants turn light into sugar. Chlorophyll is the green pigment that absorbs light.", false, false, 1_730_000_000_000L)
        st.save("https://hist.example/j", "History of Jaipur", "The city was founded in 1727 by Jai Singh II. Light rain is common in July.", false, false, 1_730_000_100_000L)
        val a = Robolectric.buildActivity(OfflineActivity::class.java).setup().get()
        val bx = OfflineActivity::class.java.getDeclaredField("searchBox").apply { isAccessible = true }.get(a) as android.widget.EditText
        bx.setText(q); bx.onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH)
        for (i in 0 until 20) { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(50) }
        val root = a.findViewById<View>(android.R.id.content); val w = 1080
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1900, View.MeasureSpec.EXACTLY)); root.layout(0, 0, w, 1900)
        val bmp = android.graphics.Bitmap.createBitmap(w, 1900, android.graphics.Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(bmp))
        java.io.File("/tmp/shots").mkdirs()
        java.io.File("/tmp/shots/offs_${tag}_${q.length}.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderOffSEn { @Test fun go() { RenderOffS.go("en"); RenderOffS.go("en", "chlorophyll green"); RenderOffS.go("en", "zzzzqq"); RenderOffS.go("en", "x") } }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderOffSTa { @Test fun go() = RenderOffS.go("ta", "chlorophyll green") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderOffSMl { @Test fun go() = RenderOffS.go("ml", "zzzzqq") }
