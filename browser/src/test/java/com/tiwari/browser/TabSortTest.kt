package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class TabSortTest {
    private fun t(u: String, pin: Boolean = false, priv: Boolean = false) = TabTools.Item(u, pin, priv)
    @Test fun sortsUnpinnedByHostAndKeepsPinnedSlots() {
        val items = listOf(t("https://z.example/"), t("https://pin.example/", pin = true), t("https://a.example/1"), t("resource://home"), t("https://a.example/2"))
        assertEquals(listOf(2, 1, 4, 0, 3), TabTools.sortBySite(items, false))
    }
    @Test fun otherSideStaysPut() {
        val items = listOf(t("https://z.example/"), t("https://q.example/", priv = true), t("https://a.example/"), t("https://b.example/", priv = true))
        assertEquals(listOf(2, 1, 0, 3), TabTools.sortBySite(items, false))
        assertEquals(listOf(0, 3, 2, 1), TabTools.sortBySite(items, true))
    }
    @Test fun alreadySortedIsIdentityAndEmptyIsSafe() {
        assertEquals(listOf(0, 1), TabTools.sortBySite(listOf(t("https://a.example/"), t("https://b.example/")), false))
        assertTrue(TabTools.sortBySite(emptyList(), false).isEmpty())
    }
    @Test fun wwwIgnoredAndEqualSitesKeepOrder() {
        val items = listOf(t("https://b.example/1"), t("https://www.a.example/"), t("https://b.example/2"))
        assertEquals(listOf(1, 0, 2), TabTools.sortBySite(items, false))
    }
}
