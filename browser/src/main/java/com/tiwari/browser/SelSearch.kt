package com.tiwari.browser

import android.app.Activity
import android.view.MenuItem
import org.mozilla.geckoview.BasicSelectionActionDelegate
import org.mozilla.geckoview.GeckoSession

/**
 * "Search" in the text-selection bar of a web page. Plain search only: the selected words are searched with the user's own chosen search engine in a NEW tab
 * (normal tab -> new normal tab, private tab -> new private tab). Never opens the text as an address, never reads bangs, never shares.
 * Not offered for password or editable fields or an empty selection. Too-long text is refused whole, never cut.
 * The built-in actions (copy, select all, ...) are left to the engine's own delegate.
 */
object SelSearch {
    const val ACTION = "tiwari.SEARCH"
    const val MAX_QUERY = 300
    const val NOTE_ACTION = "tiwari.NOTE"
    const val DEFINE_ACTION = "tiwari.DEFINE"
    const val TEXTLINK_ACTION = "tiwari.TEXTLINK"
    const val CONVERT_ACTION = "tiwari.CONVERT"
    const val MAX_QUOTE = 5000
    sealed class NotePlan { data class Save(val body: String) : NotePlan(); object TooLong : NotePlan(); object Hidden : NotePlan() }
    /** The note for "Save to Notes": the selected passage (line breaks kept, never cut) and, for web pages, the address it came from. */
    fun notePlan(text: String?, flags: Int, url: String?): NotePlan {
        if (flags and (GeckoSession.SelectionActionDelegate.FLAG_IS_PASSWORD or GeckoSession.SelectionActionDelegate.FLAG_IS_EDITABLE or GeckoSession.SelectionActionDelegate.FLAG_IS_COLLAPSED) != 0) return NotePlan.Hidden
        if (text == null) return NotePlan.Hidden
        val q = text.replace("\r", "").map { if (it.isISOControl() && it != '\n') ' ' else it }.joinToString("").replace(Regex("\n{3,}"), "\n\n").trim()
        if (q.isEmpty()) return NotePlan.Hidden
        if (q.length > MAX_QUOTE) return NotePlan.TooLong
        val src = sourceOf(url)
        return NotePlan.Save(if (src == null) q else q + "\n\n" + src)
    }
    /** http/https addresses only, shown as stored: site and path, never the query, fragment or any user:password part (they can carry private tokens). */
    fun sourceOf(url: String?): String? {
        val u = url?.trim() ?: return null
        if (!(u.startsWith("https://", true) || u.startsWith("http://", true)) || u.any { it.isWhitespace() || it.isISOControl() }) return null
        val cut = u.substringBefore('#').substringBefore('?')
        val authority = cut.substringAfter("://").substringBefore('/')
        if (authority.isEmpty() || authority.contains('@') || cut.length > 500) return null
        return cut
    }

    sealed class Plan { data class Go(val query: String) : Plan(); object TooLong : Plan(); object Hidden : Plan() }

    fun plan(text: String?, flags: Int): Plan {
        if (flags and (GeckoSession.SelectionActionDelegate.FLAG_IS_PASSWORD or GeckoSession.SelectionActionDelegate.FLAG_IS_EDITABLE or GeckoSession.SelectionActionDelegate.FLAG_IS_COLLAPSED) != 0) return Plan.Hidden
        if (text == null) return Plan.Hidden
        val q = text.map { if (it.isWhitespace() || it.isISOControl()) ' ' else it }.joinToString("").replace(Regex(" {2,}"), " ").trim()
        if (q.isEmpty()) return Plan.Hidden
        return if (q.length > MAX_QUERY) Plan.TooLong else Plan.Go(q)
    }

