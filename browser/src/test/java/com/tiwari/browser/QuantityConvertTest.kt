package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.fakes.RoboMenuItem
import org.robolectric.shadows.ShadowAlertDialog
import org.mozilla.geckoview.GeckoSession.SelectionActionDelegate as SAD
import org.mozilla.geckoview.GeckoSession.SelectionActionDelegate.Selection

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class QuantityConvertTest {
    private fun lines(t: String?, f: Int = 0) = QuantityConvert.plan(t, f)?.lines
    @Test fun convertsKnownQuantities() {
        assertEquals(listOf("5 km = 3.10686 mi"), lines("5 km")); assertEquals(1, lines("1,200 lb")!!.size)
        assertEquals(listOf("10 mi = 16.0934 km"), lines("10 miles".replace("miles", "mi")))
        assertTrue(lines("72 °F")!![0].startsWith("72 °F = 22.2222 °C")); assertEquals(2, lines("72°F")!!.size)
        assertEquals(2, lines("2.5 m")!!.size); assertTrue(lines("-5 °C")!![0].startsWith("-5 °C = 23"))
    }
    @Test fun edgeCasesStayHonest() {
        assertNotNull(lines("1.5 km")); assertNotNull(lines("1.50 km")); assertNotNull(lines("1,200.500 km")); assertNotNull(lines("-273.15 °C")); assertTrue(lines("-273.15 °C")!![1].contains("0 K"))
        assertTrue(lines("5 l")!![0].endsWith("US gal")); assertTrue(lines("999999999999999 km")!!.all { !it.contains("Infinity") && !it.contains("NaN") })
    }
    @Test fun neverGuessesAndHidesWhenUnsafe() {
        for (t in listOf("5 oz", "5 gal", "5 °K", "5 K", "-300 °C", "-500 °F", "1.200 km", "9".repeat(20) + " km", "5 c", "72 f", "5 GB", "5", "km", "5 apples", "5 km to mi", "1,2 km", "12,34 km", "5 km\n6 mi", "x".repeat(40), "5 km 6 mi", "")) assertNull(t, lines(t))
        for (f in listOf(SAD.FLAG_IS_PASSWORD, SAD.FLAG_IS_EDITABLE, SAD.FLAG_IS_COLLAPSED)) assertNull(lines("5 km", f)); assertNull(lines(null))
    }
    private fun sel(text: String?, flags: Int): Selection { val c = Selection::class.java.getDeclaredConstructor().apply { isAccessible = true }.newInstance(); Selection::class.java.getField("text").apply { isAccessible = true }.set(c, text); Selection::class.java.getField("flags").apply { isAccessible = true }.set(c, flags); return c }
    private fun give(d: SelSearch.Delegate, s: Selection?, url: String?) { org.mozilla.geckoview.BasicSelectionActionDelegate::class.java.getDeclaredField("mSelection").apply { isAccessible = true }.set(d, s); d.forceShownUrl(url) }
    @Test fun wiringOffersOnlyForQuantitiesAndShowsDialogOnTap() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = PI.fld("cur").get(a) as MainActivity.Tab; t.url = "https://news.site.org/s"
        val d = t.session.selectionActionDelegate as SelSearch.Delegate
        give(d, sel("5 km", 0), t.url); assertTrue(d.tAvail(SelSearch.CONVERT_ACTION))
        give(d, sel("5 apples", 0), t.url); assertFalse(d.tAvail(SelSearch.CONVERT_ACTION))
        give(d, sel("5 km", 0), "https://other.org/"); val before = ShadowAlertDialog.getLatestAlertDialog(); d.tAct(SelSearch.CONVERT_ACTION, RoboMenuItem()); assertSame(before, ShadowAlertDialog.getLatestAlertDialog())
        give(d, sel("5 km", 0), t.url); d.tAct(SelSearch.CONVERT_ACTION, RoboMenuItem())
        val m = ShadowAlertDialog.getLatestAlertDialog().findViewById<android.widget.TextView>(android.R.id.message).text.toString(); assertTrue(m, m.contains("5 km = 3.10686 mi"))
    }
}
