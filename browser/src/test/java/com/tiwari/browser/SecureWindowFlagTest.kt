package com.tiwari.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Window FLAG_SECURE decision (secureWindowOn): private current tab always protected; secure-extension page protected unless the diagnostic flag-off build; normal pages never. */
class SecureWindowFlagTest {
    private val base = "moz-extension://abc/page.html"

    @Test fun privateTabNormalPageIsProtected() { assertTrue(secureWindowOn(true, "https://example.com", base, false)) }
    @Test fun privateTabProtectedEvenInDiagFlagOffBuild() { assertTrue(secureWindowOn(true, "https://example.com", base, true)) }
    @Test fun normalTabNormalPageIsNotProtected() { assertFalse(secureWindowOn(false, "https://example.com", base, false)) }
    @Test fun normalTabEmptyUrlIsNotProtected() { assertFalse(secureWindowOn(false, "", base, false)) }
    @Test fun secureExtensionPageIsProtected() { assertTrue(secureWindowOn(false, "$base?p=notes", base, false)) }
    @Test fun secureExtensionPageExactBaseIsProtected() { assertTrue(secureWindowOn(false, base, base, false)) }
    @Test fun diagFlagOffBuildDisablesSecurePageProtection() { assertFalse(secureWindowOn(false, "$base?p=notes", base, true)) }
    @Test fun lookalikeUrlIsNotProtected() { assertFalse(secureWindowOn(false, "https://evil.example/$base", base, false)) }
    @Test fun nullUrlIsNotProtected() { assertFalse(secureWindowOn(false, null, base, false)) }
}
