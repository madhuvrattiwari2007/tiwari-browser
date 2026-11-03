package com.tiwari.browser

import java.math.BigDecimal
import java.math.MathContext

/** Small calculator for the address bar: + - * / ^ and brackets on plain numbers. Pure logic, nothing is stored or sent. Returns null for anything that is not clearly arithmetic (so addresses, dates and searches are never taken for sums). */
object Calc {
    private val DATE = Regex("^\\d{1,4}[-/]\\d{1,2}[-/]\\d{1,4}$")
    private class Bad : Exception()

    /** The result text for [typed], or null when it is not arithmetic with at least one operator. */
    fun eval(typed: String): String? {
        val s = typed.filter { !it.isWhitespace() }.replace('×', '*').replace('÷', '/')
        if (s.length < 3 || s.length > 60 || DATE.matches(s)) return null
        if (!s.all { it.isDigit() || it in "+-*/^()." }) return null
        if (s.none { it in "+-*/^" } || s.none { it.isDigit() }) return null
        // a lone leading sign is not an operator: "-5" is a number, not a sum
        if (s.drop(1).none { it in "+-*/^" }) return null
        return try { val p = P(s); val v = p.expr(0); if (p.i != s.length) return null; fmt(v) } catch (e: Bad) { null } catch (e: NumberFormatException) { null } catch (e: ArithmeticException) { null }
    }

    internal fun fmt(v: Double): String? {
        if (v.isNaN() || v.isInfinite() || Math.abs(v) >= 1e15) return null
        if (v == Math.rint(v)) return v.toLong().toString()
        val r = BigDecimal(v).round(MathContext(10)).stripTrailingZeros().toPlainString()
        return if (r == "-0") "0" else r
    }

    private class P(val s: String) {
        var i = 0
        fun peek() = if (i < s.length) s[i] else '\u0000'
        fun expr(depth: Int): Double {
            if (depth > 20) throw Bad()
            var v = term(depth)
            while (peek() == '+' || peek() == '-') { val op = s[i++]; val r = term(depth); v = if (op == '+') v + r else v - r }
            return v
        }
        fun term(depth: Int): Double {
            var v = pow(depth)
            while (peek() == '*' || peek() == '/') { val op = s[i++]; val r = pow(depth); if (op == '/') { if (r == 0.0) throw Bad(); v /= r } else v *= r }
            return v
        }
        fun pow(depth: Int): Double {
            val b = unary(depth)
            if (peek() == '^') { i++; val e = pow(depth); val r = Math.pow(b, e); if (r.isNaN() || r.isInfinite()) throw Bad(); return r }
            return b
        }
        fun unary(depth: Int): Double {
            if (peek() == '-') { i++; return -unary(depth) }
            if (peek() == '+') { i++; return unary(depth) }
            if (peek() == '(') { i++; val v = expr(depth + 1); if (peek() != ')') throw Bad(); i++; return v }
            val st = i
            while (peek().isDigit() || peek() == '.') i++
            if (st == i) throw Bad()
            return s.substring(st, i).toDouble()
        }
    }
}
