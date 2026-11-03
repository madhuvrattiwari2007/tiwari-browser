package com.tiwari.browser

import android.app.DownloadManager
import android.content.SharedPreferences

/** Network rules for new downloads: Wi-Fi only and no roaming. Both off by default. Apply to downloads started after the switch; running ones are not changed. */
object DownloadRules {
    const val WIFI = "dl_wifi_only"; const val ROAM = "dl_no_roam"
    fun wifiOnly(p: SharedPreferences) = p.getBoolean(WIFI, false)
    fun noRoaming(p: SharedPreferences) = p.getBoolean(ROAM, false)
    fun setWifiOnly(p: SharedPreferences, on: Boolean) { p.edit().putBoolean(WIFI, on).apply() }
    fun setNoRoaming(p: SharedPreferences, on: Boolean) { p.edit().putBoolean(ROAM, on).apply() }
    fun apply(rq: DownloadManager.Request, p: SharedPreferences): DownloadManager.Request {
        if (wifiOnly(p)) rq.setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI)
        if (noRoaming(p)) rq.setAllowedOverRoaming(false)
        return rq
    }

    /** A safe file name from what the user typed: no folders, no control characters, no leading dots, at most 120 characters (the extension is kept when the name is cut). Falls back to [fallback] when nothing usable is left. */
    fun cleanName(typed: String, fallback: String): String {
        var n = typed.trim().replace(Regex("[\\u0000-\\u001f\\u007f/\\\\:*?\"<>|\\u200e\\u200f\\u202a-\\u202e\\u2066-\\u2069]"), "_").trimStart('.', ' ')
        if (n.isEmpty() || n.all { it == '_' || it == '.' }) return fallback
        if (n.length > 120) { val dot = n.lastIndexOf('.'); val ext = if (dot > 0 && n.length - dot <= 10) n.substring(dot) else ""; var head = n.take(120 - ext.length); if (head.isNotEmpty() && Character.isHighSurrogate(head.last())) head = head.dropLast(1); n = head + ext }
        return n
    }
}
