package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** The diagnostic flag-off switch must be off in every normal and release build, and must need all three compile-time conditions. */
class DiagFlagOffTest {
    @Test fun offInNormalBuilds() { assertFalse(Cfg.DIAG_FLAG_OFF); assertFalse(BuildConfig.TEST_FLAGOFF) }
    @Test fun needsDebugAndTestBuildAndExplicitSwitch() {
        val src = listOf("src/main/java/com/tiwari/browser/Cfg.kt", "browser/src/main/java/com/tiwari/browser/Cfg.kt").map { File(it) }.first { it.exists() }.readText()
        assertTrue(src.contains("val DIAG_FLAG_OFF: Boolean = BuildConfig.DEBUG && BuildConfig.TEST_SECURE && BuildConfig.TEST_FLAGOFF"))
    }
    @Test fun gradleRefusesReleaseWithTheSwitch() {
        val g = listOf("build.gradle.kts", "browser/build.gradle.kts").map { File(it) }.first { it.exists() }.readText()
        assertTrue(g.contains("TIWARI_TEST_FLAGOFF") && g.contains("must never be present for a release build"))
    }
    @Test fun onlyMainActivitySecureFlagPathUsesIt() {
        val dir = listOf("src/main/java/com/tiwari/browser", "browser/src/main/java/com/tiwari/browser").map { File(it) }.first { it.exists() }
        val users = dir.listFiles()!!.filter { it.name.endsWith(".kt") && it.readText().contains("DIAG_FLAG_OFF") }.map { it.name }.sorted()
        assertEquals(listOf("Cfg.kt", "MainActivity.kt", "TestEvidence.kt"), users)
    }
}
