package com.tiwari.browser

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** History kept only on this phone, in the app's private storage. Normal tabs only (callers never pass private tabs). Never uploaded. */
object LocalHistory {
    class Item(val url: String, var title: String, val ts: Long)
    private const val MAX = 500
    private val lock = Any()
    private fun file(c: Context) = File(c.filesDir, "local_history.json")

    private fun read(c: Context): MutableList<Item> {
        val out = ArrayList<Item>()
        try {
            val f = file(c); if (!f.exists()) return out
            val a = JSONArray(f.readText())
            for (i in 0 until a.length()) { val o = a.getJSONObject(i); out.add(Item(o.getString("u"), o.optString("t"), o.getLong("ts"))) }
        } catch (e: Exception) { }
        return out
    }
    private fun write(c: Context, l: List<Item>) {
        val a = JSONArray(); l.forEach { a.put(JSONObject().put("u", it.url).put("t", it.title).put("ts", it.ts)) }
        file(c).writeText(a.toString())
    }

    fun add(c: Context, url: String, title: String) = synchronized(lock) {
        if (!(url.startsWith("http://") || url.startsWith("https://"))) return
        val l = read(c)
        if (l.isNotEmpty() && l.last().url == url) return
        l.add(Item(url, title, System.currentTimeMillis()))
        write(c, if (l.size > MAX) l.subList(l.size - MAX, l.size) else l)
    }
    fun setTitle(c: Context, url: String, title: String) = synchronized(lock) {
        val l = read(c); val last = l.lastOrNull() ?: return
        if (last.url == url && last.title != title) { last.title = title; write(c, l) }
    }
    fun all(c: Context): List<Item> = synchronized(lock) { read(c).asReversed() }
    /** Most-visited sites (by host) from this phone's local history, for the start page. Empty when there is none. */
    fun topSites(c: Context, n: Int): List<Pair<String, String>> = synchronized(lock) {
        val counts = LinkedHashMap<String, Int>()
        val origin = HashMap<String, String>()
        for (it in read(c)) {
            val u = try { java.net.URI(it.url) } catch (e: Exception) { continue }
            val h = u.host ?: continue
            val host = h.removePrefix("www.")
            counts[host] = (counts[host] ?: 0) + 1
            origin.putIfAbsent(host, u.scheme + "://" + h + "/")
        }
        counts.entries.sortedByDescending { it.value }.take(n).map { Pair(it.key, origin[it.key]!!) }
    }
    fun clear(c: Context) = synchronized(lock) { file(c).delete() }
}
