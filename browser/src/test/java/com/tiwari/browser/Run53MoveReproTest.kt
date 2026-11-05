package com.tiwari.browser
import android.content.Context
import org.junit.Assert.*
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Exact reproduction of CI run 42117274197 (run53) F7: readlater held the rlt-fixture link,
 *  bookmarks held only the F1 privmark bookmark; the read-later page's "Move to bookmarks" act ran;
 *  the post-act store had readlater empty and bookmarks WITHOUT the rlt entry.
 *  This test pins what the move callback MUST produce for those exact inputs. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class Run53MoveReproTest {
    private fun prefs() = RuntimeEnvironment.getApplication().getSharedPreferences("run53_" + System.nanoTime(), Context.MODE_PRIVATE)
    private val BM_RAW = """[{"t":"PRIVMARK-SAMPLE-fixture-not-real","u":"http://10.0.2.2:8000/privmark.html?f=bm-4211727419727118"}]"""
    private val RLT_URL = "http://10.0.2.2:8000/privmark.html?f=rlt-fixture"
    // MainActivity link-menu save stores Entry(element.title.orEmpty(), link); add() substitutes url for a blank title
    private val RL_RAW = """[{"t":"$RLT_URL","u":"$RLT_URL"}]"""
    @After fun clear() { BookmarkStore.onBlocked = null }

    @Test fun run53MoveMustLandTheEntryInBookmarks() {
        val pr = prefs()
        assertTrue(pr.edit().putString("bookmarks", BM_RAW).putString("readlater", RL_RAW).commit())
        // verbatim move-callback sequence from InternalDocs rl.move handler
        val (b, l) = TabTools.readLaterToBookmarks(Bookmarks.decode(pr.getString("bookmarks", null)), Bookmarks.decode(pr.getString("readlater", null)), RLT_URL)
        val bmOk = BookmarkStore.put(pr, "bookmarks", b)
        val rlOk = BookmarkStore.put(pr, "readlater", l)
        assertTrue("bookmarks put refused", bmOk); assertTrue("readlater put refused", rlOk)
        val bmAfter = pr.getString("bookmarks", null)!!; val rlAfter = pr.getString("readlater", null)!!
        assertTrue("moved entry missing from bookmarks: $bmAfter", bmAfter.contains("f=rlt-fixture"))
        assertTrue("F1 bookmark lost: $bmAfter", bmAfter.contains("f=bm-4211727419727118"))
        assertFalse("entry still in readlater: $rlAfter", rlAfter.contains("f=rlt-fixture"))
    }
    @Test fun run53DeleteAloneProducesTheObservedEndState() {
        // Control: the rl.rm (Delete) callback alone yields exactly the run53 end state (readlater empty, bookmarks unchanged)
        val pr = prefs()
        assertTrue(pr.edit().putString("bookmarks", BM_RAW).putString("readlater", RL_RAW).commit())
        assertTrue(BookmarkStore.put(pr, "readlater", Bookmarks.remove(Bookmarks.decode(pr.getString("readlater", null)), RLT_URL)))
        assertFalse(pr.getString("readlater", null)!!.contains("f=rlt-fixture"))
        assertFalse(pr.getString("bookmarks", null)!!.contains("f=rlt-fixture"))
    }
}
