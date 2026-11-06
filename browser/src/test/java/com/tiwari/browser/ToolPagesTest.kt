package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoSession
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Auto-clean history and Reminders pages: the controls change real stored state through the load-request path. Robolectric, not the phone. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class ToolPagesTest {
    @org.junit.Before fun inputPagesOn() { InternalDocs.userInputInTab = true; InternalDocs.clearDraft() }
    @org.junit.After fun inputPagesReset() { InternalDocs.userInputInTab = Cfg.IN_TAB_USER_INPUT; InternalDocs.clearDraft() }
    private fun act() = Robolectric.buildActivity(MainActivity::class.java).setup().get()
    private fun cur(a: MainActivity): MainActivity.Tab = MainActivity::class.java.getDeclaredField("cur").apply { isAccessible = true }.get(a) as MainActivity.Tab
    private fun req(uri: String): GeckoSession.NavigationDelegate.LoadRequest {
        val c = GeckoSession.NavigationDelegate.LoadRequest::class.java.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        for ((n, v) in listOf("uri" to uri, "triggerUri" to null, "target" to 0, "isRedirect" to false, "hasUserGesture" to true, "isDirectNavigation" to false))
            GeckoSession.NavigationDelegate.LoadRequest::class.java.getField(n).apply { isAccessible = true }.set(c, v)
        return c
    }
    private var secJson: org.json.JSONObject? = null
    private fun tap(a: MainActivity, from: String, key: String, v: String): String {
        if (from.startsWith("secure://")) {
            val r = SecureDocs.handle(a.applicationContext, BridgeGate.Msg.Ok("doc", "act", org.json.JSONObject().put("p", from.removePrefix("secure://")).put("q", key).put("v", v)))
            secJson = r.optJSONObject("doc") ?: secJson; return from
        }
        a.lastDocLoad = null; val t = cur(a); t.url = from
        assertEquals(AllowOrDeny.DENY, t.session.navigationDelegate!!.onLoadRequest(t.session, req("tiwari://do?k=" + key + "&v=" + java.net.URLEncoder.encode(v, "UTF-8"))).let { shadowOf(android.os.Looper.getMainLooper()).idle(); it!!.poll(1000) })
        return a.lastDocLoad ?: from }
    /** Secure-served pages open through the secure Port in every build now; the host surface for the same builders is SecureDocs. */
    private fun open(a: MainActivity, addr: String): String {
        val pg = InternalPages.resolve(addr)
        if (pg != null && InternalDocs.secureServes(pg)) {
            InternalDocs.clearDraft()
            secJson = SecureDocs.handle(a.applicationContext, BridgeGate.Msg.Ok("doc", "ready", org.json.JSONObject().put("p", InternalDocs.nameOf(pg)))).getJSONObject("doc")
            return "secure://" + InternalDocs.nameOf(pg)
        }
        secJson = null; MainActivity::class.java.getDeclaredMethod("load", String::class.java).apply { isAccessible = true }.invoke(a, addr); shadowOf(android.os.Looper.getMainLooper()).idle(); return a.lastDocLoad!!
    }
    private fun keys(u: String) = (if (u.startsWith("secure://")) secJson!! else InternalDoc.parse(u)!!).getJSONArray("b").let { a -> (0 until a.length()).map { a.getJSONObject(it).optString("q") } }
    private fun pj(u: String) = if (u.startsWith("secure://")) secJson!! else InternalDoc.parse(u)!!
    private fun seedHistory(a: MainActivity, agesDays: List<Int>) {
        val now = System.currentTimeMillis(); val arr = org.json.JSONArray()
        agesDays.forEachIndexed { i, d -> arr.put(org.json.JSONObject().put("u", "https://h.example/$i").put("t", "").put("ts", now - d * 86_400_000L)) }
        java.io.File(a.filesDir, "local_history.json").writeText(arr.toString())
    }

    @Test fun cutoffAndValidation() {
        assertEquals(0, HistoryTidy.valid(5)); assertEquals(30, HistoryTidy.valid(30)); assertEquals(Long.MIN_VALUE, HistoryTidy.cutoff(1_000_000_000L, 0))
        assertEquals(1_000_000_000L - 7 * 86_400_000L, HistoryTidy.cutoff(1_000_000_000L, 7))
    }
    @Test fun offByDefaultNeverDeletes() { val a = act(); seedHistory(a, listOf(400, 1)); assertEquals(0, HistoryTidy.days(a)); assertEquals(0, HistoryTidy.run(a)); assertEquals(2, LocalHistory.all(a).size) }
    @Test fun choiceStoresAndRunDeletesOnlyOlder() {
        val a = act(); seedHistory(a, listOf(200, 40, 3, 1)); var u = open(a, "tiwari://auto-clean")
        u = tap(a, u, "tidy.days", "2")   // 30 days
        assertEquals(30, HistoryTidy.days(a)); assertEquals(2, HistoryTidy.countOlder(a, 30))
        assertEquals(2, HistoryTidy.run(a)); assertEquals(2, LocalHistory.all(a).size)
        u = tap(a, u, "tidy.days", "99"); assertEquals(30, HistoryTidy.days(a))   // out-of-range ignored
    }
    @Test fun manualDeleteNeedsAskThenOk() {
        val a = act(); seedHistory(a, listOf(200, 100, 1)); var u = open(a, "tiwari://auto-clean")
        u = tap(a, u, "tidy.days", "1")   // 7 days
        u = tap(a, u, "tidy.now.ok", ""); assertEquals(3, LocalHistory.all(a).size)   // ok without ask does nothing
        u = tap(a, u, "tidy.now.ask", ""); assertEquals(3, LocalHistory.all(a).size); assertTrue(keys(u).contains("tidy.now.ok"))
        u = tap(a, u, "tidy.now.ok", ""); assertEquals(1, LocalHistory.all(a).size)
    }
    @Test fun remindersListSnoozeDeleteAndDeleteAll() {
        val a = act(); val now = System.currentTimeMillis()
        var l = emptyList<Reminders.Item>()
        for (i in 1..3) { val r = Reminders.put(l, "https://r.example/$i", "R$i", now + i * 3_600_000L) as Reminders.Put.Ok; l = r.list }
        Reminders.save(a, l); var u = open(a, "tiwari://reminders")
        val id1 = Reminders.load(a).first { it.url.endsWith("/1") }.id; val id2 = Reminders.load(a).first { it.url.endsWith("/2") }.id
        assertTrue(keys(u).contains("rem.del.$id1"))
        u = tap(a, u, "rem.s2.$id1", ""); assertTrue(Reminders.load(a).first { it.id == id1 }.due > now + 3 * 3_600_000L)
        u = tap(a, u, "rem.del.$id2", ""); assertEquals(2, Reminders.load(a).size)
        u = tap(a, u, "rem.all.ok", ""); assertEquals(2, Reminders.load(a).size)
        u = tap(a, u, "rem.all.ask", ""); u = tap(a, u, "rem.all.ok", ""); assertEquals(0, Reminders.load(a).size)
    }
    @Test fun downloadRulesToggleStoreAndApplyToRequest() {
        val a = act(); val pr = a.getSharedPreferences("tiwari", 0); var u = open(a, "tiwari://download-rules")
        assertFalse(DownloadRules.wifiOnly(pr)); assertFalse(DownloadRules.noRoaming(pr))
        u = tap(a, u, "dlr.wifi", "1"); assertTrue(DownloadRules.wifiOnly(pr)); assertFalse(DownloadRules.noRoaming(pr))
        u = tap(a, u, "dlr.roam", "1"); assertTrue(DownloadRules.noRoaming(pr))
        val rq = DownloadRules.apply(android.app.DownloadManager.Request(android.net.Uri.parse("https://x.example/f")), pr)
        val f = android.app.DownloadManager.Request::class.java
        assertEquals(android.app.DownloadManager.Request.NETWORK_WIFI, f.getDeclaredField("mAllowedNetworkTypes").apply { isAccessible = true }.getInt(rq))
        assertFalse(f.getDeclaredField("mRoamingAllowed").apply { isAccessible = true }.getBoolean(rq))
        u = tap(a, u, "dlr.wifi", "0"); u = tap(a, u, "dlr.roam", "0")
        val r2 = DownloadRules.apply(android.app.DownloadManager.Request(android.net.Uri.parse("https://x.example/f")), pr)
        assertTrue(f.getDeclaredField("mRoamingAllowed").apply { isAccessible = true }.getBoolean(r2))
    }
    @Test fun linkCleanerStripsShowsAndForgets() {
        val a = act(); var u = open(a, "tiwari://link-cleaner")
        val copied = ArrayList<String>(); InternalDocs.copyLink = { copied.add(it) }
        u = tap(a, u, "lc.in", "https://s.example/p?id=7&utm_source=x&fbclid=abc#top")
        val txt = pj(u).getJSONArray("b").let { b -> (0 until b.length()).map { b.getJSONObject(it).optString("x") } }
        assertTrue(txt.contains("https://s.example/p?id=7#top")); assertTrue(txt.any { it.contains("utm_source") && it.contains("fbclid") })
        InternalDocs.copyLink = { copied.add(it) }; u = tap(a, u, "lc.copy", ""); assertEquals(listOf("https://s.example/p?id=7#top"), copied)
        u = tap(a, u, "lc.in", "javascript:alert(1)"); assertFalse(pj(u).getJSONArray("b").toString().contains("lc.copy"))
        u = tap(a, u, "lc.in", "https://s.example/a?q=1"); u = tap(a, u, "lc.clear", ""); assertFalse(pj(u).getJSONArray("b").toString().contains("lc.copy"))
        assertEquals(listOf("utm_source", "fbclid"), LinkClean.removed("https://s.example/p?id=7&utm_source=x&fbclid=abc#top"))
    }
    @Test fun qrPageMakesCodeForLinksOnlyAndForgets() {
        val a = act(); var u = open(a, "tiwari://qr-code")
        fun has(k: String) = pj(u).getJSONArray("b").let { b -> (0 until b.length()).any { b.getJSONObject(it).optString("k") == k } }
        u = tap(a, u, "qr.in", "javascript:alert(1)"); assertFalse(has("q"))
        u = tap(a, u, "qr.in", "https://example.org/a?b=1"); assertTrue(has("q"))
        val img = pj(u).getJSONArray("b").let { b -> (0 until b.length()).map { b.getJSONObject(it) }.first { it.optString("k") == "q" }.getString("a") }
        assertTrue(img.startsWith("data:image/svg+xml;base64,")); assertNotNull(Qr.svgDataUri("https://example.org/a?b=1"))
        assertNull(Qr.svgDataUri("https://e.example/" + "a".repeat(800)))
        u = tap(a, u, "qr.in", "https://e.example/" + "a".repeat(700)); assertFalse(has("q"))   // too long for a code: no code, never a cut-short link
        u = tap(a, u, "qr.in", "https://example.org/"); u = tap(a, u, "qr.clear", ""); assertFalse(has("q"))
    }
    @Test fun calculatorAndConverterWork() {
        val a = act(); var u = open(a, "tiwari://calculator")
        fun hs() = pj(u).getJSONArray("b").let { b -> (0 until b.length()).map { b.getJSONObject(it) } }
        u = tap(a, u, "calc.in", "12*(3+4)"); assertTrue(hs().any { it.optString("k") == "h" && it.optString("x").contains("84") })
        val copied = ArrayList<String>(); InternalDocs.copyNote = { copied.add(it) }; u = tap(a, u, "calc.copy", ""); assertEquals(1, copied.size); assertTrue(copied[0].contains("84"))
        u = tap(a, u, "calc.in", "5 km to miles"); assertTrue(hs().any { it.optString("k") == "h" && it.optString("x").contains("3.1") })
        u = tap(a, u, "calc.in", "hello world"); assertFalse(hs().any { it.optString("k") == "h" && it.optString("q").isEmpty() && it.optString("x").contains("=") }); assertFalse(hs().any { it.optString("q") == "calc.copy" })
        u = tap(a, u, "calc.in", "2^10"); u = tap(a, u, "calc.clear", ""); assertFalse(hs().any { it.optString("q") == "calc.copy" })
    }
    @Test fun startSitesPinHideRestore() {
        val a = act(); LocalHistory.dirOverride = null; LocalHistory.clear(a); LocalHistory.unhideAll(a); for (h in LocalHistory.pinnedSites(a)) LocalHistory.unpinSite(a, h.first)
        seedHistory(a, listOf(1, 1)); java.io.File(a.filesDir, "local_history.json").writeText(org.json.JSONArray().put(org.json.JSONObject().put("u", "https://seen.example/a").put("t", "").put("ts", System.currentTimeMillis())).toString())
        var u = open(a, "tiwari://start-sites")
        u = tap(a, u, "ss.pin", "https://www.pinned.example/x?y=1"); assertEquals(listOf("pinned.example"), LocalHistory.pinnedSites(a).map { it.first })
        assertEquals("pinned.example", LocalHistory.topSites(a, 10).first().first); assertEquals("https://www.pinned.example/", LocalHistory.topSites(a, 10).first().second)
        u = tap(a, u, "ss.pin", "javascript:alert(1)"); u = tap(a, u, "ss.pin", "https://pinned.example/"); assertEquals(1, LocalHistory.pinnedSites(a).size)
        u = tap(a, u, "ss.hide.0", ""); assertTrue(LocalHistory.hiddenSites(a).contains("pinned.example")); assertFalse(LocalHistory.topSites(a, 10).any { it.first == "pinned.example" })
        u = tap(a, u, "ss.show.0", ""); assertTrue(LocalHistory.hiddenSites(a).isEmpty()); assertEquals("pinned.example", LocalHistory.topSites(a, 10).first().first)
        u = tap(a, u, "ss.unpin.0", ""); assertTrue(LocalHistory.pinnedSites(a).isEmpty())
        for (i in 1..9) LocalHistory.pinSite(a, "https://p$i.example/"); assertEquals(LocalHistory.MAX_PIN, LocalHistory.pinnedSites(a).size)
    }
    @Test fun pinnedSiteReachesTheStartPageAddress() {
        val a = act(); LocalHistory.clear(a); LocalHistory.unhideAll(a); for (h in LocalHistory.pinnedSites(a)) LocalHistory.unpinSite(a, h.first)
        assertTrue(LocalHistory.pinSite(a, "https://pin-on-home.example/"))
        val m = MainActivity::class.java.getDeclaredMethod("homeUrl", Boolean::class.javaPrimitiveType).apply { isAccessible = true }
        val url = m.invoke(a, false) as String
        val s = Regex("[&#]s=([^&]*)").find(url)!!.groupValues[1]
        val json = String(android.util.Base64.decode(s, android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING)); assertTrue(json, json.contains("pin-on-home.example"))
        LocalHistory.hideSite(a, "pin-on-home.example"); val url2 = m.invoke(a, false) as String; assertFalse(url2.contains("&s="))
    }
    @Test fun downloadNameIsMadeSafe() {
        assertEquals("report.pdf", DownloadRules.cleanName("  report.pdf ", "x.bin"))
        assertEquals("x.bin", DownloadRules.cleanName("   ", "x.bin")); assertEquals("x.bin", DownloadRules.cleanName("...", "x.bin")); assertEquals("x.bin", DownloadRules.cleanName("///", "x.bin"))
        assertEquals("a_b_c.txt", DownloadRules.cleanName("a/b\\c.txt", "x.bin")); assertEquals("hidden", DownloadRules.cleanName("..hidden", "x.bin"))
        assertEquals("a_b.txt", DownloadRules.cleanName("a\u0000b.txt", "x.bin"))
        val long = DownloadRules.cleanName("a".repeat(300) + ".pdf", "x.bin"); assertEquals(120, long.length); assertTrue(long.endsWith(".pdf"))
    }
    @Test fun downloadNameUnicodeAndSpoofing() {
        assertEquals("रिपोर्ट अंतिम.pdf", DownloadRules.cleanName("रिपोर्ट अंतिम.pdf", "x.bin"))
        val hi = DownloadRules.cleanName("क".repeat(300) + ".pdf", "x.bin"); assertTrue(hi.endsWith(".pdf")); assertTrue(hi.length <= 120)
        val emoji = DownloadRules.cleanName("\uD83D\uDE00".repeat(80) + ".pdf", "x.bin"); assertTrue(emoji.endsWith(".pdf")); assertFalse(emoji.dropLast(4).any { Character.isSurrogate(it) && false }); for (i in emoji.indices) if (Character.isHighSurrogate(emoji[i])) assertTrue(i + 1 < emoji.length && Character.isLowSurrogate(emoji[i + 1]))
        assertFalse(DownloadRules.cleanName("invoice\u202Efdp.exe", "x.bin").contains('\u202E'))
        assertEquals("a_b.txt", DownloadRules.cleanName("a:b.txt", "x.bin")); assertEquals("x.bin", DownloadRules.cleanName("..", "x.bin"))
        assertEquals(".pdf".length + 116, DownloadRules.cleanName("a".repeat(500) + ".pdf", "x.bin").length)
    }
    @Test fun clearOnStartSwitchesWork() {
        val a = act(); val pr = a.getSharedPreferences("tiwari", 0); seedHistory(a, listOf(1, 2, 400)); pr.edit().putString("dl_log", "[{\"i\":1}]").commit()
        var u = open(a, "tiwari://auto-clean")
        assertEquals(0, HistoryTidy.run(a)); assertEquals(3, LocalHistory.all(a).size); assertNotNull(pr.getString("dl_log", null))   // both off: nothing happens
        u = tap(a, u, "tidy.start.dl", "1"); assertTrue(HistoryTidy.startDownloads(a)); HistoryTidy.run(a); assertNull(pr.getString("dl_log", null)); assertEquals(3, LocalHistory.all(a).size)
        u = tap(a, u, "tidy.start.hist", "1"); assertTrue(HistoryTidy.startHistory(a)); assertEquals(3, HistoryTidy.run(a)); assertEquals(0, LocalHistory.all(a).size)
        u = tap(a, u, "tidy.start.hist", "0"); u = tap(a, u, "tidy.start.dl", "0"); assertFalse(HistoryTidy.startHistory(a)); assertFalse(HistoryTidy.startDownloads(a))
    }
    @Test fun clearOnStartKeepsPinsAndRunsOnlyOnFreshLaunch() {
        val a = act(); LocalHistory.dirOverride = null; for (h in LocalHistory.pinnedSites(a)) LocalHistory.unpinSite(a, h.first)
        assertTrue(LocalHistory.pinSite(a, "https://keep-pin.example/")); seedHistory(a, listOf(1, 2)); HistoryTidy.setStartHistory(a, true)
        HistoryTidy.run(a); assertEquals(0, LocalHistory.all(a).size); assertEquals(listOf("keep-pin.example"), LocalHistory.pinnedSites(a).map { it.first }); assertEquals("keep-pin.example", LocalHistory.topSites(a, 10).first().first)
        MainActivity.startCleanHandled = false
        // rotation / re-creation with saved state: never wipes the live session; a restored session is not a start
        seedHistory(a, listOf(1)); Robolectric.buildActivity(MainActivity::class.java).create(android.os.Bundle()); shadowOf(android.os.Looper.getMainLooper()).idle(); assertEquals(1, LocalHistory.all(a).size)
        // fresh launch runs it once; a second Activity in the same launch does not run it again
        MainActivity.startCleanHandled = false; Robolectric.buildActivity(MainActivity::class.java).create(); shadowOf(android.os.Looper.getMainLooper()).idle(); assertEquals(0, LocalHistory.all(a).size)
        seedHistory(a, listOf(1)); Robolectric.buildActivity(MainActivity::class.java).create(); shadowOf(android.os.Looper.getMainLooper()).idle(); assertEquals(1, LocalHistory.all(a).size)
        // the user leaves (finish) and reopens: that is a new start
        val ctl = Robolectric.buildActivity(MainActivity::class.java).create(); ctl.get().finish(); ctl.destroy(); assertFalse(MainActivity.startCleanHandled)
        Robolectric.buildActivity(MainActivity::class.java).create(); shadowOf(android.os.Looper.getMainLooper()).idle(); assertEquals(0, LocalHistory.all(a).size)
        MainActivity.startCleanHandled = true
        HistoryTidy.setStartHistory(a, false)
    }
    @Test fun startCleanWorkIsSmallAtTheStorageLimits() {
        val a = act(); LocalHistory.dirOverride = null; val now = System.currentTimeMillis(); val arr = org.json.JSONArray()
        for (i in 0 until 500) arr.put(org.json.JSONObject().put("u", "https://h$i.example/" + "p".repeat(150)).put("t", "t".repeat(80)).put("ts", now - i * 1000L))
        java.io.File(a.filesDir, "local_history.json").writeText(arr.toString()); HistoryTidy.setStartHistory(a, true); HistoryTidy.setStartDownloads(a, true)
        val t0 = System.nanoTime(); HistoryTidy.run(a); val ms = (System.nanoTime() - t0) / 1_000_000; HistoryTidy.setStartHistory(a, false); HistoryTidy.setStartDownloads(a, false)
        println("startclean-ms-host=" + ms + " bytes=" + arr.toString().length); assertTrue(ms < 2000)
    }

    /** The shipped default: typed-input pages open as a short explanation. Nothing typed, echoed or computed may reach the page address hash. */
    @Test fun gatedInputPagesNeverPutDraftsOrResultsInTheHash() {
        assertFalse("shipped default must be off", Cfg.IN_TAB_USER_INPUT)
        InternalDocs.userInputInTab = false
        val sample = "https://example.com/p?utm_source=x&token=SAMPLE-fixture-not-real"
        val calc = "98765*4321 SAMPLE-fixture-not-real"
        val cases = listOf(Triple("tiwari://link-cleaner", "lc.in", sample), Triple("tiwari://qr-code", "qr.in", sample), Triple("tiwari://calculator", "calc.in", calc), Triple("tiwari://start-sites", "ss.pin", sample))
        assertFalse("the address-hash input route stays off", Cfg.IN_TAB_USER_INPUT)
        for ((addr, key, v) in cases) {
            val a = act(); val u = open(a, addr)
            assertTrue(addr + " opens on the secure transport", u.startsWith("secure://"))
            assertFalse(addr + " carries no hash at all", u.contains("#") || u.contains("token="))
            val after = tap(a, u, key, v)
            assertFalse(addr + " echoed the entry into any address", java.net.URLDecoder.decode(after, "UTF-8").let { it.contains("SAMPLE-fixture-not-real") || it.contains("98765") })
            SecureDocs.handle(a.applicationContext, BridgeGate.Msg.Ok("doc", "leave", org.json.JSONObject().put("p", InternalDocs.nameOf(InternalPages.resolve(addr)!!))))
            assertEquals(addr + " forgets the entry on leave", "", InternalDocs.draftSummaryForTest())   // field drafts live in memory only and are wiped when the page is left
        }
    }

    /** Lists of the user's own text/addresses are not built in a tab by default: the address opens the phone screen, and no doc (so no hash) is created. */
    @Test fun privateDataListsAreNotBuiltInATabByDefault() {
        InternalDocs.userInputInTab = false
        val a = act(); val pr = a.getSharedPreferences("tiwari", 0)
        BookmarkStore.put(pr, "bookmarks", listOf(Bookmarks.Entry("SAMPLE-fixture-not-real title", "https://sample.example/SAMPLE-fixture-not-real")))
        LocalHistory.add(a, "https://sample.example/SAMPLE-fixture-not-real", "SAMPLE-fixture-not-real"); Thread.sleep(300)
        val pages = listOf(InternalPages.Page.HISTORY, InternalPages.Page.BOOKMARKS, InternalPages.Page.READ_LATER, InternalPages.Page.CLOSED, InternalPages.Page.SESSIONS,
            InternalPages.Page.DOWNLOADS, InternalPages.Page.REMINDERS, InternalPages.Page.PERMS, InternalPages.Page.BLOCKED, InternalPages.Page.HOMEPAGE, InternalPages.Page.PRIVACY, InternalPages.Page.BROWSING)
        for (pg in pages) {
            assertFalse(pg.name + " must not count as an in-tab page", InternalDocs.has(pg))
            assertNull(pg.name + " builds nothing", InternalDocs.build(a, pg, InternalDocs.addrOf(pg)))
        }
        a.lastDocLoad = null
        MainActivity::class.java.getDeclaredMethod("load", String::class.java).apply { isAccessible = true }.invoke(a, "tiwari://bookmarks"); shadowOf(android.os.Looper.getMainLooper()).idle()
        assertNull("no in-tab doc was loaded for bookmarks", a.lastDocLoad)
    }

    /** Counts derived from source with the shipped defaults. Pages that only show the temporary explanation do not count as working in-tab pages. */
    @Test fun countsFromSourceWithShippedDefaults() {
        InternalDocs.userInputInTab = false
        val listed = InternalPages.listed.map { it.second }.distinct()
        val inTab = listed.filter { InternalDocs.has(it) }
        val explanation = listOf(InternalPages.Page.CALC, InternalPages.Page.LINKCLEAN, InternalPages.Page.QRCODE, InternalPages.Page.STARTSITES)
        val working = inTab.filter { it !in explanation }
        println("COUNTS listed=" + listed.size + " inTabIds=" + inTab.size + " workingInTab=" + working.size)
        assertEquals(40, listed.size); assertEquals(24, inTab.size); assertEquals(20, working.size)
        InternalDocs.userInputInTab = true
        assertEquals(36, listed.filter { InternalDocs.has(it) }.size)
    }
}
