package com.tiwari.browser

import android.media.AudioFocusRequest
import android.media.AudioManager
import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Host/shadow request lifecycle only. No Gecko playback or Android17/OEM runtime claim. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [26, 34])
class MediaAudioFocusTest {
    private lateinit var service: MediaService
    private lateinit var am: AudioManager
    @Before fun setup() {
        MediaCtl.ms = null
        service = Robolectric.buildService(MediaService::class.java).create().get()
        am = service.getSystemService(AudioManager::class.java)
    }
    private fun take() { MediaService::class.java.getDeclaredMethod("takeFocus").apply { isAccessible = true }.invoke(service) }
    private fun held(): AudioFocusRequest? = MediaService::class.java.getDeclaredField("focus").apply { isAccessible = true }.get(service) as AudioFocusRequest?
    private fun release() { MediaService::class.java.getDeclaredMethod("release").apply { isAccessible = true }.invoke(service) }
    private fun listener(r: AudioFocusRequest) = AudioFocusRequest::class.java.getDeclaredMethod("getOnAudioFocusChangeListener").apply { isAccessible = true }.invoke(r) as AudioManager.OnAudioFocusChangeListener
    private fun gain(): AudioFocusRequest {
        shadowOf(am).setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        take(); return held()!!
    }
    @After fun cleanup() { release(); MediaCtl.ms = null }

    @Test fun deniedRequestDoesNotBecomeHeldAndNextEventCanRetry() {
        shadowOf(am).setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        take(); assertNull(held())
        val failed = shadowOf(am).lastAudioFocusRequest.audioFocusRequest
        val granted = gain()
        assertNotSame(failed, granted)
    }
    @Test fun unexpectedDelayedResultNotTreatedAsGranted() {
        shadowOf(am).setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_DELAYED)
        take(); assertNull(held())
        assertFalse(shadowOf(am).lastAudioFocusRequest.audioFocusRequest.acceptsDelayedFocusGain())
    }
    @Test fun heldRequestIsNotRequestedTwice() {
        val r = gain()
        shadowOf(am).setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        take(); assertSame(r, held())
        assertSame(r, shadowOf(am).lastAudioFocusRequest.audioFocusRequest)
    }
    @Test fun permanentLossClearsOwnershipAndAllowsReacquisition() {
        val r = gain(); listener(r).onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)
        assertNull(held()); assertNotSame(r, gain())
    }
    @Test fun transientLossKeepsRequestForSystemGain() {
        val r = gain()
        listener(r).onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertSame(r, held())
        listener(r).onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        assertSame(r, held())
        listener(r).onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
        assertSame(r, held())
    }
    @Test fun releasedRequestAbandonedOnceAndLateCallbackCannotClearNewRequest() {
        val old = gain(); release()
        assertNull(held()); assertSame(old, shadowOf(am).lastAbandonedAudioFocusRequest)
        val newer = gain()
        listener(old).onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)
        assertSame(newer, held())
    }
}
