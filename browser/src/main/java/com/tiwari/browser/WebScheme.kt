package com.tiwari.browser

/** "Website appearance": which colour scheme websites that support dark mode are told the phone prefers. system = follow the phone (the old behaviour). It does not recolour pages that have no dark style. */
object WebScheme {
    val IDS = listOf("system", "light", "dark")
    fun valid(v: String?): String = if (v in IDS) v!! else "system"
    /** The GeckoRuntimeSettings value: -1 system, 0 light, 1 dark. */
    fun engineValue(v: String?): Int = when (valid(v)) { "light" -> 0; "dark" -> 1; else -> -1 }
}
