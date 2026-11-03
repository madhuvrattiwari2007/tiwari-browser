package com.tiwari.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockSitesTest {

    @Test fun hostOf_typedAndPasted() {
        assertEquals("example.com", BlockSites.hostOf("example.com"))
        assertEquals("example.com", BlockSites.hostOf("Example.COM"))
        assertEquals("example.com", BlockSites.hostOf("www.example.com"))
        assertEquals("example.com", BlockSites.hostOf("https://www.example.com/some/page?x=1"))
        assertEquals("example.com", BlockSites.hostOf("https://example.com:8443/x"))
        assertEquals("sub.example.com", BlockSites.hostOf("https://sub.example.com/"))
    }

    @Test fun hostOf_invalidIsNull() {
        assertNull(BlockSites.hostOf(""))
        assertNull(BlockSites.hostOf("   "))
        assertNull(BlockSites.hostOf("not a host at all :::"))
    }

    @Test fun isBlocked_exactAndSubdomain() {
        val list = listOf("example.com")
        assertTrue(BlockSites.isBlocked("https://example.com/", list))
        assertTrue(BlockSites.isBlocked("https://www.example.com/page", list))
        assertTrue(BlockSites.isBlocked("https://m.example.com/", list))
        assertTrue(BlockSites.isBlocked("https://a.b.example.com/", list))
    }

    @Test fun isBlocked_neverLookalikes() {
        val list = listOf("example.com")
        assertFalse(BlockSites.isBlocked("https://notexample.com/", list))
        assertFalse(BlockSites.isBlocked("https://example.com.evil.net/", list))
        assertFalse(BlockSites.isBlocked("https://other.com/", list))
        assertFalse(BlockSites.isBlocked(null, list))
        assertFalse(BlockSites.isBlocked("about:blank", list))
    }

    @Test fun add_normalisesAndDedupes() {
        val l0 = emptyList<String>()
        val l1 = BlockSites.add(l0, "HTTPS://www.Example.com/page?q=1")!!
        assertEquals(listOf("example.com"), l1)
        assertNull(BlockSites.add(l1, "example.com"))
        assertNull(BlockSites.add(l1, "https://www.example.com/other"))
        assertNull(BlockSites.add(l1, "not a host :::"))
    }

    @Test fun add_capsAtMax() {
        val full = (1..BlockSites.MAX_ENTRIES).map { "site$it.com" }
        assertNull(BlockSites.add(full, "one-more.com"))
    }

    @Test fun remove_works() {
        val l = listOf("a.com", "b.com")
        assertEquals(listOf("b.com"), BlockSites.remove(l, "https://www.a.com/x"))
        assertNull(BlockSites.remove(l, "c.com"))
    }

    @Test fun encodeDecode_roundTrip() {
        val l = listOf("a.com", "b.example.org")
        assertEquals(l, BlockSites.decode(BlockSites.encode(l)))
        assertEquals(emptyList<String>(), BlockSites.decode(null))
        assertEquals(listOf("a.com"), BlockSites.decode("\n a.com \n\na.com\n"))
    }
}
