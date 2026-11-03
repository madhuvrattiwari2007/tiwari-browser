package com.tiwari.browser

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Consent-gated: nothing is sent before the user explicitly chooses Allow (first-run prompt or the Settings switch).
 * The app sends the owner exactly one thing: this phone's model (Build.MODEL), stored under a random install id.
 * Not the typed name, not browsing, history, notifications, location, Google name or email.
 * Don't allow / turning it off asks to delete that record and the random id. Default before any choice: no send.
 */
interface Remote {
    fun signUp(): InstallApi.Session
    fun refresh(rt: String): InstallApi.Session
    fun put(s: InstallApi.Session, model: String)
    fun deleteRecord(s: InstallApi.Session)
    fun deleteAccount(s: InstallApi.Session)
}

class InstallApi(private val key: String, private val project: String = "tiwari-browser",
                 private val fsBase: String = "https://firestore.googleapis.com",
                 private val idtBase: String = "https://identitytoolkit.googleapis.com",
                 private val stsBase: String = "https://securetoken.googleapis.com") : Remote {
    class Session(val uid: String, val idToken: String, val refreshToken: String)
    private val fs get() = "$fsBase/v1/projects/$project/databases/(default)/documents"

    private fun call(method: String, url: String, body: JSONObject?, token: String? = null): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method   // PATCH works with Android's HttpURLConnection (same as the earlier proven client)
        c.connectTimeout = 15000; c.readTimeout = 15000
        if (token != null) c.setRequestProperty("Authorization", "Bearer $token")
        if (body != null) { c.doOutput = true; c.setRequestProperty("Content-Type", "application/json"); c.outputStream.use { it.write(body.toString().toByteArray()) } }
        val code = c.responseCode
        val text = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.readText() ?: "{}"
        if (code >= 400) throw RuntimeException("HTTP $code")
        return if (text.isBlank()) JSONObject() else JSONObject(text)
    }

    override fun signUp(): Session { val r = call("POST", "$idtBase/v1/accounts:signUp?key=$key", JSONObject().put("returnSecureToken", true))
        return Session(r.getString("localId"), r.getString("idToken"), r.getString("refreshToken")) }
    override fun refresh(rt: String): Session { val r = call("POST", "$stsBase/v1/token?key=$key", JSONObject().put("grant_type", "refresh_token").put("refresh_token", rt))
        return Session(r.getString("user_id"), r.getString("id_token"), r.getString("refresh_token")) }

    /** The whole payload. Only this one field is ever written (updateMask lists it, nothing else). */
    fun payload(model: String): JSONObject = JSONObject().put("fields", JSONObject()
        .put("model", JSONObject().put("stringValue", model.take(40))))
    override fun put(s: Session, model: String) {
        call("PATCH", "$fs/users/${s.uid}?updateMask.fieldPaths=model", payload(model), s.idToken) }
    override fun deleteRecord(s: Session) { call("DELETE", "$fs/users/${s.uid}", null, s.idToken) }
    override fun deleteAccount(s: Session) { call("POST", "$idtBase/v1/accounts:delete?key=$key", JSONObject().put("idToken", s.idToken)) }
}

/** Simple key/value store (SharedPreferences in the app, a map in tests). */
interface Store { fun str(k: String): String?; fun bool(k: String, d: Boolean): Boolean; fun put(k: String, v: String); fun put(k: String, v: Boolean); fun remove(k: String) }

/** All decisions, run one at a time on a single background thread. State is read when each step runs, never captured earlier. */
class InstallLogic(private val st: Store, private val remote: Remote, private val model: String) {
    fun decided() = st.bool("shareInstallDecided", false)
    /** Off until the user has explicitly chosen; an explicit choice is stored by setEnabledNow. */
    fun enabled() = decided() && st.bool("shareInstall", false)

