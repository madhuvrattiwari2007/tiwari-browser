package com.tiwari.browser

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.Shadows.shadowOf

abstract class BackupRender(val tag: String) {
    private fun save(v: android.view.View, name: String) {
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(1000, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(2600, android.view.View.MeasureSpec.AT_MOST)); v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        val b = android.graphics.Bitmap.createBitmap(v.measuredWidth, v.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); v.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots").mkdirs(); java.io.File("/tmp/shots/${name}_$tag.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun go() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val idle = { shadowOf(android.os.Looper.getMainLooper()).idle() }
        Notes.save(a, listOf(Notes.Note(1, "buy milk", 1L)))
        a.showBackupSheet(); idle(); val f = MainActivity::class.java.getDeclaredField("sheet").apply { isAccessible = true }; save((f.get(a) as android.widget.PopupWindow).contentView, "b70_sheet")
        a.confirmBackupSave(); idle(); save(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, "b70_save")
        val l = BackupFile.Lists(listOf(Notes.Note(1, "buy milk", 1L), Notes.Note(2, "call bank", 2L)), listOf(Bookmarks.Entry("T", "https://a.org/x")), listOf("bad.org", "ads.example.net"), listOf(CustomBangs.Entry("zz", "Z site", "https://z.example/s?q=%s")), listOf(TabSessions.Session("work", 3L, listOf("https://w.org/1?token=abc"))))
        a.onBackupText(BackupFile.build(l, 1L)); idle(); save(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, "b70_restore")
        ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
        a.showBackupSheet(); idle(); save((f.get(a) as android.widget.PopupWindow).contentView, "b70_sheet_undo")
        a.getSharedPreferences("tiwari", 0).edit().putString("restore_journal", "{}").commit(); a.showJournalDialog(); idle(); save(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, "b72_stuck")
    }
}
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-w360dp-h800dp-xxhdpi")
class RenderBackupEn : BackupRender("en") { @Test fun r() = go() }
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-w360dp-h800dp-xxhdpi")
class RenderBackupHi : BackupRender("hi") { @Test fun r() = go() }
