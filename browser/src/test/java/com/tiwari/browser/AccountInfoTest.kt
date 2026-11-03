package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

class AccountInfoTest {
    @Test fun emptyList() { assertEquals(AccountInfo.Result.None, AccountInfo.parse("[\"gaia.l.a.r\",[]]")) }
    @Test fun oneAccountWithPhoto() {
        val r = AccountInfo.parse("[\"gaia.l.a.r\",[[\"gaia.l.a\",1,\"N\",\"a.b@example.com\",\"//lh3.googleusercontent.com/a/x=s64\",1,1,0]]]") as AccountInfo.Result.One
        assertEquals("a.b@example.com", r.email); assertEquals("https://lh3.googleusercontent.com/a/x=s64", r.photo)
    }
    @Test fun oneAccountNoPhoto() {
        val r = AccountInfo.parse("[\"gaia.l.a.r\",[[\"gaia.l.a\",1,\"N\",\"c@example.com\",\"\",1,1,0]]]") as AccountInfo.Result.One
        assertNull(r.photo); assertEquals("C", AccountInfo.initial(r.email))
    }
    @Test fun several() { assertEquals(AccountInfo.Result.Several, AccountInfo.parse("[\"gaia.l.a.r\",[[\"gaia.l.a\",1,\"N\",\"a@x.com\"],[\"gaia.l.a\",0,\"M\",\"b@x.com\"]]]")) }
    @Test fun badShapes() {
        for (s in listOf("", "{}", "[]", "[\"x\",[]]", "[\"gaia.l.a.r\",5]", "[\"gaia.l.a.r\",[5]]", "[\"gaia.l.a.r\",[[\"gaia.l.a\",1,\"N\",\"no-at\"]]]", "not json", "[\"gaia.l.a.r\",[[\"gaia.l.a\",1,\"N\",\"a b@x.com\"]]]"))
            assertEquals(s, AccountInfo.Result.Invalid, AccountInfo.parse(s))
        assertEquals(AccountInfo.Result.Invalid, AccountInfo.parse(null))
        assertEquals(AccountInfo.Result.Invalid, AccountInfo.parse("[\"gaia.l.a.r\",[]]" + " ".repeat(9000)))
    }
    @Test fun photoHostAllowlist() {
        assertNull(AccountInfo.safePhoto("https://evil.example/x.png"))
        assertNull(AccountInfo.safePhoto("http://lh3.googleusercontent.com/x"))
        assertNull(AccountInfo.safePhoto("https://googleusercontent.com.evil.com/x"))
        assertNull(AccountInfo.safePhoto("https://lh3.googleusercontent.com@evil.com/x"))
        assertNull(AccountInfo.safePhoto("javascript:alert(1)"))
        assertNull(AccountInfo.safePhoto("https://lh3.googleusercontent.com/x\"onerror=1"))
        assertEquals("https://lh3.googleusercontent.com/a", AccountInfo.safePhoto("//lh3.googleusercontent.com/a"))
    }

    @Test fun minimalMessages() {
        fun m(j: String) = org.json.JSONObject(j)
        assertEquals(AccountInfo.Result.None, AccountInfo.fromMinimal(m("{\"t\":\"acct\",\"n\":0}")))
        assertEquals(AccountInfo.Result.Several, AccountInfo.fromMinimal(m("{\"t\":\"acct\",\"n\":2}")))
        val r = AccountInfo.fromMinimal(m("{\"t\":\"acct\",\"n\":1,\"e\":\"c@example.com\",\"p\":\"//lh3.googleusercontent.com/a\"}")) as AccountInfo.Result.One
        assertEquals("https://lh3.googleusercontent.com/a", r.photo)
        assertNull((AccountInfo.fromMinimal(m("{\"t\":\"acct\",\"n\":1,\"e\":\"c@example.com\",\"p\":\"https://evil.example/a\"}")) as AccountInfo.Result.One).photo)
        for (s in listOf("{}", "{\"t\":\"fail\"}", "{\"t\":\"bad\"}", "{\"t\":\"nocheck\"}", "{\"t\":\"acct\",\"n\":1}", "{\"t\":\"acct\",\"n\":1,\"e\":\"bad\"}", "{\"t\":\"acct\",\"n\":-3}", "{\"t\":\"acct\",\"n\":\"x\"}"))
            assertEquals(s, AccountInfo.Result.Invalid, AccountInfo.fromMinimal(m(s)))
        assertEquals(AccountInfo.Result.Invalid, AccountInfo.fromMinimal(null))
    }

    @Test fun unreadableCheckIsUnknownAndExpires() {
        val one = AccountInfo.Result.One("a@x.com", null)
        assertSame(one, AccountInfo.next(one, AccountInfo.Result.Invalid, 1000))
        assertSame(AccountInfo.Result.Unknown, AccountInfo.next(one, AccountInfo.Result.Invalid, AccountInfo.STALE_MS + 1))
        assertSame(AccountInfo.Result.Unknown, AccountInfo.next(one, AccountInfo.Result.Invalid, -1))   // verified state without a timestamp is not trusted
        assertSame(AccountInfo.Result.Several, AccountInfo.next(one, AccountInfo.Result.Several, 5))
        assertSame(AccountInfo.Result.None, AccountInfo.next(one, AccountInfo.Result.None, 5))      // clear "zero accounts" answer wins at once
        assertSame(AccountInfo.Result.Unknown, AccountInfo.next(AccountInfo.Result.None, AccountInfo.Result.Invalid, 5))
        assertSame(AccountInfo.Result.None, AccountInfo.next(AccountInfo.Result.None, AccountInfo.Result.Invalid, -1))   // never verified, plain Sign in
    }
    @Test fun cookieDeleteAndSignOutPageEndTheLogin() {
        val c = org.mozilla.geckoview.StorageController.ClearFlags.COOKIES
        assertTrue(AccountInfo.clearsLogin(c, c))
        assertTrue(AccountInfo.clearsLogin(c or org.mozilla.geckoview.StorageController.ClearFlags.ALL_CACHES, c))
        assertFalse(AccountInfo.clearsLogin(org.mozilla.geckoview.StorageController.ClearFlags.ALL_CACHES, c))
        assertTrue(AccountInfo.isSignOutPage("accounts.google.com", "/Logout"))
        assertTrue(AccountInfo.isSignOutPage("accounts.google.com", "/SignOutOptions"))
        assertFalse(AccountInfo.isSignOutPage("accounts.google.com", "/ServiceLogin"))
        assertFalse(AccountInfo.isSignOutPage("evil.example", "/Logout"))
    }
    @Test fun checkGapIsAlwaysOneMinute() { assertEquals(60000L, AccountInfo.CHECK_GAP_MS) }
}
