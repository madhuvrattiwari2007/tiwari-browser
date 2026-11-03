package com.tiwari.browser
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast
import org.mozilla.geckoview.GeckoSession.HistoryDelegate.HistoryItem
import org.mozilla.geckoview.GeckoSession.HistoryDelegate.HistoryList

class FakeHist(items: List<HistoryItem>, private val cur: Int) : ArrayList<HistoryItem>(items), HistoryList { override fun getCurrentIndex() = cur }
fun fakeItem(u: String, t: String) = object : HistoryItem { override fun getUri() = u; override fun getTitle() = t }

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class HistJumpTest {
    private fun uris(n: Int) = (0 until n).map { "https://h$it.example.org/p" }
    @Test fun windowIsBoundedAndKeepsCurrent() {
        assertEquals(0, HistJump.base(5, 3)); assertEquals(0, HistJump.base(100, 99))
        val n = 1000; val s = HistJump.snap(uris(n), uris(n), 500)!!
        assertEquals(HistJump.MAX, s.uris.size); assertEquals("https://h500.example.org/p", s.uris[s.idx]); assertEquals(500, s.base + s.idx)
        val e = HistJump.snap(uris(n), uris(n), 999)!!; assertEquals("https://h999.example.org/p", e.uris[e.idx]); assertEquals(HistJump.MAX, e.uris.size)
        val b = HistJump.snap(uris(n), uris(n), 0)!!; assertEquals(0, b.base); assertEquals(0, b.idx)
        assertNull(HistJump.snap(emptyList(), emptyList(), 0)); assertNull(HistJump.snap(uris(3), uris(3), 5)); assertNull(HistJump.snap(uris(3), uris(2), 1))
    }
    @Test fun targetsAndSameCheck() {
        val s = HistJump.snap(uris(5), uris(5), 2)!!
        assertNull(HistJump.target(s, 2)); assertNull(HistJump.target(s, -1)); assertNull(HistJump.target(s, 5)); assertEquals(0, HistJump.target(s, 0)); assertEquals(4, HistJump.target(s, 4))
        assertTrue(HistJump.same(s, HistJump.snap(uris(5), uris(5), 2)))
        assertFalse(HistJump.same(s, HistJump.snap(uris(5), uris(5), 3))); assertFalse(HistJump.same(s, HistJump.snap(uris(6), uris(6), 2)))
        assertFalse(HistJump.same(s, null)); assertFalse(HistJump.same(null, s))
        val changed = uris(5).toMutableList(); changed[0] = "https://other.org/"; assertFalse(HistJump.same(s, HistJump.snap(changed, changed, 2)))
    }
    @Test fun identityUsesFullAddressNotDisplayPrefix() {
        val pre = "https://a.org/" + "x".repeat(3000)
        val a = HistJump.snap(listOf("https://b.org/", pre + "1", "https://c.org/"), listOf("b", "p", "c"), 1)!!
        val b = HistJump.snap(listOf("https://b.org/", pre + "2", "https://c.org/"), listOf("b", "p", "c"), 1)!!
        assertFalse(HistJump.same(a, b)); assertTrue(HistJump.same(a, HistJump.snap(listOf("https://b.org/", pre + "1", "https://c.org/"), listOf("b", "p", "c"), 1)))
        assertTrue(a.uris[1].length <= 300)
    }
    @Test fun labelsArePlainOneLineText() {
        assertEquals("a b c", HistJump.label("a\nb\r\tc", "https://x.org/")); assertEquals("x.org", HistJump.label("  ", "https://www.x.org/p")); assertEquals("data:", HistJump.host("data:text/html;base64,AAAA"))
        assertEquals(120, HistJump.label("x".repeat(500), "https://x.org").length)
    }
    private fun tabOf(a: MainActivity) = MainActivity::class.java.getDeclaredField("cur").apply { isAccessible = true }.get(a) as MainActivity.Tab
    private fun setCur(a: MainActivity, t: MainActivity.Tab) { MainActivity::class.java.getDeclaredField("cur").apply { isAccessible = true }.set(a, t) }
    @Test fun delegateFeedsTheTabAndJumpIsGated() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = tabOf(a)
        val d = t.session.historyDelegate; assertNotNull(d)
        d!!.onHistoryStateChange(t.session, FakeHist(listOf(fakeItem("https://a.org/", "A"), fakeItem("https://b.org/", "B"), fakeItem("https://c.org/", "C")), 1))
        val shown = t.hist!!; assertEquals(1, shown.idx); assertEquals(3, shown.uris.size)
        assertFalse(a.jumpHistory(t, shown, 1))                                         // current row: nothing to do
        d.onHistoryStateChange(t.session, FakeHist(listOf(fakeItem("https://a.org/", "A"), fakeItem("https://b.org/", "B"), fakeItem("https://z.org/", "Z")), 1))
        assertFalse(a.jumpHistory(t, shown, 0)); assertEquals(L.t(R.string.s_hist_changed), ShadowToast.getTextOfLatestToast())   // list changed since shown
        val fresh = t.hist!!; val other = MainActivity.Tab(org.mozilla.geckoview.GeckoSession(), false); setCur(a, other)
        assertFalse(a.jumpHistory(t, fresh, 0))                                         // another tab selected
        setCur(a, t); assertTrue(a.jumpHistory(t, fresh, 0))                            // same tab, same list: engine navigation requested
    }
    @Test fun longPressDialogListsEntriesAndMarksCurrent() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = tabOf(a)
        a.showHistoryJump(); assertEquals(L.t(R.string.s_hist_none), ShadowToast.getTextOfLatestToast())
        t.hist = HistJump.snap(listOf("https://a.org/", "https://b.org/"), listOf("A", "B"), 1)
        a.showHistoryJump(); ShadowLooper.idleMainLooper(); assertNotNull(ShadowAlertDialog.getLatestAlertDialog())
    }
}
