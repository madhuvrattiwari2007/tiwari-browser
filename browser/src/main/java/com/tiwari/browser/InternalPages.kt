package com.tiwari.browser

/** Addresses typed in the address bar that open the app's own screens (no web page, no script bridge). Only the exact addresses below are accepted; anything else loads as normal. Shortcuts only: each opens a screen that already exists. */
object InternalPages {
    enum class Page(val settingsPage: String? = null, val dialog: String? = null) { FLAGS("flags"), HISTORY, DOWNLOADS, BOOKMARKS, SETTINGS, ABOUT("aboutapp"), LIST, SITES("sites"), PRIVACY("privacy"), ACCESS("access"), APPEARANCE("appearance"), LANG("lang"), AUTOFILL("autofill"), NOTIF("notif"), READ_LATER, NOTES, CLOSED, SESSIONS, TABS, BLOCKED("sites", "blocked"), PERMS("sites", "perms"), GUIDE("guide"), BROWSING("browsing"), HOMEPAGE("home"), DLSET("downloads"), TABSET("tabs"), APPLANG("applang"), ABOUTME("about"), PASSGEN, OFFLINE, DINO, APPACCESS, STORAGE, REMINDERS, TIDY, DLRULES, LINKCLEAN, QRCODE, CALC, STARTSITES, CRASHES("aboutapp", "restarts") }
    private val table: List<Pair<String, Page>> = listOf(
        "tiwari://flags" to Page.FLAGS, "tiwari://experiments" to Page.FLAGS, "about:flags" to Page.FLAGS,
        "tiwari://history" to Page.HISTORY, "tiwari://downloads" to Page.DOWNLOADS, "tiwari://bookmarks" to Page.BOOKMARKS,
        "tiwari://settings" to Page.SETTINGS, "tiwari://version" to Page.ABOUT, "tiwari://credits" to Page.ABOUT,
        "tiwari://tiwari-urls" to Page.LIST, "tiwari://password-generator" to Page.PASSGEN, "tiwari://offline" to Page.OFFLINE, "tiwari://dino" to Page.DINO, "tiwari://app-access" to Page.APPACCESS, "tiwari://reminders" to Page.REMINDERS, "tiwari://auto-clean" to Page.TIDY, "tiwari://download-rules" to Page.DLRULES, "tiwari://link-cleaner" to Page.LINKCLEAN, "tiwari://qr-code" to Page.QRCODE, "tiwari://calculator" to Page.CALC, "tiwari://start-sites" to Page.STARTSITES, "tiwari://app-storage" to Page.STORAGE,
        "tiwari://site-settings" to Page.SITES, "tiwari://privacy" to Page.PRIVACY, "tiwari://accessibility" to Page.ACCESS, "tiwari://appearance" to Page.APPEARANCE,
        "tiwari://languages" to Page.LANG, "tiwari://autofill" to Page.AUTOFILL, "tiwari://notifications" to Page.NOTIF,
        "tiwari://read-later" to Page.READ_LATER, "tiwari://notes" to Page.NOTES, "tiwari://recently-closed" to Page.CLOSED, "tiwari://sessions" to Page.SESSIONS, "tiwari://tabs" to Page.TABS,
        "tiwari://blocked-sites" to Page.BLOCKED, "tiwari://site-permissions" to Page.PERMS,
        "tiwari://privacy-guide" to Page.GUIDE, "tiwari://browsing" to Page.BROWSING, "tiwari://homepage" to Page.HOMEPAGE, "tiwari://download-settings" to Page.DLSET, "tiwari://tab-settings" to Page.TABSET, "tiwari://app-language" to Page.APPLANG, "tiwari://about-me" to Page.ABOUTME)
    fun resolve(input: String): Page? { val t = input.trim().lowercase().trimEnd('/'); return table.firstOrNull { it.first == t }?.second }
    /** One address per page, for the list screen (aliases left out). */
    val listed: List<Pair<String, Page>> = listOf("tiwari://flags" to Page.FLAGS, "tiwari://history" to Page.HISTORY, "tiwari://downloads" to Page.DOWNLOADS,
        "tiwari://bookmarks" to Page.BOOKMARKS, "tiwari://settings" to Page.SETTINGS, "tiwari://version" to Page.ABOUT, "tiwari://site-settings" to Page.SITES, "tiwari://privacy" to Page.PRIVACY, "tiwari://accessibility" to Page.ACCESS,
        "tiwari://appearance" to Page.APPEARANCE, "tiwari://languages" to Page.LANG, "tiwari://autofill" to Page.AUTOFILL, "tiwari://notifications" to Page.NOTIF,
        "tiwari://read-later" to Page.READ_LATER, "tiwari://notes" to Page.NOTES, "tiwari://recently-closed" to Page.CLOSED, "tiwari://sessions" to Page.SESSIONS, "tiwari://tabs" to Page.TABS,
        "tiwari://blocked-sites" to Page.BLOCKED, "tiwari://site-permissions" to Page.PERMS, "tiwari://privacy-guide" to Page.GUIDE, "tiwari://browsing" to Page.BROWSING,
        "tiwari://homepage" to Page.HOMEPAGE, "tiwari://download-settings" to Page.DLSET, "tiwari://tab-settings" to Page.TABSET, "tiwari://app-language" to Page.APPLANG, "tiwari://about-me" to Page.ABOUTME, "tiwari://tiwari-urls" to Page.LIST, "tiwari://password-generator" to Page.PASSGEN, "tiwari://offline" to Page.OFFLINE, "tiwari://dino" to Page.DINO, "tiwari://app-access" to Page.APPACCESS, "tiwari://app-storage" to Page.STORAGE, "tiwari://reminders" to Page.REMINDERS, "tiwari://auto-clean" to Page.TIDY, "tiwari://download-rules" to Page.DLRULES, "tiwari://link-cleaner" to Page.LINKCLEAN, "tiwari://qr-code" to Page.QRCODE, "tiwari://calculator" to Page.CALC, "tiwari://start-sites" to Page.STARTSITES)
}
