package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class DownloadKindTest {
    private fun e(n: String) = DownloadLog.Entry(n.hashCode().toLong(), n, 0L)
    @Test fun kindsByEnding() {
        assertEquals(1, DownloadLog.kindOf("a.JPG")); assertEquals(2, DownloadLog.kindOf("x.mp4")); assertEquals(3, DownloadLog.kindOf("s.mp3"))
        assertEquals(4, DownloadLog.kindOf("r.pdf")); assertEquals(5, DownloadLog.kindOf("app.apk")); assertEquals(0, DownloadLog.kindOf("noext")); assertEquals(0, DownloadLog.kindOf("a.weird"))
    }
    @Test fun lastDotWinsAndHiddenNamesSafe() { assertEquals(5, DownloadLog.kindOf("photo.jpg.zip")); assertEquals(0, DownloadLog.kindOf("")); assertEquals(0, DownloadLog.kindOf("trailingdot.")) }
    @Test fun filterKeepsOrderAndAllReturnsSame() {
        val l = listOf(e("a.pdf"), e("b.png"), e("c.pdf"), e("d.zip"))
        assertEquals(listOf("a.pdf", "c.pdf"), DownloadLog.byKind(l, 4).map { it.name })
        assertEquals(l, DownloadLog.byKind(l, 0)); assertTrue(DownloadLog.byKind(l, 3).isEmpty())
    }
}
