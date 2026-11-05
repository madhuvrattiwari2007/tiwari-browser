package com.tiwari.browser

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BridgeGateTest {
    private val base = "moz-extension://abc/page.html"
    private fun s(n: String = BridgeGate.PORT, id: String? = BridgeGate.EXT_ID, env: Boolean = true, u: String? = base, cur: Boolean = true) = BridgeGate.Sender(n, id, env, u, cur)
    @Test fun acceptsOnlyOurPageInCurrentTab() {
        assertTrue(BridgeGate.acceptPort(s(), base))
        assertTrue(BridgeGate.acceptPort(s(u = "$base#x"), base))
        assertFalse(BridgeGate.acceptPort(s(id = "avatar@tiwari.local"), base))
        assertFalse(BridgeGate.acceptPort(s(id = null), base))
        assertFalse(BridgeGate.acceptPort(s(env = false), base))
        assertFalse(BridgeGate.acceptPort(s(cur = false), base))
        assertFalse(BridgeGate.acceptPort(s(n = "x"), base))
        assertFalse(BridgeGate.acceptPort(s(u = "https://evil.example/"), base))
        assertFalse(BridgeGate.acceptPort(s(u = base + "x.evil"), base))
        assertFalse(BridgeGate.acceptPort(s(u = null), base))
        assertFalse(BridgeGate.acceptPort(s(), "https://evil.example/page.html"))
    }
    @Test fun parseGatesTokenKindOpSizeAndShape() {
        val t = BridgeGate.newToken(); assertEquals(48, t.length); assertNotEquals(t, BridgeGate.newToken())
        fun m(tok: String = t, k: Any = "notes", op: Any = "save", b: Any? = JSONObject()) = JSONObject().put("tok", tok).put("k", k).put("op", op).apply { if (b != null) put("b", b) }
        assertTrue(BridgeGate.parse(m(), t) is BridgeGate.Msg.Ok)
        assertTrue(BridgeGate.parse(m(b = null), t) is BridgeGate.Msg.Ok)
        assertTrue(BridgeGate.parse(m(tok = "no"), t) === BridgeGate.Msg.Bad)
        assertTrue(BridgeGate.parse(m(), "") === BridgeGate.Msg.Bad)
        assertTrue(BridgeGate.parse(m(k = "history"), t) === BridgeGate.Msg.Bad)
        assertTrue(BridgeGate.parse(m(op = "Save;x"), t) === BridgeGate.Msg.Bad)
        assertTrue(BridgeGate.parse(m(b = "str"), t) === BridgeGate.Msg.Bad)
        assertTrue(BridgeGate.parse(m(k = 5), t) === BridgeGate.Msg.Bad)
        assertTrue(BridgeGate.parse("text", t) === BridgeGate.Msg.Bad)
        assertTrue(BridgeGate.parse(null, t) === BridgeGate.Msg.Bad)
        assertTrue(BridgeGate.parse(m(b = JSONObject().put("x", "a".repeat(70_000))), t) === BridgeGate.Msg.Bad)
        val big = BridgeGate.parse(m(b = JSONObject().put("x", "é".repeat(20_000))), t); assertTrue(big is BridgeGate.Msg.Ok)
    }
    @Test fun aReplyOverTheBudgetIsReplacedByAPlainErrorNeverCut() {
        val ok = JSONObject().put("c", "doc").put("x", "a".repeat(PortPaging.REPLY_MAX - 200)).put("tok", "t")
        assertFalse(BridgeGate.overBudget(ok)); assertSame(ok, BridgeGate.guardReply(ok))
        val big = JSONObject().put("c", "doc").put("x", "a".repeat(PortPaging.REPLY_MAX)).put("tok", "t")
        assertTrue(BridgeGate.overBudget(big)); val g = BridgeGate.guardReply(big)
        assertEquals("err", g.getString("c")); assertEquals(1, g.length()); assertFalse(g.toString().contains("aaaa"))
        val mb = JSONObject().put("x", "\u00e9".repeat(PortPaging.REPLY_MAX / 2 + 1)); assertTrue("bytes not chars", BridgeGate.overBudget(mb))
    }
    @Test fun theBudgetBoundaryIsExactForAsciiAndMultibyte() {
        fun bytes(o: JSONObject) = o.toString().toByteArray(Charsets.UTF_8).size
        fun mk(n: Int): JSONObject { val base = bytes(JSONObject().put("x", "")); return JSONObject().put("x", "a".repeat(n - base)) }
        val atMax = mk(PortPaging.REPLY_MAX); assertEquals(PortPaging.REPLY_MAX, bytes(atMax)); assertFalse(BridgeGate.overBudget(atMax)); assertSame(atMax, BridgeGate.guardReply(atMax))
        val over = mk(PortPaging.REPLY_MAX + 1); assertTrue(BridgeGate.overBudget(over)); assertEquals("err", BridgeGate.guardReply(over).getString("c"))
        // multibyte: a 2-byte character swapped for two ASCII bytes keeps the size; one more byte tips it over
        val m = JSONObject().put("x", "a".repeat((PortPaging.REPLY_MAX - bytes(JSONObject().put("x", ""))) - 2) + "\u00e9"); assertEquals(PortPaging.REPLY_MAX, bytes(m)); assertFalse(BridgeGate.overBudget(m))
        val m2 = JSONObject().put("x", "a".repeat((PortPaging.REPLY_MAX - bytes(JSONObject().put("x", ""))) - 1) + "\u00e9"); assertEquals(PortPaging.REPLY_MAX + 1, bytes(m2)); val g = BridgeGate.guardReply(m2)
        assertTrue(BridgeGate.overBudget(m2)); assertEquals(setOf("c"), g.keys().asSequence().toSet()); assertFalse(g.toString().contains("\u00e9"))
    }
}
