package com.tiwari.browser

import org.json.JSONObject
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension

/** Installs the built-in "secure pages" extension and accepts its Port only through BridgeGate. Private text lives in memory here and in the page; it never goes in an address.
 *  Not yet wired to a user-visible page: nothing calls [pageUrl] for loading until a secure page is enabled and checked on a phone. */
/** Pages of the secure extension hold private text; the window must be capture-blocked while one is current. */
fun isSecureUrl(u: String?, base: String?): Boolean = u != null && base != null && base.startsWith("moz-extension://") && (u == base || u.startsWith("$base?") || u.startsWith("$base#"))

/** Window FLAG_SECURE decision: on while a PRIVATE tab is current (recents/screenshot protection, Chrome-incognito parity), or while a secure-extension page is current (unless the diagnostic flag-off build). Pure; MainActivity applies it on every tab/page change. */
fun secureWindowOn(priv: Boolean, url: String?, base: String?, diagOff: Boolean): Boolean = priv || (isSecureUrl(url, base) && !diagOff)

/** The secure page address for a private page, or null when that page is not served there or the extension address is not known yet. Only a fixed page name is added; no text. */
fun secureUrlFor(base: String?, pg: InternalPages.Page): String? {
    if (!InternalDocs.secureServes(pg)) return null
    val n = InternalDocs.nameOf(pg)
    return if (base != null && base.startsWith("moz-extension://")) "$base?p=$n" else null
}

/** What opening an internal page should do under the secure transport. Pure decision; MainActivity performs it. Wait means the extension is not installed yet: the caller retries briefly and then says so, never a silent native screen. */
sealed class SecureOpen {
    data class Load(val url: String) : SecureOpen()
    object Wait : SecureOpen()
    object PrivateRefused : SecureOpen()
    object NotSecure : SecureOpen()
}
fun secureOpenOf(base: String?, pg: InternalPages.Page, priv: Boolean, on: Boolean): SecureOpen {
    if (!on || !InternalDocs.secureServes(pg)) return SecureOpen.NotSecure
    if (priv && pg != InternalPages.Page.PASSGEN) return SecureOpen.PrivateRefused
    val u = secureUrlFor(base, pg) ?: return SecureOpen.Wait
    return SecureOpen.Load(u)
}

/** Our extension page from any of its URLs, without the live base (unknown before install). Only our built-in extension serves page.html?p=<name>; null for anything else. */
fun securePageOf(u: String?): InternalPages.Page? {
    if (u == null || !u.startsWith("moz-extension://") || !u.contains("/page.html?")) return null
    val n = Regex("[?&]p=([a-z_]{1,16})(?:&|#|$)").find(u)?.groupValues?.get(1) ?: return null
    return InternalPages.Page.values().firstOrNull { InternalDocs.secureServes(it) && InternalDocs.nameOf(it) == n }
}

/** Display only: the tiwari:// address for a secure extension page (page.html?p=<name>), so the internal moz-extension URL is never shown in the address bar. Null for anything else. */
fun secureAddressOf(u: String?, base: String?): String? {
    if (!isSecureUrl(u, base)) return null
    val n = Regex("[?&]p=([a-z_]{1,16})(?:&|#|$)").find(u!!)?.groupValues?.get(1) ?: return null
    val pg = InternalPages.Page.values().firstOrNull { InternalDocs.nameOf(it) == n } ?: return null
    return if (InternalDocs.secureServes(pg)) InternalDocs.addrOf(pg) else null
}

