package com.tiwari.browser

import java.util.Locale

/** Pure helpers for reading a page aloud with the phone's own speech engine: cut the page text into pieces the engine accepts (it refuses very long input), and pick a language from the page's language tag. */
object ReadAloud {
    const val MAX = 3000
    /** Sentence ends in the scripts the app supports, plus a line break. */
    private val END = Regex("(?<=[.!?\u0964\u0965])\\s+|\\n+")
    /** Pieces of at most [max] characters, in order, cut at sentence ends when possible (hard cut at [max] for one huge sentence). Blank input gives an empty list. */
    fun chunks(text: String?, max: Int = MAX): List<String> {
        if (text.isNullOrBlank() || max < 10) return emptyList()
        val out = mutableListOf<String>(); val cur = StringBuilder()
        fun flush() { val s = cur.toString().trim(); if (s.isNotEmpty()) out.add(s); cur.setLength(0) }
        for (raw in text.split(END)) {
            var s = raw.replace(Regex("[ \\t]+"), " ").trim(); if (s.isEmpty()) continue
            while (s.length > max) { flush(); out.add(s.substring(0, max).trim()); s = s.substring(max).trim() }
            if (cur.length + s.length + 1 > max) flush()
            if (cur.isNotEmpty()) cur.append(' '); cur.append(s)
        }
        flush(); return out.filter { it.isNotEmpty() }
    }
    /** Locale for a page language tag like "hi", "en-IN" or "pt_BR"; null when blank so the engine default is used. */
    fun locale(tag: String?): Locale? {
        val t = tag?.trim()?.replace('_', '-')?.takeIf { it.isNotEmpty() && it.length <= 12 } ?: return null
        val l = Locale.forLanguageTag(t); return if (l.language.isEmpty()) null else l
    }
}
