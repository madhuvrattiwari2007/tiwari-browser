package com.tiwari.browser

import android.content.Intent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

/** Real MainActivity.onNewIntent with synthetic shared text: new normal tab, refusal toast, private tab never reused, recents re-launch ignored. Robolectric, not the phone. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class ShareFlowTest {
    private fun newI(a: MainActivity, i: Intent) { MainActivity::class.java.getDeclaredMethod("onNewIntent", Intent::class.java).apply { isAccessible = true }.invoke(a, i) }
    private fun tabs(a: MainActivity) = (MenuRig.fld("tabs").get(a) as List<*>).size
    private fun cur(a: MainActivity) = MenuRig.fld("cur").get(a) as MainActivity.Tab
    private fun send(a: MainActivity, t: String, flags: Int = 0) { newI(a, Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t).addFlags(flags)); MenuRig.idle() }
    @Test fun linkOpensNewNormalTab() { val a = MenuRig.make("https://a.org/", false); val n = tabs(a); send(a, "https://example.com/x?y=1"); assertEquals(n + 1, tabs(a)); assertFalse(cur(a).priv) }
    @Test fun wordsOpenNewNormalTabFromPrivate() { val a = MenuRig.make("https://a.org/", true); val n = tabs(a); send(a, "best pizza near me"); assertEquals(n + 1, tabs(a)); assertFalse("never a private tab", cur(a).priv) }
    @Test fun dangerousTextRefusedWithToastAndNoTab() { val a = MenuRig.make("https://a.org/", false); val n = tabs(a); ShadowToast.reset(); send(a, "javascript:alert(1)"); assertEquals(n, tabs(a)); assertEquals(a.getString(R.string.s_share_refused), ShadowToast.getTextOfLatestToast()) }
    @Test fun tooLongRefusedWithToast() { val a = MenuRig.make("https://a.org/", false); val n = tabs(a); ShadowToast.reset(); send(a, "a ".repeat(500)); assertEquals(n, tabs(a)); assertEquals(a.getString(R.string.s_share_toolong), ShadowToast.getTextOfLatestToast()) }
    @Test fun recentsRelaunchIgnored() { val a = MenuRig.make("https://a.org/", false); val n = tabs(a); send(a, "https://example.com/", Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY); assertEquals(n, tabs(a)) }
    @Test fun sameShareNotRepeated() { val a = MenuRig.make("https://a.org/", false); val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "https://example.com/"); newI(a, i); val n = tabs(a); newI(a, i); assertEquals(n, tabs(a)) }
    @Test fun nonTextTypeIgnored() { val a = MenuRig.make("https://a.org/", false); val n = tabs(a); newI(a, Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_TEXT, "https://example.com/")); assertEquals(n, tabs(a)) }
    @Test fun reminderTapOnPrivateTabOpensNormalTab() { val a = MenuRig.make("https://a.org/", true); val n = tabs(a); newI(a, Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://news.site.org/p")).setClass(a, MainActivity::class.java)); MenuRig.idle(); assertEquals(n + 1, tabs(a)); assertFalse(cur(a).priv) }
}
