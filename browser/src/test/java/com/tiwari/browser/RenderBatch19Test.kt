package com.tiwari.browser

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.EditText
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
class RenderBatch19En { @Test fun shots() = RenderBatch19.run("en") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class RenderBatch19Hi { @Test fun shots() = RenderBatch19.run("hi") }

/** FIXTURES: MainActivity cannot be drawn offline, so the new Downloads and Bookmarks controls are rebuilt from the same strings (fake example names). */
object RenderBatch19 {
    private fun shot(v: View, w: Int, name: String, maxH: Int = 0) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), if (maxH > 0) View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST) else View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        v.layout(0, 0, w, v.measuredHeight)
        val bmp = Bitmap.createBitmap(w, v.measuredHeight, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun run(tag: String) {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        val ac = 0xFF4F46E5.toInt()
        fun tv(s: String, c: Int, sz: Float = 14f, pad: Int = 12) = TextView(a).apply { text = s; setTextColor(c); textSize = sz; setPadding(pad, pad, pad, pad) }
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFFF8F8FD.toInt()); setPadding(48, 48, 48, 24) }
        col.addView(tv(a.getString(R.string.s_downloads), 0xFF1B1D2A.toInt(), 24f, 0))
        col.addView(EditText(a).apply { setSingleLine(); hint = a.getString(R.string.s_search_downloads); textSize = 14f })
        col.addView(tv(a.getString(R.string.sf_sort_by, a.getString(R.string.s_sort_newest)), ac, 13f))
        col.addView(tv(a.getString(R.string.s_clear_download_list), ac))
        col.addView(tv(a.getString(R.string.s_clear_failed_downloads), ac))
        val row = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 36, 48, 36); background = GradientDrawable().apply { setColor(0xFFFFFFFF.toInt()); cornerRadius = 54f } }
        row.addView(tv("example-video.mp4", 0xFF1B1D2A.toInt(), 15f, 0))
        row.addView(tv(a.getString(R.string.s_failed), 0xFFD93025.toInt(), 12f, 0))
        row.addView(LinearLayout(a).apply { gravity = android.view.Gravity.END; addView(tv(a.getString(R.string.s_try_again), ac, 13f)); addView(tv(a.getString(R.string.s_remove_from_list_keep_file), 0xFF5F6368.toInt(), 13f)) })
        col.addView(row)
        shot(col, 1080, "b19_downloads_fixture_$tag")
        val bm = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFFFFFFFF.toInt()); setPadding(48, 48, 48, 24) }
        bm.addView(tv(a.getString(R.string.s_bookmarks), 0xFF1B1C22.toInt(), 20f, 0))
        bm.addView(tv(a.getString(R.string.s_share_bookmarks), 0xFF1B1C22.toInt(), 16f))
        bm.addView(tv(a.getString(R.string.s_open_all_bookmarks), 0xFF1B1C22.toInt(), 16f))
        bm.addView(EditText(a).apply { setSingleLine(); hint = a.getString(R.string.s_search_bookmarks) })
        bm.addView(tv(a.getString(R.string.sf_sort_by, a.getString(R.string.s_sort_az)), ac, 13f))
        shot(bm, 1080, "b19_bookmarks_fixture_$tag")
        val d = AlertDialog.Builder(a).setTitle("Example Cricket")
            .setItems(arrayOf(R.string.s_open_in_new_tab, R.string.s_copy_link, R.string.s_rename_bookmark, R.string.s_share_link, R.string.s_open_in_private_tab).map { a.getString(it) }.toTypedArray(), null).show()
        shot(d.window!!.decorView, 900, "b19_bm_longpress_fixture_$tag", 1800)
        val d2 = AlertDialog.Builder(a).setMessage(a.getString(R.string.sf_open_all_q, 10)).setPositiveButton(a.getString(R.string.s_open), null).setNegativeButton(a.getString(R.string.s_cancel), null).show()
        shot(d2.window!!.decorView, 900, "b19_openall_fixture_$tag", 1800)
    }
}
