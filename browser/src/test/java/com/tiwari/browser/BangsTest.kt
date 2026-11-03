package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class BangsTest {
    @Test fun knownKey() { assertEquals("https://www.youtube.com/results?search_query=lofi+music", Bangs.resolve("!yt lofi music")) }
    @Test fun caseAndSpaces() { assertEquals("https://en.wikipedia.org/w/index.php?search=a%26b", Bangs.resolve("  !W a&b ")) }
    @Test fun unknownKeyIsNormalSearch() { assertNull(Bangs.resolve("!zzz hello")) }
    @Test fun noQueryIsNormal() { assertNull(Bangs.resolve("!yt")); assertNull(Bangs.resolve("!yt   ")) }
    @Test fun plainTextIsNormal() { assertNull(Bangs.resolve("yt hello")); assertNull(Bangs.resolve("hello !yt")) }
    @Test fun allTemplatesAreHttpsWithOnePlaceholder() { for (b in Bangs.list) { assertTrue(b.key, b.template.startsWith("https://")); assertEquals(b.key, 2, b.template.split("%s").size) } }
    @Test fun keysAreUnique() { assertEquals(Bangs.list.size, Bangs.list.map { it.key }.toSet().size) }
}
