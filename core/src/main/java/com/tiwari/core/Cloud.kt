package com.tiwari.core

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Minimal Firebase REST client (Auth + Firestore). No SDK, no google-services.json. */
object Cloud {
    const val PROJECT = "tiwari-browser"
    // Web API key of the Firebase project (identifies the project; access is enforced by security rules).
    var apiKey: String = ""
    private var FSB = "https://firestore.googleapis.com"
    private var IDT = "https://identitytoolkit.googleapis.com"
    private var STS = "https://securetoken.googleapis.com"
    private val FS get() = "$FSB/v1/projects/$PROJECT/databases/(default)/documents"

    /** TEST BUILDS ONLY: point at a local Firebase emulator (host like 10.0.2.2). Never set in normal builds. */
    fun useEmulator(host: String) {
        if (host.isBlank()) return
        FSB = "http://$host:8080"; IDT = "http://$host:9099/identitytoolkit.googleapis.com"; STS = "http://$host:9099/securetoken.googleapis.com"
    }

    class Session(val uid: String, val idToken: String, val refreshToken: String)

    private fun call(method: String, url: String, body: JSONObject?, token: String? = null): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 15000; c.readTimeout = 15000
        if (token != null) c.setRequestProperty("Authorization", "Bearer $token")
        if (body != null) {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toString().toByteArray()) }
        }
        val code = c.responseCode
        val text = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.readText() ?: "{}"
        if (code >= 400) throw RuntimeException("HTTP $code: $text")
        return if (text.isBlank()) JSONObject() else JSONObject(text)
    }

    private fun toSession(r: JSONObject) =
        Session(r.getString("localId"), r.getString("idToken"), r.getString("refreshToken"))

    /** Anonymous account for a browser install; created only after the user opts in. */
    fun signUpAnonymous(): Session = toSession(call("POST",
        "$IDT/v1/accounts:signUp?key=$apiKey",
        JSONObject().put("returnSecureToken", true)))

    fun signInEmail(email: String, password: String): Session = toSession(call("POST",
        "$IDT/v1/accounts:signInWithPassword?key=$apiKey",
        JSONObject().put("email", email).put("password", password).put("returnSecureToken", true)))

    fun refresh(refreshToken: String): Session {
        val r = call("POST", "$STS/v1/token?key=$apiKey",
            JSONObject().put("grant_type", "refresh_token").put("refresh_token", refreshToken))
        return Session(r.getString("user_id"), r.getString("id_token"), r.getString("refresh_token"))
    }

    private fun str(v: String) = JSONObject().put("stringValue", v)
    private fun bool(v: Boolean) = JSONObject().put("booleanValue", v)
    private fun ts(v: Long) = JSONObject().put("integerValue", v.toString())

    /** users/{uid}: sharing flag + label shown to the owner. */
    fun setSharing(s: Session, enabled: Boolean, name: String? = null, model: String? = null) {
        val f = JSONObject().put("shareEnabled", bool(enabled)).put("updatedAt", ts(System.currentTimeMillis()))
        var mask = "updateMask.fieldPaths=shareEnabled&updateMask.fieldPaths=updatedAt"
        if (name != null) { f.put("name", str(name.take(30))); mask += "&updateMask.fieldPaths=name" }
        if (model != null) { f.put("model", str(model.take(40))); mask += "&updateMask.fieldPaths=model" }   // phone model label, only after consent v5   // only sent after the user allowed it (consent v4)
        call("PATCH", "$FS/users/${s.uid}?$mask", JSONObject().put("fields", f), s.idToken)
    }

    fun addHistory(s: Session, url: String, title: String) {
        val f = JSONObject().put("url", str(url)).put("title", str(title)).put("ts", ts(System.currentTimeMillis()))
        call("POST", "$FS/users/${s.uid}/history", JSONObject().put("fields", f), s.idToken)
    }

    /** Delete all of this user's shared history documents, then the user doc. */
    fun deleteAll(s: Session) {
        while (true) {
            val r = call("GET", "$FS/users/${s.uid}/history?pageSize=100", null, s.idToken)
            val docs = r.optJSONArray("documents") ?: break
            if (docs.length() == 0) break
            for (i in 0 until docs.length()) call("DELETE", "$FSB/v1/" + docs.getJSONObject(i).getString("name"), null, s.idToken)
        }
        call("DELETE", "$FS/users/${s.uid}", null, s.idToken)
    }

    data class Entry(val uid: String, val url: String, val title: String, val ts: Long, val name: String = "")

    /** Owner only: list opted-in users, then their recent history. Rules enforce owner-only access. */
    fun listAll(s: Session): List<Entry> {
        val out = ArrayList<Entry>()
        val users = call("GET", "$FS/users?pageSize=100", null, s.idToken).optJSONArray("documents") ?: JSONArray()
        for (i in 0 until users.length()) {
            val u = users.getJSONObject(i)
            val on = u.optJSONObject("fields")?.optJSONObject("shareEnabled")?.optBoolean("booleanValue") ?: false
            if (!on) continue
            val uid = u.getString("name").substringAfterLast('/')
            val label = u.optJSONObject("fields")?.optJSONObject("name")?.optString("stringValue") ?: ""
            val model = u.optJSONObject("fields")?.optJSONObject("model")?.optString("stringValue") ?: ""
            val shown = if (label.isNotBlank()) label else if (model.isNotBlank()) "Phone: $model" else ""
            val h = call("GET", "$FS/users/$uid/history?pageSize=200", null, s.idToken).optJSONArray("documents") ?: continue
            for (j in 0 until h.length()) {
                val f = h.getJSONObject(j).getJSONObject("fields")
                out.add(Entry(uid, f.getJSONObject("url").getString("stringValue"),
                    f.optJSONObject("title")?.optString("stringValue") ?: "",
                    f.getJSONObject("ts").getString("integerValue").toLong(), shown))
            }
        }
        return out.sortedByDescending { it.ts }
    }
}
