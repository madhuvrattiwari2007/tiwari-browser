package com.tiwari.browser

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import java.io.File

/**
 * Full-page screenshot: the thin Android/engine half. All decisions live in ShotTool (unit tested).
 *
 * Privacy shape, matching the rest of the app:
 * - Offered for normal web tabs only (ShotTool.offer); private tabs never reach this file.
 * - The image is written on this phone only (Downloads), exactly like Save page as PDF.
 * - Sharing happens only from the user's own tap on Share, through Android's normal app picker;
 *   nothing is uploaded or sent anywhere on its own.
 */
object Shot {

    /**
     * Captures the whole scrollable page of [view] (GeckoView.captureFullPage, engine >= 157).
     * Calls [cb] on the UI thread with the bitmap to save, already downscaled to ShotTool's memory
     * budget, or null when the page is too long / the engine gave nothing.
     */
    fun capture(view: TGeckoView, cb: (Bitmap?) -> Unit) {
        try {
            view.captureFullPage().then({ bmp: Bitmap? ->
                try { if (bmp == null) {
                    cb(null)
                } else {
                    val scale = ShotTool.scaleForBudget(bmp.width, bmp.height)
                    when {
                        scale == null -> { bmp.recycle(); cb(null) }
                        scale >= 1.0 -> cb(bmp)
                        else -> {
                            val w = (bmp.width * scale).toInt().coerceAtLeast(1)
                            val h = (bmp.height * scale).toInt().coerceAtLeast(1)
                            val small = Bitmap.createScaledBitmap(bmp, w, h, true)
                            bmp.recycle()
                            cb(small)
                        }
                    }
                } } catch (e: Throwable) { try { bmp?.recycle() } catch (_: Throwable) { }; cb(null) }
                org.mozilla.geckoview.GeckoResult.fromValue<Void>(null)
            }, { _: Throwable -> cb(null); org.mozilla.geckoview.GeckoResult.fromValue<Void>(null) })
        } catch (e: Throwable) { cb(null) }
    }

    /**
     * Saves [bmp] as PNG. Android 10+ goes to the public Downloads through MediaStore (no permission,
     * visible in the Files app like PDF saves); Android 8-9 goes to the app's own downloads folder
     * (no permission needed there either). Returns the content/file Uri on success, null on failure.
     * Never sends anything off the phone.
     */
    fun save(context: Context, bmp: Bitmap, name: String): Uri? {
        return try {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name)
                    put(android.provider.MediaStore.Downloads.MIME_TYPE, "image/png")
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: return null
                uri
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return null
                val f = File(dir, name)
                f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                Uri.fromFile(f)
            }
        } catch (e: Exception) { null }
    }
}
