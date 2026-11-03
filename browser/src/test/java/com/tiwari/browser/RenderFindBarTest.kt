package com.tiwari.browser

import android.app.Activity
import android.graphics.*
import android.view.View
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** REAL SheetViews.findBar component with the real strings, drawn offline (not the activity). Info text and the lit toggle are fixture states, not engine output. */
object RenderFindBar {
    fun bar(a: Activity) = SheetViews.findBar(a, false, a.getString(R.string.s_find_in_page), a.getString(R.string.s_find_previous), a.getString(R.string.s_find_next), a.getString(R.string.s_close), a.getString(R.string.s_find_match_case), a.getString(R.string.s_find_whole_word))
    fun shot(tag: String, widthDp: Int, font: Float) {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        val cfg = android.content.res.Configuration(a.resources.configuration); cfg.fontScale = font
        val ctx = a.createConfigurationContext(cfg)
        val act = object : android.content.ContextWrapper(ctx) {}
        val fb = SheetViews.findBar(act, false, ctx.getString(R.string.s_find_in_page), ctx.getString(R.string.s_find_previous), ctx.getString(R.string.s_find_next), ctx.getString(R.string.s_close), ctx.getString(R.string.s_find_match_case), ctx.getString(R.string.s_find_whole_word))
        fb.info.text = "12/48"; fb.matchCase.setTextColor(0xFF4F46E5.toInt())
        val w = (widthDp * ctx.resources.displayMetrics.density).toInt()
        fb.view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.AT_MOST)); fb.view.layout(0, 0, w, fb.view.measuredHeight)
        val bmp = Bitmap.createBitmap(w, fb.view.measuredHeight, Bitmap.Config.ARGB_8888); fb.view.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs(); File("/tmp/shots/b37_find_$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderFindBarEn { @Test fun go() { RenderFindBar.shot("en360", 360, 1f); RenderFindBar.shot("en320_f15", 320, 1.5f) } }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi")
class RenderFindBarTa { @Test fun go() { RenderFindBar.shot("ta360", 360, 1f); RenderFindBar.shot("ta320_f15", 320, 1.5f); RenderFindBar.shot("ta320_f2", 320, 2f) } }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi")
class RenderFindBarMl { @Test fun go() { RenderFindBar.shot("ml320_f15", 320, 1.5f) } }

/** Behaviour of the real component: typed text is readable, every control is visible with a tap target, and the toggle and next/prev callbacks fire. The engine call itself is not exercised offline. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class FindBarBehaviourTest {
    @Test fun controlsVisibleAndCallbacksFire() {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get(); a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        val fb = RenderFindBar.bar(a)
        fb.field.setText("hello"); assertEquals("hello", fb.field.text.toString())
        var c = 0; var w = 0; var n = 0; var p = 0; var x = 0
        fb.matchCase.setOnClickListener { c++ }; fb.wholeWord.setOnClickListener { w++ }; fb.next.setOnClickListener { n++ }; fb.prev.setOnClickListener { p++ }; fb.close.setOnClickListener { x++ }
        listOf(fb.matchCase, fb.wholeWord, fb.next, fb.prev, fb.close).forEach { assertTrue(it.performClick()) }
        assertEquals(listOf(1, 1, 1, 1, 1), listOf(c, w, n, p, x))
        val wpx = (360 * a.resources.displayMetrics.density).toInt()
        fb.view.measure(View.MeasureSpec.makeMeasureSpec(wpx, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.AT_MOST)); fb.view.layout(0, 0, wpx, fb.view.measuredHeight)
        listOf(fb.matchCase, fb.wholeWord, fb.next, fb.prev, fb.close, fb.field).forEach { assertTrue(it.visibility == View.VISIBLE && it.width > 0 && it.height > 0) }
        assertTrue("search box keeps at least 120dp", fb.field.width >= (120 * a.resources.displayMetrics.density).toInt())
        assertEquals("Match case", fb.matchCase.contentDescription.toString())
    }
}
