package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Host-only checks of the paging state kept by SecureDocs and of stale/deleted-item control taps. Not device proof. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class SecurePagingStateTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private fun m(op: String, b: JSONObject) = BridgeGate.Msg.Ok("doc", op, b)
    private fun act(q: String, v: String = "") = SecureDocs.handle(c, m("act", JSONObject().put("p", "notes").put("q", q).put("v", v)))
    private fun keys(r: JSONObject): List<String> { val b = r.getJSONObject("doc").getJSONArray("b"); return (0 until b.length()).map { b.getJSONObject(it).optString("q") } }

    @Test fun previousAtFirstPageAndNextOnASinglePageStayOnAValidDocument() { InternalDocs.sensitiveInTab = false; L.ctx = c
        SecureDocs.handle(c, m("leave", JSONObject().put("p", "notes")))
        var r = act(PortPaging.PREV); assertEquals("doc", r.getString("c"))
        r = act(PortPaging.NEXT); assertEquals("doc", r.getString("c"))
        r = act(PortPaging.NEXT); assertEquals("doc", r.getString("c"))
        assertFalse(PortPaging.PREV in keys(r)); assertFalse(PortPaging.NEXT in keys(r))
    }
    @Test fun aTapOnADeletedOrNeverExistingNoteIsRefusedWithoutChangingAnything() { InternalDocs.sensitiveInTab = false; L.ctx = c
        SecureDocs.handle(c, m("leave", JSONObject().put("p", "notes")))
        for (k in listOf("note.del.987654321.ok", "note.del.987654321.ask", "note.edit.987654321", "note.copy.987654321", "note.save.987654321")) {
            val r = act(k, "SAMPLE-fixture-not-real")
            assertTrue("$k -> ${r.getString("c")}", r.getString("c") == "err" || !r.toString().contains("SAMPLE-fixture-not-real"))
        }
    }
    @Test fun leavingForgetsThePageNumberSoTheNextVisitStartsAtTheTop() { InternalDocs.sensitiveInTab = false; L.ctx = c
        act(PortPaging.NEXT); SecureDocs.handle(c, m("leave", JSONObject().put("p", "notes")))
        val r = SecureDocs.handle(c, m("ready", JSONObject().put("p", "notes")))
        assertEquals("doc", r.getString("c")); assertFalse(PortPaging.PREV in keys(r))
    }
    @Test fun aPageIndexPastTheEndIsClampedAndStoredSoOnePreviousTapComesBack() { L.ctx = c
        val rows = (1..900).map { InternalDoc.B.Row("SAMPLE-fixture-not-real $it " + "x".repeat(200), "https://sample.example/$it", null) }
        val d = InternalDoc.Doc("history", "tiwari://history", "T", false, rows)
        val last = PortPaging.apply(d, 10_000); assertEquals(last.pages - 1, last.page)
        val shrunk = PortPaging.apply(InternalDoc.Doc("history", "tiwari://history", "T", false, rows.take(5)), last.page)
        assertEquals(0, shrunk.page); assertEquals(1, shrunk.pages)
    }
    private fun blocks(r: JSONObject) = r.getJSONObject("doc").getJSONArray("b")
    @Test fun theRealNotesBuilderPagesByItemCountKeepsEveryNoteOnceAndShowsOneBlockPerNote() { InternalDocs.sensitiveInTab = false; L.ctx = c
        SecureDocs.handle(c, m("leave", JSONObject().put("p", "notes")))
        for (i in 1..120) act("note.new", "SAMPLE-fixture-not-real note $i\npreview $i")
        var r = SecureDocs.handle(c, m("ready", JSONObject().put("p", "notes")))
        val seen = HashSet<String>(); var pages = 0
        while (true) { pages++
            val b = blocks(r); assertTrue("page $pages has ${b.length()} blocks", b.length() <= PortPaging.MAX_BLOCKS + 8)
            assertEquals("no separate info row per note", 0, (0 until b.length()).count { b.getJSONObject(it).optString("k") == "r" })
            for (i in 0 until b.length()) { val o = b.getJSONObject(i); if (o.optString("q").startsWith("note.edit.")) { assertTrue("duplicate ${o.optString("q")}", seen.add(o.optString("q"))); assertTrue("preview+date in sub", o.optString("s").contains("preview")) } }
            val ks = keys(r); if (PortPaging.NEXT !in ks) break
            assertEquals("Next is within the first blocks, no scrolling through rows", true, ks.indexOf(PortPaging.NEXT) < 4)
            r = act(PortPaging.NEXT); assertEquals("doc", r.getString("c")) }
        assertEquals(120, seen.size); assertTrue(pages >= 3)
    }
    @Test fun anExpandedNoteKeepsEditorSaveCopyAndDeleteOnTheSamePageAtAPageBoundary() { InternalDocs.sensitiveInTab = false; L.ctx = c
        SecureDocs.handle(c, m("leave", JSONObject().put("p", "notes")))
        for (i in 1..60) act("note.new", "SAMPLE-fixture-not-real note $i\npreview $i")
        var r = SecureDocs.handle(c, m("ready", JSONObject().put("p", "notes")))
        val onPage0 = keys(r).filter { it.startsWith("note.edit.") }; val target = onPage0.last()
        r = act(target)   // expand the last note shown on page 1
        val id = target.removePrefix("note.edit.")
        var page = 0; var found = false
        while (true) { val ks = keys(r)
            if (target in ks) { found = true; for (k in listOf("note.save.$id", "note.copy.$id", "note.del.$id.ask")) assertTrue("$k on the same page as $target", k in ks); break }
            if (PortPaging.NEXT !in ks) break; r = act(PortPaging.NEXT); page++ }
        assertTrue(found)
    }
    @Test fun bookmarksCountOnlyEntriesNotToolbarControlsAndLaterPagesReportEntryRanges() { L.ctx = c; InternalDocs.sensitiveInTab = false
        val pr = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE)
        BookmarkStore.put(pr, "bookmarks", (1..150).map { Bookmarks.Entry("SAMPLE-fixture-not-real bookmark $it", "https://sample.example/path/$it") })
        SecureDocs.handle(c, m("leave", JSONObject().put("p", "bookmarks")))
        var r = SecureDocs.handle(c, m("ready", JSONObject().put("p", "bookmarks")))
        val re = Regex("\\(items (\\d+) to (\\d+) of (\\d+)\\)"); var next = 1; var pages = 0; val seen = HashSet<String>()
        while (true) { pages++
            val b = r.getJSONObject("doc").getJSONArray("b"); val head = b.getJSONObject(0).getString("x")
            val mm = re.find(head); assertNotNull("header: $head", mm); assertEquals("total counts entries only", 150, mm!!.groupValues[3].toInt())
            assertEquals("range starts where the last page ended", next, mm.groupValues[1].toInt()); next = mm.groupValues[2].toInt() + 1
            for (i in 0 until b.length()) { val q = b.getJSONObject(i).optString("q"); if (q.startsWith("bm.open.")) assertTrue("entry once $q", seen.add(q)) }
            if (PortPaging.NEXT !in keys(r)) break; r = SecureDocs.handle(c, m("act", JSONObject().put("p", "bookmarks").put("q", PortPaging.NEXT).put("v", ""))) }
        assertEquals(150, seen.size); assertEquals(151, next); assertTrue(pages >= 3)
    }
}
