package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.geckoview.ContentBlocking.SafeBrowsing as SB
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class SbStatusTest {
    private fun init() { L.ctx = ApplicationProvider.getApplicationContext<Context>() }
    @Test fun states() {
        assertEquals(SbStatus.State.UNKNOWN, SbStatus.state(null)); assertEquals(SbStatus.State.UNKNOWN, SbStatus.state(-1))
        assertEquals(SbStatus.State.OFF, SbStatus.state(0)); assertEquals(SbStatus.State.ON, SbStatus.state(SB.DEFAULT))
        assertEquals(SbStatus.State.SOME, SbStatus.state(SB.PHISHING)); assertEquals(SbStatus.State.SOME, SbStatus.state(SB.MALWARE))
    }
    @Test fun textNeverClaimsProtectionAndAlwaysSaysUnverified() {
        init()
        for ((c, p) in listOf<Pair<Int?, List<String>?>>(SB.DEFAULT to listOf("google4", "google5"), 0 to listOf("google4"), null to null, SB.PHISHING to emptyList())) {
            val t = SbStatus.text(c, p); assertTrue(t, t.contains("not been verified")); assertFalse(t, t.lowercase().contains("protected")); assertFalse(t, t.lowercase().contains("not available"))
        }
    }
    @Test fun providersOnlyWhenConfiguredAndOn() {
        init()
        assertTrue(SbStatus.text(SB.DEFAULT, listOf("google5", "google4")).contains("google4, google5"))
        assertFalse(SbStatus.text(SB.DEFAULT, emptyList()).contains("Providers"))
        assertFalse(SbStatus.text(0, listOf("google4")).contains("google4")); assertFalse(SbStatus.text(null, listOf("google4")).contains("google4"))
    }
    @Test fun unknownIsNotOff() { init(); assertTrue(SbStatus.text(null, null).contains("unknown")); assertFalse(SbStatus.text(null, null).contains("lists are off")) }
}
