package com.tiwari.browser

/**
 * Local password maker. Nothing here reads, stores, logs or sends a password. Each character is drawn uniformly and independently from the chosen pool.
 * When every chosen kind must appear, a whole password that misses a kind is thrown away and drawn again (not patched), so the result stays uniform over
 * all passwords that satisfy the rule. No strength number is computed or shown.
 */
object PasswordGen {
    fun interface Rand { fun below(n: Int): Int }
    /** The system secure random source. nextInt(bound) already removes modulo bias. */
    val secure = object : Rand { private val r = java.security.SecureRandom(); override fun below(n: Int) = r.nextInt(n) }

    const val MIN = 8; const val MAX = 64
    const val LOWER = "abcdefghijklmnopqrstuvwxyz"; const val UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"; const val DIGITS = "0123456789"; const val SYMBOLS = "!@#\$%^&*()-_=+[]{};:,.?"
    const val AMBIGUOUS = "O0oIl1|"
    private const val TRIES = 2000

    /** The pools that must each appear, in order lower, upper, digits, symbols. Empty when no kind is chosen. */
    fun pools(lower: Boolean, upper: Boolean, digits: Boolean, symbols: Boolean, noAmbiguous: Boolean): List<String> =
        listOf(lower to LOWER, upper to UPPER, digits to DIGITS, symbols to SYMBOLS).filter { it.first }.map { p -> if (noAmbiguous) p.second.filter { it !in AMBIGUOUS } else p.second }

    /** A password of [len] characters, or null when [len] is outside 8..64, no pool is chosen, or (only with a broken random source) no valid draw was found. */
    fun make(len: Int, pools: List<String>, rnd: Rand): String? {
        if (len !in MIN..MAX || pools.isEmpty() || pools.any { it.isEmpty() } || len < pools.size) return null
        val all = pools.joinToString("")
        val sb = CharArray(len)
        repeat(TRIES) {
            for (i in 0 until len) sb[i] = all[rnd.below(all.length)]
            if (pools.all { p -> sb.any { it in p } }) return String(sb)
        }
        return null
    }
}
