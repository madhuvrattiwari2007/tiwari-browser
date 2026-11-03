package com.tiwari.browser

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * Sends one photo to Google Lens's web upload endpoint and returns the results-page URL, or null.
 * Own implementation of the documented-by-observation behaviour (multipart field "encoded_image", final redirect = results page).
 * The endpoint is not a published API and may change; callers must handle null.
 * Redirects are read manually: some Android builds do not follow a 302/303 after a POST, which silently lost the results page.
 */
object LensUpload {
    private const val ENDPOINT = "https://lens.google.com/upload"
    private const val ENDPOINT_V3 = "https://lens.google.com/v3/upload"
    private const val MAXDIM = 1000
    private const val QUALITY = 60

    fun jpegBytes(file: File): ByteArray? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, o)
        if (o.outWidth <= 0) return null
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / s > MAXDIM * 2) s *= 2
        var bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = s }) ?: return null
        val deg = when (ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f; ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f; else -> 0f }
        val m = Matrix(); if (deg != 0f) m.postRotate(deg)
        val sc = MAXDIM.toFloat() / maxOf(bmp.width, bmp.height)
        if (sc < 1f) m.postScale(sc, sc)
        if (!m.isIdentity) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        val b = ByteArrayOutputStream(); bmp.compress(Bitmap.CompressFormat.JPEG, QUALITY, b)
        return b.toByteArray().also { dims = "${bmp.width},${bmp.height}" }
    }
    @Volatile private var dims = "0,0"

    /**
     * The upload done INSIDE the browser tab instead of from the app: a tiny page that puts the photo in a file input
     * (DataTransfer) and submits the multipart form straight to Lens as a normal top-level navigation. The tab itself then
     * follows the redirect, so the upload and the results page share one cookie jar, user agent and session. (Uploading from
     * the app and handing only the result URL to a tab left the results page without its photo: broken thumbnail, no matches.)
     * Returns a data: URL to load in the tab, or null when the photo can't be read.
     */
    fun pageDataUrl(file: File): String? {
        val jpg = jpegBytes(file) ?: return null
        return pageDataUrl(jpg, dims, Locale.getDefault().language)
    }
    internal fun pageDataUrl(jpg: ByteArray, dimensions: String, hl: String): String {
        val b64 = android.util.Base64.encodeToString(jpg, android.util.Base64.NO_WRAP)
        val lang = hl.filter { it.isLetter() || it == '-' }.ifEmpty { "en" }
        val html = "<!doctype html><meta name=viewport content=\"width=device-width\"><body style=\"font-family:sans-serif;color:#555\"><p>Searching\u2026</p>" +
            "<form id=f method=POST action=\"$ENDPOINT?hl=$lang&ep=fntpubb\" enctype=\"multipart/form-data\">" +
            "<input type=file name=encoded_image id=i><input type=hidden name=processed_image_dimensions value=\"$dimensions\"></form>" +
            "<script>var b=atob(\"$b64\"),u=new Uint8Array(b.length);for(var k=0;k<b.length;k++)u[k]=b.charCodeAt(k);" +
            "var dt=new DataTransfer();dt.items.add(new File([u],\"image.jpg\",{type:\"image/jpeg\"}));" +
            "document.getElementById(\"i\").files=dt.files;document.getElementById(\"f\").submit();</script>"
        return "data:text/html;base64," + android.util.Base64.encodeToString(html.toByteArray(), android.util.Base64.NO_WRAP)
    }

    /** Blocking; call off the main thread. Tries the current endpoint first, then the older one. */
    fun upload(file: File): String? {
        val jpg = jpegBytes(file) ?: return null
        val hl = Locale.getDefault().language
        return postOnce("$ENDPOINT?hl=$hl&ep=fntpubb", jpg) ?: postOnce("$ENDPOINT_V3?hl=$hl", jpg)
    }

    private fun postOnce(url: String, jpg: ByteArray): String? {
        val boundary = "----tiwari" + System.nanoTime()
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 15000; readTimeout = 30000; instanceFollowRedirects = false
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 16) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Mobile Safari/537.36")
        }
        try {
            c.outputStream.use { o ->
                o.write("--$boundary\r\nContent-Disposition: form-data; name=\"encoded_image\"; filename=\"image.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n".toByteArray())
                o.write(jpg)
                o.write("\r\n--$boundary\r\nContent-Disposition: form-data; name=\"processed_image_dimensions\"\r\n\r\n$dims\r\n--$boundary--\r\n".toByteArray())
            }
            return when (val code = c.responseCode) {
                in 300..399 -> c.getHeaderField("Location")?.let { URL(URL(url), it).toString() }?.takeIf { it.startsWith("https://") }
                in 200..299 -> c.url.toString().takeIf { it != url && it.startsWith("https://") }
                else -> null
            }
        } catch (e: Exception) { return null } finally { c.disconnect() }
    }
}
