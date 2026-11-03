package com.tiwari.browser

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

object RenderHist { fun shot(tag: String) {
    val a = Robolectric.buildActivity(HistoryActivity::class.java).setup().get()
    val root = a.findViewById<View>(android.R.id.content); val w = 1080
    root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.AT_MOST)); root.layout(0, 0, w, root.measuredHeight)
    val bmp = Bitmap.createBitmap(w, root.measuredHeight, Bitmap.Config.ARGB_8888); root.draw(Canvas(bmp))
    File("/tmp/shots").mkdirs(); File("/tmp/shots/history_$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi")
class RenderHistTa { @Test fun h() = RenderHist.shot("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi")
class RenderHistMl { @Test fun h() = RenderHist.shot("ml") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderHistEn { @Test fun h() = RenderHist.shot("en") }
