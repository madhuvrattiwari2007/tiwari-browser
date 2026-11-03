package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class OcrTextTest {
    @Test fun offeredOnlyForNormalWebPages() {
        assertTrue(OcrText.offered(false, "https://a.org/x")); assertTrue(OcrText.offered(false, "http://a.org"))
        assertFalse(OcrText.offered(true, "https://a.org")); assertFalse(OcrText.offered(false, null)); assertFalse(OcrText.offered(false, "about:blank")); assertFalse(OcrText.offered(false, "tiwari://home"))
    }
    @Test fun scaleBoundsTheLongestSide() {
        assertEquals(1.0, OcrText.scale(1080, 2400)!!, 0.0); assertEquals(0.5, OcrText.scale(6000, 1000)!!, 1e-9); assertEquals(0.25, OcrText.scale(1000, 12000)!!, 1e-9)
        assertNull(OcrText.scale(0, 10)); assertNull(OcrText.scale(10, -1))
    }
    @Test fun tidyKeepsWordsAndRefusesEmptyOrHuge() {
        val t = OcrText.tidy("Order 4521  \r\n\r\n\r\n\r\nआपका ऑर्डर\r\n", 87) as OcrText.Shown.Text
        assertEquals("Order 4521\n\nआपका ऑर्डर", t.text); assertEquals(87, t.confidence)
        assertEquals(null, (OcrText.tidy("x", 120) as OcrText.Shown.Text).confidence); assertEquals(null, (OcrText.tidy("x", -1) as OcrText.Shown.Text).confidence)
        for (e in listOf(null, "", "  \n ", "|| -- ..")) assertTrue(e.toString(), OcrText.tidy(e, 50) === OcrText.Shown.Nothing)
        assertTrue(OcrText.tidy("a".repeat(OcrText.MAX_TEXT + 1), 50) === OcrText.Shown.TooMuch); assertTrue(OcrText.tidy("a".repeat(OcrText.MAX_TEXT), 50) is OcrText.Shown.Text)
    }

    // Provenance of what ships: the exact files the build packs, checked against the pinned sources. Skipped (not failed) when the bundle is absent from a checkout; recovery/fetch-ocr.sh restores it.
    private fun sha(f: File) = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
    @Test fun bundledModelsMatchPinnedChecksums() {
        val d = File("ocr/assets/tessdata"); org.junit.Assume.assumeTrue(d.isDirectory)
        assertEquals("7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2", sha(File(d, "eng.traineddata")))
        assertEquals("4c73ffc59d497c186b19d1e90f5d721d678ea6b2e277b719bee4e2af12271825", sha(File(d, "hin.traineddata")))
    }
    @Test fun ocrLibrariesHaveNoNetworkCode() {
        val so = File("ocr/jni/arm64-v8a"); org.junit.Assume.assumeTrue(so.isDirectory)
        val bad = listOf("getaddrinfo", "gethostbyname", "socket", "connect\u0000", "libcurl", "libssl", "libcrypto")
        for (f in so.listFiles()!!.filter { it.name.endsWith(".so") }) { val b = String(f.readBytes(), Charsets.ISO_8859_1); for (w in bad) assertFalse(f.name + " has " + w, b.contains(w)) }
        val jar = java.util.zip.ZipFile(File("ocr/tesseract4android-classes.jar"))
        for (e in jar.entries()) { if (!e.name.endsWith(".class")) continue; val b = String(jar.getInputStream(e).readBytes(), Charsets.ISO_8859_1); assertFalse(e.name, b.contains("java/net/") || b.contains("okhttp") || b.contains("HttpURLConnection")) }
    }
    @Test fun manifestOfTheLibraryAsksForNoPermission() {
        val m = File("src/main/AndroidManifest.xml").readText(); org.junit.Assume.assumeTrue(m.isNotEmpty())
        // the app's own manifest is unchanged by OCR: no new permission lines mention OCR or storage reads
        assertFalse(m.contains("READ_MEDIA_IMAGES")); assertFalse(m.contains("READ_EXTERNAL_STORAGE"))
    }
}
