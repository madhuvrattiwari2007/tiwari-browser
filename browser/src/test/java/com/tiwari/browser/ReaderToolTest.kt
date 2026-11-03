package com.tiwari.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderToolTest {

    @Test fun offer_matrix() {
        assertEquals(ReaderTool.Offer.OFFER, ReaderTool.offer(false, "https://example.com/a"))
        assertEquals(ReaderTool.Offer.NOT_PRIVATE_TAB, ReaderTool.offer(true, "https://example.com/a"))
        assertEquals(ReaderTool.Offer.NOT_A_WEB_PAGE, ReaderTool.offer(false, "tiwari://home"))
        assertEquals(ReaderTool.Offer.NOT_A_WEB_PAGE, ReaderTool.offer(false, null))
    }

    @Test fun meta_decisions() {
        assertEquals(ReaderTool.Meta.READER_OK, ReaderTool.fromMetadata(true, false, 800))
        assertEquals(ReaderTool.Meta.GATED_NOTE, ReaderTool.fromMetadata(true, true, 800))
        assertEquals(ReaderTool.Meta.NOT_READABLE, ReaderTool.fromMetadata(false, false, 800))
        assertEquals(ReaderTool.Meta.NOT_READABLE, ReaderTool.fromMetadata(true, false, 10))
    }

    @Test fun clean_stripsControlsAndCollapsesBlankRuns() {
        val raw = "Hello world.\n\n\n\n\nSecond   para\t with   spaces.\n\nThird."
        val out = ReaderTool.clean(raw)
        assertFalse(out.contains(Regex("[\n]{3,}")))
        assertTrue(out.contains("Hello world."))
        assertTrue(out.contains("Second para with spaces."))
        assertTrue(out.contains("Third."))
    }

    @Test fun clean_capsAndMarksTruncation() {
        val raw = "word ".repeat(100000)
        val out = ReaderTool.clean(raw)
        assertTrue(out.length <= ReaderTool.MAX_CHARS + 2)
        assertTrue(out.endsWith("…"))
    }

    @Test fun clean_shortTextUnmarked() {
        assertEquals("short text", ReaderTool.clean("short text"))
    }

    @Test fun paragraphs_dropEmpty() {
        assertEquals(listOf("a", "b"), ReaderTool.paragraphs("a\n\n\nb\n"))
    }

    @Test fun pickTitle_prefersPageTitle() {
        assertEquals("My Article", ReaderTool.pickTitle("My Article", "https://example.com/a"))
        assertEquals("example.com", ReaderTool.pickTitle("  ", "https://www.example.com/a"))
        assertEquals("", ReaderTool.pickTitle(null, null))
    }

    @Test fun pickTitle_capsLength() {
        assertTrue(ReaderTool.pickTitle("x".repeat(500), null).length <= 120)
    }

    @Test fun ttsChunks_fitAndSplit() {
        val small = "para one\npara two"
        assertEquals(1, ReaderTool.ttsChunks(small).size)
        val longPara = "x".repeat(ReaderTool.TTS_MAX * 2 + 100)
        val chunks = ReaderTool.ttsChunks(longPara)
        assertEquals(3, chunks.size)
        assertTrue(chunks.all { it.length <= ReaderTool.TTS_MAX })
    }

    @Test fun ttsChunks_keepParagraphBoundaries() {
        val p = "y".repeat(ReaderTool.TTS_MAX - 100)
        val text = p + "\n" + p
        val chunks = ReaderTool.ttsChunks(text)
        assertEquals(2, chunks.size)
        assertEquals(p, chunks[0])
    }
}
