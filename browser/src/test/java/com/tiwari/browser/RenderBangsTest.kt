package com.tiwari.browser
import android.content.Intent
import android.view.View
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog

/** REAL SettingsActivity dialogs for custom shortcuts, drawn from the dialog window. */
object RenderBangs {
    private fun shot(d: android.app.Dialog, name: String) {
        val v = d.window!!.decorView; val w = 972
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1800, View.MeasureSpec.AT_MOST)); v.layout(0, 0, w, v.measuredHeight)
        val b = android.graphics.Bitmap.createBitmap(w, v.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); b.eraseColor(0xFFFFFFFF.toInt()); v.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots/$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun go(tag: String) {
        val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val p = c.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE); p.edit().clear().commit()
        CustomBangs.put(p, listOf(CustomBangs.Entry("wk", "Wikipedia (fixture)", "https://en.wikipedia.org/w/index.php?search=%s"), CustomBangs.Entry("cs", "Code search (fixture)", "https://code.example.org/find?q=%s")))
        val a = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "browsing")).setup().get()
        SettingsActivity::class.java.getDeclaredMethod("customBangs").apply { isAccessible = true }.invoke(a)
        shot(ShadowAlertDialog.getLatestAlertDialog(), "cb_list_$tag")
        RenderNotes.find(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, "Wikipedia")?.let { }
        val root = ShadowAlertDialog.getLatestAlertDialog().window!!.decorView
        (RenderNotes.find(root, "!wk")!!.parent as View).performClick()
        val e = ShadowAlertDialog.getLatestAlertDialog(); shot(e, "cb_edit_$tag")
        e.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); org.robolectric.shadows.ShadowLooper.idleMainLooper()
        shot(ShadowAlertDialog.getLatestAlertDialog(), "cb_confirm_$tag")
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderBangsEn { @Test fun go() = RenderBangs.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderBangsTa { @Test fun go() = RenderBangs.go("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderBangsMl { @Test fun go() = RenderBangs.go("ml") }
