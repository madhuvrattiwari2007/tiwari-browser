package com.tiwari.browser
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.LayoutInflater
import android.view.View
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class SearchWidgetTest {
    @Test fun intentIsExplicitAndInternal() {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        val i = SearchWidget.launchIntent(c)
        assertEquals(SearchWidget.ACTION, i.action); assertEquals(MainActivity::class.java.name, i.component?.className); assertEquals(c.packageName, i.component?.packageName)
        assertNull(i.data); assertEquals(setOf("wt"), i.extras!!.keySet()); assertEquals(SearchWidget.token(c), i.getStringExtra("wt")); assertEquals(SearchWidget.token(c), SearchWidget.token(c))
    }
    @Test fun viewsBuildAndManifestNeedsNoPermission() {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        assertNotNull(SearchWidget.views(c))
        val m = File("src/main/AndroidManifest.xml").readText()
        assertTrue(m.contains("android.appwidget.action.APPWIDGET_UPDATE"))
        assertFalse(Regex("<uses-permission[^>]*BIND_APPWIDGET").containsMatchIn(m))
    }
    /** FIXTURE: the widget layout inflated directly in the app, not drawn by a launcher. */
    @Test fun renderLayout() = draw("en", 1080)
    fun draw(tag: String, w: Int) {
        val c = org.robolectric.RuntimeEnvironment.getApplication(); c.setTheme(androidx.appcompat.R.style.Theme_AppCompat)
        val v = LayoutInflater.from(c).inflate(R.layout.widget_search, null)
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.AT_MOST)); v.layout(0, 0, w, v.measuredHeight)
        val b = Bitmap.createBitmap(w, v.measuredHeight, Bitmap.Config.ARGB_8888); Canvas(b).also { it.drawColor(0xFF555555.toInt()); v.draw(it) }
        File("/tmp/shots").mkdirs(); File("/tmp/shots/widget_$tag.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi")
class SearchWidgetNarrowTa { @Test fun go() { val t = SearchWidgetTest(); t.draw("ta_narrow", 540) } }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi")
class SearchWidgetNarrowMl { @Test fun go() { val t = SearchWidgetTest(); t.draw("ml_narrow", 540) } }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class SearchWidgetNarrowHi { @Test fun go() { val t = SearchWidgetTest(); t.draw("hi_narrow", 540) } }
