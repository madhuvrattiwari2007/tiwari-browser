package com.tiwari.browser

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

abstract class AppAccessRender(val tag: String) {
    fun go() {
        AppAccessActivity.source = { listOf(AppAccess.Row("android.permission.ACCESS_FINE_LOCATION", AppAccess.Kind.RUNTIME, AppAccess.State.NOT_ALLOWED), AppAccess.Row("android.permission.CAMERA", AppAccess.Kind.RUNTIME, AppAccess.State.ALLOWED), AppAccess.Row("android.permission.POST_NOTIFICATIONS", AppAccess.Kind.RUNTIME, AppAccess.State.ALLOWED), AppAccess.Row("android.permission.FOREGROUND_SERVICE", AppAccess.Kind.INSTALL, AppAccess.State.AT_INSTALL), AppAccess.Row("android.permission.INTERNET", AppAccess.Kind.INSTALL, AppAccess.State.AT_INSTALL)) }
        try {
        val a = Robolectric.buildActivity(AppAccessActivity::class.java).setup().get(); val v = a.window.decorView
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(1080, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(2400, android.view.View.MeasureSpec.EXACTLY)); v.layout(0, 0, 1080, 2400)
        val b = android.graphics.Bitmap.createBitmap(1080, 2400, android.graphics.Bitmap.Config.ARGB_8888); v.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots").mkdirs(); java.io.File("/tmp/shots/b75_access_$tag.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        } finally { AppAccessActivity.source = { AppAccess.read(it) } }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-w360dp-h800dp-xxhdpi")
class RenderAppAccessEn : AppAccessRender("en") { @Test fun r() = go() }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-w360dp-h800dp-xxhdpi")
class RenderAppAccessHi : AppAccessRender("hi") { @Test fun r() = go() }
