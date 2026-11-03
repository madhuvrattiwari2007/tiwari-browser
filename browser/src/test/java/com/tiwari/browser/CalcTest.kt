package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class CalcTest {
    @Test fun basics() {
        assertEquals("14", Calc.eval("2+3*4"))
        assertEquals("20", Calc.eval("(2+3)*4"))
        assertEquals("2.5", Calc.eval("5/2"))
        assertEquals("1024", Calc.eval("2^10"))
        assertEquals("512", Calc.eval("2^3^2"))   // right to left: 2^(3^2)
        assertEquals("-1", Calc.eval("2-3"))
        assertEquals("6", Calc.eval("12 ÷ 2"))
        assertEquals("12", Calc.eval("3 × 4"))
        assertEquals("-8", Calc.eval("-2*4"))
        assertEquals("0.3333333333", Calc.eval("1/3"))
        assertEquals("0.3", Calc.eval("0.1+0.2"))
        assertEquals("8", Calc.eval("2*(-(-4))"))
    }
    @Test fun notArithmetic() {
        for (t in listOf("", "5", "-5", "2", "example.com", "10.0.0.1", "192.168.1.1/24", "2024-11-01", "2024/11/01", "hello 2+2", "2+", "(2+3", "2+3)", "1/0", "x+1", "2**3", "1.2.3+4", "tiwari://flags", "2,5+1", "++", "()+1", "99999999999999^9"))
            assertNull("should not calculate: $t", Calc.eval(t))
    }
    @Test fun limits() {
        assertNull(Calc.eval("1+".repeat(40) + "1"))   // longer than 60 characters
        assertNull(Calc.eval("(".repeat(30) + "1+1" + ")".repeat(30)))   // too deep
        assertNull(Calc.eval("999999999*999999999"))   // result beyond 15 digits
    }
}
