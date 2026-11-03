package com.tiwari.browser

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.ListView
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

object RenderDns {
    fun find(v: View, text: String): View? {
        if (v is TextView && v.text.toString() == text) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i), text)?.let { return it }
        return null
    }
    fun shot(tag: String, title: String) {
        val a = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "privacy")).setup().get()
        var row = find(a.window.decorView, title)!!
        while (!row.isClickable && row.parent is View) row = row.parent as View
        row.performClick()
        val d = Shadows.shadowOf(android.os.Looper.getMainLooper()).let { org.robolectric.shadows.ShadowDialog.getLatestDialog() as AlertDialog }
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val lv0 = d.listView; lv0.layoutParams = lv0.layoutParams.also { it.height = 4 * 150 }
        val root = d.window!!.decorView
        val w = 1000
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.AT_MOST))
        root.layout(0, 0, w, root.measuredHeight)
        val bmp = Bitmap.createBitmap(w, root.measuredHeight, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/dns_dialog_$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val lv = d.listView
        assertEquals(4, lv.count)
        assertEquals(0, lv.checkedItemPosition)
        val names = (0 until lv.count).map { lv.adapter.getItem(it).toString() }
        assertEquals(listOf("Cloudflare", "Google", "Quad9"), names.drop(1))
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderDnsDialogEn { @Test fun dialog() = RenderDns.shot("en", "Secure DNS") }
