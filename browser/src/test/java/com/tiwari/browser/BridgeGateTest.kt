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
}
