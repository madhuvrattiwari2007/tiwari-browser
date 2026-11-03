package com.tiwari.browser

import org.mozilla.geckoview.GeckoSession.PermissionDelegate as PD

/**
 * User choice for pages that start playing media by themselves. Applied in the permission delegate per request, normal tabs only.
 * Static read of the engine (pin 158): a reply other than ALLOW counts as denied, so "default" (reply PROMPT, as before) and an explicit deny behave the same.
 * Real user-gesture playback is decided by the engine before the app is asked. Not verified on a phone.
 */
object Autoplay {
    const val DEFAULT = "default"; const val MUTED = "muted"; const val ALL = "all"
    val IDS = listOf(DEFAULT, MUTED, ALL)
    fun valid(s: String?) = if (s in IDS) s!! else DEFAULT
    /** The reply for an autoplay request of [permission] (PERMISSION_AUTOPLAY_INAUDIBLE or _AUDIBLE), or null when this is not an autoplay permission. */
    fun reply(choice: String?, permission: Int): Int? {
        if (permission != PD.PERMISSION_AUTOPLAY_INAUDIBLE && permission != PD.PERMISSION_AUTOPLAY_AUDIBLE) return null
        val allow = PD.ContentPermission.VALUE_ALLOW
        return when (valid(choice)) {
            MUTED -> if (permission == PD.PERMISSION_AUTOPLAY_INAUDIBLE) allow else PD.ContentPermission.VALUE_PROMPT
            ALL -> allow
            else -> PD.ContentPermission.VALUE_PROMPT
        }
    }
}
