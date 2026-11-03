package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class MediaGrantsTest {
    private val a = Any(); private val b = Any()
    private val cam = setOf("camera"); private val mic = setOf("microphone"); private val both = cam + mic
    private fun g() = MediaGrants<Any>()
    @Test fun sameTabSameOriginNotAskedAgain() { val m = g(); m.grant(a, "https://meet.x.com/r1", both)
        assertTrue(m.allows(a, listOf(a, b), "https://meet.x.com/r2?z=1", "https://meet.x.com:443", both)) }
    @Test fun onlyAllowedKindsCovered() { val m = g(); m.grant(a, "https://x.com/", mic)
        assertTrue(m.allows(a, listOf(a), "https://x.com/", "https://x.com:443", mic)); assertFalse(m.allows(a, listOf(a), "https://x.com/", "https://x.com:443", both)) }
    @Test fun kindsAddUp() { val m = g(); m.grant(a, "https://x.com/", mic); m.grant(a, "https://x.com/p", cam)
        assertTrue(m.allows(a, listOf(a), "https://x.com/", "https://x.com:443", both)) }
    @Test fun otherTabDenied() { val m = g(); m.grant(a, "https://x.com/", both); assertFalse(m.allows(b, listOf(a, b), "https://x.com/", "https://x.com:443", cam)) }
    @Test fun otherSchemeOrPortDenied() { val m = g(); m.grant(a, "https://x.com/", both)
        assertFalse(m.allows(a, listOf(a), "http://x.com/", "http://x.com:80", cam)); assertFalse(m.allows(a, listOf(a), "https://x.com:8443/", "https://x.com:8443", cam)) }
    @Test fun movingToAnotherSiteEndsItForGood() { val m = g(); m.grant(a, "https://x.com/", both)
        assertFalse(m.allows(a, listOf(a), "https://y.com/", "https://y.com:443", cam)); assertFalse(m.allows(a, listOf(a), "https://x.com/", "https://x.com:443", cam)) }
    @Test fun embeddedFrameDenied() { val m = g(); m.grant(a, "https://x.com/", both); assertFalse(m.allows(a, listOf(a), "https://x.com/", "https://ads.z.com:443", cam)); assertFalse(m.allows(a, listOf(a), "https://x.com/", null, cam)) }
    @Test fun closedTabDenied() { val m = g(); m.grant(a, "https://x.com/", both); m.onTabClosed(a); assertFalse(m.allows(a, listOf(a), "https://x.com/", "https://x.com:443", cam))
        val m2 = g(); m2.grant(a, "https://x.com/", both); assertFalse(m2.allows(a, listOf(b), "https://x.com/", "https://x.com:443", cam)) }
    @Test fun nonWebCannotGrant() { val m = g(); assertFalse(m.grant(a, "about:blank", both)); assertFalse(m.grant(a, "https://x.com/", emptySet())) }
}
