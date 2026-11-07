package com.tiwari.browser

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import org.mozilla.geckoview.GeckoSession

/**
 * Optional media notification. Started only while a normal tab is playing and the user switched the setting on.
 * Shows the page's title and Play/Pause/Stop. Stops on Off, Stop, end of media, tab close or 10 minutes of pause.
 */
class MediaService : Service() {
    private var sess: MediaSession? = null
    private var focus: AudioFocusRequest? = null
    private val h = Handler(Looper.getMainLooper())
    private val idle = Runnable { MediaCtl.endAll(this) }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        when (i?.action) {
            ACT_PLAY -> MediaCtl.ms?.play()
            ACT_PAUSE -> MediaCtl.ms?.pause()
            ACT_STOP -> { MediaCtl.ms?.stop(); MediaCtl.endAll(this); return START_NOT_STICKY }
            ACT_STOP_SELF -> { release(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); return START_NOT_STICKY }
        }
        val playing = if (i?.action == ACT_PLAY) true else if (i?.action == ACT_PAUSE) false else MediaCtl.flow.playing
        post(playing)
        return START_NOT_STICKY
    }

    private fun post(playing: Boolean) {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CH) == null) nm.createNotificationChannel(NotificationChannel(CH, L.t(R.string.s_bgmedia_channel), NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        val s = sess ?: MediaSession(this, "TIWARI").also { ms ->
            ms.setCallback(object : MediaSession.Callback() {
                override fun onPlay() { MediaCtl.ms?.play() }
                override fun onPause() { MediaCtl.ms?.pause() }
                override fun onStop() { MediaCtl.ms?.stop(); MediaCtl.endAll(this@MediaService) }
            })
            ms.isActive = true; sess = ms
        }
        s.setPlaybackState(PlaybackState.Builder().setActions((if (MediaCtl.flow.canPlay()) PlaybackState.ACTION_PLAY else 0L) or (if (MediaCtl.flow.canPause()) PlaybackState.ACTION_PAUSE else 0L) or (if (MediaCtl.flow.canStop()) PlaybackState.ACTION_STOP else 0L))
            .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f).build())
        val n = build(this, MediaCtl.flow.title, playing, s.sessionToken, MediaCtl.flow.features)
        try {
            if (android.os.Build.VERSION.SDK_INT >= 29) startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(NID, n)
        } catch (e: IllegalStateException) { MediaCtl.endAll(this); return }   // includes ForegroundServiceStartNotAllowedException
        catch (e: SecurityException) { MediaCtl.endAll(this); return }
        h.removeCallbacks(idle)
        if (playing) takeFocus() else h.postDelayed(idle, 10 * 60 * 1000L)
    }


    private fun takeFocus() {
        if (focus != null) return
        val am = getSystemService(AudioManager::class.java)
        lateinit var r: AudioFocusRequest
        r = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_UNKNOWN).build())
            .setOnAudioFocusChangeListener({ c ->
                // A released/replaced request must not interrupt the current tab.
                if (focus !== r) return@setOnAudioFocusChangeListener
                if (c == AudioManager.AUDIOFOCUS_LOSS) focus = null
                val g = when (c) {
                    AudioManager.AUDIOFOCUS_GAIN -> org.mozilla.geckoview.MediaSession.SYSTEM_AUDIO_FOCUS_GAIN
                    AudioManager.AUDIOFOCUS_LOSS -> org.mozilla.geckoview.MediaSession.SYSTEM_AUDIO_FOCUS_PERMANENT_LOSS
                    else -> org.mozilla.geckoview.MediaSession.SYSTEM_AUDIO_FOCUS_TRANSIENT_LOSS
                }
                MediaCtl.ms?.notifySystemAudioFocusChange(g)
            }, h).build()
        // Failure is not ownership. No delayed gain is requested; a later user/media
        // event may retry. Explicitly interrupt Gecko rather than continue without focus.
        val result = try { am.requestAudioFocus(r) } catch (e: Exception) { AudioManager.AUDIOFOCUS_REQUEST_FAILED }
        if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            focus = r
            MediaCtl.ms?.notifySystemAudioFocusChange(org.mozilla.geckoview.MediaSession.SYSTEM_AUDIO_FOCUS_GAIN)
        } else {
            MediaCtl.ms?.notifySystemAudioFocusChange(org.mozilla.geckoview.MediaSession.SYSTEM_AUDIO_FOCUS_PERMANENT_LOSS)
        }
    }

    private fun release() {
        h.removeCallbacks(idle)
        val old = focus
        focus = null
        old?.let { try { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) } catch (e: Exception) { } }
        try { sess?.release() } catch (e: Exception) { }
        sess = null
    }

    override fun onDestroy() { release(); super.onDestroy() }

    companion object {
        private fun action(c: Context, a: String, label: Int, icon: Int, rc: Int): Notification.Action =
            Notification.Action.Builder(Icon.createWithResource(c, icon), L.t(label),
                PendingIntent.getService(c, rc, Intent(c, MediaService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE)).build()

        /** Notification tied to a MediaSession token; buttons only for what the page's media supports. */
        fun build(c: Context, rawTitle: String, playing: Boolean, token: MediaSession.Token, features: Long): Notification {
            val b = Notification.Builder(c, CH).setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(rawTitle.ifEmpty { "TIWARI" }).setOnlyAlertOnce(true)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setContentIntent(PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE))
            val compact = ArrayList<Int>(); var n = 0
            if (playing && features and 2L != 0L) { b.addAction(action(c, ACT_PAUSE, R.string.s_pause, android.R.drawable.ic_media_pause, 1)); compact.add(n++) }
            if (!playing && features and 1L != 0L) { b.addAction(action(c, ACT_PLAY, R.string.s_play, android.R.drawable.ic_media_play, 2)); compact.add(n++) }
            if (features and 4L != 0L) { b.addAction(action(c, ACT_STOP, R.string.s_stop, android.R.drawable.ic_menu_close_clear_cancel, 3)); compact.add(n++) }
            return b.setStyle(Notification.MediaStyle().setMediaSession(token).setShowActionsInCompactView(*compact.toIntArray())).setOngoing(playing).build()
        }
        const val CH = "tiwari_media"; const val NID = 4107
        const val ACT_PLAY = "com.tiwari.browser.MEDIA_PLAY"; const val ACT_PAUSE = "com.tiwari.browser.MEDIA_PAUSE"
        const val ACT_STOP = "com.tiwari.browser.MEDIA_STOP"; const val ACT_STOP_SELF = "com.tiwari.browser.MEDIA_STOP_SELF"
    }
}

