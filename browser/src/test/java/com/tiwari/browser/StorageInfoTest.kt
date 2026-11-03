package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf
import java.io.File

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class StorageInfoTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun texts(v: android.view.View, out: MutableList<String> = ArrayList()): List<String> {
        if (v is android.widget.TextView) out.add(v.text.toString()); if (v is android.view.ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out); return out }
    @Test fun sumsRegularFilesInNestedFoldersAndIgnoresLinksAndMissingFolders() {
        val d = tmp.newFolder("a"); File(d, "x").writeBytes(ByteArray(1000)); val s = File(d, "sub").also { it.mkdir() }; File(s, "y").writeBytes(ByteArray(500))
        val outside = tmp.newFolder("outside"); File(outside, "big").writeBytes(ByteArray(9999))
        try { java.nio.file.Files.createSymbolicLink(File(d, "link").toPath(), outside.toPath()) } catch (e: Exception) { }
        assertEquals(StorageInfo.Size(1500, 2, false), StorageInfo.measure(d))
        assertEquals(StorageInfo.Size(0, 0, false), StorageInfo.measure(File(tmp.root, "nope"))); assertEquals(StorageInfo.Size(0, 0, false), StorageInfo.measure(null))
    }
    @Test fun stopsAtTheLimitAndSaysPartial() {
        val d = tmp.newFolder("b"); repeat(10) { File(d, "f$it").writeBytes(ByteArray(10)) }
        val s = StorageInfo.measure(d, 4); assertTrue(s.partial); assertTrue(s.files <= 4)
    }
    @Test fun aFolderThatCannotBeListedMakesTheTotalPartial() {
        val d = tmp.newFolder("c"); File(d, "x").writeBytes(ByteArray(100))
        val unlistable = object : File(d.path) { override fun listFiles(): Array<File>? = null }
        val s = StorageInfo.measure(unlistable); assertTrue(s.partial); assertEquals(0L, s.bytes); assertEquals(0, s.files)
        assertFalse(StorageInfo.measure(d).partial)   // the same folder, listable, is complete
    }
    @Test fun formatsSizes() {
        assertEquals("0 B", StorageInfo.format(0)); assertEquals("1023 B", StorageInfo.format(1023)); assertEquals("1.0 KB", StorageInfo.format(1024)); assertEquals("1.5 MB", StorageInfo.format(1572864)); assertEquals("2.0 GB", StorageInfo.format(2L * 1024 * 1024 * 1024))
    }
    @Test fun screenShowsTotalsAndCountsAndTouchesNothing() {
        StorageActivity.measure = { StorageInfo.Size(2048, 3, false) }
        try {
            val a = Robolectric.buildActivity(StorageActivity::class.java).setup().get(); Thread.sleep(300); shadowOf(android.os.Looper.getMainLooper()).idle()
            val t = texts(a.window.decorView)
            assertTrue(t.toString(), t.contains("2.0 KB in 3 files")); assertTrue(t.any { it.startsWith("Notes: ") }); assertTrue(t.any { it.contains("Nothing is cleared") })
            assertFalse(t.contains("Measuring..."))
        } finally { StorageActivity.measure = { StorageInfo.measure(it) } }
    }
    @Test fun unreadableFolderIsSaidNotShownAsZero() {
        StorageActivity.measure = { throw IllegalStateException("x") }
        try { val a = Robolectric.buildActivity(StorageActivity::class.java).setup().get(); Thread.sleep(300); shadowOf(android.os.Looper.getMainLooper()).idle()
            assertTrue(texts(a.window.decorView).count { it == "Could not be read." } >= 2)
        } finally { StorageActivity.measure = { StorageInfo.measure(it) } }
    }
    @Test fun addressResolvesAndIsListed() { assertEquals(InternalPages.Page.STORAGE, InternalPages.resolve("tiwari://app-storage")); assertTrue(InternalPages.listed.any { it.first == "tiwari://app-storage" }) }
}
