package com.tiwari.browser

/** Rules for handing the open page to Android's own print screen. Normal tabs on http(s) pages only; nothing happens until the user taps Print in a confirm that says where the page goes. */
object PrintPage {
    fun offered(priv: Boolean, url: String?): Boolean = OcrText.offered(priv, url)
    /** The print job is named after the site only, so the page title and address are not shown in the print queue. */
    fun jobName(url: String): String = Reminders.host(url).ifBlank { "page" }.take(60)
    /** The page the user confirmed must still be the one on screen when the engine hands over its print data. */
    fun sameTarget(stillOpen: Boolean, wasPrivate: Boolean, confirmedUrl: String, nowUrl: String): Boolean = stillOpen && !wasPrivate && confirmedUrl == nowUrl
    const val WAIT_MS = 20000L
}
