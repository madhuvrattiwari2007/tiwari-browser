package com.tiwari.browser

/** TEST BUILD ONLY helpers. Every entry point is inert when the caller passes enabled=false (in release Cfg.TEST_BUILD is false, host-asserted in SecurePrivatePagesTest and SecureTestHooksTest), and evidence lines carry only booleans and lengths, never page text or secrets. Host-tested in SecureTestHooksTest. */
object SecureTestHooks {
    /** Set only by the passgen copy callback in a test build; memory only, never written to disk. */
    @Volatile var lastClip: String? = null

    /** Records a test-build clipboard write. Returns the evidence line, or null when disabled (the caller then logs nothing). */
    fun onCopy(enabled: Boolean, text: String, sensitive: Boolean): String? {
        if (!enabled) return null
        lastClip = text
        return "clipboard_write sensitive=$sensitive chars=${text.length}"
    }

    /** Compares the current clipboard text with the last test-build write. Returns the evidence line, or null when disabled. */
    fun readback(enabled: Boolean, clip: String?): String? {
        if (!enabled) return null
        val m = clip != null && lastClip != null && clip == lastClip
        return "clipboard_readback match=$m chars=${clip?.length ?: -1}"
    }
}
