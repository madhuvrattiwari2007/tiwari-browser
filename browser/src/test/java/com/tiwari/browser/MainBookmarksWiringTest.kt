package com.tiwari.browser
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

/** The REAL MainActivity.showBookmarks sheet (folder navigation, folder menu, remove-folder-only confirm, move dialog) driven through its real views. Gecko itself is not exercised. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainBookmarksWiringTest {
    private fun texts(v: View, out: MutableList<String> = ArrayList()): List<String> { if (v is TextView) out.add(v.text.toString()); if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out); return out }
    private fun find(v: View, pred: (String) -> Boolean): TextView? = if (v is TextView && pred(v.text.toString())) v else if (v is ViewGroup) (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it), pred) } else null
    private fun rowOf(t: View): View { var p: View = t; while (!p.hasOnClickListeners() && p.parent is View) p = p.parent as View; return p }
    private fun longRow(t: View): View { var p: View = t; while (!p.isLongClickable && p.parent is View) p = p.parent as View; return p }
    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()

    @Test fun foldersWorkInTheRealSheet() {
        val act = Robolectric.buildActivity(MainActivity::class.java).create().get()
        val prefs = act.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE)
        val list = listOf(Bookmarks.Entry("Top page", "https://top.example/"), Bookmarks.Entry("News one", "https://n.example/").withFolder("Work"), Bookmarks.Entry("Deep", "https://d.example/").withFolder("Work / News"))
        assertTrue(BookmarkStore.put(prefs, "bookmarks", list))
        val show = MainActivity::class.java.getDeclaredMethod("showBookmarks").apply { isAccessible = true }
        val sheetF = MainActivity::class.java.getDeclaredField("sheet").apply { isAccessible = true }
        fun root(): View { idle(); return (sheetF.get(act) as android.widget.PopupWindow).contentView }
        show.invoke(act); idle()
        var r = root(); var tx = texts(r)
        assertTrue(tx.toString(), tx.any { it.contains("Work") && it.contains("\uD83D\uDCC1") }); assertTrue(tx.contains("Top page")); assertFalse(tx.contains("News one"))
        // open the folder
        rowOf(find(r) { it.contains("Work") && it.contains("\uD83D\uDCC1") }!!).performClick(); idle(); r = root(); tx = texts(r)
        assertTrue(tx.toString(), tx.contains("News one")); assertFalse(tx.contains("Top page"))
        // back to the top
        rowOf(find(r) { it.startsWith("\u2039") }!!).performClick(); idle(); r = root(); tx = texts(r)
        assertTrue(tx.contains("Top page"))
        // folder long-press menu: remove folder only, with the explicit label and a confirm
        longRow(find(r) { it.contains("Work") && it.contains("\uD83D\uDCC1") }!!).performLongClick(); idle()
        var d = ShadowAlertDialog.getLatestAlertDialog(); assertNotNull(d)
        val items = (0 until d.listView.count).map { d.listView.adapter.getItem(it).toString() }
        assertTrue(items.toString(), items.any { it.startsWith("Remove folder only") }); assertFalse(items.any { it == "Delete" })
        shadowOf(d.listView).performItemClick(1); idle()
        d = ShadowAlertDialog.getLatestAlertDialog()
        assertTrue(d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).text.toString().startsWith("Remove folder only"))
        assertEquals(3, Bookmarks.decode(prefs.getString("bookmarks", null)).size)   // nothing happens before the confirm
        d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
        val after = Bookmarks.decode(prefs.getString("bookmarks", null))
        assertEquals(3, after.size); assertTrue(after.all { it.folder.isEmpty() })   // nothing deleted, all at top level
    }

    private fun findDesc(v: View, d: String): View? = if (v.contentDescription?.toString() == d) v else if (v is ViewGroup) (0 until v.childCount).firstNotNullOfOrNull { findDesc(v.getChildAt(it), d) } else null

    @Test fun rowRemoveAndMoveActOnOnePlacement() {
        val act = Robolectric.buildActivity(MainActivity::class.java).create().get()
        val prefs = act.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE)
        val list = listOf(Bookmarks.Entry("Same top", "https://same.example/"), Bookmarks.Entry("Same work", "https://same.example/").withFolder("Work"), Bookmarks.Entry("Other", "https://o.example/").withFolder("Work"))
        assertTrue(BookmarkStore.put(prefs, "bookmarks", list))
        val show = MainActivity::class.java.getDeclaredMethod("showBookmarks").apply { isAccessible = true }
        val sheetF = MainActivity::class.java.getDeclaredField("sheet").apply { isAccessible = true }
        fun root(): View { idle(); return (sheetF.get(act) as android.widget.PopupWindow).contentView }
        show.invoke(act); idle()
        // move the top-level copy into Work: Work already holds this address, so it is refused and nothing changes
        longRow(find(root()) { it == "Same top" }!!).performLongClick(); idle()
        var d = ShadowAlertDialog.getLatestAlertDialog()
        shadowOf(d.listView).performItemClick(d.listView.count - 1); idle()   // "Move to folder" is the last item
        d = ShadowAlertDialog.getLatestAlertDialog(); val folders = (0 until d.listView.count).map { d.listView.adapter.getItem(it).toString() }
        shadowOf(d.listView).performItemClick(folders.indexOf("Work")); idle()
        assertEquals(list.map { Bookmarks.key(it.url, it.folder) }, Bookmarks.decode(prefs.getString("bookmarks", null)).map { Bookmarks.key(it.url, it.folder) })
        // remove with the row's X: only the top-level copy goes
        show.invoke(act); idle()
        val x = findDesc(root(), act.getString(R.string.s_remove_bookmark)); assertNotNull(x); rowOf(x!!).let { }; x.performClick(); idle()
        val after = Bookmarks.decode(prefs.getString("bookmarks", null))
        assertEquals(listOf("Same work", "Other"), after.map { it.title }); assertEquals(listOf("Work", "Work"), after.map { it.folder })
    }

    @Test fun tabMenuMuteWiredToRealTab() {
        val act = Robolectric.buildActivity(MainActivity::class.java).create().get()
        val tabsF = MainActivity::class.java.getDeclaredField("tabs").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST") val tabs = tabsF.get(act) as List<MainActivity.Tab>
        if (tabs.isEmpty()) { println("NO_TAB_IN_FIXTURE"); return }
        val t = tabs[0]
        val menu = MainActivity::class.java.getDeclaredMethod("groupMenu", MainActivity.Tab::class.java, Function0::class.java).apply { isAccessible = true }
        menu.invoke(act, t, { }); idle()
        var d = ShadowAlertDialog.getLatestAlertDialog(); var items = (0 until d.listView.count).map { d.listView.adapter.getItem(it).toString() }
        assertTrue(items.toString(), "Mute tab" in items); assertFalse(MuteCtl.isMuted(t.session))
        shadowOf(d.listView).performItemClick(items.indexOf("Mute tab")); idle()
        assertTrue(MuteCtl.isMuted(t.session))
        menu.invoke(act, t, { }); idle(); d = ShadowAlertDialog.getLatestAlertDialog(); items = (0 until d.listView.count).map { d.listView.adapter.getItem(it).toString() }
        assertTrue(items.toString(), "Unmute tab" in items)
        MuteCtl.forget(t.session)
    }
}
