package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class TabMoveCloseTest {
    private fun t(u: String, pin: Boolean = false, priv: Boolean = false) = TabTools.Item(u, pin, priv)
    private val items = listOf(t("https://a/"), t("https://b/", pin = true), t("https://c/"), t("https://d/", priv = true), t("https://e/"))
    @Test fun closeAfterSkipsPinnedAndOtherSide() { assertEquals(listOf(4), TabTools.closeAround(items, 2, true)); assertEquals(listOf(2, 4), TabTools.closeAround(items, 0, true)) }
    @Test fun closeBeforeSkipsPinnedAndOtherSide() { assertEquals(listOf(0), TabTools.closeAround(items, 2, false)); assertTrue(TabTools.closeAround(items, 0, false).isEmpty()) }
    @Test fun badIndexIsEmpty() { assertTrue(TabTools.closeAround(items, 9, true).isEmpty()); assertEquals(listOf(0, 1, 2, 3, 4), TabTools.moveTab(items, 9, true)) }
    @Test fun moveToStartAndEndKeepOtherSide() {
        assertEquals(listOf(4, 0, 1, 3, 2), TabTools.moveTab(items, 4, false))
        assertEquals(listOf(1, 2, 4, 3, 0), TabTools.moveTab(items, 0, true))
    }
}
