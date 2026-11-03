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
