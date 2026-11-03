package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class MediaFlowTest {
    private val A = Any(); private val B = Any()
    @Test fun offOrPrivateNeverShows() {
        val f = MediaFlow()
        assertEquals(MediaFlow.Act.NONE, f.play(A, false, false, "t"))
        assertEquals(MediaFlow.Act.NONE, f.play(A, true, true, "t"))
        assertNull(f.owner)
    }
    @Test fun playPauseEnd() {
        val f = MediaFlow()
        assertEquals(MediaFlow.Act.SHOW_PLAYING, f.play(A, true, false, " Song \n name "))
        assertEquals("Song name", f.title)
        assertEquals(MediaFlow.Act.SHOW_PAUSED, f.pause(A))
        assertEquals(MediaFlow.Act.SHOW_PLAYING, f.meta(A, "x").let { f.play(A, true, false, null) })
        assertEquals(MediaFlow.Act.STOP, f.end(A))
        assertNull(f.owner); assertEquals("", f.title)
    }
    @Test fun otherTabsCannotTouchOwner() {
        val f = MediaFlow(); f.play(A, true, false, "a")
        assertEquals(MediaFlow.Act.NONE, f.pause(B)); assertEquals(MediaFlow.Act.NONE, f.end(B)); assertEquals(MediaFlow.Act.NONE, f.meta(B, "z"))
        assertTrue(f.playing); assertEquals("a", f.title)
    }
    @Test fun disableStopsOnlyWhenRunning() {
        val f = MediaFlow(); assertEquals(MediaFlow.Act.NONE, f.disable())
        f.play(A, true, false, "a"); assertEquals(MediaFlow.Act.STOP, f.disable()); assertNull(f.owner)
    }
    @Test fun cleanCapsAndStripsControls() {
        assertEquals("", MediaFlow.clean(null))
        assertEquals("ab", MediaFlow.clean("a\u0007b"))
        assertEquals(80, MediaFlow.clean("x".repeat(200)).length)
    }
    @Test fun urlLikeTitlesAreDropped() {
        for (u in listOf("https://example.com/a?q=1", "example.com/watch", "www.site.org", "Watch on youtube.com now", "sub.example.co.uk", "a.b/c", "ftp://x"))
            assertEquals(u, "", MediaFlow.clean(u))
        for (t in listOf("Song 1.5 remix", "Mr. Smith's talk", "Episode 3: Q&A", "3.14", "Hello, world.", "e.g. this"))
            assertEquals(t, t, MediaFlow.clean(t))
    }
    @Test fun manifestDeclaresOnlyMediaPlaybackService() {
        val m = File("src/main/AndroidManifest.xml").readText()
        assertTrue(m.contains("FOREGROUND_SERVICE_MEDIA_PLAYBACK"))
        assertTrue(Regex("<service android:name=\".MediaService\" android:exported=\"false\" android:foregroundServiceType=\"mediaPlayback\"").containsMatchIn(m))
    }
    @Test fun settingDefaultsOff() {
        val s = File("src/main/java/com/tiwari/browser/Cfg.kt").readText()
        assertTrue(s.contains("getBoolean(\"bgMedia\", false)"))
    }
}
