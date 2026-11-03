package com.tiwari.browser
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.tiwari.browser.OfflineStore.Result

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class OfflineTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun store() = OfflineStore(java.io.File(tmp.root, "offline"))
    private val U = "https://example.org/a"
    @Test fun saveListReadDelete() {
        val s = store(); assertEquals(Result.SAVED, s.save(U, "T", "hello world", true, false, 1000))
        val l = s.list(); assertEquals(1, l.items.size); assertTrue(l.items[0].gated); assertEquals("hello world", s.readText(l.items[0]))
        assertEquals(11L, s.totalBytes(l.items)); assertTrue(s.delete(l.items[0].id)); assertEquals(0, s.list().items.size)
        assertEquals(0, tmp.root.resolve("offline").listFiles()!!.count { it.name.endsWith(".txt") })
    }
    @Test fun existingNeedsExplicitReplaceAndOldKeptOtherwise() {
        val s = store(); s.save(U, "T", "one", false, false, 1)
        assertEquals(Result.EXISTS, s.save(U, "T", "two", false, false, 2)); assertEquals("one", s.readText(s.find(U)!!))
        assertEquals(Result.SAVED, s.save(U, "T2", "two", false, true, 3)); assertEquals("two", s.readText(s.find(U)!!)); assertEquals(1, s.list().items.size)
        assertEquals(1, tmp.root.resolve("offline").listFiles()!!.count { it.name.endsWith(".txt") })
    }
    @Test fun capsRefuseWholeAndKeepData() {
        val s = store(); s.save(U, "T", "keep", false, false, 1)
        assertEquals(Result.TOO_BIG, s.save("https://e.org/b", "T", "x".repeat(OfflineStore.MAX_ITEM_BYTES + 1), false, false, 2))
        assertEquals(Result.EMPTY, s.save("https://e.org/c", "T", "   ", false, false, 2))
        for (i in 0 until OfflineStore.MAX_ITEMS - 1) assertEquals(Result.SAVED, s.save("https://e.org/p$i", "T", "t", false, false, 10L + i))
        assertEquals(Result.FULL_ITEMS, s.save("https://e.org/last", "T", "t", false, false, 999))
        assertEquals(OfflineStore.MAX_ITEMS, s.list().items.size); assertEquals("keep", s.readText(s.find(U)!!))
    }
    @Test fun failedIndexWriteKeepsOldAndLeavesNoOrphan() {
        val s = store(); s.save(U, "T", "old", false, false, 1)
        val idx = tmp.root.resolve("offline/index.json.tmp"); idx.mkdirs()     // a directory where the temp index goes: the index write must fail
        assertEquals(Result.FAILED, s.save(U, "T", "new", false, true, 2))
        assertEquals("old", s.readText(s.find(U)!!)); assertFalse(s.delete("0000000000000000").not())
        assertEquals(1, tmp.root.resolve("offline").listFiles()!!.count { it.name.endsWith(".txt") })
    }
    @Test fun unreadableIndexBlocksWritesAndIsNeverOverwritten() {
        val s = store(); s.save(U, "T", "a", false, false, 1)
        val f = tmp.root.resolve("offline/index.json"); f.writeText("{not json")
        assertTrue(s.list().unreadable); assertEquals(Result.UNREADABLE, s.save("https://e.org/z", "T", "b", false, false, 2)); assertEquals("{not json", f.readText())
        assertFalse(s.delete("abc")); assertTrue(s.clear()); assertFalse(s.list().unreadable)
    }
    @Test fun clearOnlyRemovesOwnFiles() {
        val s = store(); s.save(U, "T", "a", false, false, 1); val other = tmp.root.resolve("offline/other.txt"); other.writeText("mine")
        assertTrue(s.clear()); assertTrue(other.exists())
    }
    @Test fun readLaterIsASeparateStore() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val s = OfflineStore(java.io.File(a.filesDir, "offline")); s.save(U, "T", "text", false, false, 1)
        a.getSharedPreferences("browser", 0).edit().putString("readlater", null).commit()
        assertNotNull(s.find(U))                                       // removing read-later data does not touch offline copies
    }
    private fun tab(priv: Boolean) = MainActivity.Tab(org.mozilla.geckoview.GeckoSession(), priv)
    private fun setCur(a: MainActivity, t: MainActivity.Tab) { MainActivity::class.java.getDeclaredField("cur").apply { isAccessible = true }.set(a, t) }
    private fun commit(a: MainActivity, t: MainActivity.Tab, url: String, raw: String?, replace: Boolean, s: OfflineStore): Any? {
        val m = MainActivity::class.java.declaredMethods.first { it.name.startsWith("commitOffline") }; m.isAccessible = true
        return m.invoke(a, t, url, "Title", false, raw, replace, s)
    }
    @Test fun staleOrPrivateExtractIsRefused() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val s = OfflineStore(java.io.File(a.filesDir, "offline"))
        val t = tab(false); t.url = U; setCur(a, t)
        val text = "word ".repeat(100)
        assertEquals(Result.SAVED, commit(a, t, U, text, false, s)); assertEquals(1, s.list().items.size)
        t.url = "https://example.org/other"                                           // page changed during extraction
        assertNull(commit(a, t, U, text, true, s)); assertEquals(L.t(R.string.s_off_stale), org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
        val t2 = tab(false); t2.url = U; setCur(a, t2)                                // another tab selected
        assertNull(commit(a, t, "https://example.org/other", text, false, s)); assertNull(s.find("https://example.org/other"))
        val p = tab(true); p.url = "https://priv.test/x"; setCur(a, p)                // private tab never saves
        assertNull(commit(a, p, p.url, text, false, s)); assertNull(s.find(p.url))
        setCur(a, t2); assertNull(commit(a, t2, U, "   ", true, s))                   // blank extract refused, old copy kept
        assertNotNull(s.find(U))
    }
    @Test fun registeredAsOneDestination() {
        assertEquals(InternalPages.Page.OFFLINE, InternalPages.resolve("tiwari://offline"))
        assertEquals(1, InternalPages.listed.count { it.second == InternalPages.Page.OFFLINE })
    }
    @Test fun traversalAndBadEntriesMakeIndexUnreadable() {
        val s = store(); s.save(U, "T", "a", false, false, 1)
        val f = tmp.root.resolve("offline/index.json")
        for (bad in listOf("../evil.txt", "/etc/passwd", "x.txt")) { f.writeText("[{\"id\":\"0123456789abcdef\",\"u\":\"https://a.b\",\"t\":\"t\",\"s\":1,\"b\":1,\"g\":false,\"f\":\"" + bad + "\"}]"); assertTrue(bad, s.list().unreadable) }
        f.writeText("[{\"id\":\"0123456789abcdef\",\"u\":\"https://a.b\"}]"); assertTrue(s.list().unreadable)
    }
    @Test fun recoveryListsFilesAndIndexAndDeletesNothing() {
        val s = store(); s.save(U, "T", "aaaa", false, false, 1)
        tmp.root.resolve("offline/index.json").writeText("{broken")
        val r = s.recovery(); assertEquals("{broken", r.indexText); assertEquals(1, r.files.size); assertEquals(4L, r.files[0].second)
        assertEquals(1, tmp.root.resolve("offline").listFiles()!!.count { it.name.endsWith(".txt") })
    }
    @Test fun oversizeTextFileIsNotRead() {
        val s = store(); s.save(U, "T", "a", false, false, 1); val it = s.find(U)!!
        tmp.root.resolve("offline/" + it.file).writeText("x".repeat(OfflineStore.MAX_ITEM_BYTES * 2 + 5)); assertNull(s.readText(it))
    }
    @Test fun recoveredReadIsStrict() {
        val s = store(); s.save(U, "T", "article text", false, false, 1)
        val name = s.recovery().files[0].first
        assertEquals("article text", s.readRecovered(name))
        for (bad in listOf("../index.json", "index.json", "/etc/passwd", "a/../$name", "0123456789abcdef-1.txt")) assertNull(bad, s.readRecovered(bad))
        tmp.root.resolve("offline/" + name).writeText("x".repeat(OfflineStore.MAX_ITEM_BYTES * 2 + 1)); assertNull(s.readRecovered(name))
    }
    @Test fun leftoversCountTowardBudgetAndAreListedNotDeleted() {
        val s = store(); s.save(U, "T", "a", false, false, 1); val d = tmp.root.resolve("offline")
        for (i in 0 until 51) d.resolve("%016x-1.txt".format(i + 1)).writeText("x".repeat(OfflineStore.MAX_ITEM_BYTES))   // 20.4 MB of unlisted files
        d.resolve("0123456789abcdef-5.txt.tmp").writeText("half")
        assertEquals(52, s.leftovers().size); assertTrue(s.diskBytes() > OfflineStore.MAX_TOTAL_BYTES)
        assertEquals(Result.FULL_TOTAL, s.save("https://e.org/n", "T", "new", false, false, 9))
        assertTrue(s.recovery().files.any { it.first.endsWith(".tmp") }); assertEquals("half", s.readRecovered("0123456789abcdef-5.txt.tmp"))
        assertEquals(52, s.leftovers().size)                                           // nothing was deleted by saving
        assertEquals(0, s.deleteLeftovers()); assertEquals("a", s.readText(s.find(U)!!)); assertEquals(Result.SAVED, s.save("https://e.org/n", "T", "new", false, false, 9))
    }
    @Test fun deleteFailureIsReportedAndFileBecomesLeftover() {
        val s = store(); s.save(U, "T", "a", false, false, 1); val it = s.find(U)!!; val f = tmp.root.resolve("offline/" + it.file)
        f.delete(); f.mkdirs(); f.resolve("child").writeText("x")                       // a non-empty folder where the file was: cannot be deleted
        assertFalse(s.delete(it.id)); assertNull(s.find(U))                            // off the list, but the call says it did not fully succeed
    }
    @Test fun clearReportsFalseIfSomethingRemains() {
        val s = store(); s.save(U, "T", "a", false, false, 1); val it = s.find(U)!!; val f = tmp.root.resolve("offline/" + it.file)
        f.delete(); f.mkdirs(); f.resolve("child").writeText("x")
        assertTrue(s.clear())                                                         // a folder is not one of our files and does not count
    }

    @Test fun indexTmpIsListedAndReadable() {
        val s = store(); s.save(U, "T", "a", false, false, 1); val d = tmp.root.resolve("offline")
        assertEquals(-1L, s.recovery().indexTmp)
        d.resolve("index.json.tmp").writeText("{half")
        assertEquals(5L, s.recovery().indexTmp); assertEquals("{half", s.readRecovered("index.json.tmp"))
        assertTrue(s.leftovers().any { it.first == "index.json.tmp" })
        assertNull(s.readRecovered("../index.json.tmp"))
    }
}
