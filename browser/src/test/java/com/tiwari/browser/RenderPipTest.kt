package com.tiwari.browser
import android.view.View
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** REAL MainActivity window in page-fullscreen state (page area is an empty engine view in the test, so it is blank): shows only where the PiP button sits. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w800dp-h360dp-xxhdpi")
class RenderPipEn { @Test fun go() {
    val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
    org.robolectric.Shadows.shadowOf(a.packageManager).setSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE, true)
    val m = MainActivity::class.java.getDeclaredMethod("setFullscreenUi", Boolean::class.javaPrimitiveType).apply { isAccessible = true }; m.invoke(a, true)
    val v = a.window.decorView; v.measure(View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)); v.layout(0, 0, 2400, 1080)
    val b = android.graphics.Bitmap.createBitmap(2400, 1080, android.graphics.Bitmap.Config.ARGB_8888); b.eraseColor(0xFF222222.toInt()); v.draw(android.graphics.Canvas(b))
    java.io.File("/tmp/shots/pip_en.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
} }
