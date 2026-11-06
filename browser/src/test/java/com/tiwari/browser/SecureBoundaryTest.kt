package com.tiwari.browser

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Hash-boundary regression: a synthetic sensitive value must stay out of every address-hash doc URL,
 *  the persisted tab list, history, and restored secure addresses. Pure + Robolectric (no engine).
 *  Marker value is a fixture, never real data. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class SecureBoundaryTest {
    private val marker = "SAMPLE-sensitive-ZQ7-fixture-not-real"
    private val base = "moz-extension://abc/page.html"
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private fun cur(a: MainActivity): MainActivity.Tab = MainActivity::class.java.getDeclaredField("cur").apply { isAccessible = true }.get(a) as MainActivity.Tab

    @Test fun secureUrlsCarryOnlyFixedPageNames() {
        for (pg in InternalPages.Page.values().filter { InternalDocs.secureServes(it) }) {
            val u = secureUrlFor(base, pg)!!
            assertTrue("$pg address must be base + one fixed lowercase name only: $u",
                Regex("^moz-extension://[a-z0-9]+/page\\.html\\?p=[a-z_]{1,16}$").matches(u))
        }
    }

    @Test fun injectedParamsNeverReachASavedOrParsedAddress() {
        val poisoned = "$base?p=history&q=$marker"
        assertEquals("tiwari://history", secureAddressOf(poisoned, base))
        assertEquals(InternalPages.Page.HISTORY, securePageOf(poisoned))
        assertNull(secureAddressOf("$base?p=$marker", base))
        assertNull(securePageOf("$base?p=$marker"))
        assertNull(secureAddressOf("$base#$marker", base))
    }

    @Test fun rejectedInputDraftNeverEntersAnyDocHashAddress() {
        // a refused homepage input keeps the typed text as a draft for the redraw that follows
        assertTrue(InternalDocs.actSecure(ctx, InternalPages.Page.HOMEPAGE, "home.url", marker))
        // positive control: the draft really exists and shows on its own (secure-served) page
        val own = InternalDocs.buildSecure(ctx, InternalPages.Page.HOMEPAGE, "tiwari://homepage")!!
        assertTrue("draft must be set for this test to mean anything", InternalDoc.json(own).toString().contains(marker))
        assertTrue("HOMEPAGE must be secure-served so its draft never takes the hash route", InternalDocs.secureServes(InternalPages.Page.HOMEPAGE))
        try {
            val encMarker = android.util.Base64.encodeToString(marker.toByteArray(Charsets.UTF_8), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)
            for (pg in InternalPages.Page.values()) {
                if (InternalDocs.secureServes(pg)) continue   // secure pages are served over the Port, never through an address
                val d = InternalDocs.build(ctx, pg, InternalDocs.addrOf(pg)) ?: continue
                val u = InternalDoc.url(d)
                assertFalse("$pg hash carries the draft", u.contains(marker) || u.contains(encMarker))
                assertFalse("$pg decoded json carries the draft", InternalDoc.parse(u)!!.toString().contains(marker))
            }
        } finally { InternalDocs.clearDraft() }
    }

    @Test fun savedTabListAndRestoredAddressCarryNoSecurePayload() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val pr = a.getSharedPreferences("tiwari", 0); pr.edit().remove("tabsUrls").commit()
        val sb = MainActivity::class.java.getDeclaredField("secureBridge").apply { isAccessible = true }.get(a)
        SecureBridge::class.java.getDeclaredField("pageUrl").apply { isAccessible = true }.set(sb, base)
        val t = cur(a); t.url = "$base?p=history&q=$marker"
        MainActivity::class.java.getDeclaredMethod("saveTabs").apply { isAccessible = true }.invoke(a)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val saved = pr.getString("tabsUrls", "")!!
        assertEquals("tiwari://history", org.json.JSONArray(saved).getString(0))
        assertFalse("saved tab list must not carry the injected text", saved.contains(marker))
        val t2 = cur(a); t2.url = "tiwari://history"
        val r = MainActivity::class.java.getDeclaredMethod("restoredUrl", MainActivity.Tab::class.java).apply { isAccessible = true }.invoke(a, t2) as String
        assertEquals("tiwari://history", r)   // secure pages restore through the transport, never a rebuilt hash
        assertFalse(r.contains("#j="))
    }

    @Test fun historyNeverRecordsInternalOrSecureAddresses() {
        LocalHistory.clear(ctx)
        LocalHistory.add(ctx, "$base?p=history&q=$marker", marker)
        LocalHistory.add(ctx, "tiwari://history", marker)
        LocalHistory.add(ctx, "resource://android/assets/home.html#$marker", marker)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(LocalHistory.all(ctx).none { it.url.contains(marker) || it.title.contains(marker) })
    }
}
