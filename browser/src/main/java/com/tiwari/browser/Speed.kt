package com.tiwari.browser

import org.json.JSONObject
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension

/**
 * Per-tab video speed: the thin engine half. All steps, state and message shapes live in
 * SpeedTool (unit tested). The bundled vspeed extension (assets/vspeed/) does the page-side work.
 *
 * Routing contract (verified against the GeckoView 158 docs and the pinned AAR):
 * - The content script connects with browser.runtime.connectNative("tiwariSpeed"); because it is a
 *   content script, the manifest carries nativeMessaging + nativeMessagingFromContent +
 *   geckoViewAddons (all three, per the GeckoView web-extensions doc).
 * - Content-script connects land on THIS session's WebExtension.SessionController delegate, so a
 *   speed set in one tab can never reach another tab. sender.environmentType must be
 *   ENV_TYPE_CONTENT_SCRIPT.
 * - all_frames=true means EVERY frame of the tab connects its own port, so ports are tracked as a
 *   SET per session and every message is broadcast to all of them (iframe players get the speed too).
 * - The content script answers {"ack": rate}; apply() reports SENT, and [onAck] confirms delivery.
 *   No ack within the caller's patience means the page was not ready - say so, never claim applied.
 */
object Speed {

    private const val EXT_ID = "vspeed@tiwari.local"
    private const val MSG = "tiwariSpeed"

    /** All live content-script ports per tab session (one per frame). */
    private val ports = java.util.concurrent.ConcurrentHashMap<GeckoSession, MutableSet<WebExtension.Port>>()

    /** Installs the bundled extension once (same pattern as the account-check extension). */
    fun install(runtime: GeckoRuntime, sessions: () -> List<GeckoSession>, onReady: (WebExtension) -> Unit = {}) {
        try {
            runtime.webExtensionController.ensureBuiltIn("resource://android/assets/vspeed/", EXT_ID)
                .then({ ext: WebExtension? ->
                    if (ext != null) onReady(ext)
                    org.mozilla.geckoview.GeckoResult.fromValue<Void>(null)
                }, { _: Throwable -> org.mozilla.geckoview.GeckoResult.fromValue<Void>(null) })
        } catch (e: Exception) { }
    }

    /** Wires one tab's session to accept its frames' ports. Call when a tab is created. */
    fun attach(session: GeckoSession, ext: WebExtension, onNight: (Boolean, Boolean) -> Unit = { _, _ -> }, onAck: (Double, Int, Int) -> Unit = { _, _, _ -> }) {
        try {
            session.webExtensionController.setMessageDelegate(ext, object : WebExtension.MessageDelegate {
                override fun onConnect(port: WebExtension.Port) {
                    if (port.name != MSG || port.sender.webExtension.id != EXT_ID ||
                        port.sender.environmentType != WebExtension.MessageSender.ENV_TYPE_CONTENT_SCRIPT) { port.disconnect(); return }
                    val set = ports.getOrPut(session) { java.util.Collections.synchronizedSet(mutableSetOf()) }
                    set.add(port)
                    port.setDelegate(object : WebExtension.PortDelegate {
                        override fun onPortMessage(message: Any, p: WebExtension.Port) {
                            (message as? JSONObject)?.let { j -> if (j.has("nightAck")) { onNight(j.optBoolean("nightAck", false), j.optInt("ok", 0) == 1); return } }
                            val ack = (message as? JSONObject)?.optDouble("ack", Double.NaN) ?: Double.NaN
                            val media = (message as? JSONObject)?.optInt("media", 0) ?: 0
                            if (!ack.isNaN() && SpeedTool.validOrNull(ack) != null) onAck(ack, media, (message as? JSONObject)?.optInt("ok", 0) ?: 0)
                        }
                        override fun onDisconnect(p: WebExtension.Port) {
                            ports[session]?.remove(p)
                            if (ports[session]?.isEmpty() == true) ports.remove(session)
                        }
                    })
                }
            }, MSG)
        } catch (e: Exception) { }
    }

    /** Drops a closed tab's ports so they can never receive later messages. */
    fun detach(session: GeckoSession) {
        try { ports.remove(session)?.forEach { try { it.disconnect() } catch (e: Exception) { } } } catch (e: Exception) { }
    }

    /**
     * Sends [rate] to every live frame port of [session]'s tab. [rate] must come from
     * SpeedTool.STEPS; anything else is refused before it can reach a page. Returns the number of
     * frame ports the message went to; 0 means no content script is connected yet (page loading or
     * a non-web page) - the caller must then say "try when the page is ready", not "applied".
     */
    fun apply(session: GeckoSession, rate: Double): Int = send(session, SpeedTool.messageFor(rate))

    /** Sends one of the fixed messages from SpeedTool to every live frame port of this tab. Null message sends nothing. */
    fun send(session: GeckoSession, msg: String?): Int {
        if (msg == null) return 0
        val set = ports[session] ?: return 0
        var sent = 0
        synchronized(set) {
            val it = set.iterator()
            while (it.hasNext()) {
                val p = it.next()
                try { p.postMessage(JSONObject(msg)); sent++ } catch (e: Exception) { it.remove() }
            }
        }
        return sent
    }
}
