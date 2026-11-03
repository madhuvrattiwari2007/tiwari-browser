package com.tiwari.browser

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** REAL SettingsActivity opened the way the new tiwari:// addresses open it (page extra from InternalPages), drawn offline in Robolectric. Not a phone. */
object RenderUrlScreens {
    fun go(tag: String) {
        L.ctx = org.robolectric.RuntimeEnvironment.getApplication()
        for (a in listOf("tiwari://privacy-guide", "tiwari://browsing", "tiwari://homepage", "tiwari://download-settings", "tiwari://tab-settings", "tiwari://app-language", "tiwari://about-me")) {
            val pg = InternalPages.resolve(a)!!
            val act = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", pg.settingsPage)).setup().get()
            val v = act.window.decorView; val w = 1080
            v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2600, View.MeasureSpec.AT_MOST)); v.layout(0, 0, w, v.measuredHeight)
            val bmp = Bitmap.createBitmap(w, v.measuredHeight, Bitmap.Config.ARGB_8888); v.draw(Canvas(bmp))
            File("/tmp/shots").mkdirs(); File("/tmp/shots/url_${a.substringAfter("//")}_$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderUrlScreensEn { @Test fun go() = RenderUrlScreens.go("en") }
