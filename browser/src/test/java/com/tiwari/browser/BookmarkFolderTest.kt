package com.tiwari.browser
import org.junit.Assert.*
import org.junit.Test

class BookmarkFolderTest {
    private fun e(t: String, u: String, f: String = "", extra: String = "") = Bookmarks.Entry(t, u, extra).withFolder(f)
    private val l = listOf(e("a", "https://a.com"), e("b", "https://b.com", "Work"), e("c", "https://c.com", "Work / News"), e("d", "https://d.com", "Work / News"), e("x", "https://x.com", "Fun"))

    @Test fun cleanNames() {
        assertEquals("A / B", Bookmarks.cleanFolder(" A / /B ")); assertEquals("A / B", Bookmarks.cleanFolder("A/B")); assertEquals("", Bookmarks.cleanFolder(" / ")); assertEquals("", Bookmarks.cleanFolder("\n"))
        assertTrue(Bookmarks.cleanFolder("x".repeat(500)).length <= Bookmarks.MAX_FOLDER)
    }
    @Test fun folderFieldKeepsOtherFields() {
        val b = e("t", "https://a.com", "F", """{"k":[1],"z":"q"}"""); assertEquals("F", b.folder)
        val o = org.json.JSONObject(b.extra); assertEquals("q", o.getString("z")); assertEquals(1, o.getJSONArray("k").length())
        val c = b.withFolder(""); assertEquals("", c.folder); assertEquals("q", org.json.JSONObject(c.extra).getString("z"))
        assertEquals("", e("t", "https://a.com").extra)
        assertEquals("", Bookmarks.Entry("t", "https://a.com", """{"f":5}""").folder)
    }
    @Test fun folderSurvivesStorageRoundTripAndEdits() {
        val back = Bookmarks.decode(Bookmarks.encode(l)); assertEquals(l.map { it.folder }, back.map { it.folder })
        assertEquals("Work", Bookmarks.rename(l, "https://b.com", "B2").first { it.url == "https://b.com" }.folder)
        assertEquals("Work", Bookmarks.add(l, Bookmarks.Entry("again", "https://b.com")).first().folder)
    }
    @Test fun treeCounts() {
        assertEquals(listOf("Fun" to 1, "Work" to 3), Bookmarks.childFolders(l, null))
        assertEquals(listOf("Work / News" to 2), Bookmarks.childFolders(l, "Work"))
        assertEquals(listOf("a"), Bookmarks.directIn(l, null).map { it.title }); assertEquals(listOf("b"), Bookmarks.directIn(l, "Work").map { it.title })
    }
    @Test fun moveRenameRemoveNeverDelete() {
        val m = Bookmarks.moveAt(l, "https://a.com", "", "Fun")!!; assertEquals(5, m.size); assertEquals("Fun", m[0].folder)
        val r = Bookmarks.renameFolder(l, "Work", "Job")!!; assertEquals(listOf("", "Job", "Job / News", "Job / News", "Fun"), r.map { it.folder }); assertNull(Bookmarks.renameFolder(l, "Work", " / "))
        val g = Bookmarks.removeFolderOnly(l, "Work")!!; assertEquals(5, g.size); assertEquals(listOf("", "", "", "", "Fun"), g.map { it.folder }); assertEquals(l.map { it.url }, g.map { it.url })
        assertEquals(3, Bookmarks.countIn(l, "Work")); assertEquals(0, Bookmarks.countIn(l, "Wor"))
    }
    @Test fun exportNestsAndParseRestoresFolders() {
        val html = BookmarkFile.export(l)
        assertTrue(html.contains("<H3>Work</H3>")); assertTrue(html.contains("<H3>News</H3>"))
        val back = BookmarkFile.parse(html)
        assertEquals(l.map { it.url to it.folder }.toSet(), back.map { it.url to it.folder }.toSet())
        assertEquals(5, back.size)
    }
    @Test fun parseNestedChromeStyle() {
        val h = """<DL><p><DT><H3 ADD_DATE="1" PERSONAL_TOOLBAR_FOLDER="true">Bookmarks bar</H3><DL><p><DT><A HREF="https://a.com">A</A><DT><H3>Q3/Q4</H3><DL><p><DT><A HREF="https://b.com">B</A></DL><p><DT><A HREF="https://c.com">C</A></DL><p><DT><A HREF="https://d.com">D</A></DL><p>"""
        val r = BookmarkFile.parse(h).associate { it.url to it.folder }
        assertEquals("Bookmarks bar", r["https://a.com"]); assertEquals("Bookmarks bar / Q3-Q4", r["https://b.com"]); assertEquals("Bookmarks bar", r["https://c.com"]); assertEquals("", r["https://d.com"])
    }
    @Test fun parseStaysBoundedOnHugeInput() { val h = (1..6000).joinToString("") { "<A HREF=\"https://e.com/$it\">t</A>" }; assertEquals(BookmarkFile.MAX_RECORDS + 1, BookmarkFile.parse(h, BookmarkFile.MAX_RECORDS + 1).size) }
    @Test fun samePageInTwoFoldersRoundTrips() {
        val l = listOf(e("a", "https://a.com/", "Work"), e("a", "https://a.com/", "Home"), e("a", "https://a.com/", ""))
        val back = BookmarkFile.parse(BookmarkFile.export(l))
        assertEquals(3, back.size); assertEquals(setOf("Work", "Home", ""), back.map { it.folder }.toSet())
    }
    @Test fun sameFolderAndPageIsOnce() { assertEquals(1, BookmarkFile.parse("<DL><DT><H3>W</H3><DL><A HREF=\"https://a.com/\">x</A><A HREF=\"https://a.com\">y</A></DL></DL>").size) }
    @Test fun freshComparesPageAndFolder() {
        val have = listOf(e("a", "https://a.com/", "Work"))
        assertEquals(1, BookmarkFile.fresh(have, listOf(e("a", "https://a.com/", "Work"), e("a", "https://a.com/", "Home"))).size)
        assertEquals(0, BookmarkFile.fresh(have, listOf(e("a", "https://a.com/", "Work"))).size)
    }
    @Test fun hugeUnclosedMarkupIsLinear() {
        val t0 = System.currentTimeMillis()
        BookmarkFile.parse("<a href=\"https://x.com\">".repeat(190_000)); BookmarkFile.parse("<a ".repeat(1_600_000)); BookmarkFile.parse("<h3>".repeat(1_200_000))
        assertTrue("took " + (System.currentTimeMillis() - t0), System.currentTimeMillis() - t0 < 20_000)
    }
    private val two = listOf(e("a", "https://a.com/", "Work", "{\"z\":1}"), e("a2", "https://a.com/", "Home"), e("t", "https://a.com/", ""))
    @Test fun rowActionsTouchOnePlacement() {
        assertEquals(listOf("Home", ""), Bookmarks.removeAt(two, "https://a.com/", "Work").map { it.folder })
        assertEquals(listOf("a", "a2", "T"), Bookmarks.renameAt(two, "https://a.com/", "", "T").map { it.title })
        val rt = Bookmarks.retargetAt(two, "https://a.com/", "Work", "https://b.com/")!!; assertEquals(listOf("https://b.com/", "https://a.com/", "https://a.com/"), rt.map { it.url }); assertTrue(rt[0].extra.contains("\"z\":1"))
        val q = two + e("q", "https://q.com/", "Work"); assertNull(Bookmarks.retargetAt(q, "https://q.com/", "Work", "https://a.com/")); assertNotNull(Bookmarks.retargetAt(q, "https://q.com/", "Work", "https://a.com/other")); assertNull(Bookmarks.retargetAt(two, "https://a.com/", "Work", "nope")); assertSame(two, Bookmarks.retargetAt(two, "https://a.com/", "Work", "https://a.com/"))
        assertEquals(two.map { Bookmarks.key(it.url, it.folder) }.drop(1).toSet(), Bookmarks.removePlacements(two, setOf(Bookmarks.key("https://a.com/", "Work"))).map { Bookmarks.key(it.url, it.folder) }.toSet())
        assertEquals(3, TabTools.withoutRepeatsIn(two).size)
    }
    @Test fun moveCollisionRefusesAndKeepsEverything() {
        assertNull(Bookmarks.moveAt(two, "https://a.com/", "Work", "Home")); assertNull(Bookmarks.moveAt(two, "https://a.com/", "Home", ""))
        val ok = Bookmarks.moveAt(two, "https://a.com/", "Work", "Fun")!!; assertEquals(listOf("Fun", "Home", ""), ok.map { it.folder }); assertTrue(ok[0].extra.contains("\"z\":1"))
        assertSame(two, Bookmarks.moveAt(two, "https://a.com/", "Home", "Home"))
    }
    @Test fun folderRenameAndRemoveRefuseCollisions() {
        val l = listOf(e("a", "https://a.com/", "Work"), e("a", "https://a.com/", "Job"), e("b", "https://b.com/", "Work"), e("b2", "https://b.com/", ""))
        assertNull(Bookmarks.renameFolder(l, "Work", "Job")); assertNull(Bookmarks.removeFolderOnly(l, "Work"))
        assertEquals(4, Bookmarks.renameFolder(l, "Job", "Zed")!!.size)
    }
    @Test fun pinsAreForOnePlacement() {
        val pins = setOf(Bookmarks.pinKey(two[1]))
        assertEquals(listOf("a2", "a", "t"), Bookmarks.pinnedFirst(two, pins).map { it.title })
        assertEquals(listOf("t", "a", "a2"), Bookmarks.pinnedFirst(two, setOf("https://a.com/")).map { it.title })   // an older plain-address pin means the top-level one
    }
}
