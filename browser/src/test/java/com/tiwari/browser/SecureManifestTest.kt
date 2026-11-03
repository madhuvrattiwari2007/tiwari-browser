package com.tiwari.browser
import org.junit.Assert.*
import org.junit.Test
/** Source-backed (GeckoView docs + ExtensionParent.openNative): connectNative reaches the app only with geckoViewAddons; nativeMessagingFromContent is for content scripts and must stay off here. */
class SecureManifestTest {
    private val m = org.json.JSONObject(java.io.File("src/main/assets/secure/manifest.json").readText())
    @Test fun permissionsExactlyNativeMessagingAndGeckoViewAddons() {
        val p = (0 until m.getJSONArray("permissions").length()).map { m.getJSONArray("permissions").getString(it) }.toSet()
        assertEquals(setOf("nativeMessaging", "geckoViewAddons"), p)
    }
    @Test fun noContentScriptsNoWebAccessNoHostPermissions() {
        assertFalse(m.has("content_scripts")); assertFalse(m.has("web_accessible_resources")); assertFalse(m.has("host_permissions"))
        assertTrue(m.getString("content_security_policy").startsWith("default-src 'none'"))
    }
}

class SecureAddressTest {
    private val base = "moz-extension://abc-123/page.html"
    @Test fun mapsOurSecurePagesToTheirTiwariAddress() {
        assertEquals("tiwari://notes", secureAddressOf("$base?p=notes", base))
        assertEquals("tiwari://tabs", secureAddressOf("$base?p=tabs", base))
        assertEquals("tiwari://password-generator", secureAddressOf("$base?p=passgen", base))
    }
    @Test fun refusesEverythingElse() {
        assertNull(secureAddressOf("moz-extension://other/page.html?p=notes", base))
        assertNull(secureAddressOf("$base?p=nosuchpage", base))
        assertNull(secureAddressOf("$base?p=dino", base))          // not a secure page
        assertNull(secureAddressOf("https://example.com/page.html?p=notes", base))
        assertNull(secureAddressOf("$base?p=notes", null)); assertNull(secureAddressOf(null, base))
        assertNull(secureAddressOf("$base?x=1&p=NOTES", base))
        assertNull(secureAddressOf("moz-extension://abc-123/page.html.evil?p=notes", base))   // lookalike path
        assertNull(secureAddressOf("moz-extension://abc-123/page.htmlx?p=notes", base))
        assertNull(secureAddressOf("moz-extension://abc-123/other/page.html?p=notes", base))
        assertNull(secureAddressOf("moz-extension://abc-123.evil/page.html?p=notes", base))
        assertNull(secureAddressOf("$base?p=notes%00", base)); assertNull(secureAddressOf("$base?p=", base)); assertNull(secureAddressOf("$base?q=p=notes", base))
        assertNull(secureAddressOf("$base?p=notesnotesnotesnotesnotes", base))
    }
}
