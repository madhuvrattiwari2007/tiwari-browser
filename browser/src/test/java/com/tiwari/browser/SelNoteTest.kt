package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.fakes.RoboMenuItem
import org.robolectric.shadows.ShadowToast
import org.mozilla.geckoview.GeckoSession.SelectionActionDelegate.Selection
import org.mozilla.geckoview.GeckoSession.SelectionActionDelegate as SAD

class SelNotePlanTest {
    @Test fun quoteAndSourceOnly() {
        val p = SelSearch.notePlan("  line one\r\nline two  ", 0, "https://e.org/a/b") as SelSearch.NotePlan.Save
        assertEquals("line one\nline two\n\nhttps://e.org/a/b", p.body)
    }
    @Test fun sourceNeverKeepsQueryFragmentOrUserInfo() {
        assertEquals("https://e.org/a", SelSearch.sourceOf("https://e.org/a?token=SECRET#x"))
        assertNull(SelSearch.sourceOf("https://user:pw@e.org/a")); assertNull(SelSearch.sourceOf("tiwari://notes")); assertNull(SelSearch.sourceOf("resource://x")); assertNull(SelSearch.sourceOf("https://e.org/a b")); assertNull(SelSearch.sourceOf(null)); assertNull(SelSearch.sourceOf("https://"))
        assertNull(SelSearch.sourceOf("https://e.org/" + "a".repeat(600)))
        val p = SelSearch.notePlan("quote", 0, "resource://x") as SelSearch.NotePlan.Save; assertEquals("quote", p.body)   // no web address: just the quote
        assertFalse((SelSearch.notePlan("quote", 0, "https://e.org/p?token=SECRET") as SelSearch.NotePlan.Save).body.contains("SECRET"))
    }
    @Test fun hiddenAndTooLongAreWholeNotCut() {
        for (f in listOf(SAD.FLAG_IS_PASSWORD, SAD.FLAG_IS_EDITABLE, SAD.FLAG_IS_COLLAPSED)) assertTrue(SelSearch.notePlan("x", f, "https://e.org/") is SelSearch.NotePlan.Hidden)
        assertTrue(SelSearch.notePlan(null, 0, null) is SelSearch.NotePlan.Hidden); assertTrue(SelSearch.notePlan(" \n\t ", 0, null) is SelSearch.NotePlan.Hidden)
        assertTrue(SelSearch.notePlan("a".repeat(5000), 0, null) is SelSearch.NotePlan.Save); assertTrue(SelSearch.notePlan("a".repeat(5001), 0, null) is SelSearch.NotePlan.TooLong)
    }
    @Test fun controlCharactersBecomeSpacesBlankRunsCollapse() { assertEquals("a b\n\nc", (SelSearch.notePlan("a\u0000b\n\n\n\n\nc", 0, null) as SelSearch.NotePlan.Save).body) }
}

