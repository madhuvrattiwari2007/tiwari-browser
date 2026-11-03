package com.tiwari.browser

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.LinearLayout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog
import java.io.File

/** FIXTURE: real SheetViews rows, real strings and real AlertDialogs for the folder screens. The sheet is rebuilt here, it is not the live MainActivity bookmarks sheet. */
object RenderFolders {
    private fun save(card: View, name: String) {
        val w = 1080
        val frame = LinearLayout(card.context).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFFDDDDE3.toInt()); setPadding(0, 40, 0, 0); addView(card, LinearLayout.LayoutParams(-1, -2)) }
        frame.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.AT_MOST)); frame.layout(0, 0, w, frame.measuredHeight)
        val bmp = Bitmap.createBitmap(w, frame.measuredHeight, Bitmap.Config.ARGB_8888); frame.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs(); File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun go(tag: String) {
        org.robolectric.RuntimeEnvironment.setFontScale(1.5f)
        val a: Activity = Robolectric.buildActivity(NotesActivity::class.java).setup().get(); L.ctx = a
        val ink = 0xFF1B1C22.toInt()
        fun sheet(build: (LinearLayout) -> Unit, name: String) { val c = SheetViews.card(a, false, false); c.addView(SheetViews.text(a, a.getString(R.string.s_bookmarks), 20f, ink, true)); build(c); save(c, "folders_${name}_$tag") }
        val x = { android.widget.TextView(a).apply { text = "\u2715"; textSize = 16f; setPadding(40, 30, 40, 30) } }
        sheet({ c ->
            c.addView(SheetViews.row(a, false, "@ic_bookmark", "\uD83D\uDCC1 Work", L.f(R.string.sf_bm_n, 12), {}))
            c.addView(SheetViews.row(a, false, "@ic_bookmark", "\uD83D\uDCC1 Travel and holidays", L.f(R.string.sf_bm_n, 3), {}))
            c.addView(SheetViews.row(a, false, "@ic_history", "Cricket News", "https://a.example/x", {}, x()))
        }, "root")
        sheet({ c ->
            c.addView(SheetViews.row(a, false, "@ic_bookmark", "\u2039 " + L.t(R.string.s_bm_all), "Work / News", {}))
            c.addView(SheetViews.row(a, false, "@ic_history", "Daily briefing", "https://b.example/", {}, x()))
        }, "inside")
        val items = arrayOf(L.t(R.string.s_bm_top_level), "Work", "Work / News", "Travel and holidays", L.t(R.string.s_bm_new_folder))
        android.app.AlertDialog.Builder(a).setTitle(L.t(R.string.s_bm_move_folder)).setItems(items) { _, _ -> }.show()
        RenderNotes.draw(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, 900, "folders_move_$tag")
        android.app.AlertDialog.Builder(a).setMessage(L.f(R.string.sf_bm_folder_remove_q, "Work / News", 2)).setPositiveButton(L.t(R.string.s_bm_remove_folder_btn)) { _, _ -> }.setNegativeButton(L.t(R.string.s_cancel), null).show()
        RenderNotes.draw(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, 900, "folders_remove_$tag")
        android.app.AlertDialog.Builder(a).setMessage(L.f(R.string.sf_bm_remove_all_q, 3)).setPositiveButton(L.t(R.string.s_delete)) { _, _ -> }.setNegativeButton(L.t(R.string.s_cancel), null).show()
        RenderNotes.draw(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, 900, "folders_removeall_$tag")
        android.app.AlertDialog.Builder(a).setMessage(L.t(R.string.s_bm_move_exists)).show()
        RenderNotes.draw(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, 900, "folders_exists_$tag")
        android.app.AlertDialog.Builder(a).setTitle("Example").setItems(arrayOf(L.t(R.string.s_tab_mute), L.t(R.string.s_tab_unmute))) { _, _ -> }.show()
        RenderNotes.draw(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, 900, "folders_mute_$tag")
        android.app.AlertDialog.Builder(a).setMessage(L.t(R.string.s_tab_mute_pending)).show()
        RenderNotes.draw(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, 900, "folders_mutep_$tag")
        android.app.AlertDialog.Builder(a).setMessage(L.t(R.string.s_tab_muted)).show()
        RenderNotes.draw(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, 900, "folders_mutem_$tag")
        android.app.AlertDialog.Builder(a).setTitle("Work").setItems(arrayOf(L.t(R.string.s_bm_rename_folder), L.t(R.string.s_bm_remove_folder_only))) { _, _ -> }.show()
        RenderNotes.draw(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, 900, "folders_menu_$tag")
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderFoldersEn { @Test fun go() = RenderFolders.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderFoldersTa { @Test fun go() = RenderFolders.go("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderFoldersMl { @Test fun go() = RenderFolders.go("ml") }
