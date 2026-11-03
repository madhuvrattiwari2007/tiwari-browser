package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import com.tiwari.browser.InternalPages.Page

class InternalPagesTest {
    @Test fun exactAddressesResolve() { assertEquals(Page.FLAGS, InternalPages.resolve(" TIWARI://Flags/ ")); assertEquals(Page.HISTORY, InternalPages.resolve("tiwari://history")); assertEquals(Page.ABOUT, InternalPages.resolve("tiwari://credits")); assertEquals(Page.LIST, InternalPages.resolve("tiwari://tiwari-urls")); assertEquals(Page.FLAGS, InternalPages.resolve("about:flags")) }
    @Test fun settingsPagesCarryAPageName() { InternalPages.Page.values().forEach { if (it.settingsPage != null) assertTrue(it.settingsPage!!.isNotEmpty()) }; assertEquals("sites", InternalPages.resolve("tiwari://site-settings")!!.settingsPage); assertEquals("access", InternalPages.resolve("tiwari://accessibility")!!.settingsPage) }
    @Test fun dialogShortcutsLandOnSites() { assertEquals("sites", InternalPages.resolve("tiwari://blocked-sites")!!.settingsPage); assertEquals("blocked", InternalPages.resolve("tiwari://blocked-sites")!!.dialog); assertEquals("perms", InternalPages.resolve("tiwari://site-permissions")!!.dialog); assertEquals(Page.TABS, InternalPages.resolve("tiwari://tabs")) }
    @Test fun lookAlikesAndWebAddressesDoNotResolve() { listOf("tiwari://flagsx", "tiwari://history?x=1", "tiwari://history/evil", "https://tiwari://history", "chrome://flags", "chrome://history", "tiwari://", "history", "javascript:alert(1)", "tiwari://search?q=a", "tiwari://private").forEach { assertNull(it, InternalPages.resolve(it)) } }
    @Test fun everyListedAddressResolvesToItsPage() { InternalPages.listed.forEach { assertEquals(it.second, InternalPages.resolve(it.first)) }; assertEquals(InternalPages.listed.map { it.first }.toSet().size, InternalPages.listed.size) }
}

class InternalPagesSettingsScreensTest {
    @Test fun settingsScreensWithoutAnAddressNowHaveOne() {
        val want = mapOf("tiwari://privacy-guide" to "guide", "tiwari://browsing" to "browsing", "tiwari://homepage" to "home", "tiwari://download-settings" to "downloads", "tiwari://tab-settings" to "tabs", "tiwari://app-language" to "applang", "tiwari://about-me" to "about")
        want.forEach { (a, page) -> assertEquals(page, InternalPages.resolve(a)!!.settingsPage); assertTrue(InternalPages.listed.any { it.first == a }) }
        assertEquals(InternalPages.listed.map { it.second }.toSet().size, InternalPages.listed.size)   // one address per destination in the list
    }
    @Test fun sameScreenAddressesStayDistinct() { assertNotEquals(InternalPages.resolve("tiwari://downloads"), InternalPages.resolve("tiwari://download-settings")); assertNotEquals(InternalPages.resolve("tiwari://tabs"), InternalPages.resolve("tiwari://tab-settings")) }
    @Test fun passwordGeneratorIsListedOnce() { assertEquals(InternalPages.Page.PASSGEN, InternalPages.resolve("tiwari://password-generator")); assertEquals(1, InternalPages.listed.count { it.second == InternalPages.Page.PASSGEN }) }
}
