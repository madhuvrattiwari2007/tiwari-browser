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

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class PrivHandoffTest {
    private val U = "https://example.org/a"
    private fun setCur(a: MainActivity, t: MainActivity.Tab) { MainActivity::class.java.getDeclaredField("cur").apply { isAccessible = true }.set(a, t) }
    private fun open(a: MainActivity, u: String) { val m = MainActivity::class.java.declaredMethods.first { it.name == "openElsewhere" }; m.isAccessible = true; m.invoke(a, u) }
    private fun chooserCount(a: MainActivity): Int { var n = 0; while (shadowOf(a).nextStartedActivity != null) n++; return n }
    @Test fun normalTabGoesStraightToChooser() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = MainActivity.Tab(org.mozilla.geckoview.GeckoSession(), false); t.url = U; setCur(a, t)
        while (shadowOf(a).nextStartedActivity != null) { }
        open(a, U); ShadowLooper.idleMainLooper(); val i = shadowOf(a).nextStartedActivity
        assertNotNull(i); assertEquals(android.content.Intent.ACTION_CHOOSER, i.action)
    }
    @Test fun privateTabAsksFirstCancelDoesNothingConfirmOpens() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = MainActivity.Tab(org.mozilla.geckoview.GeckoSession(), true); t.url = U; setCur(a, t)
        while (shadowOf(a).nextStartedActivity != null) { }
        open(a, U); ShadowLooper.idleMainLooper()
        val d = ShadowAlertDialog.getLatestAlertDialog(); assertNotNull(d); assertNull(shadowOf(a).nextStartedActivity)
        d.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick(); ShadowLooper.idleMainLooper(); assertNull(shadowOf(a).nextStartedActivity)
        open(a, U); ShadowLooper.idleMainLooper(); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); ShadowLooper.idleMainLooper()
        assertEquals(android.content.Intent.ACTION_CHOOSER, shadowOf(a).nextStartedActivity.action)
    }
    @Test fun staleAfterConfirmIsRefused() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = MainActivity.Tab(org.mozilla.geckoview.GeckoSession(), true); t.url = U; setCur(a, t)
        while (shadowOf(a).nextStartedActivity != null) { }
        t.url = "https://other.org/"; assertFalse(a.openElsewhereChecked(t, U)); assertNull(shadowOf(a).nextStartedActivity)
        t.url = U; val o = MainActivity.Tab(org.mozilla.geckoview.GeckoSession(), false); setCur(a, o); assertFalse(a.openElsewhereChecked(t, U)); assertNull(shadowOf(a).nextStartedActivity)
        setCur(a, t); assertTrue(a.openElsewhereChecked(t, U)); assertNotNull(shadowOf(a).nextStartedActivity)
        assertFalse(a.openElsewhereChecked(t, "javascript:alert(1)"))
    }
    @Test fun noQueriesAddedToManifest() { val mf = java.io.File("src/main/AndroidManifest.xml").readText(); assertFalse(mf.contains("android.intent.action.VIEW\"/></intent></queries>")); assertEquals(1, Regex("<queries>").findAll(mf).count()) }
}
object RenderPriv {
    fun go(tag: String) {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = MainActivity.Tab(org.mozilla.geckoview.GeckoSession(), true); t.url = "https://example.org/a"
        MainActivity::class.java.getDeclaredField("cur").apply { isAccessible = true }.set(a, t)
        val m = MainActivity::class.java.declaredMethods.first { it.name == "openElsewhere" }; m.isAccessible = true; m.invoke(a, t.url); ShadowLooper.idleMainLooper()
        val v = ShadowAlertDialog.getLatestAlertDialog().window!!.decorView; val w = 1080
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2160, View.MeasureSpec.AT_MOST)); v.layout(0, 0, w, v.measuredHeight)
        val b = android.graphics.Bitmap.createBitmap(w, v.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); b.eraseColor(0xFFCCCCCC.toInt()); v.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots/ph_$tag.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderPrivEn { @Test fun go() = RenderPriv.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderPrivTa { @Test fun go() = RenderPriv.go("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderPrivMl { @Test fun go() = RenderPriv.go("ml") }
