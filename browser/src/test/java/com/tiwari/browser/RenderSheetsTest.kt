package com.tiwari.browser

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.LinearLayout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws the real sheet components (SheetViews) with the real strings and icons, for a visual check. Row set mirrors the menu; it is not the live MainActivity. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class RenderSheetsEn { @Test fun shots() = RenderSheets.run("en") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class RenderSheetsHi { @Test fun shots() = RenderSheets.run("hi") }

object RenderSheets {
    private fun save(a: Activity, card: View, name: String) {
        val w = 1080
        val frame = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFFDDDDE3.toInt()); setPadding(0, 40, 0, 0); addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)) }
        frame.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val h = frame.measuredHeight
        frame.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        frame.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun run(tag: String) {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        fun r(card: LinearLayout, icon: String, label: Int, sub: Int? = null) = card.addView(SheetViews.row(a, false, icon, a.getString(label), sub?.let { a.getString(it) }, {}))
        val menu = SheetViews.card(a, false, false)
        r(menu, "@ic_plus", R.string.s_new_tab)
        r(menu, "@ic_tabs", R.string.s_tabs, R.string.s_switch_or_close_tabs)
        r(menu, "@ic_history", R.string.s_history, R.string.s_pages_opened_on_this_phone)
        r(menu, "@ic_return", R.string.s_reopen_closed_tab, R.string.s_only_this_session_not_saved)
        menu.addView(SheetViews.divider(a, false))
        r(menu, "@ic_download", R.string.s_downloads, R.string.s_normaltab_downloads_made_in_tiwari_brows)
        r(menu, "@ic_settings", R.string.s_settings, R.string.s_data_and_privacy_browsing)
        r(menu, "@ic_private", R.string.s_new_private_tab, R.string.s_not_saved_to_history)
        r(menu, "@ic_desktop", R.string.s_desktop_site, R.string.s_off_for_this_tab)
        menu.addView(SheetViews.divider(a, false))
        r(menu, "@ic_bookmark", R.string.s_bookmarks, R.string.s_saved_on_this_phone_only)
        r(menu, "@ic_plus", R.string.s_add_bookmark)
        menu.addView(SheetViews.divider(a, false))
        r(menu, "@ic_open_app", R.string.s_open_in_another_app)
        r(menu, "@ic_search", R.string.s_find_in_page)
        r(menu, "@ic_translate", R.string.s_translate_page, R.string.s_translate_page_sub)
        menu.addView(SheetViews.divider(a, false))
        // Real UI hides the trailing quick-share icon until a most-used target exists; menu render shows that plain state.
        menu.addView(SheetViews.row(a, false, "@ic_share", a.getString(R.string.s_share_link), null, {}))
        r(menu, "@ic_copy", R.string.s_copy_link)
        r(menu, "@ic_plus", R.string.s_add_to_home, R.string.s_add_to_home_sub)
        r(menu, "@ic_download", R.string.s_save_as_pdf, R.string.s_made_on_this_phone_not_uploaded)
        menu.addView(SheetViews.row(a, false, "@ic_info", a.getString(R.string.s_engine_tracking_protection), a.getString(R.string.sf_shields_sub, 12), {}))
        menu.addView(SheetViews.divider(a, false))
        menu.addView(SheetViews.row(a, false, "@ic_delete", a.getString(R.string.s_clear_browsing_history), a.getString(R.string.s_history_and_start_page_shortcuts), {}, null, true))
        save(a, menu, "sheet_menu_$tag")
        val site = SheetViews.card(a, false, true)
        site.addView(SheetViews.text(a, "example.org", 15f, 0xFF1B1C22.toInt(), true))
        site.addView(SheetViews.row(a, false, "@ic_lock", a.getString(R.string.s_connection), a.getString(R.string.s_connection_is_secure_engine), {}))
        site.addView(SheetViews.row(a, false, "@ic_delete", a.getString(R.string.s_clear_this_sites_data), a.getString(R.string.sf_clear_site_data_sub, "example.org"), {}))
        site.addView(SheetViews.row(a, false, "@ic_settings", a.getString(R.string.s_permissions), a.getString(R.string.s_permissions_asked_each_time), {}))
        site.addView(SheetViews.row(a, false, "@ic_info", a.getString(R.string.s_about_this_page), "Example Domain", {}))
        save(a, site, "site_controls_$tag")
        // Test fixture only: how the trailing quick-share slot looks once a most-used app is known (launcher icon stands in for a real app icon).
        val qs = SheetViews.card(a, false, false)
        val sample = android.widget.ImageView(a).apply { setImageResource(a.resources.getIdentifier("ic_launcher", "mipmap", a.packageName)); setPadding(24, 24, 24, 24); layoutParams = android.widget.LinearLayout.LayoutParams(120, 120) }   // same 40dp box + 8dp padding as quickShareView
        qs.addView(SheetViews.row(a, false, "@ic_share", a.getString(R.string.s_share_link), null, {}, sample))
        save(a, qs, "quickshare_fixture_$tag")
        // Anchored proof: site-controls card drawn flush under a mock address bar (same attachment as the live sheet).
        val bar = android.widget.LinearLayout(a).apply { orientation = android.widget.LinearLayout.HORIZONTAL; setPadding(24, 16, 24, 16); setBackgroundColor(0xFFDDDDE3.toInt())
            val pill = android.widget.TextView(a).apply { text = "example.org"; textSize = 14f; setTextColor(0xFF1B1C22.toInt()); setPadding(32, 14, 32, 14)
                setBackgroundResource(a.resources.getIdentifier("pill", "drawable", a.packageName)) }
            addView(pill, android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f)) }
        val anchored = android.widget.LinearLayout(a).apply { orientation = android.widget.LinearLayout.VERTICAL; setBackgroundColor(0xFFDDDDE3.toInt()); addView(bar)
            val panel = SheetViews.card(a, false, true)
            panel.addView(SheetViews.text(a, "example.org", 15f, 0xFF1B1C22.toInt(), true))
            panel.addView(SheetViews.row(a, false, "@ic_lock", a.getString(R.string.s_connection), a.getString(R.string.s_connection_is_secure_engine), {}))
            addView(panel) }
        save(a, anchored, "site_controls_anchored_$tag")
        val ctx = SheetViews.card(a, false, false)
        ctx.addView(SheetViews.text(a, "https://example.org/some/long/page/address/that/is/tapped", 13f, 0xFF6B7280.toInt()))
        r(ctx, "@ic_plus", R.string.s_open_in_new_tab); r(ctx, "@ic_private", R.string.s_open_in_private_tab); r(ctx, "@ic_copy", R.string.s_copy_link); r(ctx, "@ic_share", R.string.s_share_link)
        r(ctx, "@ic_plus", R.string.s_open_image_in_new_tab); r(ctx, "@ic_download", R.string.s_save_image); r(ctx, "@ic_copy", R.string.s_copy_image_address)
        save(a, ctx, "sheet_link_$tag")
        val fcard = android.widget.FrameLayout(a)
        val fb = SheetViews.findBar(a, false, a.getString(R.string.s_find_in_page), a.getString(R.string.s_find_previous), a.getString(R.string.s_find_next), a.getString(R.string.s_close))
        fb.field.setText("tiwari"); fb.info.text = a.getString(R.string.sf_find_count, 2, 7)
        fcard.addView(fb.view, android.widget.FrameLayout.LayoutParams(-1, -2))
        save(a, fcard, "find_box_$tag")
        val bm = SheetViews.card(a, false, false)
        bm.addView(SheetViews.text(a, a.getString(R.string.s_bookmarks), 20f, 0xFF1B1C22.toInt(), true))
        bm.addView(SheetViews.row(a, false, "@ic_share", a.getString(R.string.s_share_bookmarks), null, {}))
        bm.addView(android.widget.EditText(a).apply { setSingleLine(); setText("cric"); hint = a.getString(R.string.s_search_bookmarks) })
        bm.addView(SheetViews.row(a, false, "@ic_history", "Cricket News", "https://a.example/x", {}, android.widget.TextView(a).apply { text = "\u2715"; textSize = 16f; setPadding(40, 30, 40, 30) }))
        save(a, bm, "bookmarks_$tag")
    }
}
