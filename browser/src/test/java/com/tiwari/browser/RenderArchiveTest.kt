package com.tiwari.browser

import android.view.View
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The confirm dialog built from the same strings and cleaner as the app, in a plain Robolectric activity (not the phone, not the real page menu). */
object RenderArch {
    fun go(tag: String) {
        val a = Robolectric.buildActivity(OfflineActivity::class.java).setup().get()
        val c = ArchiveLink.clean("https://news.site.org/a/story.html?id=77#x")!!
        val d = android.app.AlertDialog.Builder(a).setTitle(a.getString(R.string.s_archive_title)).setMessage(a.getString(R.string.sf_archive_body, c))
            .setNegativeButton(a.getString(R.string.s_cancel), null).setPositiveButton(a.getString(R.string.s_archive_go), null).show()
        val root = d.window!!.decorView; val w = 1000
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.AT_MOST)); root.layout(0, 0, w, root.measuredHeight)
        val bmp = android.graphics.Bitmap.createBitmap(w, root.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(bmp))
        java.io.File("/tmp/shots").mkdirs(); java.io.File("/tmp/shots/arch_$tag.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderArchEn { @Test fun go() = RenderArch.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderArchTa { @Test fun go() = RenderArch.go("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderArchMl { @Test fun go() = RenderArch.go("ml") }
