package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class SecureTestHooksTest {
    @Test fun disabledIsInert() {
        SecureTestHooks.lastClip = null
        assertNull(SecureTestHooks.onCopy(false, "secret-value", true))
        assertNull("disabled copy must not hold anything", SecureTestHooks.lastClip)
        assertNull(SecureTestHooks.readback(false, "secret-value"))
    }
    @Test fun copyAndReadback() {
        SecureTestHooks.lastClip = null
        val w = SecureTestHooks.onCopy(true, "abc123", true)
        assertEquals("clipboard_write sensitive=true chars=6", w)
        assertFalse("evidence never carries the text", w!!.contains("abc123"))
        assertEquals("clipboard_readback match=true chars=6", SecureTestHooks.readback(true, "abc123"))
        assertEquals("clipboard_readback match=false chars=6", SecureTestHooks.readback(true, "abc12X"))
        assertEquals("clipboard_readback match=false chars=-1", SecureTestHooks.readback(true, null))
        assertFalse("readback evidence never carries the text", SecureTestHooks.readback(true, "abc123")!!.contains("abc123"))
        SecureTestHooks.lastClip = null
    }
    @Test fun testBuildFlagDefaultsOff() {
        assertFalse("release/default builds are never a test build", Cfg.TEST_BUILD)
        assertTrue("secure in-tab serving is shipped, independent of the test build", Cfg.SECURE_PAGES); assertFalse(Cfg.DIAG_FLAG_OFF)
    }
}
