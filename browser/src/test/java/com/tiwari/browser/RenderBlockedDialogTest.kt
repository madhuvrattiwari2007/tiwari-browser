package com.tiwari.browser

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File

/** REAL SettingsActivity dialogs (opened through the dlg=blocked extra, as the tiwari://blocked-sites address does), drawn offline in Robolectric. Not a phone. */
object RenderBlocked {
    private fun draw(d: AlertDialog, name: String) {
        val v = d.window!!.decorView; val w = 900
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1800, View.MeasureSpec.AT_MOST)); v.layout(0, 0, w, v.measuredHeight)
        val bmp = Bitmap.createBitmap(w, v.measuredHeight, Bitmap.Config.ARGB_8888); v.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs(); File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun go(tag: String) {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        app.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE).edit().putString("blocked_sites", BlockSites.encode(listOf("example.com", "news.example.org"))).commit()
        val a = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("dlg", "blocked")).setup().get()
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val d = ShadowDialog.getLatestDialog() as AlertDialog
        assertEquals(2, d.listView.count)
        draw(d, "b38_blocked_list_$tag")
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick(); Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val d2 = ShadowDialog.getLatestDialog() as AlertDialog
        draw(d2, "b38_blocked_add_$tag")
        d2.getButton(AlertDialog.BUTTON_NEGATIVE).performClick(); Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("dlg", "blocked")).setup(); Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val d3 = ShadowDialog.getLatestDialog() as AlertDialog
        d3.listView.performItemClick(null, 0, 0); Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val d4 = ShadowDialog.getLatestDialog() as AlertDialog
        draw(d4, "b38_blocked_remove_$tag")
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderBlockedEn { @Test fun go() = RenderBlocked.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi")
class RenderBlockedTa { @Test fun go() = RenderBlocked.go("ta") }
