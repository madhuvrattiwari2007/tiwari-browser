package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LensUploadPageTest {
    private fun decode(u: String) = String(android.util.Base64.decode(u.removePrefix("data:text/html;base64,"), android.util.Base64.DEFAULT))
    @Test fun pageCarriesPhotoAndPostsToLensInsideTheTab() {
        val jpg = byteArrayOf(1, 2, 3, 4, 5, -1, -40)
        val u = LensUpload.pageDataUrl(jpg, "640,480", "hi")
        assertTrue(u.startsWith("data:text/html;base64,"))
        val h = decode(u)
        assertTrue(h.contains("action=\"https://lens.google.com/upload?hl=hi&ep=fntpubb\""))
        assertTrue(h.contains("enctype=\"multipart/form-data\""))
        assertTrue(h.contains("name=encoded_image"))
        assertTrue(h.contains("name=processed_image_dimensions value=\"640,480\""))
        assertTrue(h.contains("new DataTransfer()") && h.contains(".submit()"))
        assertTrue(h.contains(android.util.Base64.encodeToString(jpg, android.util.Base64.NO_WRAP)))
        File("/tmp/shots").mkdirs(); File("/tmp/shots/lens_page.html").writeText(h)
    }
    @Test fun languageCodeCannotBreakOutOfTheUrl() {
        val h = decode(LensUpload.pageDataUrl(byteArrayOf(1), "1,1", "en\"><script>x"))
        assertFalse(h.contains("<script>x"))
        assertTrue(h.contains("hl=enscriptx&"))
    }
}
