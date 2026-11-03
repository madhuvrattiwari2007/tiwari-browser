package com.tiwari.browser

import org.json.JSONArray
import org.json.JSONObject

/** Named sets of open pages ("sessions") saved on this phone. Only web addresses of normal tabs are kept; private tabs are never saved. */
object TabSessions {
    const val MAX_SESSIONS = 20
    const val MAX_URLS = 50
    data class Session(val name: String, val time: Long, val urls: List<String>)

    fun decode(json: String?): List<Session> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val a = JSONArray(json)
            (0 until a.length()).mapNotNull { i ->
                val o = a.optJSONObject(i) ?: return@mapNotNull null
                val n = o.optString("n", "").trim(); val u = o.optJSONArray("u") ?: return@mapNotNull null
                val urls = (0 until u.length()).map { u.optString(it, "") }.filter { Bookmarks.valid(it) }.take(MAX_URLS)
                if (n.isEmpty() || urls.isEmpty()) null else Session(n.take(30), o.optLong("t", 0), urls)
            }
        } catch (e: Exception) { emptyList() }
    }

    fun encode(list: List<Session>): String {
        val a = JSONArray()
        list.take(MAX_SESSIONS).forEach { s -> a.put(JSONObject().put("n", s.name).put("t", s.time).put("u", JSONArray(s.urls))) }
        return a.toString()
    }

    /** Addresses worth saving: valid web addresses, no repeats, first MAX_URLS. */
    fun cleanUrls(urls: List<String>): List<String> = urls.filter { Bookmarks.valid(it) }.distinct().take(MAX_URLS)

    /** Newest first. Saving under a name that already exists (any letter case) replaces that session. Nothing is added when there are no usable addresses or no name. */
    fun add(list: List<Session>, name: String, urls: List<String>, time: Long): List<Session> {
        val n = name.trim().take(30); val u = cleanUrls(urls)
        if (n.isEmpty() || u.isEmpty()) return list
        return (listOf(Session(n, time, u)) + list.filter { !it.name.equals(n, true) }).take(MAX_SESSIONS)
    }

    fun remove(list: List<Session>, name: String): List<Session> = list.filter { it.name != name }
}