/** REAL MainActivity + its real selection delegate and Notes storage (synthetic selection; no engine, no real pages). */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class SelNoteWiringTest {
    private fun sel(text: String?, flags: Int): Selection {
        val c = Selection::class.java.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        Selection::class.java.getField("text").apply { isAccessible = true }.set(c, text); Selection::class.java.getField("flags").apply { isAccessible = true }.set(c, flags); return c
    }
    private fun rig(priv: Boolean = false): Triple<MainActivity, MainActivity.Tab, SelSearch.Delegate> {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val t = PI.fld("cur").get(a) as MainActivity.Tab
        t.url = "https://news.site.org/story?id=7#top"
        val d = t.session.selectionActionDelegate as SelSearch.Delegate
        return Triple(a, t, d)
    }
    private fun give(d: SelSearch.Delegate, s: Selection?, url: String?) { org.mozilla.geckoview.BasicSelectionActionDelegate::class.java.getDeclaredField("mSelection").apply { isAccessible = true }.set(d, s); d.forceShownUrl(url) }
    private fun act(d: SelSearch.Delegate) = d.tAct(SelSearch.NOTE_ACTION, RoboMenuItem())
    @Test fun listedLabelledAndSavesQuoteWithPlainSource() {
        val (a, t, d) = rig(); give(d, sel("A passage\nto keep", 0), t.url)
        assertTrue(d.tAll().toList().contains(SelSearch.NOTE_ACTION)); assertTrue(d.tAvail(SelSearch.NOTE_ACTION))
        val it = RoboMenuItem(); d.tPrep(SelSearch.NOTE_ACTION, it); assertEquals(a.getString(R.string.s_sel_note), it.title.toString())
        act(d)
        val n = Notes.load(a).notes; assertEquals(1, n.size); assertEquals("A passage\nto keep\n\nhttps://news.site.org/story", n[0].text)
        assertEquals(a.getString(R.string.s_sel_note_saved), ShadowToast.getTextOfLatestToast())
    }
    @Test fun notOfferedAndNothingSavedInARealPrivateTab() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val m = MainActivity::class.java.getDeclaredMethod("newTab", Boolean::class.javaPrimitiveType, String::class.java, org.mozilla.geckoview.GeckoSession::class.java, String::class.java).apply { isAccessible = true }
        val sess = m.invoke(a, true, null, null, null) as org.mozilla.geckoview.GeckoSession
        val d = sess.selectionActionDelegate as SelSearch.Delegate
        val t = PI.fld("cur").get(a) as MainActivity.Tab; assertTrue(t.priv); t.url = "https://news.site.org/story"
        give(d, sel("secret thing", 0), t.url); assertFalse(d.tAvail(SelSearch.NOTE_ACTION)); act(d); assertTrue(Notes.load(a).notes.isEmpty())
        assertTrue(d.tAvail(SelSearch.ACTION))   // the existing private Search action is unaffected
    }
    @Test fun pageChangedPasswordAndTooLongSaveNothing() {
        val (a, t, d) = rig(); give(d, sel("quote", 0), "https://other.org/"); act(d); assertTrue(Notes.load(a).notes.isEmpty())
        give(d, sel("pw", SAD.FLAG_IS_PASSWORD), t.url); assertFalse(d.tAvail(SelSearch.NOTE_ACTION)); act(d); assertTrue(Notes.load(a).notes.isEmpty())
        give(d, sel("a".repeat(5001), 0), t.url); act(d); assertTrue(Notes.load(a).notes.isEmpty()); assertEquals(a.getString(R.string.s_sel_note_toolong), ShadowToast.getTextOfLatestToast())
    }
    @Test fun fullStorageRefusesVisiblyAndChangesNothing() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val many = (1..Notes.MAX_NOTES).map { Notes.Note(it.toLong(), "n$it", it.toLong()) }; assertTrue(Notes.save(a, many))
        a.saveSelectionNote("one more"); assertEquals(Notes.MAX_NOTES, Notes.load(a).notes.size); assertFalse(Notes.load(a).notes.any { it.text == "one more" }); assertEquals(a.getString(R.string.s_notes_full), ShadowToast.getTextOfLatestToast())
    }
    @Test fun largestQuoteWithLongestSourceIsStoredWholeNeverCut() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val q = (1..5000).map { if (it % 50 == 0) '\n' else 'x' }.joinToString("").trim(); val url = "https://e.org/" + "p".repeat(480)
        val body = (SelSearch.notePlan(q, 0, url) as SelSearch.NotePlan.Save).body; assertTrue(body.length < Notes.MAX_CHARS)
        a.saveSelectionNote(body); assertEquals(body, Notes.load(a).notes.single().text)
    }
    @Test fun unreadableStoredNotesAreKeptAsideNotLost() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE).edit().putString("notes", "{not json").commit()
        a.saveSelectionNote("new quote"); assertTrue(Notes.originals(a).contains("{not json")); assertTrue(Notes.load(a).notes.any { it.text == "new quote" })
    }
}

@org.junit.runner.RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderSavedQuoteEn { @Test fun go() {
    val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
    a.saveSelectionNote((SelSearch.notePlan("Photosynthesis is the process by which plants\nmake food from sunlight, water and carbon dioxide.", 0, "https://school.example/biology/chapter-3?session=SECRET#p2") as SelSearch.NotePlan.Save).body)
    val n = Robolectric.buildActivity(NotesActivity::class.java).create().start(); val v = n.get().window.decorView
    v.measure(android.view.View.MeasureSpec.makeMeasureSpec(1080, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(1400, android.view.View.MeasureSpec.EXACTLY)); v.layout(0, 0, 1080, 1400)
    val b = android.graphics.Bitmap.createBitmap(1080, 1400, android.graphics.Bitmap.Config.ARGB_8888); v.draw(android.graphics.Canvas(b))
    java.io.File("/tmp/shots").mkdirs(); java.io.File("/tmp/shots/note_en.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
} }
