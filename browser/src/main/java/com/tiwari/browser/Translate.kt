package com.tiwari.browser

import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.TranslationsController
import org.mozilla.geckoview.TranslationsController.RuntimeTranslation
import org.mozilla.geckoview.TranslationsController.SessionTranslation

/**
 * On-device page translation: thin engine half. All decisions live in TranslateTool (unit tested).
 * Compiled and signature-verified against the pinned GeckoView AAR 158.0.20261021001945.
 *
 * Hard scope rules enforced HERE, not just in UI:
 * - translate() ALWAYS passes downloadModel(false): a missing model fails with
 *   ERROR_MODEL_DOWNLOAD_REQUIRED instead of touching the network.
 * - The only network this object can ever cause is downloadLanguage() -> manageLanguageModel(DOWNLOAD),
 *   which the owner wires to an explicit "Download N MB" button. Nothing else here fetches anything.
 * - No auto-translate: nothing calls translate() from a delegate or page-load event. The session
 *   delegate is attached READ-ONLY to learn the page's detected language; it ignores private sessions
 *   and never starts a translation.
 * - No ALWAYS/OFFER/NEVER persistence: this object never calls setLanguageSettings.
 */
object Translate {

    // All RuntimeTranslation methods are static (verified in the pinned AAR class file).
    private val sessions = java.util.WeakHashMap<GeckoSession, SessionTranslation>()

    private fun st(session: GeckoSession): SessionTranslation =
        sessions.getOrPut(session) { SessionTranslation(session) }

    /** Is the translations engine usable on this build/device? Gate the menu row on this. */
    fun engineSupported(onResult: (Boolean) -> Unit) {
        try {
            RuntimeTranslation.isTranslationsEngineSupported().then({ v: Any? ->
                onResult(v as? Boolean == true)
                GeckoResult.fromValue<Void>(null)
            }, { _: Throwable ->
                onResult(false)
                GeckoResult.fromValue<Void>(null)
            })
        } catch (e: Exception) { onResult(false) }
    }

    /**
     * Passive page-language detection ONLY. The delegate is used to read TranslationState.detectedLanguages
     * (docLangTag, isDocLangTagSupported) so the sheet can say "Hindi page". It never calls translate(),
     * never downloads, and ignores sessions the caller marks private. onDetected receives the raw doc tag.
     */
    fun attachDetection(session: GeckoSession, isPrivate: () -> Boolean, onDetected: (String?) -> Unit) {
        if (isPrivate()) return
        try {
            session.setTranslationsSessionDelegate(object : SessionTranslation.Delegate {
                override fun onOfferTranslate(s: GeckoSession) { /* deliberately no offer UI; manual menu only */ }
                override fun onExpectedTranslate(s: GeckoSession) { /* no auto-translate */ }
                override fun onTranslationStateChange(s: GeckoSession, state: TranslationsController.SessionTranslation.TranslationState?) {  // @Nullable in AAR: override must be nullable {
                    if (isPrivate()) return
                    try { onDetected(state?.detectedLanguages?.docLangTag) } catch (e: Exception) { }
                }
            })
        } catch (e: Exception) { }
    }

    /** Engine-reported byte size for one pair (null = pair unsupported or lookup failed). Show this, never arithmetic. */
    fun pairDownloadSize(from: String, to: String, onResult: (Long?) -> Unit) {
        try {
            RuntimeTranslation.checkPairDownloadSize(from, to).then({ v: Any? ->
                onResult((v as? Number)?.toLong())
                GeckoResult.fromValue<Void>(null)
            }, { _: Throwable ->
                onResult(null)
                GeckoResult.fromValue<Void>(null)
            })
        } catch (e: Exception) { onResult(null) }
    }

    /**
     * THE ONLY NETWORK-CAUSING CALL. Downloads one language's models (Mozilla Remote Settings CDN).
     * Wire strictly to an explicit user tap that first showed the engine-reported size.
     */
    fun downloadLanguage(language: String, onResult: (Boolean) -> Unit) {
        try {
            val opts = RuntimeTranslation.ModelManagementOptions.Builder()
                .languageToManage(language)
                .operation(RuntimeTranslation.DOWNLOAD)
                .operationLevel(RuntimeTranslation.LANGUAGE)
                .build()
            RuntimeTranslation.manageLanguageModel(opts).then({ _: Any? ->
                onResult(true)
                GeckoResult.fromValue<Void>(null)
            }, { _: Throwable ->
                onResult(false)
                GeckoResult.fromValue<Void>(null)
            })
        } catch (e: Exception) { onResult(false) }
    }

    /** Deletes a language's downloaded models (Settings row). Local storage only, no network. */
    fun deleteLanguage(language: String, onResult: (Boolean) -> Unit) {
        try {
            val opts = RuntimeTranslation.ModelManagementOptions.Builder()
                .languageToManage(language)
                .operation(RuntimeTranslation.DELETE)
                .operationLevel(RuntimeTranslation.LANGUAGE)
                .build()
            RuntimeTranslation.manageLanguageModel(opts).then({ _: Any? ->
                onResult(true)
                GeckoResult.fromValue<Void>(null)
            }, { _: Throwable ->
                onResult(false)
                GeckoResult.fromValue<Void>(null)
            })
        } catch (e: Exception) { onResult(false) }
    }

    /** Currently downloaded models (Settings list). Returns (langCode, isDownloaded, sizeBytes) triples. */
    fun downloadedModels(onResult: (List<Triple<String, Boolean, Long>>) -> Unit) {
        try {
            RuntimeTranslation.listModelDownloadStates().then({ v: Any? ->
                val list = (v as? List<*>)?.mapNotNull { m ->
                    (m as? RuntimeTranslation.LanguageModel)?.let {
                        Triple(it.language?.code ?: "", it.isDownloaded == true, it.size)
                    }
                } ?: emptyList()
                onResult(list)
                GeckoResult.fromValue<Void>(null)
            }, { _: Throwable ->
                onResult(emptyList())
                GeckoResult.fromValue<Void>(null)
            })
        } catch (e: Exception) { onResult(emptyList()) }
    }

    /**
     * Translates the session's current page. CALL ONLY from an explicit user tap on a NORMAL tab,
     * after TranslateTool.plan() says the pair(s) exist and any missing models were downloaded.
     * downloadModel is ALWAYS false: this call can never cause a network fetch.
     */
    fun translate(session: GeckoSession, from: String, to: String, onResult: (ok: Boolean, errorCode: Int?) -> Unit) {
        try {
            val opts = SessionTranslation.TranslationOptions.Builder().downloadModel(false).build()
            st(session).translate(from, to, opts).then({ _: Any? ->
                onResult(true, null)
                GeckoResult.fromValue<Void>(null)
            }, { t: Throwable ->
                onResult(false, (t as? TranslationsController.TranslationsException)?.code)
                GeckoResult.fromValue<Void>(null)
            })
        } catch (e: Exception) { onResult(false, null) }
    }

    /** Back to the original, untranslated page. */
    fun restoreOriginal(session: GeckoSession, onResult: (Boolean) -> Unit) {
        try {
            st(session).restoreOriginalPage().then({ _: Any? ->
                onResult(true)
                GeckoResult.fromValue<Void>(null)
            }, { _: Throwable ->
                onResult(false)
                GeckoResult.fromValue<Void>(null)
            })
        } catch (e: Exception) { onResult(false) }
    }
}
