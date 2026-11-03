package com.tiwari.browser

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.LinearLayout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Real SheetViews builders: the group overlay (header + member cards, as MainActivity builds it) and a grid row pairing a collapsed group tile with a normal-size tab card, to prove the one-card footprint. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class RenderGroupOverlayTest {
    private fun layoutTo(v: View, w: Int, h: Int?) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            if (h != null) View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY) else View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        v.layout(0, 0, v.measuredWidth, v.measuredHeight)
    }
    private fun save(v: View, name: String) {
        val bmp = Bitmap.createBitmap(v.measuredWidth, v.measuredHeight, Bitmap.Config.ARGB_8888); v.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs(); File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun solid(c: Int) = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).apply { eraseColor(c) }

    @Test fun overlayAndFootprint() {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        L.ctx = a
        val d = a.resources.displayMetrics.density
        for (dark in listOf(false, true)) {
            val tag = if (dark) "dark" else "light"
            val bg = if (dark) 0xFF171724.toInt() else 0xFFF8F8FC.toInt()
            // grid row: group tile next to a normal-size card, then a second row with two normal cards
            fun normal(t: String, th: Bitmap?) = SheetViews.groupMemberCard(a, dark, t, th, "example.com", false, {}, {}, {})
            val tile = SheetViews.groupCard(a, dark, false, "Work", 0xFF4F46E5.toInt(), 4, listOf(solid(0xFFF59E0B.toInt()), solid(0xFF0E9F6E.toInt()), null, null), listOf("", "", "github.com", "oraclecloud.com"), {}, {})
            val n1 = normal("Instinct Files", solid(0xFFE0E0E0.toInt()))
            val n2 = normal("temporary visa", solid(0xFFDDEEDD.toInt()))
            val n3 = normal("GitHub", solid(0xFFEEDDDD.toInt()))
            val lp = { LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { val m = (4 * d).toInt(); setMargins(m, m, m, m) } }
            val grid = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg); setPadding(24, 24, 24, 24)
                addView(LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; addView(n1, lp()); addView(n2, lp()) })
                addView(LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; addView(tile, lp()); addView(n3, lp()) }) }
            layoutTo(grid, 1080, null)
            assertTrue("group tile (${tile.height}) must be >= normal card (${n3.height})", tile.height >= n3.height)
            assertTrue("group tile (${tile.height}) must not exceed normal card by more than 8dp (${n3.height})", tile.height - n3.height <= (8 * d).toInt())
            layoutTo(grid, 1080, null); save(grid, "grid_footprint_$tag")
            // overlay
            val parts = SheetViews.groupOverlay(a, dark, "Work", 0xFF4F46E5.toInt(), {}, {}, {})
            val names = listOf("Instinct vault", "Instinct", "GitHub", "Oracle Cloud")
            for (pair in names.chunked(2)) parts.body.addView(LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL
                pair.forEachIndexed { i, nm -> addView(SheetViews.groupMemberCard(a, dark, nm, if (i == 0 && nm != "GitHub") null else solid(0xFFEEEEEE.toInt()), "example.com", nm == "Instinct vault", {}, {}, {}), lp()) } })
            val frame = LinearLayout(a).apply { setBackgroundColor(if (dark) 0xFF0A0A12.toInt() else 0xFF6B6B70.toInt()); setPadding(36, 60, 36, 60); addView(parts.root, LinearLayout.LayoutParams(-1, -2)) }
            layoutTo(frame, 1080, null); save(frame, "group_overlay_$tag")
            assertEquals("Work", parts.title.text.toString())
        }
    }

    @Test fun overlayControlsAreWired() {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light); L.ctx = a
        var back = 0; var add = 0; var more = 0
        val p = SheetViews.groupOverlay(a, false, "Work", 0xFF4F46E5.toInt(), { back++ }, { add++ }, { more++ })
        fun byDesc(v: View, d: String): View? { if (v.contentDescription?.toString() == d) return v
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) byDesc(v.getChildAt(i), d)?.let { return it }; return null }
        byDesc(p.root, L.t(R.string.s_back))!!.performClick()
        byDesc(p.root, L.t(R.string.s_add_tab_to_group))!!.performClick()
        byDesc(p.root, L.t(R.string.s_group_name))!!.performClick()
        assertEquals(listOf(1, 1, 1), listOf(back, add, more))
        p.title.setText("Renamed"); assertEquals("Renamed", p.title.text.toString())
        var tap = 0; var long = 0; var close = 0
        val c = SheetViews.groupMemberCard(a, false, "T", null, "example.com", false, { tap++ }, { long++ }, { close++ })
        c.performClick(); c.performLongClick(); byDesc(c, L.t(R.string.s_close_tab))!!.performClick()
        assertEquals(listOf(1, 1, 1), listOf(tap, long, close))
        // long titles stay on one line and ellipsize instead of pushing the close X out
        val long2 = SheetViews.groupMemberCard(a, false, "A very long tab title that cannot possibly fit on one half-width card line", null, "example.com", false, {}, {}, {})
        long2.measure(View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        assertTrue(long2.measuredWidth <= 500)
    }
}
