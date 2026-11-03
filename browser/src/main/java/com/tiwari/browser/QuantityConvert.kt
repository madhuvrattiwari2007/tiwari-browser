package com.tiwari.browser

import org.mozilla.geckoview.GeckoSession

/** "Convert" in the selection bar: a selected quantity such as "5 km", "1,200 lb" or "72 °F" shown in the matching metric/imperial units. Pure local text work: no network, no storage, nothing copied or shared. */
object QuantityConvert {
    class Result(val shown: String, val lines: List<String>)
    private val PAT = Regex("^([-\\u2212]?)(\\d{1,3}(?:,\\d{3})+|\\d+)(\\.\\d+)?\\s*(°\\s*[cf]|[a-z]+)$", RegexOption.IGNORE_CASE)
    // oz (weight or fluid), gal (US or UK) and bits/bytes are left out on purpose: the selection alone cannot tell which is meant.
    private val targets = mapOf(
        "km" to listOf("mi"), "kilometer" to listOf("mi"), "kilometers" to listOf("mi"), "kilometre" to listOf("mi"), "kilometres" to listOf("mi"),
        "mi" to listOf("km"), "mile" to listOf("km"), "miles" to listOf("km"),
        "m" to listOf("ft", "yd"), "meter" to listOf("ft", "yd"), "meters" to listOf("ft", "yd"), "metre" to listOf("ft", "yd"), "metres" to listOf("ft", "yd"),
        "ft" to listOf("m", "cm"), "foot" to listOf("m", "cm"), "feet" to listOf("m", "cm"),
        "yd" to listOf("m"), "yard" to listOf("m"), "yards" to listOf("m"),
        "in" to listOf("cm"), "inch" to listOf("cm"), "inches" to listOf("cm"),
        "cm" to listOf("in"), "mm" to listOf("in"),
        "kg" to listOf("lb"), "kilogram" to listOf("lb"), "kilograms" to listOf("lb"),
        "lb" to listOf("kg"), "lbs" to listOf("kg"), "pound" to listOf("kg"), "pounds" to listOf("kg"),
        "g" to listOf("oz"), "gram" to listOf("oz"), "grams" to listOf("oz"),
        "l" to listOf("gal"), "liter" to listOf("gal"), "liters" to listOf("gal"), "litre" to listOf("gal"), "litres" to listOf("gal"),
        "°c" to listOf("f", "k"), "°f" to listOf("c", "k"))

    /** "3.106855961 mi" becomes "3.10686 mi": six significant digits, so the "rounded" note is true. */
    private fun round6(r: String): String {
        val sp = r.indexOf(' '); if (sp < 0) return r
        val v = r.substring(0, sp).toBigDecimalOrNull() ?: return r
        val u = r.substring(sp + 1).let { when (it) { "c" -> "°C"; "f" -> "°F"; "k" -> "K"; "gal" -> "US gal"; else -> it } }
        return v.round(java.math.MathContext(6)).stripTrailingZeros().toPlainString() + " " + u
    }

    /** Hidden when the selection is a password/editable/collapsed one or not exactly "number unit" with a known unit. Never guesses: no result means the action is not offered. */
    fun plan(text: String?, flags: Int): Result? {
        if (flags and (GeckoSession.SelectionActionDelegate.FLAG_IS_PASSWORD or GeckoSession.SelectionActionDelegate.FLAG_IS_EDITABLE or GeckoSession.SelectionActionDelegate.FLAG_IS_COLLAPSED) != 0) return null
        val t = text?.trim() ?: return null
        if (t.length > 30 || t.any { it == '\n' || it == '\r' }) return null
        val m = PAT.matchEntire(t) ?: return null
        val unit = m.groupValues[4].lowercase().replace(" ", "")
        // temperatures need the degree sign: a plain "5 c" or "72 f" in page text is too often not a temperature
        val to = targets[unit] ?: return null
        // "1.200 km" can mean 1.2 or 1200 depending on the reader's country: not offered when exactly three decimals follow a short whole part
        if (m.groupValues[3].length == 4 && m.groupValues[2].length <= 3 && !m.groupValues[2].contains(",")) return null
        if (m.groupValues[2].length > 15) return null
        val num = (if (m.groupValues[1].isNotEmpty()) "-" else "") + m.groupValues[2].replace(",", "") + m.groupValues[3]
        val from = unit.removePrefix("°")
        // below absolute zero is not a temperature
        if (from == "c" && num.toDouble() < -273.15) return null
        if (from == "f" && num.toDouble() < -459.67) return null
        val out = to.mapNotNull { u -> Convert.eval("$num $from to $u")?.let { r -> "$t = " + round6(r) } }
        if (out.isEmpty()) return null
        return Result(t, out)
    }
}
