package com.tiwari.browser
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** REAL SettingsActivity privacy page (en/ta/ml, 1.5x font irrelevant here: default font), with one list switched on to show the status note. */
object RenderBlockLists {
    private fun top(v: View, root: View): Int { var y = 0; var p: View? = v; while (p != null && p !== root) { y += p.top; p = p.parent as? View }; return y }
    fun go(tag: String) {
        val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        c.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        Cfg.setExtra(c, org.mozilla.geckoview.ContentBlocking.AntiTracking.CRYPTOMINING, true)
        val a = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "privacy")).setup().get()
        val root = a.findViewById<View>(android.R.id.content)
        val v = RenderNotes.find(root, L.t(R.string.s_bl_crypto))!!
        var card: View = v; while (card.parent is ViewGroup && (card.parent as ViewGroup).childCount < 6) card = card.parent as View
        var row: View = v; while (row.parent !== card) row = row.parent as View
        val cg = card as ViewGroup; val i0 = cg.indexOfChild(row)
        val w = 1080; card.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); card.layout(0, 0, w, card.measuredHeight)
        val y0 = row.top; val y1 = (0 until cg.childCount).filter { it >= i0 }.take(8).maxOf { cg.getChildAt(it).bottom }.coerceAtMost(card.measuredHeight); println("BLK i0=$i0 n=${cg.childCount} y0=$y0 y1=$y1 h=${card.measuredHeight}")
        val bmp = android.graphics.Bitmap.createBitmap(w, card.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); bmp.eraseColor(0xFFF8F8FC.toInt()); card.draw(android.graphics.Canvas(bmp))
        val crop = android.graphics.Bitmap.createBitmap(bmp, 0, y0, w, y1 - y0)
        java.io.File("/tmp/shots/blk_rows_$tag.png").outputStream().use { crop.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderBlkEn { @Test fun go() = RenderBlockLists.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderBlkTa { @Test fun go() = RenderBlockLists.go("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderBlkMl { @Test fun go() = RenderBlockLists.go("ml") }
