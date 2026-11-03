package com.tiwari.browser

/** Which sessions the engine reports as playing media right now (weak, in memory only). Independent of the background-media setting. */
object PlayState {
    private val on = java.util.Collections.newSetFromMap(java.util.WeakHashMap<Any, Boolean>())
    @Synchronized fun set(k: Any, playing: Boolean) { if (playing) on.add(k) else on.remove(k) }
    @Synchronized fun isPlaying(k: Any) = k in on
    private val pausers = java.util.WeakHashMap<Any, () -> Unit>()
    /** The engine's own pause for this session's media (set when the media session is activated). */
    @Synchronized fun attach(k: Any, pause: () -> Unit) { pausers[k] = pause }
    /** Pauses this session's media if it is playing. Pausing only, never closes or navigates. */
    fun pause(k: Any): Boolean { val f = synchronized(this) { if (k in on) pausers[k] else null } ?: return false; return try { f(); true } catch (e: Exception) { false } }
}

/** When the small floating video window (Android picture-in-picture) may start. Only on the user's tap, only for a normal tab that is in page fullscreen and playing. */
object PipGate {
    enum class Verdict { OK, UNSUPPORTED, DENIED, NOT_FULLSCREEN, PRIVATE, NOT_PLAYING }
    fun check(featureOn: Boolean, osAllows: Boolean, fullscreen: Boolean, privateTab: Boolean, playing: Boolean): Verdict = when {
        privateTab -> Verdict.PRIVATE
        !featureOn -> Verdict.UNSUPPORTED
        !osAllows -> Verdict.DENIED
        !fullscreen -> Verdict.NOT_FULLSCREEN
        !playing -> Verdict.NOT_PLAYING
        else -> Verdict.OK
    }
}
