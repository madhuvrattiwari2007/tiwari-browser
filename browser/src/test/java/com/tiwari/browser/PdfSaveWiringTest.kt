package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.geckoview.WebResponse
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowToast
import java.io.ByteArrayInputStream

/** REAL MainActivity and its real content delegate; synthetic responses and streams only. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class PdfSaveWiringTest {
    private class Tracked(b: ByteArray) : ByteArrayInputStream(b) { var closed = false; override fun close() { closed = true } }
    private fun resp(uri: String, type: String?, body: Tracked): WebResponse = WebResponse.Builder(uri).apply { if (type != null) addHeader("Content-Type", type); body(body) }.build()
    private fun privTab(a: MainActivity): MainActivity.Tab {
        val m = MainActivity::class.java.getDeclaredMethod("newTab", Boolean::class.javaPrimitiveType, String::class.java, org.mozilla.geckoview.GeckoSession::class.java, String::class.java).apply { isAccessible = true }
        m.invoke(a, true, null, null, null); val t = PI.fld("cur").get(a) as MainActivity.Tab; assertTrue(t.priv); return t
    }
    private fun deliver(t: MainActivity.Tab, r: WebResponse) = t.session.contentDelegate!!.onExternalResponse(t.session, r)
    private fun idle() = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    private val pdf = "%PDF-1.7 synthetic".toByteArray()

    @Test fun privateTabAsksFirstAndCancelWritesNothingAndClosesStream() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = privTab(a); val b = Tracked(pdf); val before = ShadowAlertDialog.getLatestAlertDialog()
        deliver(t, resp("blob:https://e.org/1", "application/pdf", b))
        val d = ShadowAlertDialog.getLatestAlertDialog(); assertNotSame(before, d); assertTrue(d.isShowing); assertFalse(b.closed)
        d.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick()
        idle(); assertTrue(b.closed)
        assertEquals(pdf.size, b.available())
    }
    @Test fun privateDialogDismissedWithoutAnswerClosesStreamUnread() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = privTab(a); val b = Tracked(pdf)
        deliver(t, resp("blob:https://e.org/1", "application/pdf", b)); ShadowAlertDialog.getLatestAlertDialog().dismiss()
        idle(); assertTrue(b.closed); assertEquals(pdf.size, b.available())
    }
    @Test fun privateTabClosedWhileAskingStopsBeforeAnyRead() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = privTab(a); val b = Tracked(pdf)
        deliver(t, resp("blob:https://e.org/1", "application/pdf", b)); val d = ShadowAlertDialog.getLatestAlertDialog()
        val m = MainActivity::class.java.getDeclaredMethod("closeTab", MainActivity.Tab::class.java).apply { isAccessible = true }; m.invoke(a, t)
        d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick()
        idle(); assertTrue(b.closed); assertEquals(pdf.size, b.available()); assertEquals(a.getString(R.string.s_pdf_save_failed), ShadowToast.getTextOfLatestToast())
    }
    @Test fun ignoredResponsesCloseTheirStreamAndAskNothing() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = PI.fld("cur").get(a) as MainActivity.Tab; val before = ShadowAlertDialog.getLatestAlertDialog()
        for ((u, ty) in listOf("blob:https://e.org/1" to "text/html", "file:///x.pdf" to "application/pdf", "intent://x" to "application/pdf", "blob:https://e.org/1" to null)) {
            val b = Tracked(pdf); deliver(t, resp(u, ty, b)); assertTrue("$u $ty", b.closed)
        }
        assertSame(before, ShadowAlertDialog.getLatestAlertDialog())
    }
}

/** The REAL private-tab consent dialog from the real delegate (synthetic response). */
abstract class PdfDlgRender(val tag: String) {
    fun go() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val m = MainActivity::class.java.getDeclaredMethod("newTab", Boolean::class.javaPrimitiveType, String::class.java, org.mozilla.geckoview.GeckoSession::class.java, String::class.java).apply { isAccessible = true }
        m.invoke(a, true, null, null, null); val t = PI.fld("cur").get(a) as MainActivity.Tab
        t.session.contentDelegate!!.onExternalResponse(t.session, WebResponse.Builder("blob:https://e.org/1").addHeader("Content-Type", "application/pdf").addHeader("Content-Disposition", "attachment; filename=\"admission-form.pdf\"").body(ByteArrayInputStream("%PDF-1.7".toByteArray())).build())
        val v = ShadowAlertDialog.getLatestAlertDialog().window!!.decorView
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(1000, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(1400, android.view.View.MeasureSpec.AT_MOST)); v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        val b = android.graphics.Bitmap.createBitmap(v.measuredWidth, v.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); v.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots").mkdirs(); java.io.File("/tmp/shots/pdfdlg_$tag.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-w360dp-h800dp-xxhdpi")
class RenderPdfDlgEn : PdfDlgRender("en") { @Test fun r() = go() }
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-w360dp-h800dp-xxhdpi")
class RenderPdfDlgTa : PdfDlgRender("ta") { @Test fun r() = go() }
