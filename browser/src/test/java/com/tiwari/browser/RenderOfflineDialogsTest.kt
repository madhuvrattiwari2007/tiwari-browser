package com.tiwari.browser
import android.view.View
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowLooper

/** REAL dialogs of the offline feature at 1.5x font, FIXTURE article text. Gated note on, very long text. */
object RenderOfflineDlg {
    fun shot(v: View, name: String, w: Int = 1080, h: Int = 2160, exact: Boolean = false) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, if (exact) View.MeasureSpec.EXACTLY else View.MeasureSpec.AT_MOST)); v.layout(0, 0, w, v.measuredHeight)
        val b = android.graphics.Bitmap.createBitmap(w, v.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); b.eraseColor(0xFFCCCCCC.toInt()); v.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots/od_$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun go(tag: String) {
        RuntimeEnvironment.setFontScale(1.5f)
        val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val dir = java.io.File(c.filesDir, "offline"); val st = OfflineStore(dir); st.clear()
        st.save("https://www.example.org/fixture-1", "Fixture article one", ("Fixture paragraph that is long enough to scroll. ".repeat(12) + "\n").repeat(40), true, false, 1_730_000_000_000L)
        val a = Robolectric.buildActivity(OfflineActivity::class.java).setup().get()
        val it0 = st.list().items[0]
        val m = OfflineActivity::class.java.declaredMethods.first { it.name.startsWith("read") && it.parameterTypes.size == 1 && it.parameterTypes[0] == OfflineStore.Item::class.java }; m.isAccessible = true; m.invoke(a, it0)
        ShadowLooper.idleMainLooper()
        shot(ShadowDialog.getLatestDialog().window!!.decorView, "${tag}_read", exact = true)
        fun sv(v: View): android.widget.ScrollView? { if (v is android.widget.ScrollView) return v; if (v is android.view.ViewGroup) for (i in 0 until v.childCount) sv(v.getChildAt(i))?.let { return it }; return null }
        val ss = sv(ShadowDialog.getLatestDialog().window!!.decorView)!!; java.io.File("/tmp/shots/scrolly.txt").writeText("scrollY=${ss.scrollY} child0=${(ss.getChildAt(0) as android.view.ViewGroup).getChildAt(0).let { (it as android.widget.TextView).text }} count=${(ss.getChildAt(0) as android.view.ViewGroup).childCount}")
        // delete confirm from the reading dialog: find the Delete button
        fun findText(v: View, t: String): View? { if (v is android.widget.TextView && v.text.toString() == t) return v; if (v is android.view.ViewGroup) for (i in 0 until v.childCount) findText(v.getChildAt(i), t)?.let { return it }; return null }
        findText(ShadowDialog.getLatestDialog().window!!.decorView, L.t(R.string.s_delete))!!.performClick(); ShadowLooper.idleMainLooper()
        shot(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, "${tag}_delete")
        ShadowAlertDialog.getLatestAlertDialog().dismiss()
        // delete all
        findText(a.findViewById(android.R.id.content), L.t(R.string.s_off_delete_all))!!.performClick(); ShadowLooper.idleMainLooper()
        shot(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, "${tag}_deleteall")
        ShadowAlertDialog.getLatestAlertDialog().dismiss()
        // corrupt index -> recovery + reset warning
        java.io.File(dir, "index.json").writeText("{broken"); a.render(); ShadowLooper.idleMainLooper()
        shot(a.findViewById(android.R.id.content), "${tag}_corrupt")
        a.showRecovery(); ShadowLooper.idleMainLooper()
        shot(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, "${tag}_recoverylist")
        a.showRecovered(st.recovery().files[0].first, st.readRecovered(st.recovery().files[0].first)); ShadowLooper.idleMainLooper()
        shot(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, "${tag}_recovered")
        ShadowAlertDialog.getLatestAlertDialog().dismiss()
        findText(a.findViewById(android.R.id.content), L.t(R.string.s_off_reset))!!.performClick(); ShadowLooper.idleMainLooper()
        shot(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, "${tag}_reset")
        ShadowAlertDialog.getLatestAlertDialog().dismiss()
        // replace confirm (MainActivity), same URL already saved
        st.clear(); st.save("https://www.example.org/fixture-1", "Fixture", "text", false, false, 1L)
        val ma = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val t = MainActivity.Tab(org.mozilla.geckoview.GeckoSession(), false); t.url = "https://www.example.org/fixture-1"
        MainActivity::class.java.getDeclaredField("cur").apply { isAccessible = true }.set(ma, t)
        val mm = MainActivity::class.java.declaredMethods.first { it.name == "saveOffline" }; mm.isAccessible = true; mm.invoke(ma, false); ShadowLooper.idleMainLooper()
        shot(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, "${tag}_replace")
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderOfflineDlgEn { @Test fun go() = RenderOfflineDlg.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderOfflineDlgTa { @Test fun go() = RenderOfflineDlg.go("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderOfflineDlgMl { @Test fun go() = RenderOfflineDlg.go("ml") }
