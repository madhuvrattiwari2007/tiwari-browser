package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.fakes.RoboMenuItem
import org.robolectric.Shadows.shadowOf
import org.mozilla.geckoview.GeckoSession.SelectionActionDelegate.Selection

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class TextLinkWiringTest {
    private fun sel(text: String?, flags: Int): Selection { val c = Selection::class.java.getDeclaredConstructor().apply { isAccessible = true }.newInstance(); Selection::class.java.getField("text").apply { isAccessible = true }.set(c, text); Selection::class.java.getField("flags").apply { isAccessible = true }.set(c, flags); return c }
    private fun give(d: SelSearch.Delegate, s: Selection?, url: String?) { org.mozilla.geckoview.BasicSelectionActionDelegate::class.java.getDeclaredField("mSelection").apply { isAccessible = true }.set(d, s); d.forceShownUrl(url) }

    @Test fun offeredForOneLineAndSharesLinkOnTapOnlyWhenPageUnchanged() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = PI.fld("cur").get(a) as MainActivity.Tab; t.url = "https://news.site.org/s"
        val d = t.session.selectionActionDelegate as SelSearch.Delegate
        while (shadowOf(a).nextStartedActivity != null) { }
        give(d, sel("two words", 0), t.url); assertTrue(d.tAvail(SelSearch.TEXTLINK_ACTION))
        give(d, sel("two\nlines", 0), t.url); assertFalse(d.tAvail(SelSearch.TEXTLINK_ACTION))
        give(d, sel("two words", 0), "https://other.org/"); d.tAct(SelSearch.TEXTLINK_ACTION, RoboMenuItem()); assertNull(shadowOf(a).nextStartedActivity)   // page changed
        give(d, sel("two words", 0), t.url); d.tAct(SelSearch.TEXTLINK_ACTION, RoboMenuItem())
        assertNull(shadowOf(a).nextStartedActivity)   // the confirm comes first, nothing is shared yet
        val dlg = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog(); assertNotNull(dlg)
        val mt = dlg.findViewById<android.widget.TextView>(android.R.id.message).text.toString(); assertTrue(mt, mt.contains("https://news.site.org/s#:~:text=two%20words"))
        dlg.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle(); assertNull(shadowOf(a).nextStartedActivity)
        give(d, sel("two words", 0), t.url); d.tAct(SelSearch.TEXTLINK_ACTION, RoboMenuItem())
        org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
        val chooser = shadowOf(a).nextStartedActivity; assertNotNull(chooser)
        val inner = chooser.getParcelableExtra<android.content.Intent>(android.content.Intent.EXTRA_INTENT)
        assertEquals("https://news.site.org/s#:~:text=two%20words", inner?.getStringExtra(android.content.Intent.EXTRA_TEXT))
        val before = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog(); a.confirmTextLink(MainActivity.Tab(t.session, true), "https://x.org/#:~:text=ab"); assertSame(before, org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog())   // private tab: no dialog
    }
}
