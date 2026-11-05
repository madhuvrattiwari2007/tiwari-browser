package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.geckoview.GeckoSession
import org.robolectric.RobolectricTestRunner

/** Per-site permission rows (perm.<i>). The fixture is built through GeckoView's own public
 *  ContentPermission.fromJson (the ctor is protected); no reflection, no weakened checks.
 *  Host-only (Robolectric); not device proof. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class PermActionsTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private fun act(k: String, v: String = "") = InternalDocs.actSecure(c, InternalPages.Page.PERMS, k, v)
    private fun cp(uri: String, perm: String, value: Int, priv: Boolean) =
        GeckoSession.PermissionDelegate.ContentPermission.fromJson(
            JSONObject("""{"uri":"$uri","perm":"$perm","value":$value,"privateMode":$priv}"""))

    @Before fun setUp() { L.ctx = c }
    @After fun tearDown() {
        InternalDocs.clearDraft(); InternalDocs.wipeSecure()
        InternalDocs.resetPerm = null; InternalDocs.loadPerms = null
    }

    @Test fun fromJsonBuildsTheFixture() {
        val p = cp("https://a.example/", "geolocation", 1, false)
        assertNotNull("GeckoView fromJson must accept the documented keys", p)
        assertEquals("https://a.example/", p!!.uri)
        assertEquals(GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION, p.permission)
        assertEquals(GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW, p.value)
        assertFalse(p.privateMode)
    }

    @Test fun rowResetInvokesCallbackAndClearsCache() {
        val target = cp("https://a.example/", "geolocation", 1, false)!!
        InternalDocs.permCache = listOf(target)
        var got: GeckoSession.PermissionDelegate.ContentPermission? = null
        InternalDocs.resetPerm = { got = it }
        assertTrue(act("perm.0"))
        assertSame("the exact row's permission object goes back for reset", target, got)
        assertNull(InternalDocs.permCache); assertNull(InternalDocs.permState)
    }

    @Test fun privateModeAndAutoplayRowsAreFilteredOut() {
        InternalDocs.permCache = listOf(
            cp("https://p.example/", "geolocation", 1, true)!!,
            cp("https://b.example/", "autoplay-media-inaudible", 1, false)!!)
        InternalDocs.resetPerm = { fail("filtered entries must not produce a row") }
        assertFalse(act("perm.0")); assertFalse(act("perm.1"))
        var loads = 0; InternalDocs.loadPerms = { loads++ }
        assertTrue(act("perm.reload")); assertEquals(1, loads)
    }
}
