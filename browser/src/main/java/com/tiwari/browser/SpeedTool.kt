package com.tiwari.browser

/**
 * Per-tab video speed: pure steps and per-tab state, kept apart so they can be unit tested.
 * The engine/extension half is Speed.kt + the bundled vspeed extension; that half can only ever
 * receive a rate from [STEPS], so a bad value can never reach a page.
 */
object SpeedTool {

    /** The only speeds the menu offers and the only values ever sent to a page. */
    val STEPS = listOf(0.5, 0.75, 1.0, 1.25, 1.5, 1.75, 2.0, 3.0)
    const val DEFAULT = 1.0

    /** The offered step nearest to [rate]; anything outside [STEPS] snaps to the closest end. */
    fun clamp(rate: Double): Double =
        STEPS.minByOrNull { kotlin.math.abs(it - rate) } ?: DEFAULT

    /** [rate] only if it is one of the offered steps, else null (callers never send null onward). */
    fun validOrNull(rate: Double): Double? = if (STEPS.any { kotlin.math.abs(it - rate) < 0.001 }) rate else null

    /** Menu label: 1x, 1.25x, 0.5x (no trailing zeros). */
    fun label(rate: Double): String {
        val s = if (rate == rate.toLong().toDouble()) rate.toLong().toString() else rate.toString()
        return s + "x"
    }

    /** Next speed up/down within [STEPS]; already at an end stays there. Unknown current value snaps via [clamp]. */
    fun step(rate: Double, dir: Int): Double {
        val c = clamp(rate)
        val i = STEPS.indexOf(c)
        return STEPS[(i + dir).coerceIn(0, STEPS.size - 1)]
    }

    /**
     * Per-tab speeds, keyed by the app's own tab index. New tabs read [DEFAULT]; closed tabs are
     * dropped with [remove]; the map is capped so a long session cannot grow it without bound.
     */
    const val MAX_TABS = 60
    fun set(map: Map<Int, Double>, tab: Int, rate: Double): Map<Int, Double> {
        val v = validOrNull(rate) ?: return map
        val m = map.toMutableMap()
        if (v == DEFAULT) m.remove(tab) else m[tab] = v
        if (m.size > MAX_TABS) { // drop the lowest stale key; tab indices grow monotonically
            m.keys.minOrNull()?.let { m.remove(it) }
        }
        return m
    }
    fun get(map: Map<Int, Double>, tab: Int): Double = map[tab] ?: DEFAULT
    fun remove(map: Map<Int, Double>, tab: Int): Map<Int, Double> = map - tab

    /** The exact message sent to this tab's content script. Shape is fixed; the page only ever sees {"rate":<step>}. */
    fun messageFor(rate: Double): String? = validOrNull(rate)?.let { "{\"rate\":$it}" }

    /** The only other message the page-side script accepts: night mode on or off for this page. */
    fun nightMessage(on: Boolean): String = "{\"night\":$on}"

    /** The exact ack value the content script must answer for [rate]; anything else is not an ack. */
    fun isAckFor(ackRate: Double, sentRate: Double): Boolean =
        validOrNull(ackRate) != null && kotlin.math.abs(ackRate - sentRate) < 0.001

    /** True only for a real http:// or https:// address with a host; "httpx://..." and "http:" alone are not web pages. */
    fun isWebUrl(url: String): Boolean {
        val u = url.trim()
        val rest = when { u.startsWith("https://", true) -> u.substring(8); u.startsWith("http://", true) -> u.substring(7); else -> return false }
        return rest.isNotEmpty() && rest[0] != '/' && rest[0] != '?' && rest[0] != '#'
    }
}
