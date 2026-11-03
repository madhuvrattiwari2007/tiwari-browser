package com.tiwari.browser
import org.junit.Assert.*
import org.junit.Test
class ShareIntakeTest {
    private fun p(s: String?) = ShareIntake.parse(s)
    @Test fun httpsOpens() { assertEquals(ShareIntake.Result.Open("https://example.com/a?b=1"), p("  https://example.com/a?b=1\n")) }
    @Test fun httpOpens() { assertEquals(ShareIntake.Result.Open("http://example.com"), p("http://example.com")) }
    @Test fun dangerousSchemesRefused() {
        for (s in listOf("javascript:alert(1)", "data:text/html,<b>x</b>", "file:///sdcard/a", "content://x/y", "intent://x#Intent;end", "tiwari://notes", "about:config", "ftp://x.com/a", "https://", "http://"))
            assertEquals(s, ShareIntake.Result.Refuse, p(s))
    }
    @Test fun blankAndNullRefused() { assertEquals(ShareIntake.Result.Refuse, p(null)); assertEquals(ShareIntake.Result.Refuse, p(" \n\t ")) }
    @Test fun plainWordsSearch() { assertEquals(ShareIntake.Result.Search("best pizza near me"), p("best  pizza\nnear me ")) }
    @Test fun multiwordWithSchemeTextIsOnlyASearch() { assertEquals(ShareIntake.Result.Search("javascript:alert(1) hello"), p("javascript:alert(1) hello")) }
    @Test fun longQueryIsRefusedNotCut() { assertEquals(ShareIntake.Result.TooLong, p("a ".repeat(500))); assertEquals(ShareIntake.Result.Search("a ".repeat(149).trim()), p("a ".repeat(149))) }
    @Test fun tooLongUrlRefused() { assertEquals(ShareIntake.Result.TooLong, p("https://example.com/" + "a".repeat(2100))) }
    @Test fun controlCharsInTokenRefusedAsUrlButSearched() { assertTrue(p("https://exa\u0000mple.com") is ShareIntake.Result.Search) }
    @Test fun searchUrlEncodesText() { val u = Engines.url(null, null, "a&b=c d"); assertFalse(u.contains("a&b=c d")) }
}
