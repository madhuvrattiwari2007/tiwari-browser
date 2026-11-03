package com.tiwari.browser

import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.PageExtractionController

/**
 * Reader mode: the thin engine half. All decisions and text handling live in ReaderTool (unit tested).
 * Extraction is an explicit user action from the page menu; it runs on demand, on this phone only,
 * and nothing is sent anywhere. Display is a native plain-text view - no WebView, no page HTML.
 */
object Reader {

    data class Meta(val readerable: Boolean, val gated: Boolean, val wordCount: Int)

    /** One metadata check after the user taps Reader, so a page with no real article says so instead of showing an empty view. */
    fun metadata(session: GeckoSession, cb: (Meta?) -> Unit) {
        try {
            PageExtractionController.SessionPageExtractor(session).getPageMetadata().then({ m: PageExtractionController.PageMetadata? ->
                cb(if (m == null) null else Meta(m.isReaderable, m.isGated, m.wordCount))
                org.mozilla.geckoview.GeckoResult.fromValue<Void>(null)
            }, { _: Throwable -> cb(null); org.mozilla.geckoview.GeckoResult.fromValue<Void>(null) })
        } catch (e: Exception) { cb(null) }
    }

    /**
     * Extracts the page's main prose as plain text (boilerplate removed, simple text - no markup).
     * [cb] gets the raw engine text for ReaderTool.clean, or null on failure.
     */
    fun extract(session: GeckoSession, cb: (String?) -> Unit) {
        try {
            PageExtractionController.SessionPageExtractor(session)
                .getPageContent(PageExtractionController.ContentParams(true, true))
                .then({ text: String? ->
                    cb(text)
                    org.mozilla.geckoview.GeckoResult.fromValue<Void>(null)
                }, { _: Throwable -> cb(null); org.mozilla.geckoview.GeckoResult.fromValue<Void>(null) })
        } catch (e: Exception) { cb(null) }
    }
}
