package com.tiwari.browser

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowToast
import org.robolectric.Shadows.shadowOf

abstract class RemindRender(val tag: String) {
    private fun save(v: android.view.View, name: String) {
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(1000, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(2400, android.view.View.MeasureSpec.AT_MOST)); v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        val b = android.graphics.Bitmap.createBitmap(v.measuredWidth, v.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); v.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots").mkdirs(); java.io.File("/tmp/shots/${name}_$tag.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun go() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = PI.fld("cur").get(a) as MainActivity.Tab; t.url = "https://news.site.org/story"; t.title = "Morning news"
        val idle = { shadowOf(android.os.Looper.getMainLooper()).idle() }
        a.remindPage(t); idle(); save(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, "b67_picker")
        shadowOf(ShadowAlertDialog.getLatestAlertDialog().listView).performItemClick(1); idle()
        java.io.File("/tmp/shots/b67_toast_set_$tag.txt").writeText(ShadowToast.getTextOfLatestToast())
        // notifications off: the denied-state message
        shadowOf(a.getSystemService(android.app.NotificationManager::class.java)).setNotificationsEnabled(false)
        val t2 = MainActivity.Tab(t.session, false); t2.url = "https://other.org/a"; (PI.fld("cur")).set(a, t2); a.remindPage(t2); idle(); shadowOf(ShadowAlertDialog.getLatestAlertDialog().listView).performItemClick(0); idle()
        java.io.File("/tmp/shots/b67_toast_denied_$tag.txt").writeText(ShadowToast.shownToastCount().toString() + "\n" + ShadowToast.getTextOfLatestToast())
        a.showReminders(); idle()
        val f = MainActivity::class.java.getDeclaredField("sheet").apply { isAccessible = true }; val d = f.get(a) as android.widget.PopupWindow
        save(d.contentView, "b67_list")
    }
}
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-w360dp-h800dp-xxhdpi")
class RenderRemindersEn : RemindRender("en") { @Test fun r() = go() }
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-w360dp-h800dp-xxhdpi")
class RenderRemindersHi : RemindRender("hi") { @Test fun r() = go() }
