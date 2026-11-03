package com.tiwari.browser

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog
import java.io.File

/** FIXTURE: real NotesActivity under Robolectric with made-up test notes. Not the phone, not real user notes. */
object RenderNotes2 {
    fun go(tag: String) {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        org.robolectric.RuntimeEnvironment.setFontScale(1.5f)
        c.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE).edit().clear().putString("notes", "[{\"t\":\"Readable test note\",\"i\":1,\"d\":1700000000000},{\"x\":1}]").commit()
        val a = Robolectric.buildActivity(NotesActivity::class.java).setup().get()
        RenderNotes.draw(a.findViewById(android.R.id.content), 1080, "notes_unread_$tag")
        RenderNotes.find(a.findViewById(android.R.id.content), L.t(R.string.s_notes_view_orig))!!.performClick()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        RenderNotes.draw(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, 900, "notes_orig_$tag")
        RenderSettings.shotPage("privacy", "privacy_bounce_$tag")
    }
}
object RenderNotes {
    fun find(v: View, text: String): View? {
        if (v is TextView && v.text.toString().startsWith(text)) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i), text)?.let { return it }
        return null
    }
    fun draw(root: View, w: Int, name: String) {
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.AT_MOST)); root.layout(0, 0, w, root.measuredHeight)
        val bmp = Bitmap.createBitmap(w, root.measuredHeight, Bitmap.Config.ARGB_8888); bmp.eraseColor(0xFF888888.toInt()); root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs(); File("/tmp/shots/$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun go(tag: String) {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        var l = (Notes.put(emptyList(), null, "Test note one with a fairly long first line to check that the title is cut off nicely at the end", 1_700_000_000_000) as Notes.Put.Ok).notes
        l = (Notes.put(l, null, "Shopping test\nmilk, bread, a long second line of made-up text that goes on and on to check the two line preview limit in the list view", 1_700_000_100_000) as Notes.Put.Ok).notes
        Notes.save(c, l)
        val a = Robolectric.buildActivity(NotesActivity::class.java).setup().get()
        draw(a.findViewById(android.R.id.content), 1080, "notes_list_$tag")
        find(a.findViewById(android.R.id.content), "Shopping")!!.let { var p = it; while (!p.isClickable && p.parent is View) p = p.parent as View; p.performClick() }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        draw(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, 900, "notes_edit_$tag")
        Notes.save(c, emptyList())
        val b = Robolectric.buildActivity(NotesActivity::class.java).setup().get()
        draw(b.findViewById(android.R.id.content), 1080, "notes_empty_$tag")
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderNotesEn { @Test fun go() = RenderNotes.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderNotesTa { @Test fun go() = RenderNotes.go("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderNotesMl { @Test fun go() = RenderNotes.go("ml") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h1600dp-xxhdpi") class RenderNotes2En { @Test fun go() = RenderNotes2.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h1600dp-xxhdpi") class RenderNotes2Ta { @Test fun go() = RenderNotes2.go("ta") }

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h1600dp-xxhdpi") class RenderNotes2Ml { @Test fun go() = RenderNotes2.go("ml") }
