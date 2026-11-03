package com.tiwari.browser

import android.app.Activity
import android.graphics.*
import android.view.View
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** FIXTURE: the real confirmCloseAll dialog drawn offline under each accent overlay, light/dark, with a callback check. The Activity here is a plain test Activity that gets the overlay the way the app's activities do (Look.applyAccentTheme). */
object RenderAccentDialog {
    fun go(dark: Boolean) {
        File("/tmp/shots").mkdirs()
        for (k in listOf("indigo", "teal", "rose")) {
            val a = Robolectric.buildActivity(Activity::class.java).setup().get(); a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
            L.ctx = a; Look.setAccent(a, k)
            val prefs = a.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE); prefs.edit().putString("theme", if (dark) "dark" else "light").apply()
            Look.applyAccentTheme(a)
            var n = 0
            val d = SheetViews.confirmCloseAll(a, false, 3) { n++ }!!
            val v = d.window!!.decorView; val w = 900
            v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); v.layout(0, 0, w, v.measuredHeight)
            val bmp = Bitmap.createBitmap(w, v.measuredHeight, Bitmap.Config.ARGB_8888); v.draw(Canvas(bmp))
            File("/tmp/shots/b38_dlg_${if (dark) "d" else "l"}_$k.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            assertEquals("confirm callback must still fire", 1, n)
        }
        Look.setAccent(org.robolectric.RuntimeEnvironment.getApplication(), "indigo")
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderAccentDialogLight { @Test fun go() = RenderAccentDialog.go(false) }

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-night-xxhdpi")
class RenderAccentDialogDark { @Test fun go() = RenderAccentDialog.go(true) }
