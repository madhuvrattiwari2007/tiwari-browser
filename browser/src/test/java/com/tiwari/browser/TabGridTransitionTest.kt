package com.tiwari.browser

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Pins the tab-grid enter motion: real view, real applyProgress at start/middle/end fractions; asserts the actual alpha/scale and saves REAL pixels of each state (motion proof without a device). Device smoothness still unproven. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class TabGridTransitionTest {
    private fun card(a: Activity): android.widget.FrameLayout {
        // parent frame applies the child's alpha/scale when drawn, so renders show the real intermediate states
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFFF8F8FC.toInt()) }
        val c = LinearLayout(a).apply { setBackgroundColor(0xFFE9EAF0.toInt()) }
        c.addView(TextView(a).apply { text = "Fixture tab card"; textSize = 16f; setTextColor(Color.BLACK); setPadding(24, 24, 24, 24) })
        col.addView(c, LinearLayout.LayoutParams(400, 300).apply { setMargins(40, 60, 40, 0) })
        return android.widget.FrameLayout(a).apply { setBackgroundColor(0xFF171724.toInt()); addView(col, android.widget.FrameLayout.LayoutParams(480, 500)) }
    }
    private fun draw(v: View, name: String) {
        v.measure(View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        val bmp = Bitmap.createBitmap(v.measuredWidth, v.measuredHeight, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    @Test fun fractions() {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        val parent = card(a)
        val v = parent.getChildAt(0)
        TabGridTransition.applyProgress(v, 0f)
        assertEquals(TabGridTransition.ALPHA_FROM, v.alpha, 0.001f)
        assertEquals(TabGridTransition.SCALE_FROM, v.scaleX, 0.001f)
        draw(parent, "tabgrid_transition_f0_fixture")
        TabGridTransition.applyProgress(v, 0.5f)
        assertEquals(0.625f, v.alpha, 0.001f)
        assertEquals(0.96f, v.scaleX, 0.001f)
        draw(parent, "tabgrid_transition_f50_fixture")
        TabGridTransition.applyProgress(v, 1f)
        assertEquals(1f, v.alpha, 0.001f)
        assertEquals(1f, v.scaleX, 0.001f)
        draw(parent, "tabgrid_transition_f100_fixture")
        assertEquals(180L, TabGridTransition.DURATION_MS)
    }
}
