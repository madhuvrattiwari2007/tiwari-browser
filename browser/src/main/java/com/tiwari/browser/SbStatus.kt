package com.tiwari.browser

import org.mozilla.geckoview.ContentBlocking

/** Read-only text for the Safe Browsing row. It reports the engine's own configuration (categories and provider names) and nothing more: never that pages are protected, never that list updates work. A read failure is "unknown", never "off". */
object SbStatus {
    enum class State { ON, SOME, OFF, UNKNOWN }
    fun state(cats: Int?): State = when {
        cats == null || cats < 0 -> State.UNKNOWN
        cats == 0 -> State.OFF
        (cats and ContentBlocking.SafeBrowsing.PHISHING) != 0 && (cats and ContentBlocking.SafeBrowsing.MALWARE) != 0 -> State.ON
        else -> State.SOME
    }
    fun text(cats: Int?, providers: List<String>?): String {
        val st = state(cats)
        val head = L.t(when (st) { State.ON -> R.string.s_sb_on; State.SOME -> R.string.s_sb_some; State.OFF -> R.string.s_sb_off; State.UNKNOWN -> R.string.s_sb_unknown })
        val names = providers?.filter { it.isNotBlank() }?.sorted().orEmpty()
        val prov = if (st == State.UNKNOWN || st == State.OFF || names.isEmpty()) "" else " " + L.f(R.string.sf_sb_providers, names.joinToString(", "))
        return head + prov + " " + L.t(R.string.s_sb_unverified)
    }
    fun read(): String {
        val s = try { MainActivity.runtime?.settings?.contentBlocking } catch (e: Throwable) { null }
        val cats = try { s?.safeBrowsingCategories } catch (e: Throwable) { null }
        val provs = try { s?.safeBrowsingProviders?.map { it.name } } catch (e: Throwable) { null }
        return text(cats, provs)
    }
}
