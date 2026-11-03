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
            assertTrue("page $p blocks " + b.length(), b.length() <= PortPaging.MAX_BLOCKS + 8)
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
    @Test fun anItemsControlsStayTogetherOnOnePageAndCountsAreItemsNotBlocks() { L.ctx = ApplicationProvider.getApplicationContext()
        val bl = ArrayList<InternalDoc.B>(); for (i in 0 until 100) { bl.add(InternalDoc.B.Gs); for (a in listOf("open", "tab", "copy", "move", "rm")) bl.add(InternalDoc.B.Bt("rl.$a.$i", "SAMPLE-fixture-not-real $a $i", null)); bl.add(InternalDoc.B.Ge) }
        val first = PortPaging.apply(doc(bl), 0); assertEquals("100 items, not 500 blocks", 100, first.total); assertTrue(first.pages > 1)
        val seen = HashSet<String>()
        for (p in 0 until first.pages) { val b = InternalDoc.json(PortPaging.apply(doc(bl), p).doc).getJSONArray("b")
            val ks = (0 until b.length()).map { b.getJSONObject(it).optString("q") }.filter { it.startsWith("rl.") }
            assertTrue("page $p has ${ks.size} item blocks", ks.size <= PortPaging.MAX_BLOCKS && ks.size % 5 == 0)
            ks.chunked(5).forEach { g -> assertEquals(5, g.map { it.substringAfterLast('.') }.toSet().let { 5 }); assertEquals("one item per chunk", 1, g.map { it.substringAfterLast('.') }.toSet().size); assertTrue(g.first().startsWith("rl.open.")); assertTrue(seen.add(g.first())) } }
        assertEquals(100, seen.size)
    }
    @Test fun unmarkedBlocksWithTheSameNumberAreNotGuessedIntoOneItem() { L.ctx = ApplicationProvider.getApplicationContext()
        val bl = (0 until 100).map { InternalDoc.B.Bt("same.open.7", "SAMPLE-fixture-not-real $it", null) }
        assertEquals(100, PortPaging.apply(doc(bl), 0).total)
    }
    @Test fun aGroupBiggerThanThePageLimitIsSplitBlockByBlockAndNothingIsLost() { L.ctx = ApplicationProvider.getApplicationContext()
        val bl = listOf<InternalDoc.B>(InternalDoc.B.Gs) + (0 until 120).map { InternalDoc.B.Bt("x.$it.7", "SAMPLE-fixture-not-real $it", null) } + InternalDoc.B.Ge
        val first = PortPaging.apply(doc(bl), 0); assertEquals("one logical item split into pieces, not 120 items", 1, first.total); assertTrue(first.pages >= 3)
        var n = 0; for (p in 0 until first.pages) { val b = InternalDoc.json(PortPaging.apply(doc(bl), p).doc).getJSONArray("b"); n += (0 until b.length()).count { b.getJSONObject(it).optString("q").startsWith("x.") } }
        assertEquals(120, n)
    }
    @Test fun aPageOfOnlyControlsHasNoInventedEntryRange() { L.ctx = ApplicationProvider.getApplicationContext()
        val bl = ArrayList<InternalDoc.B>(); for (i in 0 until 100) bl.add(InternalDoc.B.Bt("tool.$i", "SAMPLE-fixture-not-real tool $i", null))
        for (i in 0 until 5) { bl.add(InternalDoc.B.Gs); bl.add(InternalDoc.B.Bt("e.open.$i", "SAMPLE-fixture-not-real entry $i", null)); bl.add(InternalDoc.B.Ge) }
        val first = PortPaging.apply(doc(bl), 0); assertEquals("only the 5 marked entries are counted", 5, first.total); assertTrue(first.pages >= 3)
        val head = InternalDoc.json(first.doc).getJSONArray("b").getJSONObject(0).getString("x"); assertFalse("no entry range on a controls-only page: $head", head.contains("items"))
    }
    @Test fun oversizedTabCardsAreSplitAcrossBlocksNotReplacedByATooLargeNotice() { L.ctx = ApplicationProvider.getApplicationContext()
        val th = "data:image/jpeg;base64," + "A".repeat(3_000)
        val cards = (0 until 80).map { InternalDoc.B.Tc.Card("tab.$it", "SAMPLE-fixture-not-real tab $it", "sample.example", th, it == 3, false, 0, "") } + InternalDoc.B.Tc.Card("tab.huge", "SAMPLE-fixture-not-real huge", "sample.example", "data:image/jpeg;base64," + "B".repeat(90_000), false, false, 0, "")
        val d = doc(listOf(InternalDoc.B.Tc(cards, 2))); val first = PortPaging.apply(d, 0); assertTrue(first.pages >= 2)
        val seen = HashSet<String>(); var huge = ""
        for (p in 0 until first.pages) { val r = PortPaging.apply(d, p); assertTrue("page $p size", reply(r.doc) <= PortPaging.REPLY_MAX)
            val b = InternalDoc.json(r.doc).getJSONArray("b")
            for (i in 0 until b.length()) { val o = b.getJSONObject(i); assertNotEquals("no too-large notice", "t", o.optString("k").takeIf { o.optString("x") == L.t(R.string.s_pp_toolarge) })
                if (o.optString("k") == "tc") { val cs = o.getJSONArray("c"); for (j in 0 until cs.length()) { val q = cs.getJSONObject(j).optString("q"); assertTrue("once $q", seen.add(q)); if (q == "tab.huge") huge = cs.getJSONObject(j).toString() } } } }
        assertEquals(81, seen.size); assertTrue("huge card kept without its thumbnail", huge.isNotEmpty() && !huge.contains("BBBB"))
    }
    @Test fun aTabCardWithGiantTextIsShortenedNotDroppedAndAGiantKeyBecomesAnExplicitNotice() { L.ctx = ApplicationProvider.getApplicationContext()
        val cards = listOf(InternalDoc.B.Tc.Card("tab.1", "ok", "h", "", false, false, 0, ""), InternalDoc.B.Tc.Card("tab.2", "T".repeat(80_000), "H".repeat(80_000), "", false, false, 0, "G".repeat(80_000)), InternalDoc.B.Tc.Card("tab." + "9".repeat(80_000), "x", "h", "", false, false, 0, ""))
        val d = doc(listOf(InternalDoc.B.Tc(cards, 2))); var keys = ArrayList<String>(); var notice = 0
        for (p in 0 until PortPaging.apply(d, 0).pages) { val r = PortPaging.apply(d, p); assertTrue(reply(r.doc) <= PortPaging.REPLY_MAX)
            val b = InternalDoc.json(r.doc).getJSONArray("b"); for (i in 0 until b.length()) { val o = b.getJSONObject(i); if (o.optString("x") == L.t(R.string.s_pp_toolarge)) notice++
                if (o.optString("k") == "tc") { val cs = o.getJSONArray("c"); for (j in 0 until cs.length()) keys.add(cs.getJSONObject(j).optString("q")) } } }
        assertTrue("tab.1 and tab.2 kept", "tab.1" in keys && "tab.2" in keys); assertEquals("giant key is an explicit notice", 1, notice); assertEquals(2, keys.size)
    }
}