class SecureBridge(private val currentSession: () -> GeckoSession?, private val onMsg: (BridgeGate.Msg.Ok, reply: (JSONObject) -> Unit) -> Unit) {
    @Volatile var pageUrl: String? = null; private set
    private var port: WebExtension.Port? = null
    private var token = ""
    @Volatile private var delegate: WebExtension.MessageDelegate? = null
    @Volatile private var extRef: WebExtension? = null
    private val pending = mutableListOf<GeckoSession>()
    /** An extension PAGE in a tab connects through that tab's session, not the extension-wide delegate: register the same delegate (same checks) on every tab session. */
    fun attach(session: GeckoSession) {
        val d = delegate; val e = extRef
        if (d == null || e == null) { synchronized(pending) { pending.add(session) }; return }
        try { session.webExtensionController.setMessageDelegate(e, d, BridgeGate.PORT); TestEvidence.log("secure_session_delegate") } catch (x: Exception) { TestEvidence.log("secure_session_delegate_failed") }
    }
    fun install(rt: GeckoRuntime) {
        try {
            rt.webExtensionController.ensureBuiltIn("resource://android/assets/secure/", BridgeGate.EXT_ID).then({ ext ->
                if (ext != null) {
                    pageUrl = ext.metaData.baseUrl + "page.html"; TestEvidence.log("ext_installed")
                    val dlg = object : WebExtension.MessageDelegate {
                        override fun onConnect(p: WebExtension.Port) {
                            val s = p.sender
                            val ok = BridgeGate.acceptPort(BridgeGate.Sender(p.name, s.webExtension.id, s.environmentType == WebExtension.MessageSender.ENV_TYPE_EXTENSION, s.url,
                                s.session != null && s.session === currentSession()), pageUrl ?: "")
                            TestEvidence.log("port_" + (if (ok) "accepted" else "refused"))
                            if (!ok) { p.disconnect(); return }
                            InternalDocs.pushRefresh = { try { port?.postMessage(JSONObject().put("c", "refresh").put("tok", token)) } catch (e: Exception) { } }
                            port?.disconnect(); port = p; token = BridgeGate.newToken()
                            p.setDelegate(object : WebExtension.PortDelegate {
                                override fun onPortMessage(message: Any, q: WebExtension.Port) {
                                    if (q !== port) return
                                    val m = BridgeGate.parse(message, token)
                                    if (m !is BridgeGate.Msg.Ok) TestEvidence.log("msg_refused")
                                    if (m is BridgeGate.Msg.Ok) TestEvidence.log("msg_ok op=" + m.op + " page=" + m.body.optString("p").take(16) + " cls=" + BridgeGate.actClass(m.op, m.body) + BridgeGate.actGeo(m.body))
                                    if (m is BridgeGate.Msg.Ok) onMsg(m) { r -> try { val over = BridgeGate.overBudget(r.put("tok", token)); if (over) TestEvidence.log("reply_over_budget_refused"); val rr = BridgeGate.guardReply(r).put("tok", token); TestEvidence.log("doc_reply bytes=" + rr.toString().toByteArray(Charsets.UTF_8).size + " page=" + m.body.optString("p").take(16)); q.postMessage(rr) } catch (e: Exception) { } }
                                }
                                override fun onDisconnect(q: WebExtension.Port) { if (q === port) { val g0 = InternalDocs.authGen(); port = null; token = ""; InternalDocs.wipeSecure(); TestEvidence.log("port_disconnect_wiped"); TestEvidence.log("port_drop_state port_null=" + (port == null) + " token_empty=" + token.isEmpty() + " secure_state_empty=" + InternalDocs.secureStateEmpty() + " auth_gen_bumped=" + (InternalDocs.authGen() != g0)) } }
                            })
                            try { p.postMessage(JSONObject().put("c", "hello").put("tok", token)) } catch (e: Exception) { }
                        }
                    }
                    delegate = dlg; extRef = ext
                    ext.setMessageDelegate(dlg, BridgeGate.PORT)
                    synchronized(pending) { pending.forEach { se -> try { se.webExtensionController.setMessageDelegate(ext, dlg, BridgeGate.PORT); TestEvidence.log("secure_session_delegate_late") } catch (e: Exception) { TestEvidence.log("secure_session_delegate_failed") } }; pending.clear() }
                }
                GeckoResult.fromValue(null)
            }, { GeckoResult.fromValue(null) })
        } catch (e: Exception) { }
    }
}
