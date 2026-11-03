package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.fakes.RoboMenuItem
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.Shadows.shadowOf
import org.mozilla.geckoview.GeckoSession.SelectionActionDelegate.Selection
import org.mozilla.geckoview.GeckoSession.SelectionActionDelegate as SAD

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class DictionaryTest {
    private val sample = """{"en":[{"partOfSpeech":"Noun","language":"English","definitions":[{"definition":"A <a href=\"/wiki/small\">small</a> &amp; <b>round</b> thing.","examples":["not shown"]},{"definition":""}]},{"partOfSpeech":"Verb","definitions":[{"definition":"To go round."}]}],"fr":[{"partOfSpeech":"Nom","definitions":[{"definition":"hors sujet"}]}]}"""
    @Test fun onlyRealWordsAreOffered() {
        for (w in listOf("book", "Don't", "well-known", "New York", "ice cream cone", "naïve", "हिंदी")) assertEquals(w, w, (Dictionary.plan(w, 0) as Dictionary.Plan.Word).word)
        for (w in listOf("12345", "a b c d", "http://x.org", "x@y.com", "hello!", "a".repeat(61), "under_score", "word2")) assertTrue(w, Dictionary.plan(w, 0) === Dictionary.Plan.NotAWord)
        assertTrue(Dictionary.plan(" \n ", 0) === Dictionary.Plan.Hidden); assertTrue(Dictionary.plan(null, 0) === Dictionary.Plan.Hidden)
        for (f in listOf(SAD.FLAG_IS_PASSWORD, SAD.FLAG_IS_EDITABLE, SAD.FLAG_IS_COLLAPSED)) assertTrue(Dictionary.plan("book", f) === Dictionary.Plan.Hidden)
        assertEquals("don't", (Dictionary.plan("don\u2019t", 0) as Dictionary.Plan.Word).word)
    }
    @Test fun parseKeepsEnglishPlainTextBounded() {
        val f = Dictionary.parse(sample) as Dictionary.Result.Found
        assertEquals(2, f.entries.size); assertEquals("Noun", f.entries[0].pos); assertEquals(listOf("A small & round thing."), f.entries[0].defs.map { it.text }); assertTrue(f.entries[0].defs[0].examples.isEmpty())
        assertFalse(f.entries.any { it.defs.any { d -> d.text.contains("hors") || d.text.contains("<") } })
        assertTrue(Dictionary.parse("{}") === Dictionary.Result.NotFound); assertTrue(Dictionary.parse("not json") === Dictionary.Result.Bad); assertTrue(Dictionary.parse("""{"en":[{"definitions":[]}]}""") === Dictionary.Result.NotFound)
        val big = """{"en":[""" + (1..20).joinToString(",") { """{"partOfSpeech":"N","definitions":[""" + (1..20).joinToString(",") { "{\"definition\":\"" + "x".repeat(900) + "\"}" } + "]}" } + "]}"
        val g = Dictionary.parse(big) as Dictionary.Result.Found; assertEquals(8, g.entries.size); assertEquals(6, g.entries[0].defs.size); assertTrue(g.entries[0].defs[0].text.length <= 400)
    }
    @Test fun urlsAreEncodedAndOnTheOneHost() {
        assertEquals("https://en.wiktionary.org/api/rest_v1/page/definition/ice%20cream", Dictionary.apiUrl("ice cream")); assertEquals("https://en.wiktionary.org/wiki/ice_cream", Dictionary.entryUrl("ice cream"))
        assertTrue(Dictionary.apiUrl("a/b?c#d").startsWith("https://en.wiktionary.org/api/rest_v1/page/definition/a%2Fb%3Fc%23d"))
    }
    @Test fun lookupOutcomesAndLowercaseRetryOnce() {
        val urls = ArrayList<String>()
        assertTrue(Dictionary.lookup("Book") { urls.add(it); if (it.endsWith("/Book")) Dictionary.Reply(404, null) else Dictionary.Reply(200, sample) } is Dictionary.Result.Found); assertEquals(2, urls.size)
        urls.clear(); assertTrue(Dictionary.lookup("zzzq") { urls.add(it); Dictionary.Reply(404, null) } === Dictionary.Result.NotFound); assertEquals(1, urls.size)
        assertTrue(Dictionary.lookup("a") { Dictionary.Reply(429, null) } === Dictionary.Result.Busy); assertTrue(Dictionary.lookup("a") { Dictionary.Reply(503, null) } === Dictionary.Result.Busy)
        assertTrue(Dictionary.lookup("a") { Dictionary.Reply(500, null) } === Dictionary.Result.Bad); assertTrue(Dictionary.lookup("a") { Dictionary.Reply(200, null) } === Dictionary.Result.Bad)
        assertTrue(Dictionary.lookup("a") { throw java.io.IOException("x") } === Dictionary.Result.Offline)
    }
    @Test fun boundedReadAndRealRequestRefusesOtherHosts() {
        assertNotNull(Dictionary.readBounded(java.io.ByteArrayInputStream(ByteArray(1000)))); assertNull(Dictionary.readBounded(java.io.ByteArrayInputStream(ByteArray(Dictionary.MAX_BYTES + 1))))
        for (u in listOf("http://en.wiktionary.org/x", "https://evil.org/x", "https://en.wiktionary.org.evil.org/x")) assertTrue(u, try { Dictionary.httpGet(u); false } catch (e: IllegalArgumentException) { true })
    }
    @Test fun sheetTextHasSourceLicenseAndNoMarkup() {
        val t = DefineText.render(Dictionary.parse(sample), "book") { "SRC" }
        assertTrue(t.contains("Noun\n1. A small & round thing.")); assertTrue(t.contains("https://en.wiktionary.org/wiki/book")); assertTrue(t.contains("creativecommons.org/licenses/by-sa/4.0")); assertFalse(t.contains("not shown"))
    }

    private fun sel(text: String?, flags: Int): Selection { val c = Selection::class.java.getDeclaredConstructor().apply { isAccessible = true }.newInstance(); Selection::class.java.getField("text").apply { isAccessible = true }.set(c, text); Selection::class.java.getField("flags").apply { isAccessible = true }.set(c, flags); return c }
    private fun give(d: SelSearch.Delegate, s: Selection?, url: String?) { org.mozilla.geckoview.BasicSelectionActionDelegate::class.java.getDeclaredField("mSelection").apply { isAccessible = true }.set(d, s); d.forceShownUrl(url) }
    @Test fun offeredOnlyWhenLiveNormalTabWordAndAsksBeforeAnyRequest() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = PI.fld("cur").get(a) as MainActivity.Tab; t.url = "https://news.site.org/s"
        val d = t.session.selectionActionDelegate as SelSearch.Delegate; var calls = 0; a.defineLookup = { calls++; Dictionary.Result.NotFound }
        give(d, sel("book", 0), t.url)
        Dictionary.live = false; assertFalse(d.tAvail(SelSearch.DEFINE_ACTION))
        try {
            Dictionary.live = true; assertTrue(d.tAvail(SelSearch.DEFINE_ACTION)); give(d, sel("12345", 0), t.url); assertFalse(d.tAvail(SelSearch.DEFINE_ACTION))
            give(d, sel("book", 0), t.url); val before = ShadowAlertDialog.getLatestAlertDialog(); d.tAct(SelSearch.DEFINE_ACTION, RoboMenuItem())
            val dlg = ShadowAlertDialog.getLatestAlertDialog(); assertNotSame(before, dlg); assertEquals(0, calls)
            dlg.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle(); assertEquals(0, calls)
            give(d, sel("book", 0), "https://other.org/"); val b2 = ShadowAlertDialog.getLatestAlertDialog(); d.tAct(SelSearch.DEFINE_ACTION, RoboMenuItem()); assertSame(b2, ShadowAlertDialog.getLatestAlertDialog())   // page changed
            give(d, sel("book", 0), t.url); d.tAct(SelSearch.DEFINE_ACTION, RoboMenuItem()); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick()
            for (i in 1..80) { shadowOf(android.os.Looper.getMainLooper()).idle(); if (calls > 0) break; Thread.sleep(100) }; shadowOf(android.os.Looper.getMainLooper()).idle(); assertEquals(1, calls)
        } finally { Dictionary.live = false }
    }
    @Test fun notOfferedInAPrivateTab() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val m = MainActivity::class.java.getDeclaredMethod("newTab", Boolean::class.javaPrimitiveType, String::class.java, org.mozilla.geckoview.GeckoSession::class.java, String::class.java).apply { isAccessible = true }
        val sess = m.invoke(a, true, null, null, null) as org.mozilla.geckoview.GeckoSession; val d = sess.selectionActionDelegate as SelSearch.Delegate
        val t = PI.fld("cur").get(a) as MainActivity.Tab; t.url = "https://news.site.org/s"; give(d, sel("book", 0), t.url)
        try { Dictionary.live = true; assertFalse(d.tAvail(SelSearch.DEFINE_ACTION)) } finally { Dictionary.live = false }
    }
}

