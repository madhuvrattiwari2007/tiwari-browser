package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class ExternalLinksTest {
    // Fixture addresses only (example payee), no real payment is made by any test.
    @Test fun upiLinkIsHandedOver() {
        val t = ExternalLinks.parse("upi://pay?pa=test@bank&pn=Test&am=1.00&cu=INR")!!
        assertEquals("upi://pay?pa=test@bank&pn=Test&am=1.00&cu=INR", t.uri); assertNull(t.pkg); assertNull(t.fallback)
    }
    @Test fun phoneMailSmsAndPaymentAppSchemesAreHandedOver() {
        for (u in listOf("tel:+911234567890", "mailto:a@b.example?subject=Hi", "sms:+911234567890", "phonepe://pay?x=1", "paytmmt://pay?x=1", "tez://upi/pay?x=1"))
            assertNotNull(u, ExternalLinks.parse(u))
    }
    @Test fun pagesAndInternalSchemesAreNeverHandedOver() {
        for (u in listOf("https://a.example/", "http://a.example", "javascript:alert(1)", "data:text/html,hi", "file:///sdcard/x", "content://x/y", "about:blank", "resource://android/assets/home.html", "tiwari://history", "blob:https://a/x", "view-source:https://a", "android-app://com.x", "ftp://a/b", "ws://a"))
            assertNull(u, ExternalLinks.parse(u))
    }
    @Test fun intentLinkBecomesSchemeLinkWithPackageAndFallback() {
        val t = ExternalLinks.parse("intent://pay?pa=test@bank&am=1#Intent;scheme=upi;package=com.google.android.apps.nbu.paisa.user;S.browser_fallback_url=https%3A%2F%2Fpay.example%2Fweb;end")!!
        assertEquals("upi://pay?pa=test@bank&am=1", t.uri)
        assertEquals("com.google.android.apps.nbu.paisa.user", t.pkg); assertEquals("https://pay.example/web", t.fallback)
    }
    @Test fun intentWithoutPackageOrFallbackStillWorks() {
        val t = ExternalLinks.parse("intent://pay?pa=x#Intent;scheme=upi;end")!!
        assertEquals("upi://pay?pa=x", t.uri); assertNull(t.pkg); assertNull(t.fallback)
    }
    @Test fun intentCannotTargetWebOrInternalSchemesOrAddComponents() {
        assertNull(ExternalLinks.parse("intent://a.example/#Intent;scheme=https;end"))
        assertNull(ExternalLinks.parse("intent://x#Intent;scheme=file;end"))
        assertNull(ExternalLinks.parse("intent://x#Intent;scheme=javascript;end"))
        assertNull(ExternalLinks.parse("intent://x#Intent;package=com.a.b;end"))   // no scheme
        assertNull(ExternalLinks.parse("intent:#Intent;scheme=upi;end"))            // not intent://
        val t = ExternalLinks.parse("intent://pay#Intent;scheme=upi;component=com.evil/.Secret;action=android.intent.action.DELETE;S.extra=1;end")!!
        assertEquals("upi://pay", t.uri); assertNull(t.pkg)
    }
    @Test fun badPackageAndBadFallbackAreDropped() {
        val t = ExternalLinks.parse("intent://pay#Intent;scheme=upi;package=../evil;S.browser_fallback_url=javascript%3Aalert(1);end")!!
        assertNull(t.pkg); assertNull(t.fallback)
        assertNull(ExternalLinks.parse("intent://pay#Intent;scheme=upi;S.browser_fallback_url=ftp%3A%2F%2Fa;end")!!.fallback)
    }
    @Test fun garbageIsRejected() {
        assertNull(ExternalLinks.parse("")); assertNull(ExternalLinks.parse("no scheme here")); assertNull(ExternalLinks.parse("upi://pay?a=b c"))
        assertNull(ExternalLinks.parse("upi://" + "a".repeat(5000))); assertNull(ExternalLinks.parse("1abc://x")); assertNull(ExternalLinks.parse("upi://x\ny"))
    }
}
