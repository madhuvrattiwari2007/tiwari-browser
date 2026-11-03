package com.tiwari.browser

import android.app.ActivityManager
import android.content.Context

/** Local-only restart log: which Gecko callback fired, when, memory state. No URLs, no queries, no network, never shared. Newest 20 lines. */
object Diag {
    private const val KEY = "diag"
    @Volatile var lastTrim = -1
    private val recent = ArrayList<Long>()

    fun kind(url: String): String = when {
        url.startsWith("resource://") -> "home"
        url.startsWith("https://") -> "https"
        url.startsWith("http://") -> "http"
        url.isEmpty() -> "none"
        else -> "other"
    }

    @Synchronized fun add(c: Context, event: String, url: String, priv: Boolean) {
        val mi = ActivityManager.MemoryInfo()
        (c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
        noteExits(c)
        val line = java.text.SimpleDateFormat("d MMM HH:mm:ss", java.util.Locale.US).format(java.util.Date()) +
            " $event page=${kind(url)} private=$priv freeMB=${mi.availMem / 1048576} lowMem=${mi.lowMemory} lastTrim=$lastTrim"
        val p = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE)
        val old = (p.getString(KEY, "") ?: "").split("\n").filter { it.isNotBlank() }
        p.edit().putString(KEY, (listOf(line) + old).take(20).joinToString("\n")).apply()
    }

    /** Android's own record of why this app's processes (including Gecko's content processes) ended: reason code, process kind, memory. No URLs. Only entries newer than the last one recorded. */
    @Synchronized fun noteExits(c: Context) {
        try {
            val p = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE)
            val seen = p.getLong("exitSeen", 0L)
            val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val rs = am.getHistoricalProcessExitReasons(null, 0, 8).filter { it.timestamp > seen }
            if (rs.isEmpty()) return
            val fmt = java.text.SimpleDateFormat("d MMM HH:mm:ss", java.util.Locale.US)
            val lines = rs.reversed().map { r ->
                fmt.format(java.util.Date(r.timestamp)) + " ANDROID-EXIT process=" + (r.processName.substringAfter(':', "main")) + " reason=" + reasonName(r.reason) +
                    " status=" + r.status + " importance=" + r.importance + " rssMB=" + (r.rss / 1048576) + " note=" + (r.description ?: "").take(60) }
            val old = (p.getString(KEY, "") ?: "").split("\n").filter { it.isNotBlank() }
            p.edit().putString(KEY, (lines.reversed() + old).take(30).joinToString("\n")).putLong("exitSeen", rs.maxOf { it.timestamp }).apply()
        } catch (e: Exception) { }
    }
    private fun reasonName(r: Int) = when (r) {
        android.app.ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
        android.app.ApplicationExitInfo.REASON_CRASH -> "CRASH_JAVA"
        android.app.ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
        android.app.ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
        android.app.ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE"
        android.app.ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
        android.app.ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
        android.app.ApplicationExitInfo.REASON_ANR -> "ANR"
        android.app.ApplicationExitInfo.REASON_OTHER -> "OTHER"
        android.app.ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
        android.app.ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION_CHANGE"
        android.app.ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INIT_FAILURE"
        else -> "CODE_" + r
    }

    fun text(c: Context): String = (c.getSharedPreferences("tiwari", Context.MODE_PRIVATE).getString(KEY, "") ?: "").ifBlank { L.t(R.string.s_no_restarts) }
    fun clear(c: Context) { c.getSharedPreferences("tiwari", Context.MODE_PRIVATE).edit().remove(KEY).apply() }

    /** true if a 4th restart happens within 60 s: stop auto-reloading to avoid a loop */
    @Synchronized fun looping(): Boolean {
        val now = System.currentTimeMillis(); recent.add(now); recent.removeAll { now - it > 60000 }; return recent.size > 3
    }
}
