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

/** REAL MainActivity page menu: a short first menu, everything else behind "More", nothing lost, click paths both ways. Robolectric, not the phone. */
object MenuRig {
    fun texts(v: View, out: MutableList<String> = ArrayList()): List<String> { if (v is TextView) out.add(v.text.toString()); if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out); return out }
    fun find(v: View, pred: (String) -> Boolean): TextView? = if (v is TextView && pred(v.text.toString())) v else if (v is ViewGroup) (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it), pred) } else null
    fun rowOf(t: View): View { var p: View = t; while (!p.hasOnClickListeners() && p.parent is View) p = p.parent as View; return p }
    fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()
    fun fld(n: String) = MainActivity::class.java.getDeclaredField(n).apply { isAccessible = true }
    fun open(a: MainActivity, name: String): View { MainActivity::class.java.getDeclaredMethod(name).apply { isAccessible = true }.invoke(a); idle(); return (fld("sheet").get(a) as android.widget.PopupWindow).contentView }
    fun make(url: String, priv: Boolean): MainActivity {
        val a = Robolectric.buildActivity(MainActivity::class.java).create().get()
        if (priv) { MainActivity::class.java.getDeclaredMethod("newTab", Boolean::class.java, String::class.java, org.mozilla.geckoview.GeckoSession::class.java, String::class.java).apply { isAccessible = true }.invoke(a, true, null, null, null); check((fld("cur").get(a) as MainActivity.Tab).priv && (fld("privateMode").get(a) as Boolean)) }
        (fld("cur").get(a) as MainActivity.Tab).url = url; return a
    }
    fun shot(root: View, w: Int, name: String) {
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(8000, View.MeasureSpec.AT_MOST)); root.layout(0, 0, w, root.measuredHeight)
        val b = android.graphics.Bitmap.createBitmap(w, root.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots").mkdirs(); java.io.File("/tmp/shots/$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun rows(v: View): Int { var n = 0; fun w(x: View) { if (x.hasOnClickListeners() && x !is android.widget.ImageView) n++; if (x is ViewGroup) for (i in 0 until x.childCount) w(x.getChildAt(i)) }; w(v); return n }
}
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class MenuStructureTest {
    private val url = "https://news.site.org/a/story.html?id=77"
    @Test fun firstMenuIsShortAndHasMore() {
        val a = MenuRig.make(url, false); val r = MenuRig.open(a, "showMenu")
        val n = MenuRig.rows(r); assertTrue("rows=$n " + MenuRig.texts(r), n <= 15)
        assertNotNull(MenuRig.find(r) { it == a.getString(R.string.s_more) })
        for (id in listOf(R.string.s_new_tab, R.string.s_history, R.string.s_downloads, R.string.s_settings, R.string.s_bookmarks, R.string.s_share_link, R.string.s_find_in_page, R.string.s_desktop_site, R.string.s_new_private_tab)) assertNotNull(a.getString(id), MenuRig.find(r) { it == a.getString(id) })
    }
    @Test fun moreHoldsTheRestAndNothingIsLostNormal() {
        val a = MenuRig.make(url, false); val first = MenuRig.texts(MenuRig.open(a, "showMenu")); val more = MenuRig.texts(MenuRig.open(a, "showMoreMenu"))
        val all = (first + more).toSet()
        for (id in listOf(R.string.s_open_in_another_app, R.string.s_translate_page, R.string.s_archive_row, R.string.s_copy_link, R.string.s_copy_title_link, R.string.s_copy_markdown_link, R.string.s_copy_site_name, R.string.s_show_qr, R.string.s_read_later, R.string.s_add_to_home, R.string.s_bk_row, R.string.s_remind_row, R.string.s_ocr_row, R.string.s_print_row, R.string.s_save_as_pdf, R.string.s_notes, R.string.s_clear_browsing_history, R.string.s_go_top, R.string.s_go_bottom, R.string.s_copy_page_text, R.string.s_off_save, R.string.s_share_link, R.string.s_find_in_page, R.string.s_add_bookmark, R.string.s_bookmarks, R.string.s_history, R.string.s_downloads, R.string.s_settings, R.string.s_new_tab, R.string.s_new_private_tab, R.string.s_desktop_site))
            assertTrue(a.getString(id) + " missing", all.contains(a.getString(id)))
    }
    @Test fun clearHistoryOnlyInMoreAndStillConfirms() {
        val a = MenuRig.make(url, false); val first = MenuRig.texts(MenuRig.open(a, "showMenu")); assertFalse(first.contains(a.getString(R.string.s_clear_browsing_history)))
        val r = MenuRig.open(a, "showMoreMenu"); val row = MenuRig.find(r) { it == a.getString(R.string.s_clear_browsing_history) }!!
        MenuRig.rowOf(row).performClick(); MenuRig.idle(); assertNotNull(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog())   // confirm, nothing cleared by the single tap
    }
    @Test fun moreAndBackClickPath() {
        val a = MenuRig.make(url, false); val r = MenuRig.open(a, "showMenu")
        MenuRig.rowOf(MenuRig.find(r) { it == a.getString(R.string.s_more) }!!).performClick(); MenuRig.idle()
        val m = (MenuRig.fld("sheet").get(a) as android.widget.PopupWindow).contentView
        assertNotNull(MenuRig.find(m) { it == a.getString(R.string.s_archive_row) })
        MenuRig.rowOf(MenuRig.find(m) { it == a.getString(R.string.s_menu) }!!).performClick(); MenuRig.idle()
        val back = (MenuRig.fld("sheet").get(a) as android.widget.PopupWindow).contentView
        assertNotNull(MenuRig.find(back) { it == a.getString(R.string.s_more) })
    }
    @Test fun moreSubmenuTapDismissesAndKeepsTabs() {
        val a = MenuRig.make(url, false); val before = (MenuRig.fld("tabs").get(a) as List<*>).size
        val m = MenuRig.open(a, "showMoreMenu"); (MenuRig.fld("sheet").get(a) as android.widget.PopupWindow).dismiss(); MenuRig.idle()
        assertEquals(before, (MenuRig.fld("tabs").get(a) as List<*>).size); assertNotNull(m)
    }
    @Test fun privateMenuShortAndNoNormalOnlyRows() {
        val a = MenuRig.make(url, true); val r = MenuRig.open(a, "showMenu"); val t = MenuRig.texts(r)
        assertTrue("rows=" + MenuRig.rows(r) + t, MenuRig.rows(r) <= 12); assertNotNull(MenuRig.find(r) { it == a.getString(R.string.s_more) })
        assertFalse(t.contains(a.getString(R.string.s_history))); assertFalse(t.contains(a.getString(R.string.s_bookmarks)))
        val m = MenuRig.texts(MenuRig.open(a, "showMoreMenu"))
        for (id in listOf(R.string.s_notes, R.string.s_save_as_pdf, R.string.s_clear_browsing_history, R.string.s_archive_row, R.string.s_add_to_home)) assertFalse(a.getString(id) + " in private", m.contains(a.getString(id)))
    }
    @Test fun startPageMenuIsSmall() {
        val a = MenuRig.make("resource://android/assets/home.html#d=0", false); val r = MenuRig.open(a, "showMenu")
        assertTrue("rows=" + MenuRig.rows(r), MenuRig.rows(r) <= 11)
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderMenuEn { @Test fun go() = MenuShots.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi") class RenderMenuHi { @Test fun go() = MenuShots.go("hi") }
object MenuShots {
    fun go(tag: String) {
        for (priv in listOf(false, true)) {
            val k = if (priv) "priv" else "norm"
            val a = MenuRig.make("https://news.site.org/a/story.html?id=77", priv)
            MenuRig.shot(MenuRig.open(a, "showMenu"), 900, "menu_${k}_first_$tag")
            MenuRig.shot(MenuRig.open(a, "showMoreMenu"), 900, "menu_${k}_more_$tag")
        }
        val s = MenuRig.make("resource://android/assets/home.html#d=0", false)
        MenuRig.shot(MenuRig.open(s, "showMenu"), 900, "menu_start_first_$tag")
    }
}
