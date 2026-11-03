package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class TabToolsGroupTest {
    private fun t(u: String, pin: Boolean = false, priv: Boolean = false) = TabTools.Item(u, pin, priv)
    @Test fun groupsSitesWithTwoOrMoreTabsInOrder() {
        val items = listOf(t("https://a.example/1"), t("https://b.example/"), t("https://www.a.example/2"), t("https://b.example/x"), t("https://c.example/"))
        val g = TabTools.siteGroups(items, List(5) { false }, false)
        assertEquals(listOf("a.example", "b.example"), g.map { it.first }); assertEquals(listOf(0, 2), g[0].second); assertEquals(listOf(1, 3), g[1].second)
    }
    @Test fun skipsPinnedGroupedPrivateAndNonWebTabs() {
        val items = listOf(t("https://a.example/1"), t("https://a.example/2", pin = true), t("https://a.example/3"), t("https://a.example/4", priv = true), t("resource://android/assets/home.html"), t("resource://android/assets/home.html"))
        assertTrue(TabTools.siteGroups(items, listOf(false, false, true, false, false, false), false).isEmpty())
        assertEquals(listOf(0, 2), TabTools.siteGroups(items, List(6) { false }, false)[0].second)
    }
    @Test fun differentPortIsDifferentSiteAndPrivateSideIsSeparate() {
        assertTrue(TabTools.siteGroups(listOf(t("https://a.example:8443/"), t("https://a.example/")), listOf(false, false), false).isEmpty())
        assertEquals(1, TabTools.siteGroups(listOf(t("https://a.example/", priv = true), t("https://a.example/x", priv = true)), listOf(false, false), true).size)
    }
    @Test fun emptyAndShortGroupedListsAreSafe() {
        assertTrue(TabTools.siteGroups(emptyList(), emptyList(), false).isEmpty())
        assertEquals(1, TabTools.siteGroups(listOf(t("https://a.example/"), t("https://a.example/2")), emptyList(), false).size)
    }
}
