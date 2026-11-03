package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class ConvertTest {
    @Test fun length() { assertEquals("3.106855961 mi", Convert.eval("5 km to mi")); assertEquals("100 cm", Convert.eval("1 m in cm")); assertEquals("30.48 cm", Convert.eval("1 ft to cm")) }
    @Test fun massVolumeData() { assertEquals("5.511556555 lb", Convert.eval("2.5 kg to lb")); assertEquals("3.785411784 l", Convert.eval("1 gal to l")); assertEquals("1024 mb", Convert.eval("1 gb to mb")) }
    @Test fun temperature() { assertEquals("22.22222222 c", Convert.eval("72 f to c")); assertEquals("212 f", Convert.eval("100 c to f")); assertEquals("273.15 k", Convert.eval("0 c in k")); assertEquals("-40 c", Convert.eval("-40 f to c")) }
    @Test fun caseAndSpacing() { assertEquals("1000 m", Convert.eval("  1KM   TO   M ")); assertEquals("1000 m", Convert.eval("1km in m")) }
    @Test fun notConversions() {
        for (t in listOf("", "km to mi", "5 km", "5 km to kg", "5 apples to pears", "5 km to km", "5 km to mi please", "tiwari://flags", "example.com", "1e3 m to km", "5 km into mi", "1 gb to xx"))
            assertNull("should not convert: $t", Convert.eval(t))
    }
}
