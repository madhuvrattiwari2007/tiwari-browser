package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.mozilla.geckoview.GeckoSession.PermissionDelegate as PD

class AutoplayTest {
    private val ALLOW = PD.ContentPermission.VALUE_ALLOW; private val PROMPT = PD.ContentPermission.VALUE_PROMPT
    private val IN = PD.PERMISSION_AUTOPLAY_INAUDIBLE; private val AUD = PD.PERMISSION_AUTOPLAY_AUDIBLE
    @Test fun defaultAndUnknownKeepTheOldReply() {
        for (c in listOf(null, "", "default", "bogus")) { assertEquals(PROMPT, Autoplay.reply(c, IN)); assertEquals(PROMPT, Autoplay.reply(c, AUD)) }
    }
    @Test fun mutedAllowsOnlyTheInaudibleRequest() { assertEquals(ALLOW, Autoplay.reply("muted", IN)); assertEquals(PROMPT, Autoplay.reply("muted", AUD)) }
    @Test fun allAllowsBoth() { assertEquals(ALLOW, Autoplay.reply("all", IN)); assertEquals(ALLOW, Autoplay.reply("all", AUD)) }
    @Test fun otherPermissionsAreNotTouched() { for (p in listOf(PD.PERMISSION_GEOLOCATION, PD.PERMISSION_PERSISTENT_STORAGE, PD.PERMISSION_TRACKING)) assertNull(Autoplay.reply("all", p)) }
    @Test fun namedConstantsAreWhatTheEngineSays() { assertEquals(4, IN); assertEquals(5, AUD); assertEquals(1, ALLOW); assertEquals(3, PROMPT) }
}
