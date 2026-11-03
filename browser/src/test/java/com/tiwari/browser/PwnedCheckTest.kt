package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class PwnedCheckTest {
    // Fixture only: the well-known sample password "password" (SHA-1 5BAA61E4C9B93F3F0682250B6CF8331B7EE68FD8), not a real credential.
    @Test fun hashSplitsIntoFiveAndRest() {
        val h = PwnedCheck.sha1Hex("password")
        assertEquals("5BAA61E4C9B93F3F0682250B6CF8331B7EE68FD8", h)
        assertEquals("5BAA6", PwnedCheck.prefix(h)); assertEquals(35, PwnedCheck.suffix(h).length)
    }
    @Test fun prefixNeverContainsMoreThanFiveCharsOfHash() {
        val h = PwnedCheck.sha1Hex("anything at all")
        assertEquals(5, PwnedCheck.prefix(h).length)
    }
    @Test fun findsCountIgnoringCaseAndSpaces() {
        val r = "0018A45C4D1DEF81644B54AB7F969B88D65:1\r\n1E4C9B93F3F0682250B6CF8331B7EE68FD8:9545824\r\nFFF:0\r\n"
        assertEquals(9545824L, PwnedCheck.countIn(r, "1e4c9b93f3f0682250b6cf8331b7ee68fd8"))
        assertEquals(1L, PwnedCheck.countIn(r, "0018A45C4D1DEF81644B54AB7F969B88D65"))
    }
    @Test fun absentPaddingAndGarbageCountAsZero() {
        val r = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA:0\nbroken line\nBBBB:x\n"
        assertEquals(0L, PwnedCheck.countIn(r, "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"))
        assertEquals(0L, PwnedCheck.countIn(r, "BBBB")); assertEquals(0L, PwnedCheck.countIn("", "X"))
    }
    @Test fun emptyPasswordMakesNoRequest() { assertEquals(-1L, PwnedCheck.check("")) }
    @Test fun unicodeHashesAsUtf8() { assertEquals(40, PwnedCheck.sha1Hex("पासवर्ड").length) }
}
