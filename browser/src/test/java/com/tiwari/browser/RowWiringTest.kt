package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Read-later row-to-action WIRING (run54: a physical tap on the "Move to bookmarks" row
 *  dispatched act.rl.rm on an API-36 emulator). Pins the exact doc block order/keys/labels the
 *  renderer receives and the effect of each dispatched key. Host-only (Robolectric); the JS
 *  renderer half of this wiring is pinned by tools/test/render-wiring.js against the same shape. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class RowWiringTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private val pr get() = c.getSharedPreferences("tiwari", 0)
    private val FIX = "http://10.0.2.2:8000/privmark.html?f=rlt-fixture"

    @Before fun setUp() { L.ctx = c }
    @After fun tearDown() {
        InternalDocs.clearDraft(); InternalDocs.wipeSecure()
        InternalDocs.curPrivate = { false }
        InternalDocs.openUrl = null; InternalDocs.sessionOpen = null; InternalDocs.copyLink = null
        pr.edit().remove("bookmarks").remove("readlater").apply()
    }

    @Test fun readLaterDocRowsExactOrderKeysLabels() {
        BookmarkStore.put(pr, "readlater", listOf(Bookmarks.Entry("", FIX, "")))
        val d = InternalDocs.buildSecure(c, InternalPages.Page.READ_LATER, "tiwari://read-later")!!
        val j = InternalDoc.json(d)
        val b = j.getJSONArray("b")
        val rows = (0 until b.length()).map { b.getJSONObject(it) }.filter { it.getString("k") == "b" }
        assertEquals("one entry renders exactly five action rows", 5, rows.size)
        assertEquals(listOf("rl.open.0", "rl.tab.0", "rl.copy.0", "rl.move.0", "rl.rm.0"), rows.map { it.getString("q") })
        assertEquals("Move to bookmarks", rows[3].getString("x"))
        assertEquals("Delete", rows[4].getString("x"))
        assertFalse(rows[3].getBoolean("d"))
        assertTrue("only Delete is danger-marked", rows[4].getBoolean("d"))
        assertTrue("Move row carries no destructive sub", rows[3].getString("s").isEmpty())
    }

    @Test fun dispatchedMoveKeyMovesAndDeleteKeyDeletes() {
        BookmarkStore.put(pr, "readlater", listOf(Bookmarks.Entry("", FIX, "")))
        assertTrue(InternalDocs.actSecure(c, InternalPages.Page.READ_LATER, "rl.move.0", ""))
        assertTrue(Bookmarks.decode(pr.getString("readlater", null)).isEmpty())
        assertEquals(listOf(FIX), Bookmarks.decode(pr.getString("bookmarks", null)).map { it.url })
        BookmarkStore.put(pr, "readlater", listOf(Bookmarks.Entry("", FIX, "")))
        assertTrue(InternalDocs.actSecure(c, InternalPages.Page.READ_LATER, "rl.rm.0", ""))
        assertTrue(Bookmarks.decode(pr.getString("readlater", null)).isEmpty())
        assertEquals("rl.rm never touches bookmarks", listOf(FIX), Bookmarks.decode(pr.getString("bookmarks", null)).map { it.url })
    }

    @Test fun deleteKeyCannotProduceMoveShapeAndMoveKeyCannotProduceDeleteShape() {
        BookmarkStore.put(pr, "readlater", listOf(Bookmarks.Entry("", FIX, "")))
        assertTrue(InternalDocs.actSecure(c, InternalPages.Page.READ_LATER, "rl.rm.0", ""))
        assertTrue(Bookmarks.decode(pr.getString("readlater", null)).isEmpty())
        assertTrue("after rl.rm the entry is in NEITHER store (run54 end state)", Bookmarks.decode(pr.getString("bookmarks", null)).isEmpty())
        BookmarkStore.put(pr, "readlater", listOf(Bookmarks.Entry("", FIX, "")))
        assertTrue(InternalDocs.actSecure(c, InternalPages.Page.READ_LATER, "rl.move.0", ""))
        assertTrue("after rl.move the entry survives in bookmarks", Bookmarks.decode(pr.getString("bookmarks", null)).isNotEmpty())
    }

    @Test fun actGeoRendersFixedNumbersOnly() {
        val b = org.json.JSONObject().put("g", org.json.JSONArray(listOf(32, 534, 736, 636, 384, 585, 768, 924, 0, 1)))
        assertEquals(" geo=32,534,736,636 ev=384,585 vp=768,924,0 sr=1", BridgeGate.actGeo(b))
    }

    @Test fun actGeoAbsentOrMalformedIsEmpty() {
        assertEquals("", BridgeGate.actGeo(org.json.JSONObject()))
        assertEquals("", BridgeGate.actGeo(org.json.JSONObject().put("g", org.json.JSONArray(listOf(1, 2, 3)))))
        assertEquals("", BridgeGate.actGeo(org.json.JSONObject().put("g", "not-an-array")))
        assertEquals("", BridgeGate.actGeo(org.json.JSONObject().put("g", org.json.JSONArray(listOf(32, 534, 736, 636, 384, 585, 768, 924, 0, 1, 11)))))
        assertEquals("", BridgeGate.actGeo(org.json.JSONObject().put("g", org.json.JSONArray(listOf(32, 534, 736, 636, 384, 585, 768, 924, 0, 2)))))
        assertEquals("", BridgeGate.actGeo(org.json.JSONObject().put("g", org.json.JSONArray(listOf(32, 534, 736, 636, 384, 585, 0, 924, 0, 1)))))
        assertEquals("", BridgeGate.actGeo(org.json.JSONObject().put("g", org.json.JSONArray(listOf(32, 534, 736, 636, 384, 585, 99999, 924, 0, 1)))))
        assertEquals("", BridgeGate.actGeo(org.json.JSONObject().put("g", org.json.JSONArray(listOf(2000000, 534, 736, 636, 384, 585, 768, 924, 0, 1)))))
        assertEquals("", BridgeGate.actGeo(org.json.JSONObject().put("g", org.json.JSONArray(listOf(32, 534, 736, 636, "x", 585, 768, 924, 0, 1)))))
    }

    @Test fun actMessageWithGeometryStillParses() {
        val raw = org.json.JSONObject().put("tok", "t").put("k", "doc").put("op", "act")
            .put("b", org.json.JSONObject().put("p", "read_later").put("q", "rl.rm.0").put("v", "").put("g", org.json.JSONArray(listOf(32, 890, 736, 992, 384, 941, 768, 924, 0, 1))))
        val m = BridgeGate.parse(raw, "t")
        assertTrue(m is BridgeGate.Msg.Ok)
        assertEquals("act.rl.rm", BridgeGate.actClass((m as BridgeGate.Msg.Ok).op, m.body))
        assertEquals(" geo=32,890,736,992 ev=384,941 vp=768,924,0 sr=1", BridgeGate.actGeo(m.body))
    }

    @Test fun docDbgCapabilityExactlyTracksTestBuild() {
        val d = InternalDoc.Doc("read_later", "tiwari://read-later", "Read later", false, emptyList())
        val j = InternalDoc.json(d)
        assertEquals("dbg capability is present iff Cfg.TEST_BUILD (absent in production)", Cfg.TEST_BUILD, j.has("dbg"))
        if (j.has("dbg")) assertEquals(1, j.optInt("dbg", 0))
    }
}
