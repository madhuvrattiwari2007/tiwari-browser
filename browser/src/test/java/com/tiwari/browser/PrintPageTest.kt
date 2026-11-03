package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class PrintPageTest {
    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()
    @Test fun rules() {
        assertTrue(PrintPage.offered(false, "https://a.org/x")); assertFalse(PrintPage.offered(true, "https://a.org/x")); assertFalse(PrintPage.offered(false, "file:///x")); assertFalse(PrintPage.offered(false, null))
        assertEquals("news.site.org", PrintPage.jobName("https://www.news.site.org/story?token=abc")); assertEquals("page", PrintPage.jobName("https://"))
        assertTrue(PrintPage.sameTarget(true, false, "https://a.org/", "https://a.org/")); assertFalse(PrintPage.sameTarget(true, false, "https://a.org/", "https://a.org/2"))
        assertFalse(PrintPage.sameTarget(false, false, "https://a.org/", "https://a.org/")); assertFalse(PrintPage.sameTarget(true, true, "https://a.org/", "https://a.org/"))
    }
    @Test fun confirmNamesWhereThePageGoesAndNothingStartsBeforeTap() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = PI.fld("cur").get(a) as MainActivity.Tab; t.url = "https://a.org/x"
        a.confirmPrint(t); idle(); val d = ShadowAlertDialog.getLatestAlertDialog(); assertTrue(d.isShowing)
        val msg = shadowOf(d).getMessage().toString(); assertTrue(msg, msg.contains("internet") && msg.contains("charge") && msg.contains("cannot tell"))
        val before = t.session.printDelegate; assertNotNull(before)   // the view's own handler stays untouched before Print is tapped
        d.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick(); idle(); assertSame(before, t.session.printDelegate)
        // private tabs are never offered
        val p = MainActivity.Tab(t.session, true); p.url = "https://a.org/x"; a.confirmPrint(p); idle(); assertSame(d, ShadowAlertDialog.getLatestAlertDialog())
    }
    @Test fun aPageThatChangedIsNotSentAndTheStreamIsClosed() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = PI.fld("cur").get(a) as MainActivity.Tab; t.url = "https://a.org/x"
        var closed = false; val s = object : java.io.ByteArrayInputStream(ByteArray(4)) { override fun close() { closed = true; super.close() } }
        t.url = "https://a.org/other"
        val r = a.handlePrintStream(MainActivity.PrintReq(t, "https://a.org/x"), s); idle()
        assertTrue(closed); assertEquals("The page changed, so nothing was sent to print.", ShadowToast.getTextOfLatestToast()); assertEquals(false, r!!.poll(1000L))
    }
    private class Env(val a: MainActivity, val t: MainActivity.Tab, val before: Any?, val seen: ArrayList<String>)
    private fun setup(): Env {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = PI.fld("cur").get(a) as MainActivity.Tab; t.url = "https://a.org/x"
        val e = Env(a, t, t.session.printDelegate, ArrayList()); a.printRequest = { }; a.printHandoff = { n, s, _ -> e.seen.add(n); s.close() }; return e
    }
    private fun confirm(a: MainActivity, t: MainActivity.Tab) { a.confirmPrint(t); idle(); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle() }
    private fun answer(d: org.mozilla.geckoview.GeckoSession.PrintDelegate) = d.onPrintWithStatus(java.io.ByteArrayInputStream(ByteArray(4))).also { idle() }
    private fun toast() = ShadowToast.getTextOfLatestToast()

    @Test fun answerForTheConfirmedPageIsHandedOffOnceWithHostOnlyNameAndRestoresTheViewsHandler() {
        val e = setup(); var asked = 0; e.a.printRequest = { asked++ }
        confirm(e.a, e.t)
        assertEquals(1, asked); val ours = e.t.session.printDelegate!!; assertNotSame(e.before, ours)
        val r = answer(ours)
        assertEquals(listOf("a.org"), e.seen); assertThrows(java.util.concurrent.TimeoutException::class.java) { r!!.poll(0L) }   // handed off; result stays open, no success claimed
        assertSame(e.before, e.t.session.printDelegate)
        val late = answer(ours); assertEquals(1, e.seen.size); assertEquals(false, late!!.poll(1000L))
    }

    @Test fun pageChangedBeforeTheAnswerHandsNothingOver() {
        val e = setup(); confirm(e.a, e.t); val ours = e.t.session.printDelegate!!
        e.t.url = "https://a.org/elsewhere"
        val r = answer(ours)
        assertTrue(e.seen.isEmpty()); assertEquals(false, r!!.poll(1000L)); assertSame(e.before, e.t.session.printDelegate)
        assertEquals("The page changed, so nothing was sent to print.", toast())
    }

    @Test fun engineRefusingTheRequestRestoresTheHandlerAndSaysItFailed() {
        val e = setup(); e.a.printRequest = { throw IllegalStateException("no") }
        confirm(e.a, e.t)
        assertSame(e.before, e.t.session.printDelegate); assertEquals("Could not get the page ready to print.", toast()); assertTrue(e.a.printReqs.isEmpty())
    }

    @Test fun timeoutRestoresTheHandlerAndALateAnswerIsRefusedWithoutAToast() {
        val e = setup(); confirm(e.a, e.t); val ours = e.t.session.printDelegate!!
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(PrintPage.WAIT_MS + 500))
        assertSame(e.before, e.t.session.printDelegate); assertEquals("Could not get the page ready to print.", toast())
        ShadowToast.reset()
        val r = answer(ours)
        assertTrue(e.seen.isEmpty()); assertEquals(false, r!!.poll(1000L)); assertNull(toast())
    }

    @Test fun secondPrintOnTheSameTabWhileOneWaitsIsRefusedAndNeverChainsOurOwnHandler() {
        val e = setup(); confirm(e.a, e.t); val first = e.t.session.printDelegate!!
        confirm(e.a, e.t)
        assertSame(first, e.t.session.printDelegate); assertEquals("Another print request for this page is still waiting.", toast())
        answer(first); assertSame(e.before, e.t.session.printDelegate)   // the view's own handler, not ours
        confirm(e.a, e.t); val again = e.t.session.printDelegate!!; assertNotSame(first, again); answer(again); assertSame(e.before, e.t.session.printDelegate)
    }

    @Test fun printsOnTwoTabsKeepEachTabsOwnHandlerAndSwitchingTabsDoesNotBreakEither() {
        val e = setup(); val t2 = MainActivity.Tab(org.mozilla.geckoview.GeckoSession(), false); t2.url = "https://b.org/y"
        @Suppress("UNCHECKED_CAST") (PI.fld("tabs").get(e.a) as ArrayList<MainActivity.Tab>).add(t2)
        val before2 = t2.session.printDelegate
        confirm(e.a, e.t); val d1 = e.t.session.printDelegate!!
        PI.fld("cur").set(e.a, t2); confirm(e.a, t2); val d2 = t2.session.printDelegate!!
        assertNotSame(d1, d2)
        // tab 1 answers while tab 2 is on screen: refused (not the page on screen), tab 1's own handler is back
        val r1 = answer(d1); assertEquals(false, r1!!.poll(1000L)); assertSame(e.before, e.t.session.printDelegate); assertNull(toast().takeIf { it == "The page changed, so nothing was sent to print." })
        // tab 2 is unaffected and still prints
        answer(d2); assertEquals(listOf("b.org"), e.seen); assertSame(before2, t2.session.printDelegate)
    }

    @Test fun closingTheTabEndsItsRequestAndALateAnswerOrTimeoutIsHarmless() {
        val e = setup(); val t2 = MainActivity.Tab(org.mozilla.geckoview.GeckoSession(), false); t2.url = "https://b.org/y"
        @Suppress("UNCHECKED_CAST") (PI.fld("tabs").get(e.a) as ArrayList<MainActivity.Tab>).add(t2)
        confirm(e.a, e.t); val d1 = e.t.session.printDelegate!!
        MainActivity::class.java.getDeclaredMethod("closeTab", MainActivity.Tab::class.java).apply { isAccessible = true }.invoke(e.a, e.t); idle()
        assertTrue(e.a.printReqs.isEmpty())
        val r = answer(d1); assertTrue(e.seen.isEmpty()); assertEquals(false, r!!.poll(1000L))
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(PrintPage.WAIT_MS + 500))   // no crash
    }

    @Test fun handoffFailureReportsFailedAndCompletesFalse() {
        val e = setup(); e.a.printHandoff = { _, _, _ -> throw RuntimeException("x") }
        confirm(e.a, e.t); val r = answer(e.t.session.printDelegate!!)
        assertEquals(false, r!!.poll(1000L)); assertEquals("Could not get the page ready to print.", toast()); assertSame(e.before, e.t.session.printDelegate)
    }

    @Test fun privateTabNeverStartsARequest() {
        val e = setup(); var asked = 0; e.a.printRequest = { asked++ }
        val p = MainActivity.Tab(e.t.session, true); p.url = "https://a.org/x"; PI.fld("cur").set(e.a, p); e.a.startPrint(p, "https://a.org/x"); idle()
        assertEquals(0, asked); assertSame(e.before, e.t.session.printDelegate)
    }
}
