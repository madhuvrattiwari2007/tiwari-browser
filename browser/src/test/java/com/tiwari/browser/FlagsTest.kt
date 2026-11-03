package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class FlagsTest {
    @Test fun defaultsOn() { Flags.ALL.forEach { assertTrue(Flags.on({ _, d -> d }, it)) } }
    @Test fun unknownIdIsOffAndIgnored() { assertFalse(Flags.on({ _, d -> d }, "nope")); assertTrue(Flags.set("nope", false).isEmpty()) }
    @Test fun offStoresFalseOnStoresNothing() { assertEquals(mapOf("xf_reader" to false), Flags.set("reader", false)); assertEquals(mapOf<String, Boolean?>("xf_reader" to null), Flags.set("reader", true)) }
    @Test fun storedFalseReads() { assertFalse(Flags.on({ k, d -> if (k == "xf_shot") false else d }, "shot")); assertTrue(Flags.on({ k, d -> if (k == "xf_shot") false else d }, "reader")) }
    @Test fun resetCoversAll() { assertEquals(Flags.ALL.size, Flags.resetKeys().toSet().size) }
    @Test fun address() { assertTrue(Flags.isAddress(" tiwari://flags/ ")); assertTrue(Flags.isAddress("TIWARI://Experiments")); assertTrue(Flags.isAddress("about:flags")); assertFalse(Flags.isAddress("tiwari://flagsx")); assertFalse(Flags.isAddress("flags")) }
}
