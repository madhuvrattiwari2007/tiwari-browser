package com.tiwari.browser

/** Pure rules for "Text from this screen": when it is offered, how a picture is bounded, and how the recognised text is tidied. No engine here, so these are testable on a computer. */
object OcrText {
    const val MAX_SIDE = 3000          // longest side of the picture given to the engine; larger captures are scaled down
    const val MAX_TEXT = Notes.MAX_CHARS   // 20,000: the same limit as a note, so Save to Notes can never fail on length. More than this is refused, never cut
    const val LANGS = "eng+hin"        // bundled models: English and Hindi (printed text)

    fun offered(priv: Boolean, url: String?): Boolean = !priv && url != null && (url.startsWith("https://") || url.startsWith("http://"))

    /** Scale factor (<= 1) so the longest side is at most [MAX_SIDE]; 1.0 when it already fits. Null for an empty picture. */
    fun scale(w: Int, h: Int): Double? { if (w <= 0 || h <= 0) return null; val m = maxOf(w, h); return if (m <= MAX_SIDE) 1.0 else MAX_SIDE.toDouble() / m }

    sealed class Shown { object Nothing : Shown(); object TooMuch : Shown(); data class Text(val text: String, val confidence: Int?) : Shown() }

    /** Tidies engine output: unified line breaks, trailing spaces removed, runs of blank lines folded to one. The words themselves are never changed. */
    fun tidy(raw: String?, confidence: Int?): Shown {
        if (raw == null) return Shown.Nothing
        val t = raw.replace("\r\n", "\n").replace('\r', '\n').split('\n').joinToString("\n") { it.trimEnd() }.replace(Regex("\n{3,}"), "\n\n").trim()
        if (t.isEmpty() || t.none { it.isLetterOrDigit() }) return Shown.Nothing
        if (t.length > MAX_TEXT) return Shown.TooMuch
        return Shown.Text(t, confidence?.takeIf { it in 0..100 })
    }
}
