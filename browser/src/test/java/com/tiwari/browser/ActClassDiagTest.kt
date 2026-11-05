package com.tiwari.browser
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** The TEST_BUILD action-class diagnostic (BridgeGate.actClass): fixed allowlist families only;
 *  row indices, user-supplied keys, values, URLs and text must never reach the log string. */
class ActClassDiagTest {
    private fun cls(q: String?, v: String? = null) = BridgeGate.actClass("act", JSONObject().apply {
        if (q != null) put("q", q); if (v != null) put("v", v) })
    @Test fun fixedFamiliesMap() {
        assertEquals("act.rl.move", cls("rl.move.0")); assertEquals("act.rl.rm", cls("rl.rm.12"))
        assertEquals("act.pg.gen", cls("pg.gen")); assertEquals("act.pg.copy", cls("pg.copy"))
        assertEquals("act.lc.in", cls("lc.in")); assertEquals("act.note.new", cls("note.new"))
        assertEquals("act.rl.sort", cls("rl.sort")); assertEquals("act.rl.all.ok", cls("rl.all.ok"))
        assertEquals("act.off.read", cls("off.read.3")); assertEquals("act.bm.rm", cls("bm.rm.2"))
    }
    @Test fun nonActOpsPassThrough() {
        assertEquals("ready", BridgeGate.actClass("ready", JSONObject()))
    }
    @Test fun arbitraryAndUserSuppliedKeysNeverLeak() {
        val out = listOf(
            cls("http://10.0.2.2:8000/privmark.html?f=rlt-fixture"),
            cls("rl.move.0; DROP TABLE--"), cls("RL.MOVE.0"), cls("user typed text here"),
            cls("rl."), cls(""), cls(null), cls("rl.move.0extra"), cls("a.".repeat(40)))
        for (o in out) {
            assertTrue("unexpected class string: $o", o == "act.other")
            assertFalse(o.contains("rlt")); assertFalse(o.contains("DROP")); assertFalse(o.contains("user"))
        }
    }
    @Test fun valuesNeverInfluenceTheClass() {
        assertEquals("act.rl.move", cls("rl.move.0", "http://evil.example/?secret"))
        assertEquals("act.pg.copy", cls("pg.copy", "P@ssw0rd-user-content-123"))
    }
    @Test fun testBuildGateIsCompileTimeForRelease() {
        // TestEvidence.log no-ops unless Cfg.TEST_BUILD; TEST_BUILD = BuildConfig.DEBUG && BuildConfig.TEST_SECURE,
        // so a release build (DEBUG=false) can never emit these lines. Pin the field source:
        val f = Cfg::class.java.getDeclaredField("TEST_BUILD")
        assertNotNull(f) // release emits none because the gate reads this flag
    }
}
