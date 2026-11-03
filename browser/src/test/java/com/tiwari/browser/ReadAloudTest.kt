package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class ReadAloudTest {
    @Test fun blankGivesNothing() { assertTrue(ReadAloud.chunks(null).isEmpty()); assertTrue(ReadAloud.chunks("  \n ").isEmpty()) }
    @Test fun shortTextIsOnePiece() = assertEquals(listOf("Hello there. How are you?"), ReadAloud.chunks("Hello   there.  How are you?"))
    @Test fun cutsAtSentenceEndsAndKeepsOrder() { val c = ReadAloud.chunks("Aaaa aaaa. Bbbb bbbb. Cccc cccc.", 22); assertEquals(listOf("Aaaa aaaa. Bbbb bbbb.", "Cccc cccc."), c) }
    @Test fun hindiDandaIsASentenceEnd() = assertEquals(listOf("यह एक। यह दो।", "यह तीन।"), ReadAloud.chunks("यह एक। यह दो। यह तीन।", 14))
    @Test fun hugeSentenceHardCutNoPieceTooLong() { val c = ReadAloud.chunks("x".repeat(95), 40); assertEquals(3, c.size); assertTrue(c.all { it.length <= 40 }); assertEquals(95, c.sumOf { it.length }) }
    @Test fun noPieceExceedsMaxOnRealisticText() { val t = (1..800).joinToString(" ") { "Sentence number $it is here." }; val c = ReadAloud.chunks(t); assertTrue(c.all { it.length <= ReadAloud.MAX }); assertTrue(c.size > 1) }
    @Test fun lineBreaksSplit() = assertEquals(listOf("Title one", "Body text"), ReadAloud.chunks("Title one\nBody text", 12))
    @Test fun localeFromTag() { assertEquals("hi", ReadAloud.locale("hi")!!.language); assertEquals("BR", ReadAloud.locale("pt_BR")!!.country); assertNull(ReadAloud.locale("")); assertNull(ReadAloud.locale(null)) }
}
