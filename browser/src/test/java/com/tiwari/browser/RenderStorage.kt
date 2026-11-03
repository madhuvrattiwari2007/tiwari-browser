package com.tiwari.browser

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.Shadows.shadowOf

abstract class StorageRender(val tag: String) {
    fun go() {
        StorageActivity.measure = { f -> if (f?.name == "cache") StorageInfo.Size(18_400_000, 212, false) else StorageInfo.Size(96_300_000, 1480, false) }
        try {
            val a = Robolectric.buildActivity(StorageActivity::class.java).setup().get(); Thread.sleep(400); shadowOf(android.os.Looper.getMainLooper()).idle(); val v = a.window.decorView
            v.measure(android.view.View.MeasureSpec.makeMeasureSpec(1080, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(2400, android.view.View.MeasureSpec.EXACTLY)); v.layout(0, 0, 1080, 2400)
            val b = android.graphics.Bitmap.createBitmap(1080, 2400, android.graphics.Bitmap.Config.ARGB_8888); v.draw(android.graphics.Canvas(b))
            java.io.File("/tmp/shots").mkdirs(); java.io.File("/tmp/shots/b76_storage_$tag.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        } finally { StorageActivity.measure = { StorageInfo.measure(it) } }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-w360dp-h800dp-xxhdpi")
class RenderStorageEn : StorageRender("en") { @Test fun r() = go() }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-w360dp-h800dp-xxhdpi")
class RenderStorageHi : StorageRender("hi") { @Test fun r() = go() }
