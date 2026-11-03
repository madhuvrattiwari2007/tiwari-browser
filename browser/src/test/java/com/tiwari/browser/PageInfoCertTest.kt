package com.tiwari.browser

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

object PI {
    fun texts(v: View, out: MutableList<String> = ArrayList()): List<String> { if (v is TextView) out.add(v.text.toString()); if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out); return out }
    fun fld(n: String) = MainActivity::class.java.getDeclaredField(n).apply { isAccessible = true }
    fun open(url: String, secure: Boolean?, ci: CertInfo?): Pair<MainActivity, View> {
        val a = Robolectric.buildActivity(MainActivity::class.java).create().get(); val t = fld("cur").get(a) as MainActivity.Tab
        t.url = url; t.secOk = secure; t.sec = ci
        MainActivity::class.java.getDeclaredMethod("showPageInfo").apply { isAccessible = true }.invoke(a); shadowOf(android.os.Looper.getMainLooper()).idle()
        return a to (fld("sheet").get(a) as android.widget.PopupWindow).contentView
    }
    fun shot(root: View, name: String) {
        val w = 1000; root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(3000, View.MeasureSpec.AT_MOST)); root.layout(0, 0, w, root.measuredHeight)
        val b = android.graphics.Bitmap.createBitmap(w, root.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots").mkdirs(); java.io.File("/tmp/shots/$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
/** REAL MainActivity page-info sheet with a fixture CertInfo set on the tab (the engine callback itself is not exercised). */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class PageInfoCertTest {
    private val ci = CertInfo("news.site.org", "https://news.site.org", "news.site.org", "R3", 1_800_000_000_000L, false, true)
    @Test fun showsCertificateAndMixedContentWhenSecureAndSameHost() {
        val (a, r) = PI.open("https://news.site.org/a", true, ci); val t = PI.texts(r)
        assertTrue(t.toString(), t.contains(a.getString(R.string.s_cert_title))); assertTrue(t.any { it.contains("Issued to: news.site.org") && it.contains("Issued by: R3") && it.contains("2027") })
        assertTrue(t.contains(a.getString(R.string.s_mixed_title)))
    }
    @Test fun hiddenForOtherHostInsecureOrMissing() {
        for ((u, s, c) in listOf(Triple("https://other.org/", true, ci), Triple("https://news.site.org/", false, ci), Triple("https://news.site.org/", null, ci), Triple("https://news.site.org/", true, null))) {
            val (a, r) = PI.open(u, s, c); val t = PI.texts(r); assertFalse(t.toString(), t.contains(a.getString(R.string.s_cert_title)))
        }
        val (a, r) = PI.open("https://other.org/", true, ci); assertFalse(PI.texts(r).contains(a.getString(R.string.s_mixed_title)))   // flags belong to another origin
        val (a2, r2) = PI.open("https://news.site.org/", true, null); assertFalse(PI.texts(r2).contains(a2.getString(R.string.s_mixed_title)))
    }
    /** What the engine sends when mixed content loaded: not secure, no host, no certificate, but the origin and the flag. */
    @Test fun mixedRowHiddenForOtherSchemePortOrOpaqueOrigin() {
        for (o in listOf("http://news.site.org", "https://news.site.org:8443", "null", "", "about:blank", "https://other.org", null)) {
            val (a, r) = PI.open("https://news.site.org/a", false, CertInfo(null, o, null, null, null, false, true))
            assertFalse(o.toString(), PI.texts(r).contains(a.getString(R.string.s_mixed_title)))
        }
        val (a, r) = PI.open("https://news.site.org:443/a", false, CertInfo(null, "https://news.site.org", null, null, null, false, true)); assertTrue(PI.texts(r).contains(a.getString(R.string.s_mixed_title)))
    }
    @Test fun mixedRowShowsForBrokenConnectionOfThisOriginWithoutCertificate() {
        val broken = CertInfo(null, "https://news.site.org", null, null, null, false, true)
        val (a, r) = PI.open("https://news.site.org/a", false, broken); val t = PI.texts(r)
        assertTrue(t.toString(), t.contains(a.getString(R.string.s_mixed_title))); assertFalse(t.contains(a.getString(R.string.s_cert_title)))
        assertFalse(t.contains(a.getString(R.string.s_connection_is_secure_engine)))
    }
}
object RenderPi { fun broken(tag: String) { val (_, r) = PI.open("https://news.site.org/a", false, CertInfo(null, "https://news.site.org", null, null, null, false, true)); PI.shot(r, "pib_$tag") }
    fun go(tag: String) { val (_, r) = PI.open("https://news.site.org/a", true, CertInfo("news.site.org", "https://news.site.org", "news.site.org", "R3", 1_800_000_000_000L, false, true)); PI.shot(r, "pi_$tag") } }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderPiEn { @Test fun go() = RenderPi.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderPiTa { @Test fun go() = RenderPi.go("ta") }

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderPibEn { @Test fun go() = RenderPi.broken("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderPibTa { @Test fun go() = RenderPi.broken("ta") }
