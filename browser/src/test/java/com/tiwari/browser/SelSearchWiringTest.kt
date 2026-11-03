package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.fakes.RoboMenuItem
import org.mozilla.geckoview.GeckoSession.SelectionActionDelegate.Selection

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class SelSearchWiringTest {
    private fun sel(text: String?, flags: Int): Selection {
        val c = Selection::class.java.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        Selection::class.java.getField("text").apply { isAccessible = true }.set(c, text)
        Selection::class.java.getField("flags").apply { isAccessible = true }.set(c, flags)
        return c
    }
    private class Rig { val went = ArrayList<String>(); var refused = 0; var url = "https://e.org/p" }
    private fun mk(r: Rig, s: Selection?): SelSearch.Delegate {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val d = SelSearch.Delegate(a, { "DuckDuckGo" }, { r.url }, { r.went.add(it) }, { r.refused++ })
        val f = org.mozilla.geckoview.BasicSelectionActionDelegate::class.java.getDeclaredField("mSelection").apply { isAccessible = true }; f.set(d, s)
        d.forceShownUrl(r.url); return d
    }
    private fun act(d: SelSearch.Delegate) = d.tAct(SelSearch.ACTION, RoboMenuItem())
    @Test fun searchGoesOnceWithPlainQuery() { val r = Rig(); val d = mk(r, sel("two  words", 0)); assertTrue(d.tAvail(SelSearch.ACTION)); act(d); assertEquals(listOf("two words"), r.went) }
    @Test fun labelNamesTheEngine() { val r = Rig(); val d = mk(r, sel("x", 0)); val it = RoboMenuItem(); d.tPrep(SelSearch.ACTION, it); assertTrue(it.title.toString().contains("DuckDuckGo")) }
    @Test fun builtinActionsStillListed() { val d = mk(Rig(), sel("x", 0)); val all = d.tAll().toList(); assertTrue(all.contains(SelSearch.ACTION)); assertTrue(all.contains(org.mozilla.geckoview.GeckoSession.SelectionActionDelegate.ACTION_COPY)) }
    @Test fun passwordEditableCollapsedNotOffered() {
        for (f in listOf(org.mozilla.geckoview.GeckoSession.SelectionActionDelegate.FLAG_IS_PASSWORD, org.mozilla.geckoview.GeckoSession.SelectionActionDelegate.FLAG_IS_EDITABLE, org.mozilla.geckoview.GeckoSession.SelectionActionDelegate.FLAG_IS_COLLAPSED)) {
            val r = Rig(); val d = mk(r, sel("secret", f)); assertFalse(d.tAvail(SelSearch.ACTION)); act(d); assertTrue(r.went.isEmpty())
        }
    }
    @Test fun tooLongRefusedWholeNothingSearched() { val r = Rig(); val d = mk(r, sel("a".repeat(301), 0)); act(d); assertTrue(r.went.isEmpty()); assertEquals(1, r.refused) }
    @Test fun pageChangedSinceBarOpenedNothingHappens() { val r = Rig(); val d = mk(r, sel("hello", 0)); r.url = "https://other.org/"; act(d); assertTrue(r.went.isEmpty()) }
    @Test fun noSelectionIsHarmless() { val r = Rig(); val d = mk(r, null); assertFalse(d.tAvail(SelSearch.ACTION)); act(d); assertTrue(r.went.isEmpty()) }
}
