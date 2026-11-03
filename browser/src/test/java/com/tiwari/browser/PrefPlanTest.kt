package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class PrefPlanTest {
    @Test fun defaultsClearEverything() {
        val p = Cfg.prefPlan(false, false, 0)
        assertTrue(p.all { it.value == null })
    }
    @Test fun preloadOffSetsMozillaNetworkPredictionPrefs() {
        val m = Cfg.prefPlan(true, false, 0).filter { it.group == "preload" }.associate { it.name to it.value }
        assertEquals(false, m["network.prefetch-next"])
        assertEquals(true, m["network.dns.disablePrefetch"])
        assertEquals(0, m["network.http.speculative-parallel-limit"])
        assertTrue(Cfg.prefPlan(true, false, 0).filter { it.group != "preload" }.all { it.value == null })
    }
    @Test fun jitOffDisablesJitPrefsOnly() {
        val j = Cfg.prefPlan(false, true, 0).filter { it.group == "jit" }
        assertEquals(setOf("javascript.options.baselinejit", "javascript.options.ion", "javascript.options.native_regexp"), j.map { it.name }.toSet())
        assertTrue(j.all { it.value == false })
    }
    @Test fun dnsProviderSetsTrrFirstWithFallbackAndUri() {
        val m = Cfg.prefPlan(false, false, 2).filter { it.group == "dns" }.associate { it.name to it.value }
        assertEquals(2, m["network.trr.mode"])
        assertEquals("https://dns.google/dns-query", m["network.trr.uri"])
        assertTrue(Cfg.dnsProviders.all { it.second.startsWith("https://") })
    }
    @Test fun imagesNeverChosenSendsNothing() { assertTrue(Cfg.prefPlan(false, false, 0).none { it.group == "images" }); assertTrue(Cfg.prefPlan(true, true, 1, null).none { it.name == "permissions.default.image" }) }
    @Test fun imagesOnSetsDenyAndOffClearsOurValue() {
        val on = Cfg.prefPlan(false, false, 0, true).single { it.group == "images" }; assertEquals("permissions.default.image", on.name); assertEquals(2, on.value)
        val off = Cfg.prefPlan(false, false, 0, false).single { it.group == "images" }; assertNull(off.value)
        assertTrue(Cfg.prefPlan(false, false, 0, true).filter { it.group != "images" }.all { it.value == null })   // nothing else is touched
    }
}
