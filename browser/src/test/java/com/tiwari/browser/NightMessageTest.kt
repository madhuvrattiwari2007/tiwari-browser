package com.tiwari.browser
import org.junit.Assert.*
import org.junit.Test
class NightMessageTest {
    @Test fun fixedShapes() { assertEquals("{\"night\":true}", SpeedTool.nightMessage(true)); assertEquals("{\"night\":false}", SpeedTool.nightMessage(false)) }
    @Test fun parses() { assertTrue(org.json.JSONObject(SpeedTool.nightMessage(true)).getBoolean("night")) }
    @Test fun pageScriptAcceptsOnlyBooleanAndTopFrame() {
        val js = java.io.File("src/main/assets/vspeed/cs.js").readText()
        assertTrue(js.contains("typeof m.night !== \"boolean\""))
        assertTrue(js.contains("window.top !== window"))
        assertFalse("script must not read page text for night", js.contains("innerText") || js.contains("textContent;") )
    }
    @Test fun manifestStillOnlyWebPagesNoNewPermissions() {
        val m = org.json.JSONObject(java.io.File("src/main/assets/vspeed/manifest.json").readText())
        assertEquals(setOf("nativeMessaging", "nativeMessagingFromContent", "geckoViewAddons"), (0 until m.getJSONArray("permissions").length()).map { m.getJSONArray("permissions").getString(it) }.toSet())
    }
}
class NightCssTest {
    @Test fun noDoubleReinvertOfNestedMedia() {
        val js = java.io.File("src/main/assets/vspeed/cs.js").readText()
        val css = Regex("NIGHT_CSS = (.*?);", RegexOption.DOT_MATCHES_ALL).find(js)!!.groupValues[1]
        assertFalse(css.contains("picture")); assertFalse(css.contains("background-image"))
    }
}
