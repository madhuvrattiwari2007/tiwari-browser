package com.tiwari.browser

import org.json.JSONObject
import java.security.SecureRandom

/** Pure decision logic for the secure page bridge (extension page <-> app, text kept in memory, never in an address).
 *  Nothing here logs or stores message text. The caller supplies facts read from the engine's sender object. */
object BridgeGate {
    const val PORT = "tiwariSecure"
    const val EXT_ID = "secure@tiwari.local"
    const val MAX_BYTES = 64_000
    val KINDS = setOf("notes", "offline", "passgen", "doc")
    class Sender(val portName: String, val extId: String?, val isExtensionEnv: Boolean, val url: String?, val isCurrentTabPage: Boolean)
    fun newToken(): String { val b = ByteArray(24); SecureRandom().nextBytes(b); return b.joinToString("") { "%02x".format(it) } }
    /** A port is accepted only for our extension's own page, shown right now in the tab that asked. The id alone is not enough. */
    fun acceptPort(s: Sender, pageBase: String): Boolean =
        s.portName == PORT && s.extId == EXT_ID && s.isExtensionEnv && s.isCurrentTabPage &&
            s.url != null && (s.url == pageBase || s.url.startsWith("$pageBase?") || s.url.startsWith("$pageBase#")) && pageBase.startsWith("moz-extension://")
    sealed class Msg { class Ok(val kind: String, val op: String, val body: JSONObject) : Msg(); object Bad : Msg() }
    /** One message: strict JSON object, {tok,k,op,b}. Wrong token, unknown kind, oversize or malformed input is dropped without a trace of its text. */
    fun parse(raw: Any?, token: String): Msg {
        val o = raw as? JSONObject ?: return Msg.Bad
        if (o.toString().toByteArray(Charsets.UTF_8).size > MAX_BYTES) return Msg.Bad
        val tok = o.opt("tok") as? String ?: return Msg.Bad
        if (token.isEmpty() || !java.security.MessageDigest.isEqual(tok.toByteArray(), token.toByteArray())) return Msg.Bad
        val k = o.opt("k") as? String ?: return Msg.Bad
        val op = o.opt("op") as? String ?: return Msg.Bad
        if (k !in KINDS || !Regex("[a-z]{1,16}").matches(op)) return Msg.Bad
        val b = o.opt("b"); if (b != null && b !is JSONObject) return Msg.Bad
        return Msg.Ok(k, op, (b as? JSONObject) ?: JSONObject())
    }
    /** Last check on every reply before it leaves for the page: a reply over the paging budget is never sent (and never cut): the page gets a plain error instead. PortPaging keeps documents under the budget; this only catches what it did not. */
    fun overBudget(r: JSONObject): Boolean = r.toString().toByteArray(Charsets.UTF_8).size > PortPaging.REPLY_MAX
    fun guardReply(r: JSONObject): JSONObject = if (overBudget(r)) JSONObject().put("c", "err") else r
}
