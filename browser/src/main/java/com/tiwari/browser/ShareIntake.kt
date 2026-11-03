package com.tiwari.browser

/**
 * Text arriving from another app (Share, or "TIWARI" in the text-selection menu). The text is untrusted.
 * Only a lone ordinary http/https address is opened as a page; any other text is searched with the user's own search engine as plain text.
 * A lone token with any other scheme (javascript, data, file, content, intent, tiwari ...) is refused, never searched or opened.
 */
object ShareIntake {
    const val MAX_URL = 2048
    const val MAX_QUERY = 300
    sealed class Result {
        data class Open(val url: String) : Result()
        data class Search(val query: String) : Result()
        object Refuse : Result()
        object TooLong : Result()
    }
    private val schemeLike = Regex("^[A-Za-z][A-Za-z0-9+.-]*:.*")
    fun parse(raw: CharSequence?): Result {
        if (raw == null) return Result.Refuse
        val t = raw.toString().trim()
        if (t.isEmpty()) return Result.Refuse
        val oneToken = t.none { it.isWhitespace() || it.isISOControl() }
        if (oneToken && schemeLike.matches(t)) {
            val low = t.lowercase()
            val ok = (low.startsWith("https://") && t.length > 8) || (low.startsWith("http://") && t.length > 7)
            if (ok && t.length > MAX_URL) return Result.TooLong
            return if (ok && hostOk(t)) Result.Open(t) else Result.Refuse
        }
        val q = t.map { if (it.isWhitespace() || it.isISOControl()) ' ' else it }.joinToString("").replace(Regex(" {2,}"), " ").trim()
        if (q.isEmpty()) return Result.Refuse
        return if (q.length > MAX_QUERY) Result.TooLong else Result.Search(q)
    }
    private fun hostOk(u: String): Boolean = try { !java.net.URI(u).host.isNullOrEmpty() } catch (e: Exception) { false }
}
