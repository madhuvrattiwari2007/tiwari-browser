package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class TitleLinkTest {
    @Test fun titleThenLink() = assertEquals("Example Page\nhttps://a.example/x?y=1", TabTools.titleAndLink("  Example   Page ", "https://a.example/x?y=1"))
    @Test fun controlCharsAndNewlinesFolded() = assertEquals("A B\nhttps://a.example/", TabTools.titleAndLink("A\n\tB\u0007", "https://a.example/"))
    @Test fun blankOrSameAsUrlGivesNull() { assertNull(TabTools.titleAndLink(null, "https://a.example/")); assertNull(TabTools.titleAndLink("  ", "https://a.example/")); assertNull(TabTools.titleAndLink("https://a.example/", "https://a.example/")) }
    @Test fun linkIsKeptExactly() = assertEquals("T\nhttps://a.example/p?a=1&a=2#f", TabTools.titleAndLink("T", "https://a.example/p?a=1&a=2#f"))
}
