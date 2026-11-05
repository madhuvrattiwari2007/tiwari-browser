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
    internal var dirOverride: File? = null   // tests only
    private fun file(c: Context) = File(dirOverride ?: c.filesDir, "local_history.json")

    /** Start-page shortcuts the user removed (by host, without www). Kept on this phone only; cleared together with history. */
    private fun hiddenFile(c: Context) = File(dirOverride ?: c.filesDir, "hidden_sites.json")
    fun hiddenSites(c: Context): Set<String> = synchronized(lock) {
        val out = HashSet<String>()
        try {
            val f = hiddenFile(c); if (!f.exists()) return out
            val a = JSONArray(f.readText())
            for (i in 0 until a.length()) out.add(a.getString(i))
        } catch (e: Exception) { }
        return out
    }
    fun hideSite(c: Context, host: String) = synchronized(lock) {
        val h = host.removePrefix("www.").trim()
        if (h.isEmpty() || h.length > 100) return
        val set = hiddenSites(c).toMutableSet(); set.add(h)
        hiddenFile(c).writeText(JSONArray(set.toList()).toString())
        dataGen = dataGen + 1
    }

    fun unhideSite(c: Context, host: String) = synchronized(lock) {
        val h = host.removePrefix("www.").trim(); val set = hiddenSites(c).toMutableSet()
        if (set.remove(h)) { hiddenFile(c).writeText(JSONArray(set.toList()).toString()); dataGen = dataGen + 1 }
    }
    fun unhideAll(c: Context) = synchronized(lock) { if (hiddenSites(c).isNotEmpty()) { hiddenFile(c).writeText("[]"); dataGen = dataGen + 1 } }

    /** Sites the user pinned to the start page by address (host to origin). Kept on this phone; not cleared with history. At most [MAX_PIN]. */
    const val MAX_PIN = 8
    private fun pinFile(c: Context) = File(dirOverride ?: c.filesDir, "pinned_sites.json")
    fun pinnedSites(c: Context): List<Pair<String, String>> = synchronized(lock) {
        val out = ArrayList<Pair<String, String>>()
        try { val f = pinFile(c); if (!f.exists()) return out
            val a = JSONArray(f.readText())
            for (i in 0 until a.length()) { val o = a.getString(i); val u = try { java.net.URI(o) } catch (e: Exception) { continue }; val h = u.host?.removePrefix("www.") ?: continue
                if ((u.scheme == "https" || u.scheme == "http") && out.none { it.first == h }) out.add(Pair(h, o)) }
        } catch (e: Exception) { }
        return out
    }
    /** Pins the site of [url] (https or http only, origin kept). Returns false when the address is not a web address, is already pinned, or the list is full. */
    fun pinSite(c: Context, url: String): Boolean = synchronized(lock) {
        val u = try { java.net.URI(url.trim()) } catch (e: Exception) { return false }
        val h = u.host?.removePrefix("www.") ?: return false
        if (!(u.scheme == "https" || u.scheme == "http") || h.length > 100) return false
        val cur = pinnedSites(c); if (cur.size >= MAX_PIN || cur.any { it.first == h }) return false
        pinFile(c).writeText(JSONArray((cur + Pair(h, u.scheme + "://" + u.host + "/")).map { it.second }).toString())
        unhideSite(c, h); dataGen = dataGen + 1; return true
    }
    fun unpinSite(c: Context, host: String) = synchronized(lock) {
        val cur = pinnedSites(c); val n = cur.filter { it.first != host.removePrefix("www.") }
        if (n.size != cur.size) { pinFile(c).writeText(JSONArray(n.map { it.second }).toString()); dataGen = dataGen + 1 }
    }

    /** User-chosen start-page shortcut order (hosts without www). Kept on this phone only; cleared together with history. */
    private fun orderFile(c: Context) = File(dirOverride ?: c.filesDir, "site_order.json")
    fun siteOrder(c: Context): List<String> = synchronized(lock) {
        val out = ArrayList<String>()
        try {
            val f = orderFile(c); if (!f.exists()) return out
            val a = JSONArray(f.readText())
            for (i in 0 until a.length()) { val h = a.getString(i).trim(); if (h.isNotEmpty() && h.length <= 100 && !out.contains(h)) out.add(h) }
        } catch (e: Exception) { }
        return out
    }
    fun setSiteOrder(c: Context, hosts: List<String>) = synchronized(lock) {
        val clean = hosts.map { it.removePrefix("www.").trim() }.filter { it.isNotEmpty() && it.length <= 100 && it.matches(Regex("[A-Za-z0-9.-]+")) }.distinct()
        orderFile(c).writeText(JSONArray(clean).toString())
        dataGen = dataGen + 1
    }

    private fun read(c: Context): MutableList<Item> {
        val out = ArrayList<Item>()
        try {
            val f = file(c); if (!f.exists()) return out
            val a = JSONArray(f.readText())
            for (i in 0 until a.length()) { val o = a.getJSONObject(i); out.add(Item(o.getString("u"), o.optString("t"), o.getLong("ts"))) }
        } catch (e: Exception) { TestEvidence.log("hist_read_err " + e.javaClass.simpleName) }   // run-48 diagnosis: a swallowed device-side read failure is silent without this (TEST_BUILD only; class name only)
        return out
    }
    private fun write(c: Context, l: List<Item>) {
        val a = JSONArray(); l.forEach { a.put(JSONObject().put("u", it.url).put("t", it.title).put("ts", it.ts)) }
        file(c).writeText(a.toString())
    }

    private val io = java.util.concurrent.Executors.newSingleThreadExecutor()
    @Volatile private var dataGen = 0   // bumped by writes that change top sites (add / hide / clear); title writes never change hosts
    private data class TopCache(val gen: Int, val n: Int, val dir: String, val result: List<Pair<String, String>>)
    private var topCache: TopCache? = null
    /** tests only: wait until queued writes have run */
    internal fun drain() { io.submit {}.get() }
    @Volatile private var gen = 0   // bumped by clear(): queued writes from before a clear are dropped, never re-filling cleared history
    /** File read/write moved off the UI thread: add and setTitle run in order on a background thread. */
    fun add(c: Context, url: String, title: String) { if (!(url.startsWith("http://") || url.startsWith("https://"))) return; val g = gen; io.execute { try { if (g == gen) addNow(c, url, title) } catch (e: Exception) { } } }
    fun setTitle(c: Context, url: String, title: String) { val g = gen; io.execute { try { if (g == gen) setTitleNow(c, url, title) } catch (e: Exception) { } } }

    private fun addNow(c: Context, url: String, title: String) = synchronized(lock) {
        if (!(url.startsWith("http://") || url.startsWith("https://"))) return
        val l = read(c)
        if (l.isNotEmpty() && l.last().url == url) return
        l.add(Item(url, title, System.currentTimeMillis()))
        write(c, if (l.size > MAX) l.subList(l.size - MAX, l.size) else l)
        dataGen = dataGen + 1
    }
    private fun setTitleNow(c: Context, url: String, title: String) = synchronized(lock) {
        val l = read(c); val last = l.lastOrNull() ?: return
        if (last.url == url && last.title != title) { last.title = title; write(c, l) }
    }
    /** Removes the newest entry if it is for [url] and was added at or after [notBefore] (the entry a failed load just created). Older visits of the same address stay. */
    fun dropFailed(c: Context, url: String, notBefore: Long) { val g = gen; io.execute { try { if (g == gen) synchronized(lock) {
        val l = read(c); val last = l.lastOrNull() ?: return@synchronized
        if (last.url == url && last.ts >= notBefore) { l.removeAt(l.size - 1); write(c, l); dataGen = dataGen + 1; topCache = null }
    } } catch (e: Exception) { } } }
    /** Removes one history entry (matched by address and time). Top sites are recomputed from what is left. */
    fun removeEntry(c: Context, url: String, ts: Long) = synchronized(lock) {
        val l = read(c); val n = l.size
        l.removeAll { it.url == url && it.ts == ts }
        if (l.size != n) { write(c, l); dataGen = dataGen + 1; topCache = null }
    }
    /** Removes entries newer than cutoffMs (for example the last hour). The session-only recently closed tabs list is cleared too (it has no timestamps, so it cannot be cleared by range). Start-page shortcuts are not touched. Returns how many entries went. */
    fun clearSince(c: Context, cutoffMs: Long): Int = synchronized(lock) {
        val l = read(c); val n = l.size
        l.removeAll { it.ts >= cutoffMs }
        ClosedTabs.clear()
        if (l.size != n) { write(c, l); dataGen = dataGen + 1; topCache = null }
        n - l.size
    }
    /** Removes entries with fromMs <= time < toMs (one calendar day). Clears the session recently-closed list too. Returns how many entries went. */
    fun removeBetween(c: Context, fromMs: Long, toMs: Long): Int = synchronized(lock) {
        val l = read(c); val n = l.size
        l.removeAll { it.ts >= fromMs && it.ts < toMs }
        ClosedTabs.clear()
        if (l.size != n) { write(c, l); dataGen = dataGen + 1; topCache = null }
        n - l.size
    }
    /** Removes entries older than [cutoffMs] (time < cutoffMs); newer entries stay. Returns how many went. */
    fun removeOlderThan(c: Context, cutoffMs: Long): Int = removeBetween(c, Long.MIN_VALUE, cutoffMs)
    /** Host of a history address without "www.", or null when it has none. */
    fun hostOf(url: String): String? = try { java.net.URI(url).host?.removePrefix("www.") } catch (e: Exception) { null }
    fun countHost(c: Context, host: String): Int = synchronized(lock) { read(c).count { hostOf(it.url) == host } }
    /** Removes every history entry of one site (www ignored). The session-only recently closed list is cleared too. Returns how many entries went. */
    fun removeHost(c: Context, host: String): Int = synchronized(lock) {
        val l = read(c); val n = l.size
        l.removeAll { hostOf(it.url) == host }
        ClosedTabs.clear()
        if (l.size != n) { write(c, l); dataGen = dataGen + 1; topCache = null }
        n - l.size
    }
    fun all(c: Context): List<Item> = synchronized(lock) { read(c).asReversed() }
    /** Most-visited sites (by host) from this phone's local history, for the start page. Empty when there is none. */
    fun topSites(c: Context, n: Int): List<Pair<String, String>> = synchronized(lock) {
        val dirKey = (dirOverride ?: c.filesDir).absolutePath
        topCache?.let { if (it.gen == dataGen && it.n == n && it.dir == dirKey) return it.result }
        val hidden = hiddenSites(c)
        val counts = LinkedHashMap<String, Int>()
        val origin = HashMap<String, String>()
        for (it in read(c)) {
            val u = try { java.net.URI(it.url) } catch (e: Exception) { continue }
            val h = u.host ?: continue
            val host = h.removePrefix("www.")
            if (hidden.contains(host)) continue   // user removed this start-page shortcut
            counts[host] = (counts[host] ?: 0) + 1
            origin.putIfAbsent(host, u.scheme + "://" + h + "/")
        }
        val order = siteOrder(c)
        val pins = pinnedSites(c).filter { !hidden.contains(it.first) }
        val rest = counts.entries.sortedWith(compareBy({ val i = order.indexOf(it.key); if (i < 0) Int.MAX_VALUE else i }, { -it.value })).filter { e -> pins.none { it.first == e.key } }.map { Pair(it.key, origin[it.key]!!) }
        val out = (pins + rest).take(n)
        topCache = TopCache(dataGen, n, dirKey, out)
        return out
    }

    /** Warms the top-sites cache on the writer thread, in order after any queued adds, so building a start-page URL never reads disk on the UI thread. */
    fun prewarm(c: Context) { io.execute { try { topSites(c.applicationContext, 10) } catch (e: Exception) { } } }

    /** Case-insensitive history search over title and address. */
    fun filter(items: List<Item>, q: String): List<Item> {
        val s = q.trim().lowercase()
        if (s.isEmpty()) return items
        return items.filter { it.title.lowercase().contains(s) || it.url.lowercase().contains(s) }
    }
    fun clear(c: Context) = synchronized(lock) { ClosedTabs.clear(); gen++; dataGen = dataGen + 1; topCache = null; file(c).delete(); hiddenFile(c).delete(); orderFile(c).delete() }
}
