package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.mozilla.geckoview.GeckoSession

class TextLinkTest {
    private val P = GeckoSession.SelectionActionDelegate.FLAG_IS_PASSWORD
    private val E = GeckoSession.SelectionActionDelegate.FLAG_IS_EDITABLE
    private val C = GeckoSession.SelectionActionDelegate.FLAG_IS_COLLAPSED
    private fun link(t: String?, f: Int, u: String?) = (TextLink.plan(t, f, u) as? TextLink.Plan.Link)?.url

    @Test fun buildsFragmentAndEncodesSyntaxCharacters() {
        assertEquals("https://a.org/p#:~:text=hello%20world", link("hello world", 0, "https://a.org/p"))
        assertEquals("https://a.org/p#:~:text=a%2Db%2Cc%26d", link("a-b,c&d", 0, "https://a.org/p"))
        assertEquals("https://a.org/#:~:text=%E0%A4%A8%E0%A4%AE", link("नम", 0, "https://a.org/"))
    }
    @Test fun keepsQueryAndExistingFragmentAndReplacesOldDirective() {
        assertEquals("https://a.org/p?q=1#:~:text=hi%20x", link("hi x", 0, "https://a.org/p?q=1"))
        assertEquals("https://a.org/p#sec:~:text=hi%20x", link("hi x", 0, "https://a.org/p#sec"))
        assertEquals("https://a.org/p#sec:~:text=hi%20x", link("hi x", 0, "https://a.org/p#sec:~:text=old"))
        assertEquals("https://a.org/p#:~:text=hi%20x", link("hi x", 0, "https://a.org/p#:~:text=old"))
    }
    @Test fun queryOrPathWithDirectiveCharsIsNeverCut() {
        assertEquals("https://a.org/p?x=:~:y&z=1#:~:text=hi%20x", link("hi x", 0, "https://a.org/p?x=:~:y&z=1"))
        assertEquals("https://a.org/a:~:b/c#f:~:text=hi%20x", link("hi x", 0, "https://a.org/a:~:b/c#f:~:text=old"))
        assertEquals("https://a.org/p?x=:~:y#f:~:text=hi%20x", link("hi x", 0, "https://a.org/p?x=:~:y#f"))
        assertEquals("https://a.org/p#:~:text=hi%20x", TextLink.stripDirective("https://a.org/p#:~:text=old").let { link("hi x", 0, it) })
    }
    @Test fun collapsesSpacesAndHidesWhenNotSafe() {
        assertEquals("https://a.org/#:~:text=a%20b", link("  a \t  b ", 0, "https://a.org/"))
        assertNull(link("one\ntwo", 0, "https://a.org/"))
        assertNull(link("a", 0, "https://a.org/"))
        assertNull(link("x".repeat(201), 0, "https://a.org/"))
        assertNotNull(link("x".repeat(200), 0, "https://a.org/"))
        assertNull(link("hello", P, "https://a.org/")); assertNull(link("hello", E, "https://a.org/")); assertNull(link("hello", C, "https://a.org/"))
        assertNull(link(null, 0, "https://a.org/")); assertNull(link("hello", 0, null))
        assertNull(link("hello", 0, "tiwari://notes")); assertNull(link("hello", 0, "about:blank")); assertNull(link("hello", 0, "file:///x"))
    }
}
