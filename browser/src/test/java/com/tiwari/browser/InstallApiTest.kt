package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class InstallApiTest {
    @Test fun payloadHasExactlyModel() {
        val f = InstallApi("k").payload("V2347").getJSONObject("fields")
        assertEquals(setOf("model"), f.keys().asSequence().toSet())
        assertEquals("V2347", f.getJSONObject("model").getString("stringValue"))
    }
    @Test fun payloadIsLengthLimited() {
        assertEquals(40, InstallApi("k").payload("m".repeat(100)).getJSONObject("fields").getJSONObject("model").getString("stringValue").length)
    }
}
