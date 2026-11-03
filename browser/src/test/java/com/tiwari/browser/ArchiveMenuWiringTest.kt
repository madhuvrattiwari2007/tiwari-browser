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
import org.robolectric.shadows.ShadowAlertDialog

/** The REAL page menu (showMenu) of MainActivity: the archive row, its confirm dialog, cancel and confirm. Gecko and the network are not exercised; no request is made. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class ArchiveMenuWiringTest {
    private fun texts(v: View, out: MutableList<String> = ArrayList()): List<String> { if (v is TextView) out.add(v.text.toString()); if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out); return out }
    private fun find(v: View, pred: (String) -> Boolean): TextView? = if (v is TextView && pred(v.text.toString())) v else if (v is ViewGroup) (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it), pred) } else null
    private fun rowOf(t: View): View { var p: View = t; while (!p.hasOnClickListeners() && p.parent is View) p = p.parent as View; return p }
    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()
    private fun fld(n: String) = MainActivity::class.java.getDeclaredField(n).apply { isAccessible = true }
    private fun menu(url: String): Pair<MainActivity, View> {
        val a = Robolectric.buildActivity(MainActivity::class.java).create().get()
        (fld("cur").get(a) as MainActivity.Tab).url = url
        MainActivity::class.java.getDeclaredMethod("showMoreMenu").apply { isAccessible = true }.invoke(a); idle()
        return a to (fld("sheet").get(a) as android.widget.PopupWindow).contentView
    }
    private fun tabCount(a: MainActivity) = (fld("tabs").get(a) as List<*>).size
    @Test fun rowIsOfferedAndConfirmShowsExactCleanedAddress() {
        val (a, r) = menu("https://news.site.org/a/story.html?id=77#x")
        val row = find(r) { it == a.getString(R.string.s_archive_row) }; assertNotNull(texts(r).toString(), row)
        val before = tabCount(a); rowOf(row!!).performClick(); idle()
        val d = ShadowAlertDialog.getLatestAlertDialog(); assertNotNull(d)
        val msg = d.findViewById<TextView>(android.R.id.message).text.toString()
        assertTrue(msg, msg.contains("https://news.site.org/a/story.html")); assertFalse(msg, msg.contains("id=77")); assertFalse(msg, msg.contains("#x"))
        assertEquals(before, tabCount(a))   // nothing opened before the confirm
        d.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick(); idle()
        assertEquals(before, tabCount(a))   // cancel opens nothing
    }
    @Test fun confirmOpensOnlyTheArchiveTab() {
        val (a, r) = menu("https://news.site.org/a/story.html?id=77")
        rowOf(find(r) { it == a.getString(R.string.s_archive_row) }!!).performClick(); idle()
        val before = tabCount(a)
        ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
        assertEquals(before + 1, tabCount(a))
        val t = (fld("tabs").get(a) as List<*>).last() as MainActivity.Tab
        assertTrue(t.url, t.url.isEmpty() || t.url.startsWith("https://web.archive.org/web/https://news.site.org/a/story.html"))
        assertFalse(t.url.contains("id=77"))
    }
    @Test fun unsafeAddressRefusedWithToastAndNoDialog() {
        val (a, r) = menu("https://wiki.internal/a")
        val row = find(r) { it == a.getString(R.string.s_archive_row) }; assertNotNull(row)
        val before = tabCount(a); rowOf(row!!).performClick(); idle()
        ShadowAlertDialog.getLatestAlertDialog().let { d -> assertTrue(d == null || !d.isShowing || d.findViewById<TextView>(android.R.id.message)?.text?.contains("wiki.internal") != true) }; assertEquals(before, tabCount(a))
        assertEquals(a.getString(R.string.s_archive_refused), org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
    }
    @Test fun noRowOnNonWebPages() { val (a, r) = menu("about:blank"); assertNull(find(r) { it == a.getString(R.string.s_archive_row) }) }
}
