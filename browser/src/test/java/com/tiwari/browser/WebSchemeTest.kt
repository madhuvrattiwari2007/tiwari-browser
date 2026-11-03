package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class WebSchemeTest {
    @Test fun mapsToEngineValues() { assertEquals(-1, WebScheme.engineValue("system")); assertEquals(0, WebScheme.engineValue("light")); assertEquals(1, WebScheme.engineValue("dark")) }
    @Test fun unknownOrMissingFollowsPhone() { assertEquals(-1, WebScheme.engineValue(null)); assertEquals(-1, WebScheme.engineValue("auto")); assertEquals("system", WebScheme.valid("")) }
    @Test fun engineConstantsMatchPinnedApi() {
        assertEquals(org.mozilla.geckoview.GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM, WebScheme.engineValue("system"))
        assertEquals(org.mozilla.geckoview.GeckoRuntimeSettings.COLOR_SCHEME_LIGHT, WebScheme.engineValue("light"))
        assertEquals(org.mozilla.geckoview.GeckoRuntimeSettings.COLOR_SCHEME_DARK, WebScheme.engineValue("dark"))
    }
}
