package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class LinkCleanTest {
    @Test fun removesTrackersKeepsRest() {
        assertEquals("https://a.example/p?id=7&x=%20y", LinkClean.clean("https://a.example/p?utm_source=n&id=7&fbclid=Z&x=%20y&UTM_Medium=m"))
    }
    @Test fun dropsQuestionMarkWhenNothingLeftAndKeepsFragment() {
        assertEquals("https://a.example/p#top", LinkClean.clean("https://a.example/p?gclid=1&utm_term=2#top"))
        assertEquals("https://a.example/", LinkClean.clean("https://a.example/?msclkid=1"))
    }
    @Test fun untouchedWhenNoTrackersOrNotWeb() {
        for (u in listOf("https://a.example/p?id=7", "https://a.example/", "ftp://a/b?utm_source=x", "upi://pay?utm_source=x", "not a url", "https://a.example/p#frag?utm_source=x"))
            assertEquals(u, LinkClean.clean(u))
    }
    @Test fun siOnlyOnShareHosts() {
        assertEquals("https://youtu.be/abc?t=5", LinkClean.clean("https://youtu.be/abc?si=XYZ&t=5"))
        assertEquals("https://open.spotify.com/track/1", LinkClean.clean("https://open.spotify.com/track/1?si=q"))
        assertEquals("https://shop.example/p?si=42", LinkClean.clean("https://shop.example/p?si=42"))
    }
    @Test fun valueWithEqualsAndEmptyPartsSurvive() {
        assertEquals("https://a.example/p?token=a=b&k", LinkClean.clean("https://a.example/p?&token=a=b&&utm_id=1&k"))
    }
    @Test fun hasTrackersMatchesChange() {
        assertTrue(LinkClean.hasTrackers("https://a.example/?fbclid=1")); assertFalse(LinkClean.hasTrackers("https://a.example/?a=1"))
    }
    @Test fun hostWithUserInfoAndPortIsParsed() {
        assertEquals("https://u:p@youtu.be:443/x", LinkClean.clean("https://u:p@youtu.be:443/x?si=1"))
    }
}

class LinkCleanKeepTest {
    @Test fun duplicateAndEmptyValueParamsSurviveInOrder() {
        assertEquals("https://a.example/p?a=1&a=2&b=&c", LinkClean.clean("https://a.example/p?a=1&utm_source=x&a=2&b=&c"))
    }
    @Test fun emptyQueryAndTrailingQuestionMarkUnchanged() {
        assertEquals("https://a.example/p?", LinkClean.clean("https://a.example/p?"))
        assertEquals("https://a.example/p?#f", LinkClean.clean("https://a.example/p?#f"))
    }
}
