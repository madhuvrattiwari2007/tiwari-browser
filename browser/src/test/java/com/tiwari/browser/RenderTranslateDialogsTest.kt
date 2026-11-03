package com.tiwari.browser
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
/** FIXTURE: the real TranslateUi dialog construction and strings, driven with made-up sizes and a made-up language list. No engine, no network, no models. Not a phone. */
object RenderTrDlg {
    private fun draw(d: android.app.AlertDialog, name: String) {
        val v = d.window!!.decorView; val w = 900
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1800, View.MeasureSpec.AT_MOST)); v.layout(0, 0, w, v.measuredHeight)
        val bmp = Bitmap.createBitmap(w, v.measuredHeight, Bitmap.Config.ARGB_8888); v.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs(); File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    fun go(tag: String) {
        L.ctx = org.robolectric.RuntimeEnvironment.getApplication()
        val act = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        draw(TranslateUi.form(act, "ta") { }.dialog, "trd_form_$tag")
        draw(TranslateUi.confirm(act, 72_400_000L) { }, "trd_confirm_$tag")
        draw(TranslateUi.confirm(act, 0L) { }, "trd_confirm_nosize_$tag")
        draw(TranslateUi.models(act, listOf(Triple("hi", true, 22_700_000L), Triple("ta", true, 25_000_000L))) { }, "trd_models_$tag")
        draw(TranslateUi.models(act, emptyList()) { }, "trd_empty_$tag")
        draw(TranslateUi.deleteConfirm(act, "hi") { }, "trd_delete_$tag")
        draw(NightUi.dialog(act) { }, "trd_night_$tag")
        // FIXTURE: the real SheetViews.row helper with the real strings, three rows side by side as in the page menu; not the MainActivity menu itself.
        val col = android.widget.LinearLayout(act).apply { orientation = android.widget.LinearLayout.VERTICAL; setBackgroundColor(android.graphics.Color.WHITE) }
        col.addView(SheetViews.row(act, false, "@ic_translate", L.t(R.string.s_translate_page), L.t(R.string.s_translate_page_sub), { }))
        col.addView(SheetViews.row(act, false, "@ic_reader", L.t(R.string.s_translate_local), L.t(R.string.s_translate_local_sub), { }))
        col.addView(SheetViews.row(act, false, "@ic_dark", L.t(R.string.s_night_mode), L.t(R.string.s_night_sub), { }))
        val w = 1080; col.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.AT_MOST)); col.layout(0, 0, w, col.measuredHeight)
        val bmp = Bitmap.createBitmap(w, col.measuredHeight, Bitmap.Config.ARGB_8888); col.draw(Canvas(bmp))
        File("/tmp/shots/trd_rows_$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderTrDlgEn { @Test fun go() = RenderTrDlg.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderTrDlgTa { @Test fun go() = RenderTrDlg.go("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderTrDlgMl { @Test fun go() = RenderTrDlg.go("ml") }
