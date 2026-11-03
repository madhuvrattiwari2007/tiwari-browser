package com.tiwari.browser

/** Pure decision logic for the optional media notification. Normal tabs only, one owner at a time, nothing starts unless the user turned the setting on. */
class MediaFlow {
    enum class Act { NONE, SHOW_PLAYING, SHOW_PAUSED, STOP }
    var owner: Any? = null; private set
    var playing = false; private set
    var title = ""; private set
    var features = 0L; private set
    fun canPlay() = features and 1L != 0L
    fun canPause() = features and 2L != 0L
    fun canStop() = features and 4L != 0L
    fun feat(k: Any, f: Long): Act {
        if (owner !== k) { if (owner == null) pending = f; return Act.NONE }
        features = f
        return if (playing) Act.SHOW_PLAYING else Act.SHOW_PAUSED
    }
    private var pending = 0L

    fun meta(k: Any, t: String?): Act {
        if (owner !== k) return Act.NONE
        title = clean(t)
        return if (playing) Act.SHOW_PLAYING else Act.SHOW_PAUSED
    }
    fun play(k: Any, enabled: Boolean, priv: Boolean, t: String?): Act {
        if (!enabled || priv) return Act.NONE
        if (owner !== k) title = clean(t)
        if (owner !== k) features = pending
        owner = k; playing = true
        return Act.SHOW_PLAYING
    }
    fun pause(k: Any): Act { if (owner !== k) return Act.NONE; playing = false; return Act.SHOW_PAUSED }
    fun end(k: Any): Act { if (owner !== k) return Act.NONE; return reset() }
    fun disable(): Act = if (owner == null) Act.NONE else reset()
    private fun reset(): Act { owner = null; playing = false; title = ""; features = 0L; pending = 0L; return Act.STOP }

    companion object {
        /** Page-supplied text: strip control characters, collapse spaces, cap length. Never a URL fallback. */
        /** Heuristic: any word that looks like a web address makes the whole title unusable (the notification then says TIWARI). Not a guarantee for every odd format. */
        fun urlLike(t: String): Boolean = t.split(' ').any { w ->
            val x = w.lowercase().trim('(', ')', '[', ']', '<', '>', '"', '\'', ',', ';')
            x.contains("://") || x.startsWith("www.") || Regex("^[a-z0-9-]+(\\.[a-z0-9-]+)+\\.?(:[0-9]+)?(/.*)?$").matches(x) && Regex("[a-z]{2,}$|/").containsMatchIn(x) && !Regex("^[0-9.]+$").matches(x)
        }
        fun clean(s: String?): String {
            val t = (s ?: "").filter { !it.isISOControl() }.replace(Regex("\\s+"), " ").trim()
            if (urlLike(t)) return ""
            return if (t.length > 80) t.take(79) + "\u2026" else t
        }
    }
}
