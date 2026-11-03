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
object RenderNewLabels {
    fun shot(tag: String) {
        val a = Robolectric.buildActivity(Activity::class.java).setup().get()
        a.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
        val col = LinearLayout(a); col.orientation = LinearLayout.VERTICAL; col.setBackgroundColor(Color.WHITE)
        for (id in listOf(R.string.s_copy_markdown_link, R.string.s_copy_site_name, R.string.s_sort_by_title, R.string.s_invert_selection, R.string.s_unpin_tabs, R.string.s_add_to_existing_group, R.string.s_save_session, R.string.s_saved_sessions, R.string.s_edit_address, R.string.s_pin_bookmark, R.string.s_copy_image_description, R.string.s_clear_closed_list, R.string.s_tab_grid_columns, R.string.s_accent_colour, R.string.s_delete_these)) {
            val tv = TextView(a); tv.text = a.getString(id); tv.textSize = 16f; tv.setPadding(40, 26, 40, 26); tv.setTextColor(Color.BLACK); tv.maxLines = 1; tv.ellipsize = android.text.TextUtils.TruncateAt.END; col.addView(tv)
        }
        val mw = (220 * a.resources.displayMetrics.density).toInt()
        col.measure(View.MeasureSpec.makeMeasureSpec(mw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(3000, View.MeasureSpec.AT_MOST)); col.layout(0, 0, mw, col.measuredHeight)
        val bmp = Bitmap.createBitmap(mw, col.measuredHeight, Bitmap.Config.ARGB_8888); col.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs(); File("/tmp/shots/b38_newlbl_$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderNewLblEn { @Test fun go() = RenderNewLabels.shot("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class RenderNewLblHi { @Test fun go() = RenderNewLabels.shot("hi") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi")
class RenderNewLblTa { @Test fun go() = RenderNewLabels.shot("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi")
class RenderNewLblMl { @Test fun go() = RenderNewLabels.shot("ml") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "te-rIN-w360dp-h800dp-xxhdpi")
class RenderNewLblTe { @Test fun go() = RenderNewLabels.shot("te") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "bn-rIN-w360dp-h800dp-xxhdpi")
class RenderNewLblBn { @Test fun go() = RenderNewLabels.shot("bn") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "kn-rIN-w360dp-h800dp-xxhdpi")
class RenderNewLblKn { @Test fun go() = RenderNewLabels.shot("kn") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "gu-rIN-w360dp-h800dp-xxhdpi")
class RenderNewLblGu { @Test fun go() = RenderNewLabels.shot("gu") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "mr-rIN-w360dp-h800dp-xxhdpi")
class RenderNewLblMr { @Test fun go() = RenderNewLabels.shot("mr") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "pa-rIN-w360dp-h800dp-xxhdpi")
class RenderNewLblPa { @Test fun go() = RenderNewLabels.shot("pa") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "or-rIN-w360dp-h800dp-xxhdpi")
class RenderNewLblOr { @Test fun go() = RenderNewLabels.shot("or") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "sa-rIN-w360dp-h800dp-xxhdpi")
class RenderNewLblSa { @Test fun go() = RenderNewLabels.shot("sa") }