/** Bridge between GeckoView's per-tab media callbacks and the service. Main thread only. */
object MediaCtl {
    val flow = MediaFlow()
    private val closed = java.util.Collections.newSetFromMap(java.util.WeakHashMap<GeckoSession, Boolean>())
    var ms: org.mozilla.geckoview.MediaSession? = null
    private fun run(c: Context, a: MediaFlow.Act) {
        when (a) {
            MediaFlow.Act.NONE -> {}
            MediaFlow.Act.STOP -> { ms = null; try { c.startService(Intent(c, MediaService::class.java).setAction(MediaService.ACT_STOP_SELF)) } catch (e: Exception) { } }
            else -> try { c.startForegroundService(Intent(c, MediaService::class.java)) } catch (e: IllegalStateException) { /* background start not allowed (ForegroundServiceStartNotAllowedException): no notification, playback unaffected */ }
            catch (e: SecurityException) { }
        }
    }
    fun endAll(c: Context) { run(c, flow.disable()) }

    fun delegate(c: Context, session: GeckoSession, priv: Boolean): org.mozilla.geckoview.MediaSession.Delegate = object : org.mozilla.geckoview.MediaSession.Delegate {
        private var last = ""; private var lastF = 0L
        override fun onFeatures(s: GeckoSession, m: org.mozilla.geckoview.MediaSession, f: Long) { lastF = f; if (session !in closed) run(c, flow.feat(session, f)) }
        override fun onActivated(s: GeckoSession, m: org.mozilla.geckoview.MediaSession) { PlayState.attach(session) { m.pause() }; MuteCtl.activated(session, m); if (flow.owner === session || flow.owner == null) ms = m }
        override fun onMetadata(s: GeckoSession, m: org.mozilla.geckoview.MediaSession, md: org.mozilla.geckoview.MediaSession.Metadata) { if (session in closed) return; last = MediaFlow.clean(md.title); run(c, flow.meta(session, last)) }
        override fun onPlay(s: GeckoSession, m: org.mozilla.geckoview.MediaSession) { if (session in closed) return; PlayState.set(session, true); val a = flow.play(session, Cfg.bgMedia(c), priv, last); if (a != MediaFlow.Act.NONE) { ms = m; flow.feat(session, lastF) }; run(c, a) }
        override fun onPause(s: GeckoSession, m: org.mozilla.geckoview.MediaSession) { PlayState.set(session, false); run(c, flow.pause(session)) }
        override fun onStop(s: GeckoSession, m: org.mozilla.geckoview.MediaSession) { PlayState.set(session, false); run(c, flow.end(session)) }
        override fun onDeactivated(s: GeckoSession, m: org.mozilla.geckoview.MediaSession) { PlayState.set(session, false); MuteCtl.deactivated(session); run(c, flow.end(session)) }
    }
    fun tabClosed(c: Context, session: GeckoSession) { closed.add(session); run(c, flow.end(session)) }
}
