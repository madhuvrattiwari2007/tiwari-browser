package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.mozilla.geckoview.GeckoSession.SelectionActionDelegate as SAD

class SelSearchTest {
    private fun p(t: String?, f: Int = 0) = SelSearch.plan(t, f)
    @Test fun normalTextGoes() { assertEquals(SelSearch.Plan.Go("hello world"), p("  hello \n  world ")) }
    @Test fun addressLikeTextIsStillPlainSearch() { assertEquals(SelSearch.Plan.Go("javascript:alert(1)"), p("javascript:alert(1)")); assertEquals(SelSearch.Plan.Go("https://e.org"), p("https://e.org")) }
    @Test fun bangIsNotInterpreted() { assertEquals(SelSearch.Plan.Go("!g cats"), p("!g cats")) }
    @Test fun hiddenCases() {
        assertTrue(p(null) is SelSearch.Plan.Hidden); assertTrue(p("   ") is SelSearch.Plan.Hidden)
        for (f in listOf(SAD.FLAG_IS_PASSWORD, SAD.FLAG_IS_EDITABLE, SAD.FLAG_IS_COLLAPSED, SAD.FLAG_IS_EDITABLE or SAD.FLAG_IS_PASSWORD)) assertTrue(f.toString(), p("secret", f) is SelSearch.Plan.Hidden)
    }
    @Test fun tooLongIsRefusedWholeNotCut() {
        assertEquals(SelSearch.Plan.Go("a".repeat(300)), p("a".repeat(300))); assertEquals(SelSearch.Plan.TooLong, p("a".repeat(301)))
    }
}
