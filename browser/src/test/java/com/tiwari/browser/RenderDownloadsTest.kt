package com.tiwari.browser

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.GradientDrawable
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
class RenderDownloadsEn { @Test fun shots() = RenderDownloads.run("en") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class RenderDownloadsHi { @Test fun shots() = RenderDownloads.run("hi") }

/** FIXTURES: the Downloads row actions and the delete confirmation are rebuilt from the same strings/colours as MainActivity (it cannot be drawn offline). The History long-press menu is the REAL one. */
object RenderDownloads {
    private fun shot(v: View, w: Int, name: String, maxH: Int = 0) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), if (maxH > 0) View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST) else View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        v.layout(0, 0, w, v.measuredHeight)
        val bmp = Bitmap.createBitmap(w, v.measuredHeight, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun rowWith(v: View): LinearLayout? = if (v is LinearLayout && v.isLongClickable) v else if (v is ViewGroup) (0 until v.childCount).firstNotNullOfOrNull { rowWith(v.getChildAt(it)) } else null
    fun run(tag: String) {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFFF8F8FD.toInt()); setPadding(48, 48, 48, 24) }
        col.addView(TextView(a).apply { text = a.getString(R.string.s_downloads); textSize = 24f; setTextColor(0xFF1B1D2A.toInt()); typeface = android.graphics.Typeface.DEFAULT_BOLD })
        col.addView(TextView(a).apply { text = a.getString(R.string.s_clear_download_list); setTextColor(0xFF4F46E5.toInt()); textSize = 14f; setPadding(0, 24, 0, 36) })
        val row = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 36, 48, 36); background = GradientDrawable().apply { setColor(0xFFFFFFFF.toInt()); cornerRadius = 54f } }
        row.addView(TextView(a).apply { text = "example-report.pdf"; setTextColor(0xFF1B1D2A.toInt()); textSize = 15f })
        row.addView(TextView(a).apply { text = a.getString(R.string.sf_complete, "2.4 MB"); setTextColor(0xFF5F6368.toInt()); textSize = 12f; setPadding(0, 12, 0, 0) })
        val act = LinearLayout(a).apply { gravity = android.view.Gravity.END }
        val act2 = LinearLayout(a).apply { gravity = android.view.Gravity.END }
        fun t(s: Int, c: Int, bold: Boolean = false, second: Boolean = false) = (if (second) act2 else act).addView(TextView(a).apply { text = a.getString(s); setTextColor(c); textSize = 13f; if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(36, 24, 36, 12) })
        t(R.string.s_open, 0xFF4F46E5.toInt(), true); t(R.string.s_share_file, 0xFF4F46E5.toInt()); t(R.string.s_remove_from_list_keep_file, 0xFF5F6368.toInt(), false, true); t(R.string.s_delete_file, 0xFFD93025.toInt(), true, true)
        row.addView(act); row.addView(act2); col.addView(row)
        shot(col, 1080, "dl_row_$tag")
        val d = AlertDialog.Builder(a).setTitle(a.getString(R.string.s_delete_file)).setMessage(a.getString(R.string.sf_delete_file_q, "example-report.pdf"))
            .setPositiveButton(a.getString(R.string.s_delete), null).setNegativeButton(a.getString(R.string.s_cancel), null).show()
        shot(d.window!!.decorView, 900, "dl_delete_dialog_$tag", 1800)
        d.dismiss()
        // FIXTURES of the Bookmarks long-press menu, the rename dialog and the download-link action (same strings; MainActivity itself cannot be drawn offline)
        val bm = AlertDialog.Builder(a).setTitle("Example Blog Post").setItems(arrayOf(a.getString(R.string.s_open_in_new_tab), a.getString(R.string.s_copy_link), a.getString(R.string.s_rename_bookmark)), null).show()
        shot(bm.window!!.decorView, 900, "fx_bookmark_longpress_$tag", 1800); bm.dismiss()
        val et = android.widget.EditText(a).apply { setText("Example Blog Post"); setSingleLine() }
        val rn = AlertDialog.Builder(a).setTitle(a.getString(R.string.s_rename_bookmark)).setView(et).setPositiveButton(a.getString(R.string.s_save), null).setNegativeButton(a.getString(R.string.s_cancel), null).show()
        shot(rn.window!!.decorView, 900, "fx_bookmark_rename_$tag", 1800); rn.dismiss()
        val dl = AlertDialog.Builder(a).setTitle("example-report.pdf").setItems(arrayOf(a.getString(R.string.s_copy_link)), null).show()
        shot(dl.window!!.decorView, 900, "fx_download_link_$tag", 1800); dl.dismiss()
        val dir = File(System.getProperty("java.io.tmpdir"), "dlshot-$tag").apply { deleteRecursively(); mkdirs() }
        LocalHistory.dirOverride = dir
        try {
            val seed = org.robolectric.RuntimeEnvironment.getApplication()
            LocalHistory.add(seed, "https://news.example.com/top-story", "Example News - Top Story")
            val deadline = System.currentTimeMillis() + 4000
            while (LocalHistory.all(seed).isEmpty() && System.currentTimeMillis() < deadline) Thread.sleep(25)
            val h = Robolectric.buildActivity(HistoryActivity::class.java).setup().get()
            rowWith(h.window.decorView)!!.performLongClick()
            val dd = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()
            shot(dd.window!!.decorView, 900, "history_longpress_$tag", 1800)
            dd.listView.performItemClick(null, 2, 2)   // third option: the REAL site-history confirmation
            val cd = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()
            shot(cd.window!!.decorView, 900, "site_history_confirm_$tag", 1800)
        } finally { LocalHistory.dirOverride = null }
    }
}
