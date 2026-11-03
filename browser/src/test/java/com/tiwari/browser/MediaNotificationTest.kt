package com.tiwari.browser

import android.app.Notification
import android.app.PendingIntent
import android.media.session.MediaSession
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Constructed offline under Robolectric: checks the notification's contract. Not a real device or OEM rendering. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class MediaNotificationTest {
    private fun tok(c: android.content.Context) = MediaSession(c, "t").sessionToken
    private fun acts(n: Notification) = n.actions?.map { it.title.toString() } ?: emptyList()

    @Test fun tiedToSessionTokenAndPrivateOnLockScreen() {
        val c = org.robolectric.RuntimeEnvironment.getApplication(); val t = tok(c)
        val n = MediaService.build(c, "My song", true, t, 7L)
        assertEquals(Notification.VISIBILITY_PRIVATE, n.visibility)
        assertEquals("android.app.Notification\$MediaStyle", n.extras.getString(Notification.EXTRA_TEMPLATE))
        assertEquals(t, n.extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java))
        assertEquals("My song", n.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertTrue(n.flags and Notification.FLAG_ONGOING_EVENT != 0)
    }
    @Test fun onlyOfferedButtons() {
        val c = org.robolectric.RuntimeEnvironment.getApplication(); val t = tok(c)
        assertEquals(listOf(L.t(R.string.s_pause), L.t(R.string.s_stop)), acts(MediaService.build(c, "a", true, t, 7L)))
        assertEquals(listOf(L.t(R.string.s_play), L.t(R.string.s_stop)), acts(MediaService.build(c, "a", false, t, 7L)))
        assertEquals(listOf(L.t(R.string.s_stop)), acts(MediaService.build(c, "a", true, t, 4L)))
        assertEquals(emptyList<String>(), acts(MediaService.build(c, "a", false, t, 0L)))
        assertEquals(emptyList<String>(), acts(MediaService.build(c, "a", true, t, 1L)))   // Play only offered while paused
    }
    @Test fun pausedIsDismissibleAndEmptyTitleNeverShowsUrl() {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        val n = MediaService.build(c, "", false, tok(c), 7L)
        assertEquals(0, n.flags and Notification.FLAG_ONGOING_EVENT)
        assertEquals("TIWARI", n.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
    }
    @Test fun buttonIntentsAreImmutableExplicitInternal() {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        val n = MediaService.build(c, "a", true, tok(c), 7L)
        for (a in n.actions) {
            val pi = a.actionIntent
            val i = org.robolectric.Shadows.shadowOf(pi).savedIntent
            assertEquals(MediaService::class.java.name, i.component?.className); assertEquals(c.packageName, i.component?.packageName)
            assertNull(i.data); assertTrue(org.robolectric.Shadows.shadowOf(pi).flags and PendingIntent.FLAG_IMMUTABLE != 0)
        }
    }
    @Test fun featuresFollowEngineBitmask() {
        val f = MediaFlow(); val k = Any()
        f.feat(k, 7L); assertFalse(f.canPlay())
        f.play(k, true, false, "t"); f.feat(k, 2L)
        assertTrue(f.canPause()); assertFalse(f.canPlay()); assertFalse(f.canStop())
        f.end(k); assertEquals(0L, f.features)
    }
}
