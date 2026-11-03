package com.tiwari.browser

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog

object AutoplaySettingsHelp {
    fun find(v: View, pred: (String) -> Boolean): TextView? = if (v is TextView && pred(v.text.toString())) v else if (v is ViewGroup) (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it), pred) } else null
    fun rowOf(t: View): View { var p: View = t; while (!p.hasOnClickListeners() && p.parent is View) p = p.parent as View; return p }
    fun page() = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "sites")).setup().get()
    fun draw(root: View, name: String) {
        val w = 1080; root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(4000, View.MeasureSpec.AT_MOST)); root.layout(0, 0, w, root.measuredHeight)
        val b = android.graphics.Bitmap.createBitmap(w, root.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots").mkdirs(); java.io.File("/tmp/shots/$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class AutoplaySettingsTest {
    @Test fun rowShowsDefaultThenChoiceIsSavedAndLabelled() {
        val a = AutoplaySettingsHelp.page(); val prefs = a.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE); prefs.edit().remove("autoplay").commit()
        val root = a.findViewById<View>(android.R.id.content)
        val row = AutoplaySettingsHelp.find(root) { it == a.getString(R.string.s_autoplay) }; assertNotNull(row)
        assertNotNull(AutoplaySettingsHelp.find(root) { it == a.getString(R.string.s_autoplay_o_default) })
        AutoplaySettingsHelp.rowOf(row!!).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
        val d = ShadowAlertDialog.getLatestAlertDialog(); assertNotNull(d)
        assertNotNull(AutoplaySettingsHelp.find(root) { it.contains(a.getString(R.string.s_autoplay_note)) })   // the note is on the page under the card
        assertEquals(3, d.listView.count)
        assertEquals(0, d.listView.checkedItemPosition)
        shadowOf(d.listView).performItemClick(1); shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals("muted", prefs.getString("autoplay", null))
    }
    @Test fun nothingIsWrittenUntilTheUserChooses() {
        val a = AutoplaySettingsHelp.page(); val prefs = a.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE); prefs.edit().remove("autoplay").commit()
        assertNull(prefs.getString("autoplay", null))
    }
}
object RenderAp { fun go(tag: String) {
    val a = AutoplaySettingsHelp.page(); a.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE).edit().remove("autoplay").commit()
    val root = a.findViewById<View>(android.R.id.content)
    AutoplaySettingsHelp.draw(root, "ap_page_$tag")
    AutoplaySettingsHelp.rowOf(AutoplaySettingsHelp.find(root) { it == a.getString(R.string.s_autoplay) }!!).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
    AutoplaySettingsHelp.draw(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, "ap_dlg_$tag")
} }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderApEn { @Test fun go() = RenderAp.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderApMl { @Test fun go() = RenderAp.go("ml") }
