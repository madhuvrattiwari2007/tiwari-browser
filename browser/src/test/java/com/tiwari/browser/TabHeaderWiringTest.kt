package com.tiwari.browser

import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Callback dispatch of the REAL SheetViews.tabHeader: new tab, Tabs segment, Private segment, overflow, and the hidden-Private case. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class TabHeaderWiringTest {
    private val c = IntArray(4)  // plus, normal, priv, overflow
    private fun build(priv: String?, showPrivate: Boolean = false): LinearLayout {
        val a = Robolectric.buildActivity(android.app.Activity::class.java).setup().get(); L.ctx = a
        return SheetViews.tabHeader(a, 0xFF000000.toInt(), 0xFFE6E4F7.toInt(), showPrivate, "New tab", "Tabs 3", priv,
            SheetViews.tabOverflowButton(a, false, false, true) { c[3]++ }, { c[0]++ }, { c[1]++ }, { c[2]++ })
    }
    private fun all(v: View): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    private fun byDesc(h: View, d: String) = all(h).firstOrNull { it.contentDescription?.toString() == d }

    @Test fun plusCallsOnPlusOnly() { val h = build("Private 2"); byDesc(h, "New tab")!!.performClick(); assertArrayEquals(intArrayOf(1, 0, 0, 0), c) }
    @Test fun segmentsCallTheirOwnCallback() {
        val h = build("Private 2"); byDesc(h, "Tabs 3")!!.performClick(); byDesc(h, "Private 2")!!.performClick(); byDesc(h, "Private 2")!!.performClick()
        assertArrayEquals(intArrayOf(0, 1, 2, 0), c)
    }
    @Test fun overflowCallsOverflowOnly() { val h = build("Private 2"); all(h).filterIsInstance<ImageView>().first { it.contentDescription == L.t(R.string.s_tab_options) }.performClick(); assertArrayEquals(intArrayOf(0, 0, 0, 1), c) }
    @Test fun hiddenPrivateHasNoPrivateSegment() {
        val h = build(null); assertNull(byDesc(h, "Private 2"))
        assertEquals(1, all(h).filterIsInstance<TextView>().size); byDesc(h, "Tabs 3")!!.performClick(); assertArrayEquals(intArrayOf(0, 1, 0, 0), c)
    }
    @Test fun segmentsKeepFullLabelAsAccessibilityText() { val h = build("Private 2"); for (t in all(h).filterIsInstance<TextView>()) assertEquals(t.text.toString(), t.contentDescription.toString()) }
}
