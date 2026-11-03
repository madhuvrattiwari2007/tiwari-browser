package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class OcrWiringTest {
    private fun msg() = ShadowAlertDialog.getLatestAlertDialog().findViewById<android.widget.TextView>(android.R.id.message)?.text?.toString() ?: ""
    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()
    @Test fun confirmComesFirstThenCaptureAndLocalEngineOnly() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = PI.fld("cur").get(a) as MainActivity.Tab; t.url = "https://news.site.org/s"
        var caps = 0; var runs = 0; val sizes = ArrayList<Int>()
        a.ocrBitmap = { _, cb -> caps++; cb(android.graphics.Bitmap.createBitmap(4000, 1000, android.graphics.Bitmap.Config.ARGB_8888)) }
        a.ocrEngine = { b -> runs++; sizes.add(maxOf(b.width, b.height)); OcrRun.Out.Done("Order 4521\n\nआपका ऑर्डर", 91) }
        a.confirmOcr(t); assertEquals(0, caps); assertTrue(msg(), msg().contains("Nothing is uploaded"))
        ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick(); idle(); assertEquals(0, caps); assertEquals(0, runs)
        a.confirmOcr(t); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick()
        for (i in 1..50) { idle(); if (runs > 0) break; Thread.sleep(100) }; for (i in 1..20) { idle(); Thread.sleep(50) }
        assertEquals(1, caps); assertEquals(1, runs); assertEquals(3000, sizes[0])   // 4000 px side scaled to the 3000 cap
        val shown = ShadowAlertDialog.getLatestAlertDialog(); val all = (shown.findViewById<android.view.View>(android.R.id.content) as android.view.ViewGroup)
        fun texts(v: android.view.View, o: ArrayList<String>) { if (v is android.widget.TextView) o.add(v.text.toString()); if (v is android.view.ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), o) }
        val o = ArrayList<String>(); texts(shown.window!!.decorView, o); val j = o.joinToString("|")
        assertTrue(j, j.contains("Order 4521") && j.contains("आपका ऑर्डर") && j.contains("score: 91 out of 100") && j.contains("mistakes"))
    }
    @Test fun privateTabsAndChangedPagesDoNothing() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = PI.fld("cur").get(a) as MainActivity.Tab; t.url = "https://news.site.org/s"
        var caps = 0; a.ocrBitmap = { _, cb -> caps++; cb(android.graphics.Bitmap.createBitmap(100, 100, android.graphics.Bitmap.Config.ARGB_8888)) }; a.ocrEngine = { OcrRun.Out.Done("x1", 50) }
        val before = ShadowAlertDialog.getLatestAlertDialog(); a.confirmOcr(MainActivity.Tab(t.session, true)); assertSame(before, ShadowAlertDialog.getLatestAlertDialog())
        a.confirmOcr(t); val pos = ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE); t.url = "https://other.org/"; pos.performClick(); idle()
        assertEquals(1, caps); val d = ShadowAlertDialog.getLatestAlertDialog(); assertNotSame(null, d)   // capture was taken but the page changed, so the result is dropped with a message, no text dialog
        assertFalse(msg().contains("x1"))
    }
    @Test fun failuresAndEmptyShowMessagesNotText() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = PI.fld("cur").get(a) as MainActivity.Tab; t.url = "https://news.site.org/s"
        a.ocrBitmap = { _, cb -> cb(android.graphics.Bitmap.createBitmap(100, 100, android.graphics.Bitmap.Config.ARGB_8888)) }
        for (out in listOf(OcrRun.Out.Failed("init"), OcrRun.Out.Done("  ", 10), OcrRun.Out.Done(null, null))) {
            a.ocrEngine = { out }; a.confirmOcr(t); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick()
            for (i in 1..30) { idle(); Thread.sleep(30) }
            assertFalse(msg().contains("Reader score"))
        }
    }
    @Test fun savedTextGoesToNotesAndDialogClosesCopyIsExplicit() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.showOcrText(OcrText.tidy("Order 4521", 40) as OcrText.Shown.Text)
        val d = ShadowAlertDialog.getLatestAlertDialog(); idle(); d.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).performClick(); idle()
        val ns = Notes.load(a).notes.map { it.text }; assertTrue("notes=" + ns, ns.contains("Order 4521")); assertFalse("still showing", d.isShowing)
    }
    @Test fun damagedModelCopiesAreReplacedFromTheAppAndChecked() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val root = OcrRun.prepare(a)!!; val f = java.io.File(root, "tessdata/hin.traineddata"); val good = f.length(); assertTrue(good > 1_000_000)
        f.writeBytes(f.readBytes().copyOf(1000)); OcrRun.forgetVerified(); OcrRun.prepare(a); assertEquals(good, f.length())      // cut copy
        val b = f.readBytes(); b[5000] = (b[5000] + 1).toByte(); f.writeBytes(b); OcrRun.forgetVerified(); OcrRun.prepare(a)        // same size, one byte wrong
        assertEquals("4c73ffc59d497c186b19d1e90f5d721d678ea6b2e277b719bee4e2af12271825", java.security.MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) })
        assertFalse(java.io.File(root, "tessdata/hin.traineddata.tmp").exists())
    }
    @Test fun ocrLimitEqualsNoteLimit() { assertEquals(Notes.MAX_CHARS, OcrText.MAX_TEXT) }
    @Test fun leavingThePageBlocksCopyAndSaveAndLateResult() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = PI.fld("cur").get(a) as MainActivity.Tab; t.url = "https://news.site.org/s"
        var same = true
        a.showOcrText(OcrText.tidy("Order 4521", 40) as OcrText.Shown.Text) { same }
        val d = ShadowAlertDialog.getLatestAlertDialog(); idle(); same = false
        d.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).performClick(); idle()
        assertFalse(d.isShowing); assertTrue(Notes.load(a).notes.none { it.text == "Order 4521" })
        // result arriving after the page changed is not shown
        a.ocrBitmap = { _, cb -> cb(android.graphics.Bitmap.createBitmap(100, 100, android.graphics.Bitmap.Config.ARGB_8888)) }
        a.ocrEngine = { t.url = "https://other.org/"; OcrRun.Out.Done("Secret 9999", 50) }
        a.confirmOcr(t); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick()
        for (i in 1..40) { idle(); Thread.sleep(30) }
        val all = ArrayList<String>(); fun texts(v: android.view.View) { if (v is android.widget.TextView) all.add(v.text.toString()); if (v is android.view.ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i)) }
        ShadowAlertDialog.getLatestAlertDialog()?.window?.decorView?.let { texts(it) }; assertFalse(all.joinToString("|"), all.joinToString("|").contains("Secret 9999"))
    }
}
