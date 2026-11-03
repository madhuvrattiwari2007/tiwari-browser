package com.tiwari.browser
import android.graphics.Bitmap
import android.graphics.Canvas
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
/** FIXTURE: the two shortcut icon drawables drawn on a dark and a light stand-in launcher background. Not a launcher. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderShortcutIconsTest { @Test fun go() {
    val c = org.robolectric.RuntimeEnvironment.getApplication()
    val b = Bitmap.createBitmap(640, 200, Bitmap.Config.ARGB_8888); val cv = Canvas(b)
    cv.drawColor(0xFF202020.toInt()); cv.save(); cv.clipRect(320, 0, 640, 200); cv.drawColor(0xFFF5F5F5.toInt()); cv.restore()
    listOf(R.drawable.sc_new_tab to 20, R.drawable.sc_private_tab to 120).forEach { (r, x) -> listOf(0, 320).forEach { dx ->
        val d = c.getDrawable(r)!!; d.setBounds(x + dx + 40, 40, x + dx + 140, 140); d.draw(cv) } }
    File("/tmp/shots").mkdirs(); File("/tmp/shots/sc_icons.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