abstract class DefineRender(val tag: String) {
    private fun snap(name: String) {
        val v = ShadowAlertDialog.getLatestAlertDialog().window!!.decorView
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(1000, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(1700, android.view.View.MeasureSpec.AT_MOST)); v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        val b = android.graphics.Bitmap.createBitmap(v.measuredWidth, v.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); v.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots").mkdirs(); java.io.File("/tmp/shots/${name}_$tag.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun go() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = PI.fld("cur").get(a) as MainActivity.Tab
        a.defineLookup = { Dictionary.parse("""{"en":[{"partOfSpeech":"Noun","definitions":[{"definition":"A set of written pages bound together."},{"definition":"A written work published in printed or electronic form."}]},{"partOfSpeech":"Verb","definitions":[{"definition":"To reserve in advance."}]}]}""") }
        Dictionary.live = true
        try {
            a.confirmDefine(t, "book"); snap("confirm")
            ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); Thread.sleep(1500); shadowOf(android.os.Looper.getMainLooper()).idle(); snap("sheet")
        } finally { Dictionary.live = false }
    }
}
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-w360dp-h800dp-xxhdpi")
class RenderDefineEn : DefineRender("en") { @org.junit.Test fun r() = go() }
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "hi-w360dp-h800dp-xxhdpi")
class RenderDefineHi : DefineRender("hi") { @org.junit.Test fun r() = go() }