    /** [label] gives the chosen engine's name at the moment the bar is built. [urlNow] is the page address of the tab that owns this bar. [go] opens the search; [refuse] shows a message. */
    class Delegate(act: Activity, private val label: () -> String, private val urlNow: () -> String, private val go: (String) -> Unit, private val refuse: (Boolean) -> Unit,
                   private val noteSave: ((String) -> Unit)? = null, private val noteOk: () -> Boolean = { false }, private val noteRefuse: () -> Unit = {},
                   private val define: ((String) -> Unit)? = null, private val defineOk: () -> Boolean = { false },
                   private val textLink: ((String) -> Unit)? = null, private val textLinkOk: () -> Boolean = { false },
                   private val convert: ((QuantityConvert.Result) -> Unit)? = null) : BasicSelectionActionDelegate(act) {
        private var shownUrl: String? = null
        override fun onShowActionRequest(session: GeckoSession, selection: GeckoSession.SelectionActionDelegate.Selection) {
            shownUrl = try { urlNow() } catch (e: Exception) { null }
            super.onShowActionRequest(session, selection)
        }
        override fun getAllActions(): Array<String> = try { super.getAllActions() + ACTION + NOTE_ACTION + DEFINE_ACTION + TEXTLINK_ACTION + CONVERT_ACTION } catch (e: Exception) { super.getAllActions() }
        override fun isActionAvailable(action: String): Boolean =
            if (action == CONVERT_ACTION) (try { val s = mSelection; convert != null && s != null && QuantityConvert.plan(s.text, s.flags) != null } catch (e: Exception) { false })
            else if (action == TEXTLINK_ACTION) (try { val s = mSelection; textLink != null && textLinkOk() && s != null && TextLink.plan(s.text, s.flags, shownUrl) is TextLink.Plan.Link } catch (e: Exception) { false })
            else if (action == DEFINE_ACTION) (try { val s = mSelection; define != null && defineOk() && s != null && Dictionary.plan(s.text, s.flags) is Dictionary.Plan.Word } catch (e: Exception) { false })
            else if (action == NOTE_ACTION) (try { val s = mSelection; noteSave != null && noteOk() && s != null && notePlan(s.text, s.flags, shownUrl) !is NotePlan.Hidden } catch (e: Exception) { false })
            else if (action == ACTION) (try { val s = mSelection; s != null && plan(s.text, s.flags) !is Plan.Hidden } catch (e: Exception) { false }) else super.isActionAvailable(action)
        override fun prepareAction(action: String, item: MenuItem) {
            if (action == CONVERT_ACTION) item.title = try { L.t(R.string.s_sel_convert) } catch (e: Exception) { "Convert units" }
            else if (action == TEXTLINK_ACTION) item.title = try { L.t(R.string.s_sel_textlink) } catch (e: Exception) { "Share link to text" }
            else if (action == DEFINE_ACTION) item.title = try { L.t(R.string.s_sel_define) } catch (e: Exception) { "Define" }
            else if (action == NOTE_ACTION) item.title = try { L.t(R.string.s_sel_note) } catch (e: Exception) { "Save to Notes" }
            else if (action == ACTION) item.title = try { L.f(R.string.sf_sel_search, label()) } catch (e: Exception) { "Search" } else super.prepareAction(action, item)
        }
        override fun performAction(action: String, item: MenuItem): Boolean {
            if (action == CONVERT_ACTION) {
                try {
                    val s = mSelection; val u = shownUrl
                    if (convert != null && s != null && u != null && u == urlNow()) QuantityConvert.plan(s.text, s.flags)?.let { convert.invoke(it) }
                    mActionMode?.finish()
                } catch (e: Exception) { }
                return true
            }
            if (action == TEXTLINK_ACTION) {
                try {
                    val s = mSelection; val u = shownUrl
                    if (textLink != null && textLinkOk() && s != null && u != null && u == urlNow()) (TextLink.plan(s.text, s.flags, u) as? TextLink.Plan.Link)?.let { textLink.invoke(it.url) }
                    mActionMode?.finish()
                } catch (e: Exception) { }
                return true
            }
            if (action == DEFINE_ACTION) {
                try {
                    val s = mSelection; val u = shownUrl
                    if (define != null && defineOk() && s != null && u != null && u == urlNow()) (Dictionary.plan(s.text, s.flags) as? Dictionary.Plan.Word)?.let { define.invoke(it.word) }
                    mActionMode?.finish()
                } catch (e: Exception) { }
                return true
            }
            if (action == NOTE_ACTION) {
                try {
                    val s = mSelection; val u = shownUrl
                    if (noteSave != null && noteOk() && s != null && u != null && u == urlNow()) when (val p = notePlan(s.text, s.flags, u)) {
                        is NotePlan.Save -> noteSave.invoke(p.body)
                        NotePlan.TooLong -> noteRefuse()
                        NotePlan.Hidden -> {}
                    }
                    mActionMode?.finish()
                } catch (e: Exception) { }
                return true
            }
            if (action != ACTION) return super.performAction(action, item)
            try {
                val s = mSelection
                when (val p = if (s == null) Plan.Hidden else plan(s.text, s.flags)) {
                    is Plan.Go -> if (shownUrl != null && shownUrl == urlNow()) go(p.query)     // the page changed since the bar opened: nothing happens
                    Plan.TooLong -> refuse(true)
                    Plan.Hidden -> {}
                }
                mActionMode?.finish()
            } catch (e: Exception) { }
            return true
        }
        /** For tests: what the bar would do with a selection. */
        internal fun forceShownUrl(u: String?) { shownUrl = u }
        internal fun tAll() = getAllActions()
        internal fun tAvail(a: String) = isActionAvailable(a)
        internal fun tPrep(a: String, i: MenuItem) = prepareAction(a, i)
        internal fun tAct(a: String, i: MenuItem) = performAction(a, i)
    }
}
