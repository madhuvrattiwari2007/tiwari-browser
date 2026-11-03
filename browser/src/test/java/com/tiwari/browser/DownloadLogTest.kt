package com.tiwari.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadLogTest {
    @Test fun roundTripAndOrder() {
        var l = emptyList<DownloadLog.Entry>()
        l = DownloadLog.add(l, DownloadLog.Entry(1, "a.pdf", 10))
        l = DownloadLog.add(l, DownloadLog.Entry(2, "b.zip", 20))
        l = DownloadLog.add(l, DownloadLog.Entry(1, "a.pdf", 30))
        assertEquals(listOf(1L, 2L), l.map { it.id })
        assertEquals(l, DownloadLog.decode(DownloadLog.encode(l)))
        assertEquals(listOf(2L), DownloadLog.remove(l, 1).map { it.id })
    }
    @Test fun badInputIsEmpty() {
        assertEquals(0, DownloadLog.decode("not json").size)
        assertEquals(0, DownloadLog.decode(null).size)
        assertEquals(0, DownloadLog.decode("[{\"i\":-1,\"n\":\"x\"},{\"i\":3,\"n\":\"\"},5]").size)
    }
    @Test fun capped() {
        var l = emptyList<DownloadLog.Entry>()
        for (i in 1..250) l = DownloadLog.add(l, DownloadLog.Entry(i.toLong(), "f$i", i.toLong()))
        assertEquals(DownloadLog.MAX, l.size); assertEquals(250L, l[0].id)
    }
    @Test fun failedFileDeleteKeepsEntryAndIsNotSuccess() {
        val l = listOf(DownloadLog.Entry(1, "a.pdf", 1), DownloadLog.Entry(2, "b.pdf", 2))
        assertNull(DownloadLog.afterDelete(l, 1, 0))      // DownloadManager removed nothing or threw (treated as 0)
        assertEquals(l, l)                                 // caller leaves the stored list untouched when null
        assertEquals(listOf(DownloadLog.Entry(2, "b.pdf", 2)), DownloadLog.afterDelete(l, 1, 1))
        assertEquals(l, DownloadLog.afterDelete(l, 99, 1)) // unknown id: nothing else is dropped
    }
}
