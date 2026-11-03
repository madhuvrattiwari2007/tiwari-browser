package com.tiwari.browser

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/** Languages the app menus can really be shown in. A row is added here only when its translation file exists and has passed the checks. */
object AppLang {
    class Item(val tag: String, val native: String, val english: String)
    val items: List<Item> = listOf(
        Item("en-IN", "English (India)", "English (India)"),
        Item("hi-IN", "हिन्दी (भारत)", "Hindi (India)"),
        Item("sa-IN", "संस्कृतम् (भारत)", "Sanskrit (India)"),
        Item("bn-IN", "বাংলা (ভারত)", "Bengali (India)"),
        Item("ta-IN", "தமிழ் (இந்தியா)", "Tamil (India)"),
        Item("te-IN", "తెలుగు (భారతదేశం)", "Telugu (India)"),
        Item("mr-IN", "मराठी (भारत)", "Marathi (India)"),
        Item("kn-IN", "ಕನ್ನಡ (ಭಾರತ)", "Kannada (India)"),
        Item("gu-IN", "ગુજરાતી (ભારત)", "Gujarati (India)"),
        Item("ml-IN", "മലയാളം (ഇന്ത്യ)", "Malayalam (India)"),
        Item("pa-IN", "ਪੰਜਾਬੀ (ਭਾਰਤ)", "Punjabi (India)"),
        Item("or-IN", "ଓଡ଼ିଆ (ଭାରତ)", "Odia (India)")
    )
    /** "" = follow the phone */
    fun current(): String = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore(",")
    fun set(tag: String) = AppCompatDelegate.setApplicationLocales(if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag))
}
