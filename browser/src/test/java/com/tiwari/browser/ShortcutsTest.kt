package com.tiwari.browser
import org.junit.Assert.*
import org.junit.Test
class ShortcutsTest {
    private val x = java.io.File("src/main/res/xml/shortcuts.xml").readText()
    @Test fun twoShortcutsInternalOnly() {
        assertEquals(2, Regex("<shortcut ").findAll(x).count())
        assertTrue(x.contains("targetClass=\"com.tiwari.browser.MainActivity\"")); assertFalse(x.contains("android:data")); assertFalse(x.contains("<extra"))
        assertTrue(x.contains("SHORTCUT_NEW_TAB")); assertTrue(x.contains("SHORTCUT_PRIVATE_TAB"))
    }
    @Test fun actionsMatchHandler() {
        val m = java.io.File("src/main/java/com/tiwari/browser/MainActivity.kt").readText()
        assertTrue(m.contains("\"com.tiwari.browser.SHORTCUT_NEW_TAB\"") && m.contains("\"com.tiwari.browser.SHORTCUT_PRIVATE_TAB\""))
        assertTrue(java.io.File("src/main/AndroidManifest.xml").readText().contains("android.app.shortcuts"))
    }
}
