package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** note.new / note.save edge refusals: blank, too-long (boundary), full-store (and the edit
 *  exception). Host-only (Robolectric); not device proof. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class NoteEdgeTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private val pr get() = c.getSharedPreferences("tiwari", 0)
    private fun act(k: String, v: String = "") = InternalDocs.actSecure(c, InternalPages.Page.NOTES, k, v)
    private fun count() = Notes.load(c).notes.size

    @Before fun setUp() { L.ctx = c }
    @After fun tearDown() {
        InternalDocs.clearDraft(); InternalDocs.wipeSecure()
        pr.edit().remove("notes").apply()
    }

    @Test fun blankNoteIsRefused() {
        assertTrue(act("note.new", "   \n  ")); assertEquals(0, count())
    }

    @Test fun tooLongRefusedAtTheBoundary() {
        assertTrue(act("note.new", "x".repeat(Notes.MAX_CHARS + 1))); assertEquals(0, count())
        assertTrue(act("note.new", "x".repeat(Notes.MAX_CHARS))); assertEquals(1, count())
    }

    @Test fun fullStoreRefusesNewButAllowsEdit() {
        val seed = (1L..Notes.MAX_NOTES.toLong()).map { Notes.Note(it, "n$it", it) }
        assertTrue(Notes.save(c, seed)); assertEquals(Notes.MAX_NOTES, count())
        assertTrue(act("note.new", "one too many")); assertEquals(Notes.MAX_NOTES, count())
        assertTrue(act("note.edit.1"))   // expand the row first; note.save.<id> exists only when expanded
        assertTrue(act("note.save.1", "edited")); assertEquals(Notes.MAX_NOTES, count())
        assertEquals("edited", Notes.load(c).notes.first { it.id == 1L }.text)
    }
}
