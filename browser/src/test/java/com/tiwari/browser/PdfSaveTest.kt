package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class PdfSaveTest {
    private val pdf = mapOf("Content-Type" to "application/pdf")
    @Test fun onlyBlobOrDataPdfIsTaken() {
        assertTrue(PdfSave.plan("blob:https://e.org/1", pdf, "S") is PdfSave.Plan.Save)
        assertTrue(PdfSave.plan("data:application/pdf;base64,AA", mapOf("content-type" to "Application/PDF; x=y"), "S") is PdfSave.Plan.Save)
        assertTrue(PdfSave.plan("https://e.org/a.pdf", pdf, "S") === PdfSave.Plan.Ignore)
        assertTrue(PdfSave.plan("file:///x.pdf", pdf, "S") === PdfSave.Plan.Ignore)
        assertTrue(PdfSave.plan("intent://x", pdf, "S") === PdfSave.Plan.Ignore)
        assertTrue(PdfSave.plan("blob:https://e.org/1", mapOf("Content-Type" to "text/html"), "S") === PdfSave.Plan.Ignore)
        assertTrue(PdfSave.plan("blob:https://e.org/1", null, "S") === PdfSave.Plan.Ignore)
        assertTrue(PdfSave.plan(null, pdf, "S") === PdfSave.Plan.Ignore)
    }
    @Test fun namesAreSafe() {
        assertEquals("Tiwari-S.pdf", PdfSave.safeName(null, "S"))
        assertEquals("report.pdf", PdfSave.safeName("attachment; filename=\"report.pdf\"", "S"))
        assertEquals("passwd.pdf", PdfSave.safeName("attachment; filename=\"../../etc/passwd\"", "S"))
        assertEquals("a_b_c.pdf", PdfSave.safeName("attachment; filename=\"a:b*c.pdf\"", "S"))
        assertEquals("Tiwari-S.pdf", PdfSave.safeName("attachment; filename=\"...\"", "S"))
        assertTrue(PdfSave.safeName("filename=\"" + "a".repeat(300) + "\"", "S").length <= 84)
    }
    @Test fun copyIsBoundedAndChecked() {
        val ok = "%PDF-1.4 hello".toByteArray(); val o = ByteArrayOutputStream()
        assertTrue(PdfSave.copy(ByteArrayInputStream(ok), o)); assertArrayEquals(ok, o.toByteArray())
        assertFalse(PdfSave.copy(ByteArrayInputStream("<html>".toByteArray()), ByteArrayOutputStream()))
        assertFalse(PdfSave.copy(ByteArrayInputStream(ByteArray(0)), ByteArrayOutputStream()))
        assertFalse(PdfSave.copy(ByteArrayInputStream(ok), ByteArrayOutputStream(), 5))
        var threw = false
        try { PdfSave.copy(object : java.io.InputStream() { var n = 0; override fun read() = -1; override fun read(b: ByteArray): Int { if (n++ == 0) { "%PDF".toByteArray().copyInto(b); return 4 }; throw java.io.IOException("cut") } }, ByteArrayOutputStream()) } catch (e: java.io.IOException) { threw = true }
        assertTrue(threw)
    }

    private class FakeSink(val commitOk: Boolean = true, val discardOk: Boolean = true, val openFails: Boolean = false) : PdfSave.Sink {
        val buf = ByteArrayOutputStream(); var discarded = false
        override fun open(): java.io.OutputStream { if (openFails) throw java.io.IOException("x"); return buf }
        override fun commit() = commitOk
        override fun discard(): Boolean { discarded = true; return discardOk }
    }
    private class Tracked(b: ByteArray) : ByteArrayInputStream(b) { var closed = false; override fun close() { closed = true } }
    private val good = "%PDF-1.7 body".toByteArray()
    @Test fun savedOnlyWhenWholeAndCommitted() {
        val i = Tracked(good); val s = FakeSink()
        assertSame(PdfSave.Outcome.Saved, PdfSave.run(i, s, good.size.toLong())); assertTrue(i.closed); assertFalse(s.discarded)
        assertSame(PdfSave.Outcome.Saved, PdfSave.run(Tracked(good), FakeSink(), null))
    }
    @Test fun lengthMismatchBadTypeOversizeCommitFailureAllDiscardAndClose() {
        for ((data, exp, max, sink) in listOf(
            listOf(good, good.size + 5L, PdfSave.MAX_BYTES, FakeSink()), listOf("<html>".toByteArray(), null, PdfSave.MAX_BYTES, FakeSink()),
            listOf(good, null, 5L, FakeSink()), listOf(good, null, PdfSave.MAX_BYTES, FakeSink(commitOk = false)), listOf(ByteArray(0), null, PdfSave.MAX_BYTES, FakeSink()))) {
            val i = Tracked(data as ByteArray); val s = sink as FakeSink
            val r = PdfSave.run(i, s, exp as Long?, max as Long)
            assertEquals(PdfSave.Outcome.Failed(false), r); assertTrue(s.discarded); assertTrue(i.closed)
        }
    }
    @Test fun failedCleanupIsReportedAsPartialLeft() {
        assertEquals(PdfSave.Outcome.Failed(true), PdfSave.run(Tracked(good), FakeSink(commitOk = false, discardOk = false), null))
        val i = Tracked(good); assertEquals(PdfSave.Outcome.Failed(false), PdfSave.run(i, FakeSink(openFails = true), null)); assertTrue(i.closed)
    }
    @Test fun midStreamReadErrorIsFailureWithCleanup() {
        val s = FakeSink(); var closed = false
        val inp = object : java.io.InputStream() { var n = 0; override fun read() = -1; override fun read(b: ByteArray): Int { if (n++ == 0) { "%PDF".toByteArray().copyInto(b); return 4 }; throw java.io.IOException("cut") }; override fun close() { closed = true } }
        assertEquals(PdfSave.Outcome.Failed(false), PdfSave.run(inp, s, null)); assertTrue(s.discarded); assertTrue(closed)
    }
    @Test fun expectedLengthParse() {
        assertEquals(12L, PdfSave.expectedLength(mapOf("Content-Length" to " 12 "))); assertNull(PdfSave.expectedLength(mapOf("content-length" to "-1"))); assertNull(PdfSave.expectedLength(mapOf("content-length" to "abc"))); assertNull(PdfSave.expectedLength(null))
    }
}
