package com.tiwari.browser
import android.view.View
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast

object LeftoverUi {
    fun findStarts(v: View, t: String): View? { if (v is android.widget.TextView && v.text.toString().startsWith(t)) return v; if (v is android.view.ViewGroup) for (i in 0 until v.childCount) findStarts(v.getChildAt(i), t)?.let { return it }; return null }
    fun setup(): OfflineActivity {
        val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val st = OfflineStore(java.io.File(c.filesDir, "offline")); st.clear(); st.save("https://www.example.org/f1", "Fixture one", "fixture text", false, false, 1_730_000_000_000L)
        java.io.File(c.filesDir, "offline/0123456789abcdef-5.txt").writeText("x".repeat(30000)); java.io.File(c.filesDir, "offline/0123456789abcdee-5.txt.tmp").writeText("half")
        return Robolectric.buildActivity(OfflineActivity::class.java).setup().get()
    }
    fun go(tag: String) {
        val a = setup(); val c = a.applicationContext
        findStarts(a.findViewById(android.R.id.content), "2 ")!!.performClick(); ShadowLooper.idleMainLooper()   // the red leftover line itself
        val first = ShadowAlertDialog.getLatestAlertDialog(); assertEquals(L.t(R.string.s_off_recover), shadowOf(first).title.toString()); first.dismiss()
        findStarts(a.findViewById(android.R.id.content), L.t(R.string.s_off_leftover_delete))!!.performClick(); ShadowLooper.idleMainLooper()
        val d = ShadowAlertDialog.getLatestAlertDialog(); val v = d.window!!.decorView; val w = 1080
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2160, View.MeasureSpec.AT_MOST)); v.layout(0, 0, w, v.measuredHeight)
        val b = android.graphics.Bitmap.createBitmap(w, v.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); b.eraseColor(0xFFCCCCCC.toInt()); v.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots/lo_$tag.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        d.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick(); ShadowLooper.idleMainLooper()
        assertEquals(2, OfflineStore(java.io.File(c.filesDir, "offline")).leftovers().size)                  // cancel deletes nothing
        findStarts(a.findViewById(android.R.id.content), L.t(R.string.s_off_leftover_delete))!!.performClick(); ShadowLooper.idleMainLooper()
        ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); ShadowLooper.idleMainLooper()
        assertEquals(0, OfflineStore(java.io.File(c.filesDir, "offline")).leftovers().size); assertEquals(1, OfflineStore(java.io.File(c.filesDir, "offline")).list().items.size)
        assertEquals(L.t(R.string.s_off_deleted), ShadowToast.getTextOfLatestToast())
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class LeftoverUiEn { @Test fun go() = LeftoverUi.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class LeftoverUiTa { @Test fun go() = LeftoverUi.go("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class LeftoverUiMl { @Test fun go() = LeftoverUi.go("ml") }
