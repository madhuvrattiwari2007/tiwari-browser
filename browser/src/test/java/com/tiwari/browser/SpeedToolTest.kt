package com.tiwari.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedToolTest {

    @Test fun clamp_snapsToSteps() {
        assertEquals(1.0, SpeedTool.clamp(0.9), 0.0001)
        assertEquals(0.5, SpeedTool.clamp(0.1), 0.0001)
        assertEquals(3.0, SpeedTool.clamp(99.0), 0.0001)
        assertEquals(1.25, SpeedTool.clamp(1.2), 0.0001)
    }

    @Test fun validOrNull_onlySteps() {
        assertEquals(1.5, SpeedTool.validOrNull(1.5)!!, 0.0001)
        assertNull(SpeedTool.validOrNull(1.6))
        assertNull(SpeedTool.validOrNull(-2.0))
    }

    @Test fun label_format() {
        assertEquals("1x", SpeedTool.label(1.0))
        assertEquals("0.5x", SpeedTool.label(0.5))
        assertEquals("1.25x", SpeedTool.label(1.25))
        assertEquals("3x", SpeedTool.label(3.0))
    }

    @Test fun step_bounds() {
        assertEquals(1.25, SpeedTool.step(1.0, +1), 0.0001)
        assertEquals(0.75, SpeedTool.step(1.0, -1), 0.0001)
        assertEquals(3.0, SpeedTool.step(3.0, +1), 0.0001)
        assertEquals(0.5, SpeedTool.step(0.5, -1), 0.0001)
    }

    @Test fun perTab_defaultAndIsolation() {
        var m = emptyMap<Int, Double>()
        m = SpeedTool.set(m, 0, 2.0)
        m = SpeedTool.set(m, 1, 0.5)
        assertEquals(2.0, SpeedTool.get(m, 0), 0.0001)
        assertEquals(0.5, SpeedTool.get(m, 1), 0.0001)
        assertEquals(1.0, SpeedTool.get(m, 2), 0.0001) // untouched tab stays default
        m = SpeedTool.remove(m, 0)
        assertEquals(1.0, SpeedTool.get(m, 0), 0.0001)
    }

    @Test fun perTab_backToDefaultDropsEntry() {
        var m = SpeedTool.set(emptyMap(), 3, 2.0)
        m = SpeedTool.set(m, 3, 1.0)
        assertTrue(m.isEmpty())
    }

    @Test fun perTab_capped() {
        var m = emptyMap<Int, Double>()
        for (i in 0 until SpeedTool.MAX_TABS + 10) m = SpeedTool.set(m, i, 2.0)
        assertTrue(m.size <= SpeedTool.MAX_TABS)
    }

    @Test fun ack_matching() {
        assertTrue(SpeedTool.isAckFor(1.5, 1.5))
        org.junit.Assert.assertFalse(SpeedTool.isAckFor(1.5, 2.0))
        org.junit.Assert.assertFalse(SpeedTool.isAckFor(1.6, 1.6))
    }

    @Test fun message_exactShapeOnly() {
        assertEquals("{\"rate\":1.5}", SpeedTool.messageFor(1.5))
        assertNull(SpeedTool.messageFor(1.6))
        assertNull(SpeedTool.messageFor(0.0))
    }

    @org.junit.Test fun webUrlIsStrict() {
        for (u in listOf("http://a.com", "https://a.com/x?y=1", "HTTPS://A.com")) org.junit.Assert.assertTrue(u, SpeedTool.isWebUrl(u))
        for (u in listOf("", "http", "http:", "http://", "httpx://a.com", "ftp://a.com", "about:blank", "https:///a", "file:///sdcard/a.html", "tiwari://flags")) org.junit.Assert.assertFalse(u, SpeedTool.isWebUrl(u))
    }
}
