package com.tiwari.browser

import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** The REAL onLocationChange recording gate (MainActivity.recordVisit) on the device fixture's URL shape:
 *  normal-tab fixture URLs must reach the local store file; private tabs, hand-off schemes and
 *  engine-reported failures must not. Host-only; Robolectric app context, real store file. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class RecordVisitTest {
    private fun fld(n: String) = MainActivity::class.java.getDeclaredField(n).apply { isAccessible = true }
    private val FIX = "http://10.0.2.2:8000/privmark.html?f=norm-424242"

    @After fun tearDown() {
        val c = ApplicationProvider.getApplicationContext<android.content.Context>()
        LocalHistory.clear(c); LocalHistory.drain()
    }

    private fun withActivity(block: (MainActivity) -> Unit) {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        try { shadowOf(android.os.Looper.getMainLooper()).idle(); block(a) } finally { a.finish() }
    }

    @Test fun normalTabFixtureUrlLandsInTheStoreFile() = withActivity { a ->
        val tab = fld("cur").get(a) as MainActivity.Tab
        assertFalse(tab.priv)
        a.recordVisit(tab, FIX, 1_000L); LocalHistory.drain()
        val all = LocalHistory.all(a)
        assertEquals("the committed normal-tab fixture navigation must be recorded", 1, all.count { it.url == FIX })
        a.recordVisit(tab, FIX, 2_000L); LocalHistory.drain()
        assertEquals("consecutive duplicate stays one entry", 1, LocalHistory.all(a).count { it.url == FIX })
    }

    @Test fun privateTabRecordsNothing() = withActivity { a ->
        val tab = MainActivity.Tab(org.mozilla.geckoview.GeckoSession(), true)
        a.recordVisit(tab, FIX, 1_000L); LocalHistory.drain()
        assertTrue(LocalHistory.all(a).isEmpty())
    }

    @Test fun handOffAndDataSchemesNeverReachTheStore() = withActivity { a ->
        val tab = fld("cur").get(a) as MainActivity.Tab
        a.recordVisit(tab, "tiwari://search/?q=http%3A%2F%2F10.0.2.2%3A8000%2Fprivmark.html", 1_000L)
        a.recordVisit(tab, "data:text/html,<h1>x</h1>", 1_001L); LocalHistory.drain()
        assertTrue(LocalHistory.all(a).isEmpty())
    }

    @Test fun engineErrorSuppressesTheEntryAndDropsAJustAddedOne() = withActivity { a ->
        val tab = fld("cur").get(a) as MainActivity.Tab
        // the failure path the delegate takes (MainActivity onLoadError): mark the error, then a same-URL commit is refused
        tab.fg.onError(FIX, 5_000L)
        a.recordVisit(tab, FIX, 6_000L); LocalHistory.drain()
        assertTrue("an address the engine just failed is not a visited page", LocalHistory.all(a).isEmpty())
        // and the real removal path: an entry that landed just before the error is dropped again
        a.recordVisit(tab, FIX, 20_001L); LocalHistory.drain()
        assertEquals(1, LocalHistory.all(a).count { it.url == FIX })
        tab.fg.onError(FIX, 21_001L)?.let { t -> LocalHistory.dropFailed(a, FIX, t - 1000) }; LocalHistory.drain()
        assertTrue(LocalHistory.all(a).isEmpty())
    }

    @Test fun errorForADifferentUrlDoesNotSuppress() = withActivity { a ->
        val tab = fld("cur").get(a) as MainActivity.Tab
        tab.fg.onError("http://10.0.2.2:8000/other.html", 5_000L)
        a.recordVisit(tab, FIX, 6_000L); LocalHistory.drain()
        assertEquals(1, LocalHistory.all(a).count { it.url == FIX })
    }
}
