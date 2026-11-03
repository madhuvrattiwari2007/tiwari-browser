package com.tiwari.browser

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class RenderNewUiEn { @Test fun shots() = RenderNewUi.run("en") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class RenderNewUiHi { @Test fun shots() = RenderNewUi.run("hi") }

/** Range dialog = the REAL dialog from the real HistoryActivity. Recently-closed sheet, menu row and Downloads button are FIXTURES built from the same SheetViews/strings (MainActivity itself cannot be drawn here). */
object RenderNewUi {
    private fun shot(v: View, w: Int, name: String, maxH: Int = 0) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), if (maxH > 0) View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST) else View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        v.layout(0, 0, w, v.measuredHeight)
        val bmp = Bitmap.createBitmap(w, v.measuredHeight, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun find(v: View, text: String): TextView? = when {
        v is TextView && v.text.toString() == text -> v
        v is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it), text) }
        else -> null
    }
    fun run(tag: String) {
        val dir = File(System.getProperty("java.io.tmpdir"), "newui-$tag").apply { deleteRecursively(); mkdirs() }
        LocalHistory.dirOverride = dir
        try {
            val h = Robolectric.buildActivity(HistoryActivity::class.java).setup().get()
            find(h.window.decorView, h.getString(R.string.s_clear))!!.performClick()
            val d = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()
            shot(d.window!!.decorView, 900, "range_dialog_$tag", 1800)
        } finally { LocalHistory.dirOverride = null }
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        val menu = SheetViews.card(a, false, false)
        menu.addView(SheetViews.row(a, false, "@ic_return", a.getString(R.string.s_reopen_closed_tab), a.getString(R.string.s_only_this_session_not_saved), {}))
        menu.addView(SheetViews.row(a, false, "@ic_history", a.getString(R.string.s_recent_closed), a.getString(R.string.sf_recent_closed_sub, 3), {}))
        shot(menu, 1080, "fx_menu_rows_$tag")
        val sheet = SheetViews.card(a, false, false)
        sheet.addView(SheetViews.text(a, a.getString(R.string.s_recent_closed), 20f, 0xFF1B1C22.toInt(), true))
        listOf("Example News - Top Story" to "https://news.example.com/top-story", "Example Blog Post" to "https://blog.example.com/post", "Example Shop Item" to "https://shop.example.com/item")
            .forEach { sheet.addView(SheetViews.row(a, false, "@ic_history", it.first, it.second, {})) }
        shot(sheet, 1080, "fx_recent_closed_$tag")
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFFF8F8FD.toInt()); setPadding(48, 48, 48, 24) }
        col.addView(TextView(a).apply { text = a.getString(R.string.s_downloads); textSize = 24f; setTextColor(0xFF1B1D2A.toInt()); typeface = android.graphics.Typeface.DEFAULT_BOLD })
        col.addView(TextView(a).apply { text = a.getString(R.string.s_files_downloaded_in_normal_tiwari_browse); textSize = 12f; setTextColor(0xFF5F6368.toInt()); setPadding(0, 12, 0, 36) })
        col.addView(TextView(a).apply { text = a.getString(R.string.s_clear_download_list); setTextColor(0xFF4F46E5.toInt()); textSize = 14f; setPadding(0, 12, 0, 36) })
        shot(col, 1080, "fx_downloads_clear_$tag")
    }
}
