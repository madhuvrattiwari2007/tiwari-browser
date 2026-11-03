package com.tiwari.browser

import java.io.InputStream
import java.io.OutputStream

/** Saving a PDF that the engine's viewer hands over as a stream (blob: or data: address). Only a response that says it is a PDF is taken; everything else is left alone. */
object PdfSave {
    const val MAX_BYTES = 150L * 1024 * 1024
    sealed class Plan { object Ignore : Plan(); data class Save(val name: String) : Plan() }

    private fun header(h: Map<String, String>?, key: String): String? = h?.entries?.firstOrNull { it.key.equals(key, true) }?.value

    /** Only blob: and data: addresses with a PDF content type. http(s) goes through the normal download path; other schemes are never consumed. */
    fun plan(uri: String?, headers: Map<String, String>?, stamp: String): Plan {
        val scheme = uri?.substringBefore(':', "")?.lowercase() ?: return Plan.Ignore
        if (scheme != "blob" && scheme != "data") return Plan.Ignore
        val type = header(headers, "content-type")?.substringBefore(';')?.trim()?.lowercase()
        if (type != "application/pdf") return Plan.Ignore
        return Plan.Save(safeName(header(headers, "content-disposition"), stamp))
    }

    /** File name from a Content-Disposition value: letters, digits, dot, dash, underscore and spaces only, no path parts, always ends in .pdf, at most 80 characters. */
    fun safeName(disposition: String?, stamp: String): String {
        val raw = disposition?.let { Regex("filename\\*?=(?:UTF-8'')?\"?([^\";]+)", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1) }
        val base = raw?.substringAfterLast('/')?.substringAfterLast('\\')?.removeSuffix(".pdf")?.removeSuffix(".PDF").orEmpty()
            .map { if (it.isLetterOrDigit() || it == '.' || it == '-' || it == '_' || it == ' ') it else '_' }.joinToString("").trim().trim('.').take(80)
        return (if (base.isBlank() || base.all { it == '_' }) "Tiwari-$stamp" else base) + ".pdf"
    }

    /** Bytes copied, or -1 when the stream is empty, too big, or does not start with %PDF. Reading errors are thrown to the caller. */
    fun copyCounted(input: InputStream, out: OutputStream, max: Long = MAX_BYTES): Long {
        val buf = ByteArray(16 * 1024); var total = 0L
        while (true) {
            val n = input.read(buf); if (n < 0) break
            if (total == 0L && !(n >= 4 && buf[0] == '%'.code.toByte() && buf[1] == 'P'.code.toByte() && buf[2] == 'D'.code.toByte() && buf[3] == 'F'.code.toByte())) return -1
            total += n; if (total > max) return -1
            out.write(buf, 0, n)
        }
        return if (total > 0) total else -1
    }
    fun copy(input: InputStream, out: OutputStream, max: Long = MAX_BYTES): Boolean = copyCounted(input, out, max) >= 0

    /** Content-Length when the response states one. */
    fun expectedLength(headers: Map<String, String>?): Long? = header(headers, "content-length")?.trim()?.toLongOrNull()?.takeIf { it >= 0 }

    /** Where the bytes go. discard() returns true only when nothing is left behind. */
    interface Sink { fun open(): OutputStream; fun commit(): Boolean; fun discard(): Boolean }
    sealed class Outcome { object Saved : Outcome(); data class Failed(val partialLeft: Boolean) : Outcome() }

    /** Streams [input] into [sink]. The stream is always closed. When a length was stated it must match; only then is the copy known to be whole. Any failure discards the partial file and says if that discard did not work. */
    fun run(input: InputStream, sink: Sink, expected: Long?, max: Long = MAX_BYTES): Outcome {
        var ok = false; var opened = false
        try {
            input.use { inp ->
                val out = sink.open(); opened = true
                val n = out.use { copyCounted(inp, it, max) }
                ok = n >= 0 && (expected == null || expected == n) && sink.commit()
            }
        } catch (e: Throwable) { ok = false }
        if (ok) return Outcome.Saved
        val clean = try { sink.discard() } catch (e: Throwable) { false }
        return Outcome.Failed(!clean)
    }
}
