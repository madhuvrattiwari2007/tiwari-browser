package com.tiwari.browser

/**
 * Reader mode: pure decision and text helpers, kept apart so they can be unit tested.
 * The engine call lives in Reader.kt; the display must be a native scroll view of plain text -
 * never a WebView and never the page's own HTML - so reader view cannot run page scripts, fetch
 * external resources, or inject anything.
 *
 * TTS coordination: the text this produces (clean + paragraphs) is exactly the text a read-aloud
 * feature should speak. ttsChunks() is provided for that owner; no TTS code lives here.
 */
object ReaderTool {

    enum class Offer { OFFER, NOT_PRIVATE_TAB, NOT_A_WEB_PAGE }

    /** Same rule as full-page screenshot: normal tabs showing a real web page only. */
    fun offer(privateTab: Boolean, url: String?): Offer {
        if (privateTab) return Offer.NOT_PRIVATE_TAB
        val u = url?.trim() ?: return Offer.NOT_A_WEB_PAGE
        return if (u.startsWith("https://") || u.startsWith("http://")) Offer.OFFER else Offer.NOT_A_WEB_PAGE
    }

    /** What to do once the engine's page metadata is known. */
    enum class Meta { READER_OK, GATED_NOTE, NOT_READABLE }

    /**
     * [readerable]/[gated]/[wordCount] come from PageExtractionController.PageMetadata.
     * Gated (paywall/login wall) pages still open, but the UI must say the text may be incomplete.
     * Very short "readable" pages are treated as not readable: there is nothing worth a reader view.
     */
    const val MIN_WORDS = 60
    fun fromMetadata(readerable: Boolean, gated: Boolean, wordCount: Int): Meta = when {
        !readerable || wordCount < MIN_WORDS -> Meta.NOT_READABLE
        gated -> Meta.GATED_NOTE
        else -> Meta.READER_OK
    }

    /** Display cap so a huge article cannot stall a native text view. */
    const val MAX_CHARS = 200_000

    /**
     * Makes engine-extracted prose safe and pleasant for a plain TextView:
     * drops control characters, normalises whitespace runs, caps at [MAX_CHARS] with a marker.
     * Input is already plain text (ContentParams useSimpleText), never HTML; nothing here re-parses it.
     */
    fun clean(raw: String, maxChars: Int = MAX_CHARS): String {
        val sb = StringBuilder(raw.length.coerceAtMost(maxChars + 64))
        var blankRun = 0
        for (line in raw.lines()) {
            val t = line.replace(Regex("[\\p{Cntrl}&&[^\\t]]"), " ").replace(Regex("[ \\t]+"), " ").trim()
            if (t.isEmpty()) { if (++blankRun > 1) continue } else blankRun = 0
            sb.append(t).append('\n')
            if (sb.length >= maxChars) break
        }
        var out = sb.toString().trim()
        if (out.length > maxChars) out = out.substring(0, maxChars)
        val truncated = raw.trim().length > out.length
        return if (truncated) out + " …" else out
    }

    /** Paragraphs of a cleaned text, empties removed - one TextView per paragraph or one joined text. */
    fun paragraphs(cleaned: String): List<String> = cleaned.split("\n").map { it.trim() }.filter { it.isNotEmpty() }

    /** Title for the reader header: the page title if any, else the host. */
    fun pickTitle(pageTitle: String?, url: String?): String {
        val t = pageTitle?.trim().orEmpty()
        if (t.isNotEmpty()) return t.take(120)
        return try { java.net.URI(url ?: "").host?.removePrefix("www.") ?: "" } catch (e: Exception) { "" }
    }

    /** Android TTS speaks at most ~4000 chars per utterance; chunk on paragraph boundaries, hard-split long ones. */
    const val TTS_MAX = 3800
    fun ttsChunks(cleaned: String, maxLen: Int = TTS_MAX): List<String> {
        val out = mutableListOf<String>()
        var cur = StringBuilder()
        fun flush() { if (cur.isNotEmpty()) { out.add(cur.toString()); cur = StringBuilder() } }
        for (p in paragraphs(cleaned)) {
            if (p.length > maxLen) {
                flush()
                var i = 0
                while (i < p.length) { out.add(p.substring(i, minOf(i + maxLen, p.length))); i += maxLen }
            } else if (cur.length + p.length + 1 > maxLen) {
                flush(); cur.append(p)
            } else {
                if (cur.isNotEmpty()) cur.append('\n'); cur.append(p)
            }
        }
        flush()
        return out
    }
}
