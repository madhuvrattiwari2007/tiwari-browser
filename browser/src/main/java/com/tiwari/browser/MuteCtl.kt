package com.tiwari.browser

import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.MediaSession

/** Per-tab mute, kept in memory only. The engine mutes a page's media through the media session it reports, so the mute switch is remembered per tab and applied whenever that tab reports an active media session.
 *  Sound that never reports as media (some games, Web Audio) is not covered. Private tabs get a delegate that only remembers the session object: no notification, no history, nothing written. */
object MuteCtl {
    private val muted = java.util.Collections.newSetFromMap(java.util.WeakHashMap<Any, Boolean>())
    private val live = java.util.WeakHashMap<Any, (Boolean) -> Unit>()
    /** What a toggle did, so the message can say it truthfully. */
    enum class Result { MUTED_NOW, MUTE_PENDING, UNMUTED }

    fun isMuted(s: Any) = s in muted
    fun activated(s: GeckoSession, m: MediaSession) = activatedWith(s) { m.muteAudio(it) }
    /** A tab reported an active media session; [mute] switches that session's sound. Applies the tab's mute switch at once. */
    fun activatedWith(s: Any, mute: (Boolean) -> Unit) { live[s] = mute; if (s in muted) try { mute(true) } catch (e: Exception) { } }
    fun deactivated(s: Any) { live.remove(s) }
    fun forget(s: Any) { muted.remove(s); live.remove(s) }

    fun toggle(s: Any): Result {
        val m = live[s]
        return if (s in muted) { muted.remove(s); try { m?.invoke(false) } catch (e: Exception) { }; Result.UNMUTED }
        else { muted.add(s); if (m != null) { try { m(true); Result.MUTED_NOW } catch (e: Exception) { Result.MUTE_PENDING } } else Result.MUTE_PENDING }
    }

    /** For private tabs: remembers the media session so it can be muted; does nothing else. */
    fun privateDelegate(s: GeckoSession): MediaSession.Delegate = object : MediaSession.Delegate {
        override fun onActivated(session: GeckoSession, m: MediaSession) { activated(s, m) }
        override fun onDeactivated(session: GeckoSession, m: MediaSession) { deactivated(s) }
    }
}
