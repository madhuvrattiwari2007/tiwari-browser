package com.tiwari.browser

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import org.json.JSONArray
import org.json.JSONObject

/** "Remind me about this page": a page address and a time, kept on this phone only (app-private preferences, no sync, no network). One inexact system alarm per reminder opens a notification that shows the site name only. */
object Reminders {
    const val MAX = 30
    const val KEY = "reminders"
    data class Item(val id: Long, val url: String, val title: String, val due: Long)

    fun offered(priv: Boolean, url: String?): Boolean = OcrText.offered(priv, url)

    /** Site name for the notification: the host without "www.", never the path or query. */
    fun host(url: String): String = try { (android.net.Uri.parse(url).host ?: "").removePrefix("www.") } catch (e: Exception) { "" }

    /** The times offered: in 1 hour, in 3 hours, and tomorrow at 9:00 local time. */
    data class Choice(val code: Int, val due: Long)
    fun choices(now: Long, tz: java.util.TimeZone = java.util.TimeZone.getDefault()): List<Choice> {
        val c = java.util.Calendar.getInstance(tz).apply { timeInMillis = now; add(java.util.Calendar.DAY_OF_YEAR, 1); set(java.util.Calendar.HOUR_OF_DAY, 9); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }
        return listOf(Choice(0, now + 3_600_000L), Choice(1, now + 3 * 3_600_000L), Choice(2, c.timeInMillis))
    }

    fun encode(l: List<Item>): String { val a = JSONArray(); l.forEach { a.put(JSONObject().put("i", it.id).put("u", it.url).put("t", it.title).put("d", it.due)) }; return a.toString() }
    fun decode(s: String?): List<Item> {
        if (s == null) return emptyList()
        return try { val a = JSONArray(s); val out = ArrayList<Item>()
            for (i in 0 until a.length()) { val o = a.optJSONObject(i) ?: continue; val u = o.optString("u", ""); if (u.isBlank() || !o.has("i") || !o.has("d")) continue; out.add(Item(o.optLong("i"), u, o.optString("t", ""), o.optLong("d"))) }
            out.sortedBy { it.due } } catch (e: Exception) { emptyList() }
    }

    sealed class Put { data class Ok(val list: List<Item>, val item: Item) : Put(); object Full : Put(); object NotPage : Put() }
    /** Adds a reminder. A second reminder for the same address replaces the first (one alarm per page). A full list or a non-page address is refused and nothing changes. */
    fun put(l: List<Item>, url: String, title: String, due: Long): Put {
        if (!(url.startsWith("https://") || url.startsWith("http://"))) return Put.NotPage
        val same = l.firstOrNull { it.url == url }
        if (same == null && l.size >= MAX) return Put.Full
        val id = same?.id ?: ((l.maxOfOrNull { it.id } ?: 0L) + 1)
        val it = Item(id, url, title.trim().take(120), due)
        return Put.Ok((l.filter { x -> x.url != url } + it).sortedBy { x -> x.due }, it)
    }
    fun remove(l: List<Item>, id: Long) = l.filter { it.id != id }

    private fun prefs(c: Context) = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE)
    fun load(c: Context): List<Item> = decode(prefs(c).getString(KEY, null))
    fun save(c: Context, l: List<Item>): Boolean = prefs(c).edit().putString(KEY, encode(l)).commit()

    private fun pi(c: Context, id: Long): PendingIntent =
        PendingIntent.getBroadcast(c, id.toInt(), Intent(c, ReminderReceiver::class.java).setData(android.net.Uri.parse("tiwari-reminder:$id")).putExtra("id", id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    /** Sets one inexact alarm (the phone may delay it). False if the system refused. */
    fun arm(c: Context, it: Item): Boolean = try { (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, it.due, pi(c, it.id)); true } catch (e: Exception) { false }
    fun disarm(c: Context, id: Long) { try { (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi(c, id)) } catch (e: Exception) { } }
    /** Alarms do not survive a phone restart. Opening TIWARI sets them again for reminders that are still in the future; ones already past stay in the list as "Due". */
    fun rearm(c: Context, now: Long = System.currentTimeMillis()) { load(c).filter { it.due > now }.forEach { arm(c, it) } }

    const val CHANNEL = "tiwari_reminders"
}
