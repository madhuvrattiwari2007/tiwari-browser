package com.tiwari.browser

import android.app.Activity
import android.graphics.*
import android.view.View
import android.widget.TextView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** FIXTURE: real AlertDialog (device-default style, same builder call as MainActivity) with the real strings, plus the menu label in a 220dp text row (the real menu is the system PopupMenu, not rendered). */
object RenderGroupDlg {
    fun shot(tag: String) {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        val d = androidx.appcompat.app.AlertDialog.Builder(a).setMessage(a.getString(R.string.sf_group_by_site_q, 3, 7))
            .setPositiveButton(a.getString(R.string.s_group_by_site_go), null).setNegativeButton(a.getString(R.string.s_cancel), null).create()
        d.show()
        val dv = d.window!!.decorView
        val w = (300 * a.resources.displayMetrics.density).toInt()
        dv.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(3000, View.MeasureSpec.AT_MOST))
        dv.layout(0, 0, w, dv.measuredHeight)
        val tv = TextView(a); tv.text = a.getString(R.string.s_group_by_site); tv.textSize = 16f; tv.setPadding(40, 30, 40, 30); tv.setBackgroundColor(Color.WHITE); tv.setTextColor(Color.BLACK); tv.maxLines = 1; tv.ellipsize = android.text.TextUtils.TruncateAt.END
        val mw = (220 * a.resources.displayMetrics.density).toInt()
        tv.measure(View.MeasureSpec.makeMeasureSpec(mw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.AT_MOST)); tv.layout(0, 0, mw, tv.measuredHeight)
        val bmp = Bitmap.createBitmap(w, dv.measuredHeight + tv.measuredHeight + 20, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp); c.drawColor(Color.LTGRAY); dv.draw(c); c.translate(0f, dv.measuredHeight + 20f); tv.draw(c)
        File("/tmp/shots").mkdirs(); File("/tmp/shots/b35_grp_$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderGroupDlgEn { @Test fun go() = RenderGroupDlg.shot("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class RenderGroupDlgHi { @Test fun go() = RenderGroupDlg.shot("hi") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "sa-rIN-w360dp-h800dp-xxhdpi")
class RenderGroupDlgSa { @Test fun go() = RenderGroupDlg.shot("sa") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "bn-rIN-w360dp-h800dp-xxhdpi")
class RenderGroupDlgBn { @Test fun go() = RenderGroupDlg.shot("bn") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi")
class RenderGroupDlgTa { @Test fun go() = RenderGroupDlg.shot("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "te-rIN-w360dp-h800dp-xxhdpi")
class RenderGroupDlgTe { @Test fun go() = RenderGroupDlg.shot("te") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "mr-rIN-w360dp-h800dp-xxhdpi")
class RenderGroupDlgMr { @Test fun go() = RenderGroupDlg.shot("mr") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "kn-rIN-w360dp-h800dp-xxhdpi")
class RenderGroupDlgKn { @Test fun go() = RenderGroupDlg.shot("kn") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "gu-rIN-w360dp-h800dp-xxhdpi")
class RenderGroupDlgGu { @Test fun go() = RenderGroupDlg.shot("gu") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi")
class RenderGroupDlgMl { @Test fun go() = RenderGroupDlg.shot("ml") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "pa-rIN-w360dp-h800dp-xxhdpi")
class RenderGroupDlgPa { @Test fun go() = RenderGroupDlg.shot("pa") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "or-rIN-w360dp-h800dp-xxhdpi")
class RenderGroupDlgOr { @Test fun go() = RenderGroupDlg.shot("or") }
