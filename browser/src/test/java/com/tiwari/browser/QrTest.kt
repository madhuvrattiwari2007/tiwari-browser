package com.tiwari.browser

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.*
import org.junit.Test

/** Every code is decoded again with ZXing (a real QR reader, test-only), so "it scans" is proven for sizes across all supported versions. */
class QrTest {
    private fun decode(text: String): String {
        val m = Qr.encode(text)!!
        val q = 4; val s = 4; val n = (m.size + 2 * q) * s
        val px = IntArray(n * n) { 0xFFFFFF }
        for (r in m.indices) for (c in m.indices) if (m[r][c]) for (dy in 0 until s) for (dx in 0 until s) px[((r + q) * s + dy) * n + (c + q) * s + dx] = 0x000000
        return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(n, n, px)))).text
    }
    @Test fun smallUrl() = assertEquals("https://example.com", decode("https://example.com"))
    @Test fun everyLengthFrom1To260Roundtrips() { for (len in 1..260) { val t = ("https://a.b/" + "x".repeat(len)).take(len); assertEquals("len $len", t, decode(t)) } }
    @Test fun longUrlsAcrossAllVersionsRoundtrip() { for (len in listOf(300, 350, 400, 450, 500, 550, 600, 650, 666)) { val t = (0 until len).joinToString("") { ('a' + (it * 7) % 26).toString() }; assertEquals("len $len", t, decode(t)) } }
    @Test fun unicodeAndQueryRoundtrip() { val t = "https://example.com/p?q=\u0928\u092E\u0938\u094D\u0924\u0947&x=1#frag"; assertEquals(t, decode(t)) }
    @Test fun emptyAndTooLongGiveNull() { assertNull(Qr.encode("")); assertNull(Qr.encode("a".repeat(667))) }
}