    /** Send the model if sharing is on and this model was not sent yet. Never runs after opt-out. */
    fun syncNow() {
        if (!enabled() || st.str("iiSentModel") == model) return
        try {
            val rt = st.str("iiRefresh")
            val s = try { if (rt != null) remote.refresh(rt) else remote.signUp() } catch (e: Exception) { if (rt != null && (e.message ?: "").contains("HTTP 400")) { st.remove("iiRefresh"); remote.signUp() } else throw e }
            st.put("iiRefresh", s.refreshToken)
            if (!enabled()) return            // switched off while we were signing in: stopNow() will delete the id
            remote.put(s, model)
            st.put("iiSentModel", model)
        } catch (e: Exception) { }
    }

    /** Opt-out: delete the record and the random id. Retried at next start until it succeeds. Never creates anything. */
    fun stopNow() {
        st.remove("iiSentModel")
        val rt = st.str("iiRefresh")
        if (rt == null) { st.put("iiPendingDelete", false); return }
        st.put("iiPendingDelete", true)
        try {
            val s = try { remote.refresh(rt) } catch (e: Exception) {
                if ((e.message ?: "").contains("HTTP 400")) { st.remove("iiRefresh"); st.put("iiPendingDelete", false); return }   // id already gone
                throw e }
            try { remote.deleteRecord(s) } catch (e: Exception) { if (!(e.message ?: "").contains("404")) throw e }
            remote.deleteAccount(s)
            st.remove("iiRefresh"); st.put("iiPendingDelete", false)
        } catch (e: Exception) { }
    }

    /** At app start. */
    fun resumeNow() { if (!enabled()) { if (st.bool("iiPendingDelete", false)) stopNow() } else syncNow() }
    fun setEnabledNow(on: Boolean) { st.put("shareInstallDecided", true); st.put("shareInstall", on); if (on) st.put("iiPendingDelete", false) }
}

object InstallInfo {
    private val io = Executors.newSingleThreadExecutor { r -> Thread(r).apply { isDaemon = true } }
    private fun prefs(c: Context) = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE)
    /** Only a real Google web API key enables any of this; placeholder keys make every path inert. */
    fun available() = BuildConfig.API_KEY.startsWith("AIza")
    fun decided(c: Context) = prefs(c).getBoolean("shareInstallDecided", false)
    fun enabled(c: Context) = decided(c) && prefs(c).getBoolean("shareInstall", false)
    fun model(): String = android.os.Build.MODEL ?: ""
    const val EXPLAIN = "If you allow, this app sends this phone's model (for example V2347) to the app owner, saved under a random install ID created for this app. It sends no other data of yours to the owner: not your name, browsing, history, location or notifications. Like any internet request, the connection itself reaches Google's servers and carries what every request does, such as your network address. Nothing is sent before you choose. Turn the switch off later to stop and delete what was sent."

    private fun logic(c: Context): InstallLogic {
        val p = prefs(c.applicationContext)
        val store = object : Store {
            override fun str(k: String) = p.getString(k, null)
            override fun bool(k: String, d: Boolean) = p.getBoolean(k, d)
            override fun put(k: String, v: String) { p.edit().putString(k, v).apply() }
            override fun put(k: String, v: Boolean) { p.edit().putBoolean(k, v).apply() }
            override fun remove(k: String) { p.edit().remove(k).apply() } }
        return InstallLogic(store, InstallApi(BuildConfig.API_KEY), model())
    }
    fun resume(c: Context) { if (available()) { val l = logic(c); io.execute { l.resumeNow() } } }
    fun sync(c: Context) { if (available()) { val l = logic(c); io.execute { l.syncNow() } } }
    fun setEnabled(c: Context, on: Boolean) { if (!available()) return; val l = logic(c); l.setEnabledNow(on)
        io.execute { if (on) l.syncNow() else l.stopNow() } }
    /** The first-run choice. Allow starts the one-model send; Don't allow never sends and cleans any earlier record. */
    fun decide(c: Context, allow: Boolean) = setEnabled(c, allow)
}
