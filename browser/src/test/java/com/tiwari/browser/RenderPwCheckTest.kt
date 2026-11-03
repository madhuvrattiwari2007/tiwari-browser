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
import java.io.File

/** Real SettingsActivity privacy page and the real password-check dialog (opened by tapping the real row). Result texts are set directly: fixtures, no network. */
object RenderPw {
    fun draw(root: View, w: Int, path: String) {
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(7000, View.MeasureSpec.AT_MOST))
        root.layout(0, 0, w, root.measuredHeight)
        val bmp = Bitmap.createBitmap(w, root.measuredHeight, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp)); File("/tmp/shots").mkdirs()
        File(path).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun shot(tag: String) {
        val a = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "privacy")).setup().get()
        draw(a.findViewById(android.R.id.content), 1080, "/tmp/shots/pw_page_$tag.png")
        val title = L.t(R.string.s_pw_check)
        var row = RenderDns.find(a.window.decorView, title)!!
        while (!row.isClickable && row.parent is View) row = row.parent as View
        row.performClick()
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val d = org.robolectric.shadows.ShadowDialog.getLatestDialog() as AlertDialog
        draw(d.window!!.decorView, 1000, "/tmp/shots/pw_dialog_${tag}_0.png")
        d.setMessage(L.f(R.string.sf_pw_check_found, 52372427)); draw(d.window!!.decorView, 1000, "/tmp/shots/pw_dialog_${tag}_1.png")
        d.setMessage(L.t(R.string.s_pw_check_clear)); draw(d.window!!.decorView, 1000, "/tmp/shots/pw_dialog_${tag}_2.png")
        d.setMessage(L.t(R.string.s_pw_check_failed)); draw(d.window!!.decorView, 1000, "/tmp/shots/pw_dialog_${tag}_3.png")
        assertNotNull(d.getButton(AlertDialog.BUTTON_POSITIVE))
    }
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderPwEn { @Test fun go() = RenderPw.shot("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class RenderPwHi { @Test fun go() = RenderPw.shot("hi") }
