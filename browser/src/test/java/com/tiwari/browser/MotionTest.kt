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

/** Motion gate + wiring: honours the system animator-duration scale (accessibility), grid transition only when motion is on, fade falls back to hard visibility when off. Also draws the group card in its pressed (0.97) state as visual evidence. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class MotionTest {
    private fun act() = Robolectric.buildActivity(Activity::class.java).setup().get()

    @Test fun gateFollowsSystemScale() {
        val a = act()
        android.provider.Settings.Global.putFloat(a.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        assertFalse(Motion.enabled(a))
        assertNull(Motion.gridTransition(a))
        val v = View(a)
        Motion.fade(v, true)   // with motion off: hard show, no animator
        assertEquals(View.VISIBLE, v.visibility)
        assertEquals(1f, v.alpha)
        Motion.fade(v, false)
        assertEquals(View.GONE, v.visibility)
        android.provider.Settings.Global.putFloat(a.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        assertTrue(Motion.enabled(a))
        assertNotNull(Motion.gridTransition(a))
    }

    @Test fun fadeInOutRemoveHonoursGate() {
        val a = act()
        android.provider.Settings.Global.putFloat(a.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val parent = android.widget.LinearLayout(a)
        val v = View(a); parent.addView(v)
        Motion.fadeIn(v)                      // motion off: instantly opaque
        assertEquals(1f, v.alpha)
        Motion.fadeOutRemove(v)               // motion off: instantly detached
        assertNull(v.parent)
        android.provider.Settings.Global.putFloat(a.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        val v2 = View(a); parent.addView(v2)
        Motion.fadeIn(v2)                     // motion on: starts transparent and animates up
        assertEquals(0f, v2.alpha)
        Motion.fadeOutRemove(v2)              // motion on: still attached while the fade runs
        assertNotNull(v2.parent)
    }

    @Test fun gridTransitionSkippedWhileSearching() {
        val a = act()
        android.provider.Settings.Global.putFloat(a.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        assertNull(Motion.gridTransitionForSearch(a, true))     // typing: no mass animations
        assertNotNull(Motion.gridTransitionForSearch(a, false)) // idle grid: structural changes animate
        android.provider.Settings.Global.putFloat(a.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        assertNull(Motion.gridTransitionForSearch(a, false))    // accessibility gate still wins
    }

    @Test fun findBarMidFadeRender() {
        val a = act()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        L.ctx = a
        val fb = SheetViews.findBar(a, false, "Find in page", "Previous", "Next", "Close")
        fb.field.setText("tiwari")
        fb.info.text = "2/5"
        fb.view.alpha = 0.55f   // mid-fade state: Motion.fadeIn animates alpha 0 -> 1 over 150ms
        val frame = android.widget.FrameLayout(a).apply { setBackgroundColor(0xFFFFFFFF.toInt()); addView(fb.view, android.widget.FrameLayout.LayoutParams(-1, -2, android.view.Gravity.BOTTOM)) }
        frame.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY))
        frame.layout(0, 0, 1080, 1200)
        val bmp = Bitmap.createBitmap(1080, 1200, Bitmap.Config.ARGB_8888)
        frame.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/find_bar_midfade_en.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(File("/tmp/shots/find_bar_midfade_en.png").length() > 4000)
    }

    @Test fun startPageMotionRulesPresent() {
        val a = act()
        val html = a.resources.assets.open("home_old.html").bufferedReader().use { it.readText() }
        assertTrue(html.contains("prefers-reduced-motion: no-preference"))   // every start-page animation is accessibility-gated
        assertTrue(html.contains(".grid a:active"))
        assertTrue(html.contains(".pnl.o"))
        val htmlNew = a.resources.assets.open("home.html").bufferedReader().use { it.readText() }
        assertTrue(htmlNew.contains(".botbar"))   // new start page keeps the bottom search bar
        assertTrue(htmlNew.contains("prefers-reduced-motion: no-preference"))
    }

    @Test fun pressedStateRender() {
        val a = act()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        L.ctx = a
        val card = SheetViews.groupCard(a, false, false, "Work", 0xFF4F46E5.toInt(), 4,
            listOf(Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF4F46E5.toInt()) }, null, null, null),
            listOf("", "github.com", "oraclecloud.com", ""), {}, {})
        card.scaleX = 0.97f; card.scaleY = 0.97f   // the state Motion.press applies while held
        val frame = LinearLayout(a).apply { setBackgroundColor(0xFFF8F8FC.toInt()); setPadding(24, 24, 24, 24); addView(card) }
        frame.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        frame.layout(0, 0, frame.measuredWidth, frame.measuredHeight)
        val bmp = Bitmap.createBitmap(frame.measuredWidth, frame.measuredHeight, Bitmap.Config.ARGB_8888)
        frame.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/group_card_pressed_light_en.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(File("/tmp/shots/group_card_pressed_light_en.png").length() > 5000)
    }
}
