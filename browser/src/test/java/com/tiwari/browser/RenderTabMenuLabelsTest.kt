package com.tiwari.browser

import android.app.Activity
import android.graphics.*
import android.view.View
import android.widget.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** FIXTURE: the tab-grid overflow menu labels in a 220dp single-line text column (the real menu is the system PopupMenu, not rendered). */
object RenderTabMenuLabels {
    fun shot(tag: String) {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        val col = LinearLayout(a); col.orientation = LinearLayout.VERTICAL; col.setBackgroundColor(Color.WHITE)
        for (id in listOf(R.string.s_group_by_site, R.string.s_sort_by_site, R.string.s_bookmark_all_tabs, R.string.s_close_duplicate_tabs, R.string.s_copy_all_tab_links, R.string.s_share_all_tab_links)) {
            val tv = TextView(a); tv.text = a.getString(id); tv.textSize = 16f; tv.setPadding(40, 26, 40, 26); tv.setTextColor(Color.BLACK); tv.maxLines = 1; tv.ellipsize = android.text.TextUtils.TruncateAt.END; col.addView(tv)
        }
        val mw = (220 * a.resources.displayMetrics.density).toInt()
        col.measure(View.MeasureSpec.makeMeasureSpec(mw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(3000, View.MeasureSpec.AT_MOST)); col.layout(0, 0, mw, col.measuredHeight)
        val bmp = Bitmap.createBitmap(mw, col.measuredHeight, Bitmap.Config.ARGB_8888); col.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs(); File("/tmp/shots/b36_tabmenu_$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderTabMenuEn { @Test fun go() = RenderTabMenuLabels.shot("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class RenderTabMenuHi { @Test fun go() = RenderTabMenuLabels.shot("hi") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi")
class RenderTabMenuTa { @Test fun go() = RenderTabMenuLabels.shot("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi")
class RenderTabMenuMl { @Test fun go() = RenderTabMenuLabels.shot("ml") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "te-rIN-w360dp-h800dp-xxhdpi")
class RenderTabMenuTe { @Test fun go() = RenderTabMenuLabels.shot("te") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "bn-rIN-w360dp-h800dp-xxhdpi")
class RenderTabMenuBn { @Test fun go() = RenderTabMenuLabels.shot("bn") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "kn-rIN-w360dp-h800dp-xxhdpi")
class RenderTabMenuKn { @Test fun go() = RenderTabMenuLabels.shot("kn") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "gu-rIN-w360dp-h800dp-xxhdpi")
class RenderTabMenuGu { @Test fun go() = RenderTabMenuLabels.shot("gu") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "mr-rIN-w360dp-h800dp-xxhdpi")
class RenderTabMenuMr { @Test fun go() = RenderTabMenuLabels.shot("mr") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "pa-rIN-w360dp-h800dp-xxhdpi")
class RenderTabMenuPa { @Test fun go() = RenderTabMenuLabels.shot("pa") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "or-rIN-w360dp-h800dp-xxhdpi")
class RenderTabMenuOr { @Test fun go() = RenderTabMenuLabels.shot("or") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "sa-rIN-w360dp-h800dp-xxhdpi")
class RenderTabMenuSa { @Test fun go() = RenderTabMenuLabels.shot("sa") }
