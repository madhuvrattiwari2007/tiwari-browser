package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Dynamic row families, round 2 - prioritized: destructive confirm gates, persistence, private
 *  disclosure gates, row identity, tab/group lifecycle. Host-only (Robolectric, secure action
 *  map); not device proof. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class RowActions2Test {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private val pr get() = c.getSharedPreferences("tiwari", 0)
    private fun act(p: InternalPages.Page, k: String, v: String = "") = InternalDocs.actSecure(c, p, k, v)
    private fun e(t: String, u: String, x: String = "") = Bookmarks.Entry(t, u, x)

    class Host : InternalDocs.TabsHost {
        val tabs = mutableListOf(
            InternalDocs.TabsHost.T(1, "One", "https://one.example/", "one.example", true, false, false, 1, "Team", "g1"),
            InternalDocs.TabsHost.T(2, "Two", "https://two.example/", "two.example", false, false, false, 0, ""),
            InternalDocs.TabsHost.T(3, "Three", "https://three.example/", "three.example", false, false, false, 0, ""))
        val pinned = ArrayList<Int>(); val closed = ArrayList<Int>()
        val renamed = ArrayList<Pair<String, String>>(); val colored = ArrayList<String>(); val ungrouped = ArrayList<String>()
        val groupAdded = ArrayList<Pair<List<Int>, String>>(); val staleClosed = ArrayList<Int>()
        override fun tabs() = tabs
        override fun thumb(h: Int): String? = null
        override fun privAllowed() = true
        override fun open(h: Int) {}
        override fun close(h: Int) { closed.add(h) }
        override fun pin(h: Int) { pinned.add(h) }
        override fun newTab(priv: Boolean) {}
        override fun closeMany(hs: List<Int>) {}
        override fun setPinned(hs: List<Int>, p: Boolean) {}
        override fun groupNew(hs: List<Int>, name: String, priv: Boolean) {}
        override fun groupAdd(hs: List<Int>, gid: String) { groupAdded.add(hs to gid) }
        override fun groups(priv: Boolean) = listOf("g1" to "Team")
        override fun closeAll(priv: Boolean) {}
        override fun dupCount(priv: Boolean) = 0
        override fun closeDupes(priv: Boolean) {}
        override fun canSort(site: Boolean, priv: Boolean) = false
        override fun sort(site: Boolean, priv: Boolean) {}
        override fun siteGroupCount() = 0 to 0
        override fun groupBySite() {}
        override fun closedCount() = 0
        override fun reopenClosed() {}
        override fun curInKind(priv: Boolean) = false
        override fun groupWithCurrent(name: String, priv: Boolean) {}
        override fun bookmarkTabs(hs: List<Int>) {}
        override fun shareTabs(hs: List<Int>) = true
        override fun bookmarkAllCount() = 0
        override fun bookmarkAll() {}
        override fun linkCount() = 0
        override fun copyLinks() {}
        override fun shareLinks() {}
        override fun canSaveSession() = false
        override fun saveSession(name: String) = false
        override fun sessionCount() = 0
        override fun tabMenu(h: Int) = emptyList<Triple<String, String, Boolean>>()
        override fun tabDo(h: Int, id: String) {}
        override fun authPrivate(done: () -> Unit) = done()
        override fun columns() = 1
        override fun renameGroup(gid: String, name: String) { renamed.add(gid to name) }
        override fun recolorGroup(gid: String) { colored.add(gid) }
        override fun ungroup(gid: String) { ungrouped.add(gid) }
        override fun staleCount(age: Int) = if (age == 0) 2 else 0
        override fun closeStale(age: Int) { staleClosed.add(age) }
        override fun clearHistoryAsk() {}
        override fun openAddr(addr: String) {}
    }
    private lateinit var host: Host

    @Before fun setUp() { L.ctx = c; host = Host(); InternalDocs.tabsHost = host }
    @After fun tearDown() {
        InternalDocs.clearDraft(); InternalDocs.wipeSecure(); InternalDocs.tabsHost = null
        InternalDocs.curPrivate = { false }
        InternalDocs.openUrl = null; InternalDocs.sessionOpen = null; InternalDocs.copyLink = null
        InternalDocs.copyNote = null; InternalDocs.shareText = null; InternalDocs.openPriv = null
        InternalDocs.copyLinks = null
        pr.edit().remove("bookmarks").remove("readlater").remove("sessions").remove("bm_pins").remove(Reminders.KEY).apply()
    }

    @Test fun noteRowEditSaveCopyDeleteWithConfirmAndIdentity() {
        Notes.save(c, listOf(Notes.Note(1L, "SAMPLE-fixture-not-real alpha", 1000), Notes.Note(2L, "SAMPLE-fixture-not-real beta", 2000)))
        var copied: String? = null; InternalDocs.copyNote = { copied = it }
        assertTrue(act(InternalPages.Page.NOTES, "note.edit.1"))
        assertTrue(act(InternalPages.Page.NOTES, "note.save.1", "SAMPLE-fixture-not-real alpha edited"))
        assertTrue(act(InternalPages.Page.NOTES, "note.edit.1"))
        assertTrue(act(InternalPages.Page.NOTES, "note.copy.1")); assertEquals("SAMPLE-fixture-not-real alpha edited", copied)
        assertTrue(act(InternalPages.Page.NOTES, "note.del.1.ask")); assertEquals(2, Notes.load(c).notes.size)
        assertTrue(act(InternalPages.Page.NOTES, "note.del.1.ok"))
        val left = Notes.load(c).notes
        assertEquals(1, left.size); assertEquals("SAMPLE-fixture-not-real beta", left[0].text)
    }

    @Test fun noteNewSavesAndPrivateGateBlocksEverything() {
        assertTrue(act(InternalPages.Page.NOTES, "note.new", "SAMPLE-fixture-not-real fresh"))
        assertEquals(1, Notes.load(c).notes.size)
        InternalDocs.curPrivate = { true }
        assertFalse("private mode shows the normal-only notice, no row keys", act(InternalPages.Page.NOTES, "note.new", "x"))
        assertEquals(1, Notes.load(c).notes.size)
    }

    @Test fun readLaterRowActionsWithIdentity() {
        BookmarkStore.put(pr, "readlater", listOf(e("R", "https://r.example/")))
        var opened: String? = null; var tabbed: List<String>? = null; var copied: String? = null
        InternalDocs.openUrl = { opened = it }; InternalDocs.sessionOpen = { tabbed = it }; InternalDocs.copyLink = { copied = it }
        assertTrue(act(InternalPages.Page.READ_LATER, "rl.open.0")); assertEquals("https://r.example/", opened)
        assertTrue(act(InternalPages.Page.READ_LATER, "rl.tab.0")); assertEquals(listOf("https://r.example/"), tabbed)
        assertTrue(act(InternalPages.Page.READ_LATER, "rl.copy.0")); assertEquals("https://r.example/", copied)
        assertTrue(act(InternalPages.Page.READ_LATER, "rl.rm.0")); assertTrue(Bookmarks.decode(pr.getString("readlater", null)).isEmpty())
    }

    @Test fun readLaterMoveGoesToBookmarks() {
        BookmarkStore.put(pr, "readlater", listOf(e("R", "https://r.example/")))
        assertTrue(act(InternalPages.Page.READ_LATER, "rl.move.0"))
        assertTrue(Bookmarks.decode(pr.getString("readlater", null)).isEmpty())
        assertEquals(listOf("https://r.example/"), Bookmarks.decode(pr.getString("bookmarks", null)).map { it.url })
    }

    @Test fun sessionRowsAskFirstForBothOpenAndDelete() {
        pr.edit().putString("sessions", TabSessions.encode(listOf(TabSessions.Session("S1", 100, listOf("https://a.example/", "https://b.example/"))))).apply()
        var opened: List<String>? = null; InternalDocs.sessionOpen = { opened = it }
        assertTrue(act(InternalPages.Page.SESSIONS, "sess.open.0.ask")); assertNull(opened)
        assertTrue(act(InternalPages.Page.SESSIONS, "sess.open.0.ok")); assertEquals(2, opened!!.size)
        assertTrue(act(InternalPages.Page.SESSIONS, "sess.del.0.ask")); assertEquals(1, TabSessions.decode(pr.getString("sessions", null)).size)
        assertTrue(act(InternalPages.Page.SESSIONS, "sess.del.0.ok")); assertTrue(TabSessions.decode(pr.getString("sessions", null)).isEmpty())
    }

    @Test fun reminderRowsOpenSnoozeAndDelete() {
        val now = System.currentTimeMillis()
        Reminders.save(c, listOf(Reminders.Item(7L, "https://r.example/", "Rem", now + 3_600_000)))
        var opened: String? = null; InternalDocs.openUrl = { opened = it }
        assertTrue(act(InternalPages.Page.REMINDERS, "rem.open.7")); assertEquals("https://r.example/", opened)
        assertTrue(act(InternalPages.Page.REMINDERS, "rem.s1.7"))
        val d1 = Reminders.load(c)[0].due; assertTrue(d1 > now + 3_500_000 && d1 < now + 7_300_000)
        assertTrue(act(InternalPages.Page.REMINDERS, "rem.s2.7")); assertTrue(Reminders.load(c)[0].due > now)
        assertTrue(act(InternalPages.Page.REMINDERS, "rem.del.7")); assertTrue(Reminders.load(c).isEmpty())
    }

    @Test fun bookmarkRowOpenAndRemoveHitTheRightEntry() {
        BookmarkStore.put(pr, "bookmarks", listOf(e("Alpha", "https://a.example/"), e("Beta", "https://b.example/"), e("Gamma", "https://g.example/")))
        var opened: String? = null; InternalDocs.openUrl = { opened = it }
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.q", "beta"))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.open.0")); assertEquals("https://b.example/", opened)
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.more.0"))   // row actions live behind the row's more menu
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.rm.0"))
        assertEquals(listOf("https://a.example/", "https://g.example/"), Bookmarks.decode(pr.getString("bookmarks", null)).map { it.url }.sorted())
    }

    @Test fun bookmarkHostRowsAskFirstAndKeepOtherHosts() {
        BookmarkStore.put(pr, "bookmarks", listOf(e("alpha one", "https://one.example/a"), e("alpha two", "https://one.example/b"), e("beta", "https://other.example/c")))
        var opened: List<String>? = null; InternalDocs.sessionOpen = { opened = it }
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.q", "alpha"))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.more.0"))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.hall.0.ask")); assertNull(opened)
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.hall.0.ok")); assertEquals(2, opened!!.size)
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.hdel.0.ask")); assertEquals(3, Bookmarks.decode(pr.getString("bookmarks", null)).size)
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.hdel.0.ok"))
        assertEquals(listOf("https://other.example/c"), Bookmarks.decode(pr.getString("bookmarks", null)).map { it.url })
    }

    @Test fun bookmarkRenameAndMovePersist() {
        BookmarkStore.put(pr, "bookmarks", listOf(e("Old", "https://a.example/", "{\"f\":\"Work\"}")))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.fo.0"))     // enter the Work folder: top level shows folders, not their entries
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.more.0"))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.rn.0"))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.rn.0.go", "New Name"))
        assertEquals("New Name", Bookmarks.decode(pr.getString("bookmarks", null))[0].title)
        // row menu stays expanded after the rename, so bm.mv.0 is directly available (bm.more would toggle it shut)
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.mv.0"))
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.mv.0.top"))
        assertEquals("", Bookmarks.decode(pr.getString("bookmarks", null))[0].folder)
    }

    @Test fun privateModeHidesBookmarkShareAndPrivateOpen() {
        BookmarkStore.put(pr, "bookmarks", listOf(e("A", "https://a.example/")))
        var shared = 0; var priv = 0; InternalDocs.shareText = { shared++ }; InternalDocs.openPriv = { priv++ }
        InternalDocs.curPrivate = { true }
        assertTrue(act(InternalPages.Page.BOOKMARKS, "bm.more.0"))
        assertFalse(act(InternalPages.Page.BOOKMARKS, "bm.sh.0"))
        assertFalse(act(InternalPages.Page.BOOKMARKS, "bm.pt.0"))
        assertEquals(0, shared); assertEquals(0, priv)
    }

    @Test fun tabCloseAndPinGoStraightToTheHost() {
        assertTrue(act(InternalPages.Page.TABS, "tab.close.2")); assertEquals(listOf(2), host.closed)
        assertTrue(act(InternalPages.Page.TABS, "tab.pin.1")); assertEquals(listOf(1), host.pinned)
    }

    @Test fun groupLifecycleRenameColorAddUngroupWithConfirm() {
        assertTrue(act(InternalPages.Page.TABS, "tabs.gmenu.g1"))
        assertTrue(act(InternalPages.Page.TABS, "tabs.grename.g1", "Renamed")); assertEquals(listOf("g1" to "Renamed"), host.renamed)
        assertTrue(act(InternalPages.Page.TABS, "tabs.gcolor.g1")); assertEquals(listOf("g1"), host.colored)
        assertTrue(act(InternalPages.Page.TABS, "tabs.gadd.g1.2")); assertEquals(listOf(listOf(2) to "g1"), host.groupAdded)
        assertTrue(act(InternalPages.Page.TABS, "tabs.gungroup.g1.ask")); assertTrue(host.ungrouped.isEmpty())
        assertTrue(act(InternalPages.Page.TABS, "tabs.gungroup.g1.ok")); assertEquals(listOf("g1"), host.ungrouped)
    }

    @Test fun closeStaleAsksFirst() {
        assertTrue(act(InternalPages.Page.TABS, "tabs.stale.0.ask")); assertTrue(host.staleClosed.isEmpty())
        assertTrue(act(InternalPages.Page.TABS, "tabs.stale.0.ok")); assertEquals(listOf(0), host.staleClosed)
    }
}
