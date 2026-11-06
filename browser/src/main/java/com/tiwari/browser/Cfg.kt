package com.tiwari.browser

import android.content.Context
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoPreferenceController
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings

/**
 * Privacy / browsing options stored on this phone only. Nothing here is uploaded.
 * A value is only applied to the engine when the user has chosen it, so untouched settings keep the engine's own defaults.
 * Low-level engine preferences report whether the engine accepted them (status), so the Settings screen never claims more than happened.
 */
object Cfg {
    /** Release switch for two permission changes the user has not approved in words: the 60 s per-tab location menu window, and camera/mic allow-once per tab+site. false = the older behaviour (ask every time with the site dialog). */
    /** Notes, offline and the password generator as secure extension pages. OFF until the engine behaviour (moz-extension load, session form data, snapshots) is checked on a phone; the phone screens are used while it is off. */
    /** Test-build switch only: true needs a debug build made with TIWARI_TEST_SECURE=1. Release builds and normal debug builds are always false. */
    val TEST_BUILD: Boolean = BuildConfig.DEBUG && BuildConfig.TEST_SECURE
    /** Internal pages hold private text and open as built-in extension pages inside a tab (the requested Chrome-style behavior); on in every build. The transport carries no text in the address. Typed-input tools stay behind IN_TAB_USER_INPUT. */
    const val SECURE_PAGES: Boolean = true
    /** DIAGNOSTIC synthetic-pixel test ONLY: FLAG_SECURE is left off on secure pages so a screenshot of synthetic data can be inspected. Needs a DEBUG build, TIWARI_TEST_SECURE=1 and TIWARI_TEST_FLAGOFF=1; false in every release and normal build (a unit test asserts it). Proves nothing about privacy. */
    val DIAG_FLAG_OFF: Boolean = BuildConfig.DEBUG && BuildConfig.TEST_SECURE && BuildConfig.TEST_FLAGOFF
    /** Typed-input and private-data pages (calculator, link cleaner, QR code, start-page sites) inside a tab. OFF until the secure page transport is checked on a phone: their text would sit in the tab address hash, which the engine keeps in memory (back list, session state). Not removed, only unavailable meanwhile. */
    const val IN_TAB_USER_INPUT = false
    const val SESSION_PERMISSIONS = false
    private fun p(c: Context) = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE)

    // ---- third-party cookies ----
    val cookieValues = intArrayOf(ContentBlocking.CookieBehavior.ACCEPT_ALL, ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS,
        ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS, ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY)
    val cookieNames get() = arrayOf(L.t(R.string.s_ck_allow_all), L.t(R.string.s_ck_block_trackers), L.t(R.string.s_ck_isolate), L.t(R.string.s_ck_block_3p))
    fun cookieLabel(v: Int) = when (v) { 0 -> cookieNames[0]; 4 -> cookieNames[1]; 5 -> cookieNames[2]; 1 -> cookieNames[3]; 3 -> L.t(R.string.s_ck_visited_only); 2 -> L.t(R.string.s_ck_block_all); else -> L.t(R.string.s_ck_engine_default) }
    fun cookieChosen(c: Context): Int? = if (p(c).contains("cookieB")) p(c).getInt("cookieB", 5) else null
    fun setCookie(c: Context, v: Int) { p(c).edit().putInt("cookieB", v).apply() }

    // ---- secure connections (HTTPS-only) : 0 off, 1 private tabs only, 2 all tabs ----
    fun https(c: Context) = p(c).getInt("httpsMode", 0)
    fun setHttps(c: Context, v: Int) { p(c).edit().putInt("httpsMode", v).apply() }

    // ---- Do Not Track / Global Privacy Control ----
    /** Privacy and data toggles. Each is only pushed to the engine once the user has chosen a value, so untouched phones keep the engine defaults. */
    fun stripParams(c: Context) = p(c).getBoolean("stripParams", false)
    fun setStripParams(c: Context, v: Boolean) { p(c).edit().putBoolean("stripParams", v).apply() }
    fun bgMedia(c: Context) = p(c).getBoolean("bgMedia", false)
    fun setBgMedia(c: Context, v: Boolean) { p(c).edit().putBoolean("bgMedia", v).apply() }
    fun startBg(c: Context) = p(c).getInt("startBg", 0).coerceIn(0, 4)
    fun setStartBg(c: Context, v: Int) { p(c).edit().putInt("startBg", v.coerceIn(0, 4)).apply() }
    /** Bounce-tracking protection. Until the user picks, the switch shows what the engine itself started with (remembered from the first apply). */
    fun bounce(c: Context) = if (p(c).contains("bounce")) p(c).getBoolean("bounce", false) else p(c).getInt("btpEngine", 0) == ContentBlocking.BounceTrackingProtectionMode.BOUNCE_TRACKING_PROTECTION_MODE_ENABLED
    fun setBounce(c: Context, v: Boolean) { p(c).edit().putBoolean("bounce", v).apply() }
    /** The blocking categories the browser starts with. Extra lists are added on top only when the user switches them on; switching all off restores exactly this set. */
    const val AT_BASE = ContentBlocking.AntiTracking.AD or ContentBlocking.AntiTracking.ANALYTIC or ContentBlocking.AntiTracking.SOCIAL or ContentBlocking.AntiTracking.CONTENT or ContentBlocking.AntiTracking.STP
    val AT_EXTRA = intArrayOf(ContentBlocking.AntiTracking.CRYPTOMINING, ContentBlocking.AntiTracking.FINGERPRINTING, ContentBlocking.AntiTracking.EMAIL)
    fun extraOn(c: Context, bit: Int) = (p(c).getInt("atExtra", 0) and bit) != 0
    fun setExtra(c: Context, bit: Int, on: Boolean) { val now = p(c).getInt("atExtra", 0) and AT_EXTRA.reduce { a, b -> a or b }; p(c).edit().putInt("atExtra", if (on) now or bit else now and bit.inv()).apply() }
    /** The category set to give the engine for a saved choice: the starting set plus the chosen extras, nothing else. */
    fun atWanted(extra: Int) = AT_BASE or (extra and AT_EXTRA.reduce { a, b -> a or b })
    fun socialBlock(c: Context) = p(c).getBoolean("socialBlock", false)
    fun setSocialBlock(c: Context, v: Boolean) { p(c).edit().putBoolean("socialBlock", v).apply() }
    fun webFonts(c: Context) = p(c).getBoolean("webFonts", true)
    fun setWebFonts(c: Context, v: Boolean) { p(c).edit().putBoolean("webFonts", v).apply() }
    fun fingerprint(c: Context) = p(c).getBoolean("fingerprint", false)
    fun setFingerprint(c: Context, v: Boolean) { p(c).edit().putBoolean("fingerprint", v).apply() }
    fun doubleTapZoom(c: Context) = p(c).getBoolean("doubleTapZoom", true)
    fun setDoubleTapZoom(c: Context, v: Boolean) { p(c).edit().putBoolean("doubleTapZoom", v).apply() }
    fun inputAutoZoom(c: Context) = p(c).getBoolean("inputAutoZoom", true)
    fun setInputAutoZoom(c: Context, v: Boolean) { p(c).edit().putBoolean("inputAutoZoom", v).apply() }
    fun dnt(c: Context) = p(c).getBoolean("dnt", false)
    fun setDnt(c: Context, v: Boolean) { p(c).edit().putBoolean("dnt", v).apply() }

    // ---- preload pages (off = no link prefetch / predictor / speculative connections) ----
    fun preloadOff(c: Context) = p(c).getBoolean("preloadOff", false)
    fun setPreloadOff(c: Context, v: Boolean) { p(c).edit().putBoolean("preloadOff", v).apply() }

    // ---- block images (experimental): written only after the user chooses ----
    fun imagesChosen(c: Context) = p(c).contains("imagesOff")
    fun imagesOff(c: Context) = p(c).getBoolean("imagesOff", false)
    fun setImagesOff(c: Context, v: Boolean) { p(c).edit().putBoolean("imagesOff", v).apply() }

    // ---- JavaScript optimization (JIT) ----
    fun jitOff(c: Context) = p(c).getBoolean("jitOff", false)
    fun setJitOff(c: Context, v: Boolean) { p(c).edit().putBoolean("jitOff", v).apply() }

    // ---- Secure DNS (0 = off, phone DNS; 1.. = provider in dnsProviders) ----
    val dnsProviders = listOf("Cloudflare" to "https://mozilla.cloudflare-dns.com/dns-query", "Google" to "https://dns.google/dns-query", "Quad9" to "https://dns.quad9.net/dns-query")
    fun dns(c: Context) = p(c).getInt("dnsProvider", 0).coerceIn(0, dnsProviders.size)
    fun setDns(c: Context, v: Int) { p(c).edit().putInt("dnsProvider", v).apply() }

    /** What to tell the engine. value null = clear our user value so the engine default returns. Pure, so it is testable. */
    data class PrefOp(val name: String, val value: Any?, val group: String)
    /** [imagesOff] null = the user never chose: no operation at all (engine default untouched). false after a choice = our user value is cleared. */
    fun prefPlan(preloadOff: Boolean, jitOff: Boolean, dns: Int, imagesOff: Boolean? = null): List<PrefOp> = listOfNotNull(
        imagesOff?.let { PrefOp("permissions.default.image", if (it) 2 else null, "images") },
        PrefOp("network.prefetch-next", if (preloadOff) false else null, "preload"),
        PrefOp("network.dns.disablePrefetch", if (preloadOff) true else null, "preload"),
        PrefOp("network.http.speculative-parallel-limit", if (preloadOff) 0 else null, "preload"),
        PrefOp("javascript.options.baselinejit", if (jitOff) false else null, "jit"),
        PrefOp("javascript.options.ion", if (jitOff) false else null, "jit"),
        PrefOp("javascript.options.native_regexp", if (jitOff) false else null, "jit"),
        PrefOp("network.trr.mode", if (dns in 1..dnsProviders.size) 2 else null, "dns"),
        PrefOp("network.trr.uri", if (dns in 1..dnsProviders.size) dnsProviders[dns - 1].second else null, "dns"))

    // ---- site settings ----
    fun jsOn(c: Context) = p(c).getBoolean("jsOn", true)
    fun setJsOn(c: Context, v: Boolean) { p(c).edit().putBoolean("jsOn", v).apply() }

    // ---- accessibility ----
    val textScales = intArrayOf(75, 100, 125, 150, 175, 200)
    fun textScale(c: Context) = p(c).getInt("textScale", 100)
    fun setTextScale(c: Context, v: Int) { p(c).edit().putInt("textScale", v).apply() }
    fun autoFont(c: Context) = p(c).getBoolean("autoFont", false)
    fun setAutoFont(c: Context, v: Boolean) { p(c).edit().putBoolean("autoFont", v).apply() }
    fun forceZoom(c: Context) = p(c).getBoolean("forceZoom", false)
    fun setForceZoom(c: Context, v: Boolean) { p(c).edit().putBoolean("forceZoom", v).apply() }

    // ---- languages: websites are told these languages are preferred ("" = phone default) ----
    val langIds = arrayOf("", "en", "hi,en", "sa,hi,en", "hi", "sa")
    val langNames get() = arrayOf(L.t(R.string.s_lg_phone_default), L.t(R.string.s_lg_english), L.t(R.string.s_lg_hindi_english), L.t(R.string.s_lg_sanskrit_hindi_english), L.t(R.string.s_lg_hindi), L.t(R.string.s_lg_sanskrit))
    fun lang(c: Context) = p(c).getString("lang", "") ?: ""
    fun setLang(c: Context, v: String) { p(c).edit().putString("lang", v).apply() }
    fun langLabel(c: Context): String { val i = langIds.indexOf(lang(c)); return if (i >= 0) langNames[i] else L.t(R.string.s_lg_phone_default) }

    // ---- homepage (Home button): "" = TIWARI start page, otherwise an http(s) address ----
    fun homepage(c: Context) = p(c).getString("homepage", "") ?: ""
    fun setHomepage(c: Context, v: String) { p(c).edit().putString("homepage", v).apply() }

    // ---- start page style: "" or "new" = new layout, "old" = classic layout ----
    fun homeStyle(c: Context) = p(c).getString("homeStyle", "") ?: ""
    fun setHomeStyle(c: Context, v: String) { p(c).edit().putString("homeStyle", v).apply() }
    fun validHomepage(s: String): Boolean {
        if (s.length > 400) return false
        val u = try { android.net.Uri.parse(s) } catch (e: Exception) { return false }
        return (u.scheme == "https" || u.scheme == "http") && !u.host.isNullOrBlank()
    }

    // ---- autofill (phone's own password manager; this browser stores no passwords) ----
    fun autofill(c: Context) = p(c).getBoolean("autofill", true)
    fun setAutofill(c: Context, v: Boolean) { p(c).edit().putBoolean("autofill", v).apply() }

    // ---- tabs / downloads / private lock ----
    fun restoreTabs(c: Context) = p(c).getBoolean("restoreTabs", true)
    fun setRestoreTabs(c: Context, v: Boolean) { p(c).edit().putBoolean("restoreTabs", v).apply() }
    fun keepScreenOn(c: Context) = p(c).getBoolean("keepScreenOn", false)
    fun setKeepScreenOn(c: Context, v: Boolean) { p(c).edit().putBoolean("keepScreenOn", v).apply() }
    fun askDownload(c: Context) = p(c).getBoolean("askDl", false)
    fun setAskDownload(c: Context, v: Boolean) { p(c).edit().putBoolean("askDl", v).apply() }
    fun lockPrivate(c: Context) = p(c).getBoolean("lockPriv", false)
    fun setLockPrivate(c: Context, v: Boolean) { p(c).edit().putBoolean("lockPriv", v).apply() }

    /** pref group -> false when the engine refused a preference; missing/true = accepted or not yet answered. */
    val status = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    private fun setPrefs(list: List<Triple<String, Any, String>>) {
        for ((name, value, group) in list) {
            try {
                val r = when (value) {
                    is Boolean -> GeckoPreferenceController.setGeckoPref(name, value, GeckoPreferenceController.PREF_BRANCH_USER)
                    is Int -> GeckoPreferenceController.setGeckoPref(name, value, GeckoPreferenceController.PREF_BRANCH_USER)
                    else -> null
                }
                r?.accept({ }, { status[group] = false })
            } catch (e: Exception) { status[group] = false }
        }
    }

    private fun runPlan(plan: List<PrefOp>) {
        for (op in plan) {
            try {
                val r = when (val v = op.value) {
                    null -> GeckoPreferenceController.clearGeckoUserPref(op.name)
                    is Boolean -> GeckoPreferenceController.setGeckoPref(op.name, v, GeckoPreferenceController.PREF_BRANCH_USER)
                    is Int -> GeckoPreferenceController.setGeckoPref(op.name, v, GeckoPreferenceController.PREF_BRANCH_USER)
                    is String -> GeckoPreferenceController.setGeckoPref(op.name, v, GeckoPreferenceController.PREF_BRANCH_USER)
                    else -> null
                }
                r?.accept({ status.remove(op.group + ":refused") }, { status[op.group] = false })
            } catch (e: Exception) { status[op.group] = false }
        }
    }

    /** Applies the user's choices. Safe to call again after any change. Only things the user changed are touched. */
    fun apply(c: Context, rt: GeckoRuntime) {
        val s = rt.settings
        try { cookieChosen(c)?.let { s.contentBlocking.setCookieBehavior(it); s.contentBlocking.setCookieBehaviorPrivateMode(it) } } catch (e: Exception) { }
        try { s.setAllowInsecureConnections(when (https(c)) { 2 -> GeckoRuntimeSettings.HTTPS_ONLY; 1 -> GeckoRuntimeSettings.HTTPS_ONLY_PRIVATE; else -> GeckoRuntimeSettings.ALLOW_ALL }) } catch (e: Exception) { }
        try { s.setGlobalPrivacyControl(dnt(c)) } catch (e: Exception) { }
        try { s.setPreferredColorScheme(WebScheme.engineValue(c.getSharedPreferences("tiwari", Context.MODE_PRIVATE).getString("web_scheme", null))) } catch (e: Exception) { }
        if (p(c).contains("stripParams")) try { s.contentBlocking.setQueryParameterStrippingEnabled(stripParams(c)); s.contentBlocking.setQueryParameterStrippingPrivateBrowsingEnabled(stripParams(c)) } catch (e: Exception) { }
        try {
            if (p(c).contains("bounce")) s.contentBlocking.setBounceTrackingProtectionMode(if (bounce(c)) ContentBlocking.BounceTrackingProtectionMode.BOUNCE_TRACKING_PROTECTION_MODE_ENABLED else ContentBlocking.BounceTrackingProtectionMode.BOUNCE_TRACKING_PROTECTION_MODE_DISABLED)
            else p(c).edit().putInt("btpEngine", s.contentBlocking.bounceTrackingProtectionMode).apply()
        } catch (e: Exception) { }
        if (p(c).contains("atExtra")) try { val want = atWanted(p(c).getInt("atExtra", 0)); s.contentBlocking.setAntiTracking(want); status["blocklists"] = (s.contentBlocking.antiTrackingCategories and want) == want } catch (e: Exception) { status["blocklists"] = false }
        if (p(c).contains("socialBlock")) try { s.contentBlocking.setStrictSocialTrackingProtection(socialBlock(c)) } catch (e: Exception) { }
        if (p(c).contains("fingerprint")) try { s.setFingerprintingProtection(fingerprint(c)); s.setFingerprintingProtectionPrivateBrowsing(fingerprint(c)) } catch (e: Exception) { }
        if (p(c).contains("doubleTapZoom")) try { s.setDoubleTapZoomingEnabled(doubleTapZoom(c)) } catch (e: Exception) { }
        if (p(c).contains("inputAutoZoom")) try { s.setInputAutoZoomEnabled(inputAutoZoom(c)) } catch (e: Exception) { }
        if (p(c).contains("webFonts")) try { s.setWebFontsEnabled(webFonts(c)) } catch (e: Exception) { }
        try { s.setJavaScriptEnabled(jsOn(c)) } catch (e: Exception) { }
        try { s.setFontSizeFactor(textScale(c) / 100f) } catch (e: Exception) { }
        try { s.setAutomaticFontSizeAdjustment(autoFont(c)) } catch (e: Exception) { }
        try { s.setForceUserScalableEnabled(forceZoom(c)) } catch (e: Exception) { }
        try { val l = lang(c); if (l.isNotEmpty()) s.setLocales(l.split(",").toTypedArray()) } catch (e: Exception) { }
        status.clear()
        runPlan(prefPlan(preloadOff(c), jitOff(c), dns(c), if (imagesChosen(c)) imagesOff(c) else null))
    }

    /** One honest line for the status of an engine-preference group. */
    fun statusNote(group: String, wanted: Boolean): String = if (!wanted) "" else when (status[group]) {
        false -> " " + L.t(R.string.s_engine_refused)
        else -> " " + L.t(R.string.s_engine_sent)
    }
}
