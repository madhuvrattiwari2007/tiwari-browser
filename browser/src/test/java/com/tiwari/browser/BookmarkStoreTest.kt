package com.tiwari.browser
import android.content.Context
import android.content.SharedPreferences
import org.junit.Assert.*
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class BookmarkStoreTest {
    private fun prefs() = RuntimeEnvironment.getApplication().getSharedPreferences("bm_t_" + System.nanoTime(), Context.MODE_PRIVATE)
    private val good = """[{"t":"A","u":"https://a.com"},{"t":"B","u":"https://b.com"}]"""
    private val entry = Bookmarks.Entry("N", "https://n.com")
    @After fun clear() { BookmarkStore.onBlocked = null }

    @Test fun unreadableCounts() {
        assertEquals(0, Bookmarks.unreadableCount(good)); assertEquals(0, Bookmarks.unreadableCount(null)); assertEquals(0, Bookmarks.unreadableCount("[]"))
        assertEquals(1, Bookmarks.unreadableCount("not json")); assertEquals(1, Bookmarks.unreadableCount("{"))
        assertEquals(1, Bookmarks.unreadableCount("""[{"t":"A","u":"javascript:1"}]""")); assertEquals(1, Bookmarks.unreadableCount("[1]"))
        assertEquals(2, Bookmarks.unreadableCount("""[{"t":"A","u":"https://a.com"},null,{"t":5,"u":"https://x.com"}]"""))
        assertEquals(0, Bookmarks.unreadableCount("""[{"t":"A","u":"https://a.com","f":"x"},{"u":"https://b.com"}]"""))
    }
    @Test fun extraFieldsRoundTripThroughEveryEdit() {
        val raw = """[{"t":"A","u":"https://a.com","f":"work","n":{"k":[1,2]}},{"t":"B","u":"https://b.com"}]"""
        val l = Bookmarks.decode(raw)
        assertEquals(2, l.size)
        fun extras(x: List<Bookmarks.Entry>) = org.json.JSONArray(Bookmarks.encode(x)).getJSONObject(x.indexOfFirst { it.url == "https://a.com" })
        assertEquals("work", extras(l).getString("f"))
        assertEquals("work", extras(Bookmarks.rename(l, "https://a.com", "Z")).getString("f"))
        assertEquals("work", extras(Bookmarks.add(l, Bookmarks.Entry("New title", "https://a.com"))).getString("f"))
        assertEquals("work", org.json.JSONArray(Bookmarks.encode(Bookmarks.retarget(l, "https://a.com", "https://a2.com")!!)).getJSONObject(0).getString("f"))
        assertEquals("""{"k":[1,2]}""", extras(l).getJSONObject("n").toString().replace(" ", ""))
    }
    @Test fun longTitleIsNotCutOnDecode() { val t = "x".repeat(300); assertEquals(300, Bookmarks.decode("""[{"t":"$t","u":"https://a.com"}]""")[0].title.length) }
    @Test fun sameAddressRecordsAreNotMerged() {
        val raw = """[{"t":"A","u":"https://a.com","f":"1"},{"t":"A2","u":"https://a.com","f":"2"}]"""
        val out = Bookmarks.add(Bookmarks.decode(raw), Bookmarks.Entry("T", "https://a.com"))
        assertEquals(2, out.size); assertEquals(setOf("1", "2"), out.map { org.json.JSONObject(it.extra).getString("f") }.toSet()); assertEquals("T", out[0].title)
    }
    @Test fun addDoesNotCutAtTheLimitAnymore() { val l = (1..Bookmarks.MAX).map { Bookmarks.Entry("t", "https://a.com/$it") }; assertEquals(Bookmarks.MAX + 1, Bookmarks.add(l, entry).size) }
    @Test fun fullListRefusesAddButAllowsEdit() {
        val p = prefs(); val l = (1..Bookmarks.MAX).map { Bookmarks.Entry("t", "https://a.com/$it") }
        val raw = Bookmarks.encode(l); p.edit().putString("bookmarks", raw).commit()
        var reason = -1; BookmarkStore.onBlocked = { reason = it }
        assertEquals(raw, BookmarkStore.enc(p, "bookmarks", Bookmarks.add(l, entry))); assertEquals(BookmarkStore.FULL, reason)
        reason = -1
        val edited = BookmarkStore.enc(p, "bookmarks", Bookmarks.rename(l, "https://a.com/1", "renamed"))
        assertEquals(-1, reason); assertEquals(Bookmarks.MAX, Bookmarks.decode(edited).size)
        assertEquals(Bookmarks.MAX - 1, Bookmarks.decode(BookmarkStore.enc(p, "bookmarks", Bookmarks.remove(l, "https://a.com/2"))).size)
    }
    @Test fun unreadableDataBlocksEveryWriteUntilRepair() {
        val p = prefs(); val raw = """[{"t":"A","u":"https://a.com"},{"t":"Bad","u":"javascript:1"}]"""; p.edit().putString("bookmarks", raw).commit()
        var reason = -1; BookmarkStore.onBlocked = { reason = it }
        assertEquals(raw, BookmarkStore.enc(p, "bookmarks", Bookmarks.add(Bookmarks.decode(raw), entry)))
        assertEquals(BookmarkStore.UNREADABLE, reason)
        assertTrue(BookmarkStore.originals(p).contains("bookmarks\n$raw"))
        assertEquals(1, BookmarkStore.unreadable(p))
        assertTrue(BookmarkStore.repair(p))
        assertEquals(0, BookmarkStore.unreadable(p)); assertEquals(listOf("https://a.com"), Bookmarks.decode(p.getString("bookmarks", null)).map { it.url })
        assertTrue(BookmarkStore.originals(p).contains("bookmarks\n$raw"))
        reason = -1; BookmarkStore.enc(p, "bookmarks", Bookmarks.decode(p.getString("bookmarks", null)) + entry); assertEquals(-1, reason)
    }
    @Test fun damagedTextIsNeverOverwrittenAndIsCopied() {
        val p = prefs(); p.edit().putString("readlater", "{damaged").commit()
        assertEquals("{damaged", BookmarkStore.enc(p, "readlater", listOf(entry)))
        assertEquals(listOf("readlater\n{damaged"), BookmarkStore.originals(p))
    }
    @Test fun copyIsNotRepeatedAndCleanMakesNone() {
        val p = prefs(); p.edit().putString("bookmarks", "x").commit(); BookmarkStore.ensureCopy(p, "bookmarks"); BookmarkStore.ensureCopy(p, "bookmarks"); assertEquals(1, BookmarkStore.originals(p).size)
        val q = prefs(); q.edit().putString("bookmarks", good).commit(); BookmarkStore.enc(q, "bookmarks", Bookmarks.decode(good)); assertTrue(BookmarkStore.originals(q).isEmpty())
    }
    @Test fun failedCopyBlocksRepairAndWrite() {
        val real = prefs(); real.edit().putString("bookmarks", "{damaged").commit()
        val failing = object : SharedPreferences by real {
            override fun edit(): SharedPreferences.Editor { val e = real.edit(); return object : SharedPreferences.Editor by e { override fun commit() = false; override fun putStringSet(k: String?, v: MutableSet<String>?) = apply { e.putStringSet(k, v) } } }
        }
        var reason = -1; BookmarkStore.onBlocked = { reason = it }
        assertEquals("{damaged", BookmarkStore.enc(failing, "bookmarks", listOf(entry))); assertEquals(BookmarkStore.NO_COPY, reason)
        assertFalse(BookmarkStore.repair(failing)); assertEquals("{damaged", real.getString("bookmarks", null))
    }
    @Test fun putReportsTrueOnlyWhenStored() {
        val p = prefs(); assertTrue(BookmarkStore.put(p, "bookmarks", listOf(entry))); assertEquals(1, Bookmarks.decode(p.getString("bookmarks", null)).size)
        val full = (1..Bookmarks.MAX).map { Bookmarks.Entry("t", "https://a.com/$it") }; assertTrue(BookmarkStore.put(p, "bookmarks", full))
        var reason = -1; BookmarkStore.onBlocked = { reason = it }
        assertFalse(BookmarkStore.put(p, "bookmarks", Bookmarks.add(full, entry))); assertEquals(BookmarkStore.FULL, reason)
        assertEquals(Bookmarks.MAX, Bookmarks.decode(p.getString("bookmarks", null)).size)
        val q = prefs(); q.edit().putString("readlater", "[1]").commit(); reason = -1
        assertFalse(BookmarkStore.put(q, "readlater", listOf(entry))); assertEquals(BookmarkStore.UNREADABLE, reason); assertEquals("[1]", q.getString("readlater", null))
    }
    @Test fun importableWithoutCapSeesEverything() {
        val ex = (1..400).map { Bookmarks.Entry("t", "https://a.com/$it") }; val found = (1..300).map { Bookmarks.Entry("n", "https://b.com/$it") }
        assertEquals(300, TabTools.importable(ex, found, Int.MAX_VALUE).size); assertEquals(100, TabTools.importable(ex, found).size)
        assertEquals(1000, TabTools.parseLinks((1..1000).joinToString("\n") { "https://c.com/$it" }, Int.MAX_VALUE).size)
    }
}
