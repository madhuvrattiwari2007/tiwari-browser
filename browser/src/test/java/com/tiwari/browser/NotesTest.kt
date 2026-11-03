package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class NotesTest {
    private fun ok(r: Notes.Put) = (r as Notes.Put.Ok).notes
    private fun prefs(c: android.content.Context) = c.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE)
    @Test fun addEditDeleteSort() {
        var l = ok(Notes.put(emptyList(), null, "  first\nsecond line  ", 100))
        assertEquals("first", l[0].title()); assertEquals("second line", l[0].preview())
        l = ok(Notes.put(l, null, "later", 200)); assertEquals(listOf("later", "first"), l.map { it.title() })
        val id = l.last().id; l = ok(Notes.put(l, id, "first edited", 300)); assertEquals("first edited", l[0].title()); assertEquals(2, l.size)
        assertEquals(1, Notes.remove(l, id).size)
    }
    @Test fun blankSaveNeverDeletes() {
        val l = ok(Notes.put(emptyList(), null, "keep me", 1))
        assertSame(Notes.Put.Blank, Notes.put(l, l[0].id, "   \n ", 2))
        assertSame(Notes.Put.Blank, Notes.put(emptyList(), null, "", 2))
        assertEquals("keep me", l[0].text)
    }
    @Test fun limitsRefuseInsteadOfDropping() {
        var l = emptyList<Notes.Note>()
        for (i in 1..Notes.MAX_NOTES) l = ok(Notes.put(l, null, "n$i", i.toLong()))
        assertSame(Notes.Put.Full, Notes.put(l, null, "one more", 9999))
        assertEquals(Notes.MAX_NOTES, l.size); assertTrue(l.any { it.title() == "n1" })
        assertTrue(Notes.put(l, l[0].id, "edit existing works when full", 10000) is Notes.Put.Ok)
        assertSame(Notes.Put.TooLong, Notes.put(emptyList(), null, "x".repeat(Notes.MAX_CHARS + 1), 1))
        assertEquals(Notes.MAX_CHARS, ok(Notes.put(emptyList(), null, "x".repeat(Notes.MAX_CHARS), 1))[0].text.length)
        assertEquals(60, Notes.Note(1, "y".repeat(100), 1).title().length)
    }
    @Test fun roundTripKeepsEverything() {
        val l = ok(Notes.put(ok(Notes.put(emptyList(), null, "a \"quoted\" \u0939\u093f\u0902\u0926\u0940\nline", 1)), null, "b", 2))
        val back = Notes.decodeStrict(Notes.encode(l)); assertEquals(0, back.unreadable); assertEquals(l, back.notes)
        val long = "z".repeat(Notes.MAX_CHARS + 500)   // never cut when reading
        assertEquals(long.length, Notes.decodeStrict(Notes.encode(listOf(Notes.Note(1, long, 1)))).notes[0].text.length)
    }
    @Test fun unreadableDataIsCountedAndOriginalIsKept() {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        for (raw in listOf("not json", "[1,{\"t\":\"\",\"i\":1,\"d\":2}]", "[{\"t\":\"ok\",\"i\":1,\"d\":2},{\"x\":1}]")) {
            prefs(c).edit().clear().putString("notes", raw).commit()
            val r = Notes.load(c); assertTrue(raw, r.unreadable > 0)
            assertTrue(raw, prefs(c).getStringSet("notes_unreadable", emptySet())!!.contains(raw))
            assertEquals(raw, prefs(c).getString("notes", null))   // loading alone never rewrites
        }
        prefs(c).edit().clear().putString("notes", "[{\"t\":\"ok\",\"i\":1,\"d\":2},{\"x\":1}]").commit()
        assertEquals(listOf("ok"), Notes.load(c).notes.map { it.text })
        Notes.save(c, Notes.load(c).notes)   // saving good notes afterwards leaves the preserved copy
        assertTrue(prefs(c).getStringSet("notes_unreadable", emptySet())!!.contains("[{\"t\":\"ok\",\"i\":1,\"d\":2},{\"x\":1}]"))
    }
    @Test fun guardBlocksOverwriteWhenBackupFails() {
        val bad = "[{\"x\":1}]"
        var wrote: Set<String>? = null
        assertFalse(Notes.saveGuard(bad, emptySet()) { false })
        assertTrue(Notes.saveGuard(bad, emptySet()) { wrote = it; true }); assertEquals(setOf(bad), wrote)
        assertTrue(Notes.saveGuard(bad, setOf(bad)) { fail("no second copy needed"); false })
        assertTrue(Notes.saveGuard("[]", emptySet()) { fail("readable data needs no copy"); false })
        assertTrue(Notes.saveGuard(null, emptySet()) { fail(); false })
    }
    @Test fun originalsAreListedAndSurviveSave() {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        val bad = "[{\"t\":\"ok\",\"i\":1,\"d\":2},{\"x\":1}]"
        prefs(c).edit().clear().putString("notes", bad).commit()
        assertTrue(Notes.save(c, Notes.load(c).notes))
        assertEquals(listOf(bad), Notes.originals(c))
        assertEquals(0, Notes.load(c).unreadable)   // main key is now readable; the original stays recoverable
        assertEquals(listOf(bad), Notes.originals(c))
    }
    @Test fun storeAndAddress() {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        assertTrue(Notes.load(c).notes.isEmpty()); assertEquals(0, Notes.load(c).unreadable)
        Notes.save(c, ok(Notes.put(emptyList(), null, "hello", 5))); assertEquals("hello", Notes.load(c).notes[0].text)
        assertEquals(InternalPages.Page.NOTES, InternalPages.resolve("tiwari://notes"))
        assertTrue(InternalPages.listed.any { it.first == "tiwari://notes" })
    }
}
