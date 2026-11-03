package com.tiwari.browser

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws the REAL HistoryActivity, seeded with three fixture entries (fake example.* pages, not user data), then types "news" into the real search box so the list filters through the real watcher. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class RenderHistoryEn { @Test fun shot() = RenderHistory.run("en") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class RenderHistoryHi { @Test fun shot() = RenderHistory.run("hi") }

object RenderHistory {
    private fun firstEdit(v: View): EditText? = when (v) {
        is EditText -> v
        is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { firstEdit(v.getChildAt(it)) }
        else -> null
    }
    fun run(tag: String) {
        val dir = File(System.getProperty("java.io.tmpdir"), "histshot-$tag").apply { deleteRecursively(); mkdirs() }
        LocalHistory.dirOverride = dir
        try {
            val seedCtx = org.robolectric.RuntimeEnvironment.getApplication()
            LocalHistory.add(seedCtx, "https://news.example.com/top-story", "Example News - Top Story")
            LocalHistory.add(seedCtx, "https://blog.example.com/post", "Example Blog Post")
            LocalHistory.add(seedCtx, "https://shop.example.com/item", "Example Shop Item")
            LocalHistory.add(seedCtx, "https://news.example.com/world", "Example News - World")
            LocalHistory.add(seedCtx, "https://blog.example.com/post2", "Example Blog Post 2")
            val deadline = System.currentTimeMillis() + 4000
            while (LocalHistory.all(seedCtx).size < 5 && System.currentTimeMillis() < deadline) Thread.sleep(25)
            if (LocalHistory.all(seedCtx).size < 5) error("fixture history did not land")
            val a = Robolectric.buildActivity(HistoryActivity::class.java).setup().get()   // created AFTER seeding: onCreate reads the fixtures
            val search = firstEdit(a.window.decorView) ?: error("search box not found")
            run {
                val v0 = a.window.decorView
                v0.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.AT_MOST))
                v0.layout(0, 0, v0.measuredWidth, v0.measuredHeight)
                val b0 = Bitmap.createBitmap(v0.measuredWidth, v0.measuredHeight, Bitmap.Config.ARGB_8888); v0.draw(Canvas(b0))
                File("/tmp/shots").mkdirs(); File("/tmp/shots/history_top_$tag.png").outputStream().use { b0.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            search.setText("news")   // filters through the real TextWatcher + renderList
            val v = a.window.decorView
            val w = 1080
            v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.AT_MOST))
            v.layout(0, 0, v.measuredWidth, v.measuredHeight)
            val bmp = Bitmap.createBitmap(v.measuredWidth, v.measuredHeight, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(bmp))
            File("/tmp/shots").mkdirs()
            File("/tmp/shots/history_search_$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            LocalHistory.dirOverride = null
        }
    }
}
