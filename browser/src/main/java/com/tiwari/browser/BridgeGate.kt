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
    /** TEST_BUILD diagnostics only: maps an internal-page act to a fixed action CLASS. The allowlist is
     *  explicit and fixed at build time; the raw key, its row index, every value, URL and any user text are
     *  NEVER logged - an unlisted or malformed key reports as "other". */
    private val ACT_CLASSES = setOf(
        "rl.move", "rl.rm", "rl.open", "rl.tab", "rl.copy", "rl.sort", "rl.all.ask", "rl.all.ok",
        "lc.in", "lc.clear", "lc.copy", "lc.open",
        "pg.gen", "pg.copy", "pg.len",
        "note.new", "note.orig.copy",
        "off.read", "off.del", "off.all", "off.back", "off.left", "off.orig", "off.recover", "off.reset", "off.search",
        "bm.ad", "bm.rm", "bm.mv", "bm.open", "bm.cp", "bm.rn", "bm.pin", "bm.pt", "bm.nt", "bm.sh", "bm.more", "bm.dup", "bm.fd", "bm.fo", "bm.fr", "bm.hall", "bm.hdel", "bm.all", "bm.export", "bm.import", "bm.paste", "bm.q", "bm.copyall", "bm.copyfound", "bm.delfound",
        "tabs.new", "tabs.q", "tabs.hist", "tabs.reopen", "tabs.restore", "tabs.select", "tabs.settings", "tabs.closeall", "tabs.bmall", "tabs.dupes", "tabs.gcur", "tabs.gsite", "tabs.cm",
        "hist.q", "hist.copyfound", "hist.export", "aa.open", "aa.refresh", "blocked.add", "blocked.rm", "autofill.svc")
    /** TEST_BUILD diagnostics only: the dispatched control's own layout at event time - fixed numbers
     *  (row rect, event point, viewport), never text, addresses or values. Absent/malformed reports empty. */
    fun actGeo(body: org.json.JSONObject): String {
        val g = body.optJSONArray("g") ?: return ""
        if (g.length() != 10) return ""
        val n = IntArray(10) { i -> val v = g.opt(i); if (v is Number) v.toInt() else return "" }
        for (i in 0..8) if (n[i] < -1_000_000 || n[i] > 1_000_000) return ""
        if (n[6] < 1 || n[6] > 20_000 || n[7] < 1 || n[7] > 20_000) return ""
        if (n[9] != 0 && n[9] != 1) return ""
        return " geo=" + n[0] + "," + n[1] + "," + n[2] + "," + n[3] + " ev=" + n[4] + "," + n[5] + " vp=" + n[6] + "," + n[7] + "," + n[8] + " sr=" + n[9]
    }
    fun actClass(op: String, body: org.json.JSONObject): String {
        if (op != "act") return op
        val q = body.optString("q")
        if (!Regex("[a-z.]{1,32}(\\.[0-9]{1,6})?").matches(q)) return "act.other"
        val fam = if (q.substringAfterLast('.').all { it.isDigit() } && q.contains('.')) q.substringBeforeLast('.') else q
        return "act." + (if (fam in ACT_CLASSES) fam else "other")
    }
    /** Last check on every reply before it leaves for the page: a reply over the paging budget is never sent (and never cut): the page gets a plain error instead. PortPaging keeps documents under the budget; this only catches what it did not. */
    fun overBudget(r: JSONObject): Boolean = r.toString().toByteArray(Charsets.UTF_8).size > PortPaging.REPLY_MAX
    fun guardReply(r: JSONObject): JSONObject = if (overBudget(r)) JSONObject().put("c", "err") else r
}
