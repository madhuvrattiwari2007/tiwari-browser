package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class TabSearchTest {
    @Test fun emptyQueryMatchesAll() = assertTrue(TabTools.tabMatches("x", "https://a/", false, ""))
    @Test fun titleOrUrlCaseInsensitiveForNormalTabs() { assertTrue(TabTools.tabMatches("Hello World", "https://a/", false, "world")); assertTrue(TabTools.tabMatches("t", "https://Shop.Example/Cart", false, "shop.example")) }
    @Test fun privateTabAddressNeverSearched() { assertFalse(TabTools.tabMatches("t", "https://secret.example/", true, "secret")); assertTrue(TabTools.tabMatches("secret page", "https://x/", true, "secret")) }
    @Test fun noMatch() = assertFalse(TabTools.tabMatches("abc", "https://a/", false, "zzz"))
}
