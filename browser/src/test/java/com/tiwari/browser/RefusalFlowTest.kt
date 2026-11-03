package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowToast

/** Real dialogs with a restore journal waiting: a refused save keeps what the user typed. Renders to /tmp/shots. */
open class RefusalFlow(private val lang: String) {
    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()
    private fun save(v: android.view.View, name: String) {
        val b = android.graphics.Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), android.graphics.Bitmap.Config.ARGB_8888); v.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots").mkdirs(); java.io.FileOutputStream("/tmp/shots/${name}_$lang.png").use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun edit(v: android.view.View): android.widget.EditText? { if (v is android.widget.EditText) return v; if (v is android.view.ViewGroup) for (i in 0 until v.childCount) edit(v.getChildAt(i))?.let { return it }; return null }
    private fun pend(a: android.content.Context) = a.getString(R.string.s_bk_pending).let { _ -> L.t(R.string.s_bk_pending) }
    fun go() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val pf = a.getSharedPreferences("tiwari", 0)
        pf.edit().putString("restore_journal", "{}").commit(); assertTrue(BackupGuard.blocked(pf))
        // session name
        a.askSaveSession(""); idle(); var d = ShadowAlertDialog.getLatestAlertDialog(); edit(d.window!!.decorView)!!.setText("my session")
        d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
        assertEquals(pend(a), ShadowToast.getTextOfLatestToast())
        val d2 = ShadowAlertDialog.getLatestAlertDialog(); assertTrue(d2.isShowing); assertEquals("my session", edit(d2.window!!.decorView)!!.text.toString()); assertNull(pf.getString("sessions", null))
        save(d2.window!!.decorView, "r1_session")
        // notes editor
        val n = Robolectric.buildActivity(NotesActivity::class.java).setup().get()
        n.javaClass.getDeclaredMethod("edit", Notes.Note::class.java).apply { isAccessible = true }.invoke(n, null as Notes.Note?); idle()
        val nd = ShadowAlertDialog.getLatestAlertDialog(); edit(nd.window!!.decorView)!!.setText("typed note text")
        nd.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
        assertTrue(nd.isShowing); assertEquals("typed note text", edit(nd.window!!.decorView)!!.text.toString()); assertEquals(pend(a), ShadowToast.getTextOfLatestToast()); assertEquals(0, Notes.load(n).notes.size)
        save(nd.window!!.decorView, "r2_note")
        // blocked-site add in Settings
        val s = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        s.javaClass.getDeclaredMethod("blockedDialog").apply { isAccessible = true }.invoke(s); idle()
        ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
        val sd = ShadowAlertDialog.getLatestAlertDialog(); edit(sd.window!!.decorView)!!.setText("typed-host.example")
        sd.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
        assertEquals(pend(a), ShadowToast.getTextOfLatestToast())
        val sd2 = ShadowAlertDialog.getLatestAlertDialog(); assertTrue(sd2.isShowing); assertEquals("typed-host.example", edit(sd2.window!!.decorView)!!.text.toString()); assertNull(pf.getString("blocked_sites", null))
        save(sd2.window!!.decorView, "r3_host")
        java.io.File("/tmp/shots/toast_$lang.txt").writeText(ShadowToast.getTextOfLatestToast())
    }
}
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-w360dp-h800dp-xxhdpi")
class RefusalFlowEn : RefusalFlow("en") { @Test fun r() = go() }
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-w360dp-h800dp-xxhdpi")
class RefusalFlowHi : RefusalFlow("hi") { @Test fun r() = go() }
