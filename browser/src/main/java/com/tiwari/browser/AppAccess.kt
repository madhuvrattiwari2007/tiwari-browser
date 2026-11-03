package com.tiwari.browser

import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo

/**
 * "App access": the permissions this app declares and Android's current setting for each. Read-only: nothing is requested, changed or sent.
 * This is Android's phone-level state only. It says nothing about whether any website has been allowed, and an allowed permission does not mean it is in use.
 */
object AppAccess {
    enum class Kind { RUNTIME, INSTALL, SYSTEM, UNKNOWN }
    enum class State { ALLOWED, NOT_ALLOWED, AT_INSTALL, SYSTEM_ONLY, UNKNOWN }
    data class Row(val name: String, val kind: Kind, val state: State)

    /** protectionBase is PermissionInfo's base protection (0 normal, 1 dangerous, 2 signature) or null when Android could not say. */
    fun classify(protectionBase: Int?): Kind = when (protectionBase) {
        PermissionInfo.PROTECTION_DANGEROUS -> Kind.RUNTIME
        PermissionInfo.PROTECTION_NORMAL -> Kind.INSTALL
        PermissionInfo.PROTECTION_SIGNATURE -> Kind.SYSTEM
        else -> Kind.UNKNOWN
    }
    fun state(kind: Kind, grantedFlag: Boolean): State = when (kind) {
        Kind.RUNTIME -> if (grantedFlag) State.ALLOWED else State.NOT_ALLOWED
        Kind.INSTALL -> if (grantedFlag) State.AT_INSTALL else State.UNKNOWN
        Kind.SYSTEM -> State.SYSTEM_ONLY
        Kind.UNKNOWN -> State.UNKNOWN
    }
    fun short(name: String): String = name.substringAfterLast('.')
    /** Runtime permissions first (the ones a person can change), then the rest, each group by name. */
    fun order(rows: List<Row>): List<Row> = rows.sortedWith(compareBy({ if (it.kind == Kind.RUNTIME) 0 else 1 }, { short(it.name) }))
    fun purpose(name: String): Int? = when (short(name)) {
        "INTERNET" -> R.string.s_aa_why_internet
        "CAMERA" -> R.string.s_aa_why_camera
        "RECORD_AUDIO" -> R.string.s_aa_why_mic
        "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION" -> R.string.s_aa_why_loc
        "POST_NOTIFICATIONS" -> R.string.s_aa_why_notif
        "FOREGROUND_SERVICE", "FOREGROUND_SERVICE_MEDIA_PLAYBACK" -> R.string.s_aa_why_fgs
        else -> null
    }
    fun stateText(s: State): Int = when (s) {
        State.ALLOWED -> R.string.s_aa_allowed; State.NOT_ALLOWED -> R.string.s_aa_not_allowed
        State.AT_INSTALL -> R.string.s_aa_install; State.SYSTEM_ONLY -> R.string.s_aa_system; State.UNKNOWN -> R.string.s_aa_unknown
    }
    /** Reads this app's own declared permissions. Returns null when Android cannot be read. */
    fun read(c: Context): List<Row>? = try {
        val pm = c.packageManager
        val pi = if (android.os.Build.VERSION.SDK_INT >= 33) pm.getPackageInfo(c.packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
                 else @Suppress("DEPRECATION") pm.getPackageInfo(c.packageName, PackageManager.GET_PERMISSIONS)
        val names = pi.requestedPermissions ?: emptyArray()
        val flags = pi.requestedPermissionsFlags
        order(names.mapIndexed { i, n ->
            val base = try { pm.getPermissionInfo(n, 0).let { if (android.os.Build.VERSION.SDK_INT >= 28) it.protection else it.protectionLevel and PermissionInfo.PROTECTION_MASK_BASE } } catch (e: Exception) { null }
            val k = classify(base)
            Row(n, k, state(k, flags != null && i < flags.size && (flags[i] and android.content.pm.PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0))
        })
    } catch (e: Exception) { null }
}
