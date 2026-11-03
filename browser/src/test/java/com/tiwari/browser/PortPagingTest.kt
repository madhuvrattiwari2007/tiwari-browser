package com.tiwari.browser

import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class PortPagingTest {
    private fun doc(blocks: List<InternalDoc.B>) = InternalDoc.Doc("history", "tiwari://history", "Title", false, blocks)
    private fun reply(d: InternalDoc.Doc) = PortPaging.bytes(InternalDoc.json(d).toString()) + 120
    @Test fun smallDocIsUntouched() { L.ctx = ApplicationProvider.getApplicationContext()
        val r = PortPaging.apply(doc(listOf(InternalDoc.B.T("a"), InternalDoc.B.Row("x", "y", null))), 0); assertEquals(1, r.pages); assertEquals(2, r.doc.blocks.size) }
    @Test fun longHindiListIsPagedUnderTheByteBudgetWithCountsAndNavigation() { L.ctx = ApplicationProvider.getApplicationContext()
        val rows = (1..900).map { InternalDoc.B.Row("SAMPLE-fixture-not-real शीर्षक संख्या $it " + "लम्बा".repeat(30), "https://sample.example/" + "पथ".repeat(40) + "/$it", null) }
        val first = PortPaging.apply(doc(rows), 0); assertTrue(first.pages > 3); assertEquals(900, first.total)
        var seen = 0
        for (p in 0 until first.pages) { val r = PortPaging.apply(doc(rows), p)
            assertTrue("page $p size " + reply(r.doc), reply(r.doc) <= PortPaging.REPLY_MAX)
            JSONObject(InternalDoc.json(r.doc).toString())   // parses: never partial JSON
            val b = InternalDoc.json(r.doc).getJSONArray("b"); val keys = (0 until b.length()).map { b.getJSONObject(it).optString("q") }
            assertEquals(p > 0, PortPaging.PREV in keys); assertEquals(p < first.pages - 1, PortPaging.NEXT in keys)
            seen += (0 until b.length()).count { b.getJSONObject(it).optString("k") == "r" } }
        assertEquals("every row on exactly one page", 900, seen)
        assertEquals("out-of-range page is clamped", first.pages - 1, PortPaging.apply(doc(rows), 999).page)
    }
    @Test fun aLongTextBlockIsSplitAtWholeCharactersAndNeverCut() { L.ctx = ApplicationProvider.getApplicationContext()
        val txt = "😀हिन्दी".repeat(30000)   // surrogate pairs + combining marks
        val pieces = PortPaging.chunks(txt, 5000); assertEquals(txt, pieces.joinToString("")); assertTrue(pieces.all { PortPaging.bytes(it) <= 5000 })
        assertTrue(pieces.all { !Character.isLowSurrogate(it.first()) && !Character.isHighSurrogate(it.last()) })
        val r = PortPaging.apply(doc(listOf(InternalDoc.B.Pre("t", txt))), 0)
        assertTrue(r.pages > 1); assertEquals(txt, (0 until r.pages).joinToString("") { p -> val b = InternalDoc.json(PortPaging.apply(doc(listOf(InternalDoc.B.Pre("t", txt))), p).doc).getJSONArray("b"); (0 until b.length()).map { b.getJSONObject(it) }.filter { it.optString("k") == "p" }.joinToString("") { it.getString("y") } })
        assertTrue(reply(r.doc) <= PortPaging.REPLY_MAX) }
    @Test fun anUnsplittableBlockThatCannotFitBecomesAnExplicitNotice() { L.ctx = ApplicationProvider.getApplicationContext()
        val r = PortPaging.apply(doc(listOf(InternalDoc.B.QrImg("data:image/svg+xml;base64," + "A".repeat(80000), "alt"))), 0)
        val s = InternalDoc.json(r.doc).toString(); assertFalse(s.contains("AAAAAAAA")); assertTrue(s.contains(L.t(R.string.s_pp_toolarge))); assertTrue(reply(r.doc) <= PortPaging.REPLY_MAX) }
    @Test fun inboundLimitCountsUtf8BytesNotCharacters() {
        val tok = "t".repeat(48); val big = "ह".repeat(22000)   // 22,000 chars = 66,000 bytes
        assertTrue(BridgeGate.parse(JSONObject().put("tok", tok).put("k", "doc").put("op", "act").put("b", JSONObject().put("v", big)), tok) is BridgeGate.Msg.Bad)
        assertTrue(BridgeGate.parse(JSONObject().put("tok", tok).put("k", "doc").put("op", "act").put("b", JSONObject().put("v", "ह".repeat(100))), tok) is BridgeGate.Msg.Ok) }
    @Test fun qrAtTheLinkLimitFitsOneReply() { L.ctx = ApplicationProvider.getApplicationContext()
        val link = "https://e.example/" + "a".repeat(640); val svg = Qr.svgDataUri(link)
        assertNotNull(svg); val r = PortPaging.apply(doc(listOf(InternalDoc.B.QrImg(svg!!, "alt"), InternalDoc.B.T(link))), 0)
        assertEquals(1, r.pages); assertTrue(InternalDoc.json(r.doc).toString().contains("data:image")); assertTrue(reply(r.doc) <= PortPaging.REPLY_MAX) }
}
