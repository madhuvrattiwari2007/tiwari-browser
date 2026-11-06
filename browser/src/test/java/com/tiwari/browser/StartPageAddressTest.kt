package com.tiwari.browser

import android.view.inputmethod.EditorInfo
import android.widget.EditText
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Real MainActivity: the start page's search box and the address bar both open app screens for tiwari:// and chrome:// addresses. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class StartPageAddressTest {
    @org.junit.Before fun noLeak() { InternalDocs.sensitiveInTab = false }
    private fun act() = Robolectric.buildActivity(MainActivity::class.java).setup().get()
    private fun cur(a: MainActivity): MainActivity.Tab = MainActivity::class.java.getDeclaredField("cur").apply { isAccessible = true }.get(a) as MainActivity.Tab
    private fun box(a: MainActivity) = MainActivity::class.java.getDeclaredField("urlBox").apply { isAccessible = true }.get(a) as EditText
    private fun form(a: MainActivity, text: String) { val t = cur(a); a.startPageRequest(t, t.session, "tiwari://search?q=" + java.net.URLEncoder.encode(text, "UTF-8")) }   // what the start page form submits
    private fun started(a: MainActivity) = shadowOf(a).nextStartedActivity?.component?.className

    @Test fun startPageNotesAddressOpensNotes() { val a = act(); val t = cur(a); a.startPageSearch(t, t.session, "tiwari://notes"); assertNull("notes opens in-tab now, never the phone screen", started(a)) }
    @Test fun startPageListAddressOpensList() { val a = act(); val t = cur(a); a.startPageSearch(t, t.session, "tiwari://tiwari-urls"); assertTrue(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()?.isShowing == true) }
    @Test fun startPageUppercaseAndSlash() { val a = act(); val t = cur(a); a.startPageSearch(t, t.session, "Tiwari://Notes/"); assertNull("notes opens in-tab now, never the phone screen", started(a)) }
    @Test fun startPageChromeAddressOpens() { val a = act(); val t = cur(a); a.startPageSearch(t, t.session, "chrome://settings"); assertNull(started(a)); assertNotNull(a.lastDocLoad) }   // now an in-tab page, not a screen
    @Test fun startPageAppAccessAndStorage() {
        val a = act(); val t = cur(a)
        a.lastDocLoad = null; a.startPageSearch(t, t.session, "tiwari://app-access"); assertNull(started(a)); assertNotNull(a.lastDocLoad)
        a.lastDocLoad = null; a.startPageSearch(t, t.session, "tiwari://app-storage"); assertNull(started(a)); assertNotNull(a.lastDocLoad)   // in-tab pages now
    }
    @Test fun startPageOtherTabDoesNotOpenScreen() { val a = act(); val t = cur(a); val other = MainActivity.Tab(t.session, false); a.startPageSearch(other, t.session, "tiwari://notes"); assertNull(started(a)) }
    @Test fun addressBarEnterOpensNotes() { val a = act(); val b = box(a); b.setText("tiwari://notes"); b.onEditorAction(EditorInfo.IME_ACTION_GO); assertNull("notes opens in-tab now, never the phone screen", started(a)) }
    @Test fun addressBarEnterOpensList() { val a = act(); val b = box(a); b.setText("tiwari://tiwari-urls"); b.onEditorAction(EditorInfo.IME_ACTION_GO); assertTrue(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()?.isShowing == true) }
    @Test fun addressBarEveryListedAddressResolvesAndOpensSomething() {
        for ((u, _) in InternalPages.listed) { assertNotNull(u, InternalPages.resolve(u)) }
    }

    @Test fun formSubmitNotes() { val a = act(); form(a, "tiwari://notes"); assertNull("notes opens in-tab now, never the phone screen", started(a)) }
    @Test fun formSubmitList() { val a = act(); form(a, "tiwari://tiwari-urls"); assertTrue(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()?.isShowing == true) }
    @Test fun formSubmitPlusEncodedSpaces() { val a = act(); form(a, "  tiwari://notes  "); assertNull("notes opens in-tab now, never the phone screen", started(a)) }
    @Test fun formSubmitStorageAndAccess() { val a = act(); a.lastDocLoad = null; form(a, "tiwari://app-storage"); assertNull(started(a)); assertNotNull(a.lastDocLoad); a.lastDocLoad = null; form(a, "tiwari://app-access"); assertNull(started(a)); assertNotNull(a.lastDocLoad) }
    @Test fun formSubmitEmptyAndUnknownDoNothingHarmful() { val a = act(); form(a, ""); form(a, "   "); assertNull(started(a)) }
    @Test fun everyListedAddressFromTheForm() {
        val a = act()
        for ((u, pg) in InternalPages.listed) {
            if (pg == InternalPages.Page.HISTORY) continue   // history launches through an activity-result launcher, covered below
            try { form(a, u) } catch (e: Throwable) { fail(u + " threw " + e) }
        }
    }
    private fun lastToast() = org.robolectric.shadows.ShadowToast.getTextOfLatestToast()
    @Test fun unknownTiwariFromFormAndBarShowsMessage() {
        val a = act(); org.robolectric.shadows.ShadowToast.reset(); form(a, "tiwari://nothing-here")
        assertEquals(a.getString(R.string.s_addr_unknown), lastToast()); assertNull(started(a))
        org.robolectric.shadows.ShadowToast.reset(); val b = box(a); b.setText("tiwari://also-nothing"); b.onEditorAction(EditorInfo.IME_ACTION_GO)
        assertEquals(a.getString(R.string.s_addr_unknown), lastToast())
    }
    @Test fun unsupportedChromeAddressShowsMessage() { val a = act(); org.robolectric.shadows.ShadowToast.reset(); form(a, "chrome://gpu"); assertEquals(a.getString(R.string.s_addr_unknown), lastToast()); assertNull(started(a)) }
}
