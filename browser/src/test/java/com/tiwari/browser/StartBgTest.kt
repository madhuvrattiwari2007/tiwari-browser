package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class StartBgTest {
    @Test fun defaultsToNoneAndClamps() {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        assertEquals(0, Cfg.startBg(c)); Cfg.setStartBg(c, 3); assertEquals(3, Cfg.startBg(c))
        Cfg.setStartBg(c, 99); assertEquals(4, Cfg.startBg(c)); Cfg.setStartBg(c, -2); assertEquals(0, Cfg.startBg(c))
    }
    @Test fun pageHasLightAndDarkRulesForEachPreset() {
        val h = File("src/main/assets/home.html").readText()
        for (n in 1..4) { assertTrue(h.contains("html.b$n body,")); assertTrue(h.contains("html.b$n body.d,")) }
        assertTrue(h.contains("bg=([1-4])"))
        assertFalse("dead selector", h.contains("body.d body.d"))
        assertTrue(h.contains("\nbody.d .strip{"))
        assertFalse(File("src/main/assets/home_old.html").readText().contains("bg=("))   // classic style unchanged
    }
    @Test fun stringsExistInAllLanguages() {
        for (d in File("src/main/res").listFiles()!!.filter { it.name.startsWith("values") && File(it, "strings_ui.xml").exists() && it.name != "values-night" })
            for (k in listOf("s_start_bg", "s_start_bg_note", "s_bg_default", "s_bg_sunset", "s_bg_ocean", "s_bg_forest", "s_bg_graphite")) assertTrue("${d.name} $k", File(d, "strings_ui.xml").readText().contains("name=\"$k\""))
    }
}
