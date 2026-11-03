package com.tiwari.browser

/**
 * Pure logic for on-device page translation. No Android, no Gecko imports: fully unit testable.
 * The app injects the engine-reported supported languages and pairs; nothing here assumes a model exists.
 *
 * Ground rules this encodes (owner agreed scope):
 * - Manual action on NORMAL tabs only: no auto-translate, no private-tab offers, no ALWAYS persistence.
 * - Every model download is an explicit user tap; translate itself never downloads (engine option downloadModel=false).
 * - The catalog has NO non-English pairs (live-checked, 116 pairs, all pivot through English), so a
 *   Hindi -> Tamil page translation needs BOTH hi->en and en->ta models.
 */
object TranslateTool {

    const val PIVOT = "en"

    enum class PlanError { UNSUPPORTED_SOURCE, UNSUPPORTED_TARGET, SAME_LANGUAGE }

    data class Plan(
        val from: String,
        val to: String,
        /** Engine pairs to run, in order: one direct pair, or two pivoting through English. Empty on error. */
        val pairs: List<Pair<String, String>>,
        val error: PlanError? = null
    ) { val ok get() = error == null }

    /** BCP-47 page tag -> catalog code: exact match first, then base subtag ("en-US" -> "en"). Null = not supported. */
    fun normalize(tag: String?, supported: Set<String>): String? {
        if (tag.isNullOrBlank()) return null
        val t = tag.trim().replace('_', '-').lowercase()
        if (t in supported) return t
        val base = t.substringBefore('-')
        return if (base in supported) base else null
    }

    /** The engine pairs needed for from -> to: direct if the pair exists, else two via English; error if no route. */
    fun plan(fromRaw: String?, toRaw: String?, supportedLangs: Set<String>, pairs: Set<Pair<String, String>>): Plan {
        val from = normalize(fromRaw, supportedLangs)
            ?: return Plan(fromRaw.orEmpty(), toRaw.orEmpty(), emptyList(), PlanError.UNSUPPORTED_SOURCE)
        val to = normalize(toRaw, supportedLangs)
            ?: return Plan(from, toRaw.orEmpty(), emptyList(), PlanError.UNSUPPORTED_TARGET)
        if (from == to) return Plan(from, to, emptyList(), PlanError.SAME_LANGUAGE)
        if ((from to to) in pairs) return Plan(from, to, listOf(from to to))
        if (from != PIVOT && to != PIVOT && (from to PIVOT) in pairs && (PIVOT to to) in pairs)
            return Plan(from, to, listOf(from to PIVOT, PIVOT to to))
        return Plan(from, to, emptyList(),
            if (from != PIVOT && (from to PIVOT) !in pairs) PlanError.UNSUPPORTED_SOURCE else PlanError.UNSUPPORTED_TARGET)
    }

    /** Which of the plan's pairs still need the one-time explicit download. */
    fun missingModels(plan: Plan, downloaded: Set<Pair<String, String>>): List<Pair<String, String>> =
        plan.pairs.filter { it !in downloaded }

    /**
     * Whether the "Translate page" row may act for this tab. False for private tabs, opted-out sites,
     * unsupported page/UI languages, and pages already in the target language.
     */
    fun canAct(isPrivateTab: Boolean, pageLangRaw: String?, targetLangRaw: String?, host: String?,
               neverHosts: Set<String>, supportedLangs: Set<String>): Boolean {
        if (isPrivateTab) return false
        if (host != null && host in neverHosts) return false
        val from = normalize(pageLangRaw, supportedLangs) ?: return false
        val to = normalize(targetLangRaw, supportedLangs) ?: return false
        return from != to
    }

    /** Label for the download button from the ENGINE-REPORTED byte count only; never invent a number. */
    fun formatSize(bytes: Long): String = when {
        bytes <= 0L -> ""
        bytes < 1_000_000L -> "${bytes / 1_000} KB"
        else -> "${(bytes + 500_000) / 1_000_000} MB"
    }

    /**
     * Sum of engine-reported per-pair sizes. For a two-model pivot the caller MUST present this as
     * approximate ("about N MB"): per-pair sizes may exclude shared metadata, and catalog sync bytes
     * are not included. Never show a summed total as exact.
     */
    fun totalSize(sizes: List<Long>): Long = sizes.sum()
}
