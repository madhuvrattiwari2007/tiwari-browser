package com.tiwari.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShotToolTest {

    @Test fun offer_normalWebTab() {
        assertEquals(ShotTool.Offer.OFFER, ShotTool.offer(false, "https://example.com/page"))
        assertEquals(ShotTool.Offer.OFFER, ShotTool.offer(false, "http://example.com"))
    }

    @Test fun offer_privateTabNeverOffered() {
        assertEquals(ShotTool.Offer.NOT_PRIVATE_TAB, ShotTool.offer(true, "https://example.com"))
    }

    @Test fun offer_nonWebPagesNotOffered() {
        assertEquals(ShotTool.Offer.NOT_A_WEB_PAGE, ShotTool.offer(false, "tiwari://home"))
        assertEquals(ShotTool.Offer.NOT_A_WEB_PAGE, ShotTool.offer(false, "about:blank"))
        assertEquals(ShotTool.Offer.NOT_A_WEB_PAGE, ShotTool.offer(false, null))
        assertEquals(ShotTool.Offer.NOT_A_WEB_PAGE, ShotTool.offer(false, "  "))
        assertEquals(ShotTool.Offer.NOT_A_WEB_PAGE, ShotTool.offer(false, "file:///sdcard/x.html"))
    }

    @Test fun scale_smallPageUnchanged() {
        // 1080 x 5000 px = 21.6 MB, under the 64 MB budget
        assertEquals(1.0, ShotTool.scaleForBudget(1080, 5000)!!, 0.0001)
    }

    @Test fun scale_longPageDownscales() {
        // 1080 x 30000 px = 129.6 MB -> scale sqrt(64/129.6) ~ 0.703, fits
        val s = ShotTool.scaleForBudget(1080, 30000)!!
        assertTrue(s in 0.69..0.72)
        val w = (1080 * s).toInt(); val h = (30000 * s).toInt()
        assertTrue(w.toLong() * h * 4 <= ShotTool.MAX_BITMAP_BYTES)
    }

    @Test fun scale_extremePageRejected() {
        // 1080 x 260000 px = 1.12 GB would need scale ~0.244 < MIN_SCALE 0.25 -> null (too long)
        assertNull(ShotTool.scaleForBudget(1080, 260000))
    }

    @Test fun scale_badInputRejected() {
        assertNull(ShotTool.scaleForBudget(0, 100))
        assertNull(ShotTool.scaleForBudget(-5, 100))
    }

    @Test fun scale_budgetBoundary() {
        // exactly at the budget stays 1.0: side = sqrt(64MB/4) = 4096 -> 4096 x 4096 px = 64 MiB
        assertEquals(1.0, ShotTool.scaleForBudget(4096, 4096)!!, 0.0001)
    }

    @Test fun fileName_hasHostAndTimestamp() {
        val name = ShotTool.fileNameFor("https://www.example.com/some/page?a=1", 1761864000000L)
        assertTrue(name.startsWith("TIWARI-page-example.com-"))
        assertTrue(name.endsWith(".png"))
    }

    @Test fun fileName_stripsWww() {
        assertTrue(ShotTool.fileNameFor("https://www.example.co.in/x", 0L).startsWith("TIWARI-page-example.co.in-"))
    }

    @Test fun fileName_hostWithIllegalCharsFallsBack() {
        // java.net.URI rejects hosts with underscores, so the host reads as unknown -> "page"
        assertTrue(ShotTool.fileNameFor("https://www.exa_mple.co.in/x", 0L).startsWith("TIWARI-page-page-"))
    }

    @Test fun fileName_unknownHostFallsBack() {
        assertTrue(ShotTool.fileNameFor("not a url", 0L).startsWith("TIWARI-page-page-"))
        assertTrue(ShotTool.fileNameFor(null, 0L).startsWith("TIWARI-page-page-"))
    }

    @Test fun fileName_distinctTimesDistinctNames() {
        val a = ShotTool.fileNameFor("https://example.com", 1761864000000L)
        val b = ShotTool.fileNameFor("https://example.com", 1761864001000L)
        assertTrue(a != b)
        assertTrue(a.length <= 80 && b.length <= 80)
    }

    @Test fun fileName_longHostCapped() {
        val long = "https://" + "a".repeat(100) + ".com/"
        assertTrue(ShotTool.fileNameFor(long, 0L).length <= 80)
    }

    @Test fun hostOf_matchesLocalHistoryBehaviour() {
        assertEquals("example.com", ShotTool.hostOf("https://www.example.com/x"))
        assertEquals("sub.example.com", ShotTool.hostOf("https://sub.example.com"))
        assertNull(ShotTool.hostOf("not a url"))
    }
}
