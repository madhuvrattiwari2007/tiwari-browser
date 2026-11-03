package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class EnginesTest {
    @Test fun defaultIsGoogle() { assertEquals("https://www.google.com/search?q=a+b%26c", Engines.url(null, null, "a b&c")) }
    @Test fun allBuiltInsHaveOnePlaceholderAndHttps() { for (e in Engines.list) { assertTrue(e.id, e.template.startsWith("https://")); assertEquals(e.id, 2, e.template.split("%s").size) } }
    @Test fun encodesQueryInEveryEngine() { for (e in Engines.list) assertTrue(Engines.url(e.id, null, "x y#z").contains("x+y%23z")) }
    @Test fun customValidation() {
        assertTrue(Engines.validCustom("https://search.example.com/?q=%s"))
        assertFalse(Engines.validCustom("http://search.example.com/?q=%s"))
        assertFalse(Engines.validCustom("https://example.com/?q="))
        assertFalse(Engines.validCustom("https://example.com/?q=%s&r=%s"))
        assertFalse(Engines.validCustom("https://localhost/?q=%s"))
        assertFalse(Engines.validCustom("javascript:alert(1)//%s"))
        assertFalse(Engines.validCustom("https:///?q=%s"))
    }
    @Test fun invalidCustomFallsBackToGoogle() { assertEquals(Engines.list[0].template, Engines.template("custom", "http://bad/%s")) }
    @Test fun customUsed() { assertEquals("https://s.example.org/find?w=hi", Engines.url("custom", "https://s.example.org/find?w=%s", "hi")) }
}
