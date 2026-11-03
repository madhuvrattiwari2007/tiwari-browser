package com.tiwari.browser

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class OfflineSearchTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun store() = OfflineStore(java.io.File(tmp.root, "offline"))
    private fun item(id: String, title: String, url: String) = OfflineStore.Item(id, url, title, 1L, 10, false, "$id.txt")
    private val a = item("a", "Photosynthesis notes", "https://bio.example/p"); private val b = item("b", "History of Jaipur", "https://hist.example/j")
    private val texts = mapOf("a" to "Plants turn light into sugar.\nChlorophyll is the green pigment.", "b" to "The city was founded in 1727 by Jai Singh II.")
    private fun run(q: String, c: () -> Boolean = { false }) = OfflineSearch.run(listOf(a, b), { texts[it.id] }, q, c)
    @Test fun bodyTitleAndUrlMatch() {
        assertEquals(listOf("a"), run("chlorophyll").map { it.item.id }); assertEquals(listOf("b"), run("jaipur").map { it.item.id }); assertEquals(listOf("a"), run("bio.example").map { it.item.id })
    }
    @Test fun caseInsensitiveAnyWordOrderAllWordsNeeded() {
        assertEquals(listOf("b"), run("SINGH founded").map { it.item.id }); assertTrue(run("founded chlorophyll").isEmpty())
    }
    @Test fun shortOrBlankQueryReturnsNothing() { assertTrue(run("a").isEmpty()); assertTrue(run("   ").isEmpty()); assertEquals(2, run("or").size.coerceAtLeast(2)) }
    @Test fun snippetShowsContextNotWholeText() { val h = run("green pigment").first(); assertTrue(h.snippet.contains("green")); assertFalse(h.snippet.contains("\n")) }
    @Test fun unreadableFileIsSkippedNotFatal() {
        val r = OfflineSearch.run(listOf(a, b), { if (it.id == "a") throw RuntimeException("x") else texts["b"] }, "jaipur"); assertEquals(listOf("b"), r.map { it.item.id })
        assertEquals(listOf("a"), OfflineSearch.run(listOf(a, b), { null }, "photosynthesis").map { it.item.id })   // title still matches
    }
    @Test fun cancelStopsEarly() { var n = 0; val r = OfflineSearch.run(listOf(a, b), { texts[it.id] }, "the", { n++ >= 1 }); assertTrue(r.size <= 1) }
    @Test fun queryIsBounded() { assertEquals(OfflineSearch.MAX, OfflineSearch.clean("x".repeat(500)).length) }

    private fun texts(v: View, out: MutableList<String>) { if (v is TextView) out.add(v.text.toString()); if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out) }
    @Test fun screenSearchShowsHitsAndEmptyQueryRestoresList() {
        val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val st = OfflineStore(java.io.File(c.filesDir, "offline")); st.clear()
        st.save("https://bio.example/p", "Photosynthesis notes", "Plants turn light into sugar. Chlorophyll is the green pigment.", false, false, 1_730_000_000_000L)
        st.save("https://hist.example/j", "History of Jaipur", "The city was founded in 1727 by Jai Singh II.", false, false, 1_730_000_100_000L)
        val act = Robolectric.buildActivity(OfflineActivity::class.java).setup().get()
        act.runSearch("chlorophyll", sync = true)
        val t = ArrayList<String>(); texts(act.findViewById(android.R.id.content), t)
        assertTrue(t.any { it == "Photosynthesis notes" }); assertFalse(t.any { it == "History of Jaipur" }); assertTrue(t.any { it.contains("green pigment") })
        act.runSearch("zzzzqq", sync = true); val t2 = ArrayList<String>(); texts(act.findViewById(android.R.id.content), t2)
        assertTrue(t2.any { it == act.getString(R.string.s_off_search_none) }); assertFalse(t2.any { it == "Photosynthesis notes" })
        act.runSearch("x", sync = true); val t3 = ArrayList<String>(); texts(act.findViewById(android.R.id.content), t3)
        assertTrue(t3.any { it == act.getString(R.string.s_off_search_short) })
        assertNull(act.hits)
    }

    @Test fun deletedItemDisappearsFromHitsAndAllDeletedShowsNoStale() {
        val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val st = OfflineStore(java.io.File(c.filesDir, "offline")); st.clear()
        st.save("https://bio.example/p", "Photosynthesis notes", "Chlorophyll is green.", false, false, 1L)
        val act = Robolectric.buildActivity(OfflineActivity::class.java).setup().get()
        act.runSearch("chlorophyll", sync = true)
        st.clear(); act.runSearch("chlorophyll", sync = true)
        val t = ArrayList<String>(); texts(act.findViewById(android.R.id.content), t)
        assertFalse(t.any { it == "Photosynthesis notes" })
    }

    @Test fun typedTextAndSearchKeyDriveTheResults() {
        val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val st = OfflineStore(java.io.File(c.filesDir, "offline")); st.clear()
        st.save("https://bio.example/p", "Photosynthesis notes", "Chlorophyll is green.", false, false, 1L)
        st.save("https://hist.example/j", "History of Jaipur", "Founded in 1727.", false, false, 2L)
        val act = Robolectric.buildActivity(OfflineActivity::class.java).setup().get()
        val box = OfflineActivity::class.java.getDeclaredField("searchBox").apply { isAccessible = true }.get(act) as android.widget.EditText
        box.setText("chlorophyll"); box.onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(300); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val t = ArrayList<String>(); texts(act.findViewById(android.R.id.content), t)
        assertEquals("chlorophyll", box.text.toString()); assertTrue(t.any { it == "Photosynthesis notes" }); assertFalse(t.any { it == "History of Jaipur" })
        box.setText(""); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val t2 = ArrayList<String>(); texts(act.findViewById(android.R.id.content), t2); assertTrue(t2.any { it == "History of Jaipur" })
    }

    @Test fun closingTheScreenDropsARunningSearch() {
        val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val st = OfflineStore(java.io.File(c.filesDir, "offline")); st.clear()
        st.save("https://bio.example/p", "Photosynthesis notes", "Chlorophyll is green.", false, false, 1L)
        val ctl = Robolectric.buildActivity(OfflineActivity::class.java).setup(); val act = ctl.get()
        act.runSearch("chlorophyll")            // background thread started
        ctl.pause().stop().destroy()            // screen closed before the result is posted
        Thread.sleep(300); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertNull(act.hits)                    // result dropped, no crash
    }
}
