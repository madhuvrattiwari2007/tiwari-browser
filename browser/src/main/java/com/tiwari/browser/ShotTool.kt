package com.tiwari.browser

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full-page screenshot: pure decision and naming helpers, kept apart so they can be unit tested.
 * Android and engine calls stay in Shot.kt; this file decides WHEN the feature is offered, WHAT the
 * file is called, and HOW MUCH bitmap memory is acceptable.
 */
object ShotTool {

    /** Whether the page menu offers "Full-page screenshot" for a tab. */
    enum class Offer { OFFER, NOT_PRIVATE_TAB, NOT_A_WEB_PAGE }

    /**
     * Offer only for a normal tab showing a real web page.
     * Private tabs never get it: a saved image of a private page would stay on the phone after the
     * tab is gone, the same reason "Add to Home screen" is not offered there.
     * Browser pages (tiwari://, about:) and empty tabs have nothing meaningful to capture.
     */
    fun offer(privateTab: Boolean, url: String?): Offer {
        if (privateTab) return Offer.NOT_PRIVATE_TAB
        val u = url?.trim() ?: return Offer.NOT_A_WEB_PAGE
        return if (u.startsWith("https://") || u.startsWith("http://")) Offer.OFFER else Offer.NOT_A_WEB_PAGE
    }

    /** Decoded-bitmap memory budget in bytes (ARGB_8888 = 4 bytes/px). 64 MB keeps capture safe on low-RAM phones. */
    const val MAX_BITMAP_BYTES: Long = 64L * 1024 * 1024
    /** Never downscale below this; a page needing more is reported as too long instead of saved unreadably small. */
    const val MIN_SCALE: Double = 0.25

    /**
     * Scale factor for a capture of (width x height) to fit [MAX_BITMAP_BYTES], or null when even
     * [MIN_SCALE] cannot fit it. 1.0 means save as captured. Square-root scaling keeps the aspect ratio.
     */
    fun scaleForBudget(width: Int, height: Int): Double? {
        if (width <= 0 || height <= 0) return null
        val bytes = width.toLong() * height.toLong() * 4L
        if (bytes <= MAX_BITMAP_BYTES) return 1.0
        val scale = kotlin.math.sqrt(MAX_BITMAP_BYTES.toDouble() / bytes.toDouble())
        return if (scale >= MIN_SCALE) scale else null
    }

    /** Same host extraction as LocalHistory.hostOf (www ignored, null on unparseable). Kept local so this file stays self-contained; owner may swap for LocalHistory.hostOf at integration. */
    internal fun hostOf(url: String): String? = try { java.net.URI(url).host?.removePrefix("www.") } catch (e: Exception) { null }

    /**
     * Download file name for a capture: "TIWARI-page-<host>-<yyyyMMdd-HHmmss>.png".
     * Host is cleaned of characters that are unsafe in file names; unknown hosts become "page".
     * The timestamp makes two captures of the same page in different seconds distinct files.
     */
    fun fileNameFor(url: String?, now: Long): String {
        val host = (hostOf(url ?: "") ?: "page")
            .replace(Regex("[^A-Za-z0-9.-]"), "-")
            .trim('-').ifEmpty { "page" }
            .take(40)
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now))
        return "TIWARI-page-$host-$stamp.png"
    }
}
