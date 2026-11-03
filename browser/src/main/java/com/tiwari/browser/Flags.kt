package com.tiwari.browser

/** In-app Experiments page (tiwari://flags). Each switch only shows or hides one menu row of a newer feature, so a feature that misbehaves can be switched off. All default ON. No engine flags. Stored on this phone only. */
object Flags {
    const val READER = "reader"; const val ALOUD = "aloud"; const val SHOT = "shot"; const val REFRESH = "refresh"; const val BLOCK = "block"; const val SPEED = "speed"
    val ALL = listOf(READER, ALOUD, SHOT, REFRESH, BLOCK, SPEED)
    private fun key(id: String) = "xf_$id"
    fun on(get: (String, Boolean) -> Boolean, id: String) = id in ALL && get(key(id), true)
    /** Returns the keys to write: only a value that differs from the default is stored. Unknown ids are ignored. */
    fun set(id: String, v: Boolean): Map<String, Boolean?> = if (id !in ALL) emptyMap() else mapOf(key(id) to (if (v) null else false))
    fun resetKeys(): List<String> = ALL.map { key(it) }
    /** Address-bar words that open the page. */
    fun isAddress(input: String): Boolean = input.trim().lowercase().trimEnd('/') in setOf("tiwari://flags", "tiwari://experiments", "about:flags")
    fun on(c: android.content.Context, id: String) = on({ k, d -> c.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE).getBoolean(k, d) }, id)
    fun setPref(c: android.content.Context, id: String, v: Boolean) {
        val e = c.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE).edit()
        set(id, v).forEach { (k, x) -> if (x == null) e.remove(k) else e.putBoolean(k, x) }; e.apply() }
    fun resetPref(c: android.content.Context) { val e = c.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE).edit(); resetKeys().forEach { e.remove(it) }; e.apply() }
}
