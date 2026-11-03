package com.tiwari.browser
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.mozilla.geckoview.ContentBlocking.AntiTracking as AT

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class BlockListsTest {
    @Test fun baseIsTheStartingSetAndNothingElse() { assertEquals(AT.AD or AT.ANALYTIC or AT.SOCIAL or AT.CONTENT or AT.STP, Cfg.AT_BASE); assertEquals(286, Cfg.AT_BASE) }
    @Test fun wantedAddsOnlyChosenExtras() {
        assertEquals(Cfg.AT_BASE, Cfg.atWanted(0)); assertEquals(Cfg.AT_BASE or AT.CRYPTOMINING, Cfg.atWanted(AT.CRYPTOMINING))
        assertEquals(Cfg.AT_BASE or 64 or 128 or 512, Cfg.atWanted(Int.MAX_VALUE))   // unknown bits in a saved value are ignored
        assertEquals(0, Cfg.atWanted(AT.STP or AT.TEST) and AT.TEST)
    }
    @Test fun togglesStoreOnlyOnUserChoiceAndOffRestoresBase() {
        val c = RuntimeEnvironment.getApplication(); val p = c.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE); p.edit().clear().apply()
        assertFalse(p.contains("atExtra")); assertFalse(Cfg.extraOn(c, AT.EMAIL))   // untouched until the user chooses
        Cfg.setExtra(c, AT.EMAIL, true); Cfg.setExtra(c, AT.CRYPTOMINING, true); assertTrue(Cfg.extraOn(c, AT.EMAIL)); assertFalse(Cfg.extraOn(c, AT.FINGERPRINTING))
        Cfg.setExtra(c, AT.EMAIL, false); Cfg.setExtra(c, AT.CRYPTOMINING, false)
        assertEquals(Cfg.AT_BASE, Cfg.atWanted(p.getInt("atExtra", -1)))
    }
}
