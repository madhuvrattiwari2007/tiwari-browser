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

/** Controls on the in-tab pages through the real load-request callback: each toggle and choice changes the stored setting and the page redraws with the new state. Robolectric, not the phone. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class InternalDocControlsTest {
    @org.junit.Before fun inputPagesOn() { InternalDocs.userInputInTab = true }
    @org.junit.After fun resetSensitive() { InternalDocs.sensitiveInTab = false; InternalDocs.userInputInTab = Cfg.IN_TAB_USER_INPUT; InternalDocs.clearDraft() }
    private fun act() = Robolectric.buildActivity(MainActivity::class.java).setup().get()
    private fun cur(a: MainActivity): MainActivity.Tab = MainActivity::class.java.getDeclaredField("cur").apply { isAccessible = true }.get(a) as MainActivity.Tab
    private fun req(uri: String): GeckoSession.NavigationDelegate.LoadRequest {
        val c = GeckoSession.NavigationDelegate.LoadRequest::class.java.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        for ((n, v) in listOf("uri" to uri, "triggerUri" to null, "target" to 0, "isRedirect" to false, "hasUserGesture" to true, "isDirectNavigation" to false))
            GeckoSession.NavigationDelegate.LoadRequest::class.java.getField(n).apply { isAccessible = true }.set(c, v)
        return c
    }
    private fun tap(a: MainActivity, from: String, key: String, v: String): String {
        if (from.startsWith("secure://")) {
            val r = SecureDocs.handle(a.applicationContext, BridgeGate.Msg.Ok("doc", "act", org.json.JSONObject().put("p", from.removePrefix("secure://")).put("q", key).put("v", v)))
            secJson = r.optJSONObject("doc") ?: secJson   // an err reply (rejected/unknown key) leaves the page as-is, like the doc route returning without a reload
            return from
        }
        a.lastDocLoad = null; val t = cur(a); t.url = from
        assertEquals(AllowOrDeny.DENY, t.session.navigationDelegate!!.onLoadRequest(t.session, req("tiwari://do?k=" + key + "&v=" + java.net.URLEncoder.encode(v, "UTF-8"))).let { shadowOf(android.os.Looper.getMainLooper()).idle(); it!!.poll(1000) })
        return a.lastDocLoad ?: from }
    private var secJson: org.json.JSONObject? = null
    private fun secureReady(a: MainActivity, name: String): org.json.JSONObject =
        SecureDocs.handle(a.applicationContext, BridgeGate.Msg.Ok("doc", "ready", org.json.JSONObject().put("p", name))).getJSONObject("doc")
    /** Secure-served pages open through the secure Port in every build now; the host surface for the same builders is SecureDocs. */
    private fun open(a: MainActivity, addr: String): String {
        val pg = InternalPages.resolve(addr)
        if (pg != null && InternalDocs.secureServes(pg)) {
            InternalDocs.clearDraft()   // openInternal clears drafts on entry; this is an entry, not a refresh
            secJson = secureReady(a, InternalDocs.nameOf(pg)); return "secure://" + InternalDocs.nameOf(pg)
        }
        secJson = null; MainActivity::class.java.getDeclaredMethod("load", String::class.java).apply { isAccessible = true }.invoke(a, addr); shadowOf(android.os.Looper.getMainLooper()).idle(); return a.lastDocLoad!!
    }
    private fun bl(u: String) = (if (u.startsWith("secure://")) secJson!! else InternalDoc.parse(u)!!).getJSONArray("b").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
    private fun blk(u: String, key: String) = bl(u).first { it.optString("q") == key }

    @Test fun everyToggleFlipsStoresAndRedraws() {
        for (addr in listOf("tiwari://tab-settings", "tiwari://accessibility", "tiwari://flags", "tiwari://autofill", "tiwari://download-settings", "tiwari://site-settings")) {
            val a = act(); var u = open(a, addr)
            val keys = bl(u).filter { it.optString("k") == "g" }.map { it.getString("q") }; assertTrue("$addr has no toggles", keys.isNotEmpty())
            for (k in keys) {
                val before = blk(u, k).getBoolean("on")
                u = tap(a, u, k, if (before) "0" else "1"); assertEquals("$addr $k flipped", !before, blk(u, k).getBoolean("on"))
                u = tap(a, u, k, if (before) "1" else "0"); assertEquals("$addr $k restored", before, blk(u, k).getBoolean("on"))
            }
        }
    }
    @Test fun everyChoiceSetsAndRedraws() {
        for (addr in listOf("tiwari://accessibility", "tiwari://site-settings")) {
            val a = act(); var u = open(a, addr)
            for (k in bl(u).filter { it.optString("k") == "c" }.map { it.getString("q") }) {
                val n = blk(u, k).getJSONArray("o").length(); val before = blk(u, k).getInt("i"); val target = (before + 1) % n
                u = tap(a, u, k, target.toString()); assertEquals("$addr $k", target, blk(u, k).getInt("i"))
                val n0 = u; u = tap(a, u, k, "99"); assertEquals("out-of-range ignored", target, blk(u, k).getInt("i")); assertEquals(n0.substringBefore('#'), u.substringBefore('#'))
            }
        }
    }
    @Test fun accessibilityScaleReallyStored() { val a = act(); var u = open(a, "tiwari://accessibility"); tap(a, u, "access.scale", "3"); assertEquals(Cfg.textScales[3], Cfg.textScale(a)) }
    @Test fun flagsHaveSearchAndResetAll() {
        val a = act(); var u = open(a, "tiwari://flags"); assertNotNull(InternalDoc.parse(u)!!.optString("f").takeIf { it.isNotEmpty() })
        u = tap(a, u, "flag.reader", "0"); assertFalse(Flags.on(a, Flags.READER)); u = tap(a, u, "flag.speed", "0"); assertFalse(Flags.on(a, Flags.SPEED))
        u = tap(a, u, "flags.reset", ""); assertTrue(Flags.on(a, Flags.READER)); assertTrue(Flags.on(a, Flags.SPEED)); assertTrue(blk(u, "flag.reader").getBoolean("on"))
    }
    @Test fun blockedSitesAddDuplicateRemove() {
        val a = act(); var u = open(a, "tiwari://blocked-sites")
        u = tap(a, u, "blocked.add", "Example.com"); assertEquals(listOf("example.com"), BlockSites.decode(a.getSharedPreferences("tiwari", 0).getString("blocked_sites", null)))
        assertTrue(bl(u).any { it.optString("x") == "example.com" })
        org.robolectric.shadows.ShadowToast.reset(); u = tap(a, u, "blocked.add", "example.com"); assertEquals(1, BlockSites.decode(a.getSharedPreferences("tiwari", 0).getString("blocked_sites", null)).size)
        assertEquals(a.getString(R.string.s_site_already_blocked), org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
        val rm = bl(u).first { it.optString("q").startsWith("blocked.rm.") }.getString("q"); u = tap(a, u, rm, ""); assertTrue(BlockSites.decode(a.getSharedPreferences("tiwari", 0).getString("blocked_sites", null)).isEmpty()); assertFalse(bl(u).any { it.optString("q").startsWith("blocked.rm.") })
    }
    @Test fun removeWithStaleKeyOfAnotherSiteNeverRemovesTheWrongOne() {
        val a = act(); var u = open(a, "tiwari://blocked-sites"); u = tap(a, u, "blocked.add", "a.com"); u = tap(a, u, "blocked.add", "b.com")
        val keyA = bl(u).first { it.optString("x") == "a.com" }.getString("q"); u = tap(a, u, keyA, ""); u = tap(a, u, keyA, "")   // second tap of the same stale control
        assertEquals(listOf("b.com"), BlockSites.decode(a.getSharedPreferences("tiwari", 0).getString("blocked_sites", null)))
    }
    @Test fun controlsDoNothingFromAWebPageOrOtherPage() {
        val a = act(); open(a, "tiwari://accessibility"); val t = cur(a); t.url = "https://evil.example/"; a.lastDocLoad = null
        t.session.navigationDelegate!!.onLoadRequest(t.session, req("tiwari://do?k=access.scale&v=3")); shadowOf(android.os.Looper.getMainLooper()).idle(); assertEquals(100, Cfg.textScale(a))
        val u = open(a, "tiwari://tab-settings"); tap(a, u, "access.scale", "3"); assertEquals(100, Cfg.textScale(a))   // a key from another page is not accepted here
    }
    @Test fun appearanceChoicesReallyStored() {
        val a = act(); var u = open(a, "tiwari://appearance"); val pr = a.getSharedPreferences("tiwari", 0)
        u = tap(a, u, "look.theme", "3"); assertEquals("auto", Theme.choice(a))
        u = tap(a, u, "look.theme", "1"); assertEquals("light", Theme.choice(a))
        u = tap(a, u, "look.web", "2"); assertEquals("dark", pr.getString("web_scheme", null))
        u = tap(a, u, "look.look", "1"); assertFalse(Look.fresh(a))
        u = tap(a, u, "look.accent", "2"); assertEquals(Look.ACCENTS[2].first, Look.accentChoice(a))
        u = tap(a, u, "look.cols", "2"); assertEquals(3, pr.getInt("grid_cols", 0))
        u = tap(a, u, "look.cols", "7"); assertEquals(3, pr.getInt("grid_cols", 0)); assertEquals(2, blk(u, "look.cols").getInt("i"))
    }
    @Test fun homepageUrlStyleBackground() {
        val a = act(); var u = open(a, "tiwari://homepage")
        u = tap(a, u, "home.url", "https://example.org/x"); assertEquals("https://example.org/x", Cfg.homepage(a)); assertEquals("https://example.org/x", blk(u, "home.url").getString("v"))
        u = tap(a, u, "home.url", "javascript:alert(1)"); assertEquals("https://example.org/x", Cfg.homepage(a)); assertEquals("javascript:alert(1)", blk(u, "home.url").getString("v"))
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(30)); val t = cur(a); val re = InternalDocs.build(a, InternalPages.Page.HOMEPAGE, "tiwari://homepage")!!; assertEquals("javascript:alert(1)", InternalDoc.parse(InternalDoc.url(re))!!.getJSONArray("b").let { arr -> (0 until arr.length()).map { arr.getJSONObject(it) }.first { it.optString("q") == "home.url" }.getString("v") }); assertNotNull(t)
        u = open(a, "tiwari://homepage"); assertEquals("https://example.org/x", blk(u, "home.url").getString("v"))
        u = tap(a, u, "home.url", "ftp://x"); assertEquals("https://example.org/x", Cfg.homepage(a))
        u = tap(a, u, "home.default", ""); assertEquals("", Cfg.homepage(a))
        u = tap(a, u, "home.style", "1"); assertEquals("old", Cfg.homeStyle(a)); u = tap(a, u, "home.style", "0"); assertEquals("", Cfg.homeStyle(a))
        u = tap(a, u, "home.bg", "3"); assertEquals(3, Cfg.startBg(a)); u = tap(a, u, "home.bg", "9"); assertEquals(3, Cfg.startBg(a))
    }
    @Test fun languagePagesStoreChoices() {
        val a = act(); var u = open(a, "tiwari://languages"); val n = Cfg.langIds.size
        u = tap(a, u, "lang.pref", "1"); assertEquals(Cfg.langIds[1], Cfg.lang(a)); u = tap(a, u, "lang.pref", "999"); assertEquals(Cfg.langIds[1], Cfg.lang(a)); assertTrue(n > 1)
        u = open(a, "tiwari://app-language"); u = tap(a, u, "applang.pick", "2"); assertEquals("hi-IN", AppLang.current())
        u = tap(a, u, "applang.pick", "0"); assertEquals("", AppLang.current())
    }
    @Test fun browsingEngineToggleBangsAndModels() {
        val a = act(); var u = open(a, "tiwari://browsing"); val pr = a.getSharedPreferences("tiwari", 0)
        u = tap(a, u, "browse.engine", "2"); assertEquals("ddg", pr.getString("engine", null))
        u = tap(a, u, "browse.engine", "10"); assertEquals("ddg", pr.getString("engine", null))   // custom chosen with no saved address: ignored
        u = tap(a, u, "browse.custom", "http://bad/%s"); assertEquals("ddg", pr.getString("engine", null)); assertEquals("http://bad/%s", blk(u, "browse.custom").getString("v"))
        u = tap(a, u, "browse.custom", "https://x.example/s?q=%s"); assertEquals("custom", pr.getString("engine", null))
        u = tap(a, u, "browse.desktop", "1"); assertTrue(pr.getBoolean("desktopDefault", false))
        u = tap(a, u, "browse.keepon", "1"); assertTrue(Cfg.keepScreenOn(a)); u = tap(a, u, "browse.bgmedia", "0"); assertFalse(Cfg.bgMedia(a))
        // shortcuts: bad line saves nothing and keeps the text; good line needs the confirm control before it is stored
        u = tap(a, u, "browse.bang.add", "zz\u0001Z only\u0001"); assertNull(pr.getString(CustomBangs.PREF, null)); assertEquals("Z only", blk(u, "browse.bang.add").getJSONArray("m").getJSONObject(1).getString("v"))
        u = tap(a, u, "browse.bang.add", "zz\u0001Zed\u0001https://zed.example/s?q=%s"); assertNull(pr.getString(CustomBangs.PREF, null))
        u = tap(a, u, "browse.bang.add.ok", ""); assertEquals(listOf("zz"), CustomBangs.decode(pr.getString(CustomBangs.PREF, null)).list.map { it.key })
        u = tap(a, u, "browse.bangs.copy", ""); assertTrue((a.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).primaryClip?.getItemAt(0)?.text?.contains("zz") == true)
        u = tap(a, u, "browse.bang.zz.ok", ""); assertEquals(1, CustomBangs.decode(pr.getString(CustomBangs.PREF, null)).list.size)   // confirm without the first tap does nothing
        u = tap(a, u, "browse.bang.zz.ask", ""); u = tap(a, u, "browse.bang.zz.ok", ""); assertEquals(0, CustomBangs.decode(pr.getString(CustomBangs.PREF, null)).list.size)
        u = tap(a, u, "browse.tm.refresh", ""); assertFalse(blk(u, "browse.tm.refresh").optString("x").isEmpty())
    }
    @Test fun solarAppearanceShowsOffWithoutFreshFixAndStatusWithOne() {
        val a = act(); val pr = a.getSharedPreferences("tiwari", 0); var u = open(a, "tiwari://appearance")
        assertTrue(bl(u).none { it.optString("q") == "look.tz" })   // nothing solar is shown until solar is chosen
        u = tap(a, u, "look.theme", "4"); assertEquals("solar", Theme.choice(a))
        assertTrue(bl(u).any { it.optString("q") == "look.tz" })
        assertTrue("off text", bl(u).any { it.toString().contains("OFF") })   // no permission and no fix: clearly off
        assertEquals(androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, androidx.appcompat.app.AppCompatDelegate.getDefaultNightMode())
        shadowOf(a.application).grantPermissions(android.Manifest.permission.ACCESS_COARSE_LOCATION)
        SolarLocation.store(a, 26.91, 75.79, System.currentTimeMillis() - 2 * 60000)
        u = open(a, "tiwari://appearance"); assertTrue("status", bl(u).any { it.toString().contains("Dark from sunset") })
        SolarLocation.store(a, 26.91, 75.79, System.currentTimeMillis() - 20 * 60000)   // older than 15 min: no longer usable
        u = open(a, "tiwari://appearance"); assertTrue(bl(u).any { it.toString().contains("OFF") }); assertTrue(bl(u).none { it.toString().contains("Dark from sunset") })
        u = tap(a, u, "look.tz", "0"); assertEquals("", SolarLocation.tzId(a))
    }
    @Test fun privacyPageControlsStoreAndDeleteNeedsConfirm() {
        val a = act(); var u = open(a, "tiwari://privacy"); val pr = a.getSharedPreferences("tiwari", 0)
        u = tap(a, u, "priv.name", "  Asha  "); assertEquals("Asha", pr.getString("name", null))
        for ((k, get) in listOf<Pair<String, () -> Boolean>>("priv.dnt" to { Cfg.dnt(a) }, "priv.strip" to { Cfg.stripParams(a) }, "priv.social" to { Cfg.socialBlock(a) }, "priv.fonts" to { Cfg.webFonts(a) }, "priv.bounce" to { Cfg.bounce(a) }, "priv.fp" to { Cfg.fingerprint(a) }, "priv.img" to { Cfg.imagesOff(a) }, "priv.preload" to { Cfg.preloadOff(a) }, "priv.jit" to { !Cfg.jitOff(a) })) {
            val before = get(); u = tap(a, u, k, if (before) "0" else "1"); assertEquals("$k stored", !before, get()); assertEquals("$k shown", !before, blk(u, k).getBoolean("on"))
        }
        u = tap(a, u, "priv.https", "2"); assertEquals(2, Cfg.https(a)); u = tap(a, u, "priv.https", "9"); assertEquals(2, Cfg.https(a))
        u = tap(a, u, "priv.cookie", "3"); assertEquals(Cfg.cookieValues[3], Cfg.cookieChosen(a))
        u = tap(a, u, "priv.lock", "1"); assertFalse("no screen lock in the test: stays off", Cfg.lockPrivate(a))
        assertEquals("dns starts off and nothing selected for the user", 0, Cfg.dns(a)); u = tap(a, u, "priv.dns", "9"); assertEquals("out of range ignored", 0, Cfg.dns(a)); u = tap(a, u, "priv.dns", "2"); assertEquals("user choice stored", 2, Cfg.dns(a)); assertEquals(2, blk(u, "priv.dns").getInt("i")); u = tap(a, u, "priv.dns", "0"); assertEquals(0, Cfg.dns(a))
        assertTrue("no password field on the page: the check opens the phone dialog", bl(u).none { it.optString("k") == "n" && it.optString("q") == "priv.pw" } && bl(u).any { it.optString("q") == "priv.pw.native" })
        InternalDocs.installAvail = { false }; u = open(a, "tiwari://privacy"); assertTrue("no key: no switch, honest note", bl(u).none { it.optString("q") == "priv.share" } && bl(u).any { it.toString().contains("no phone-model sharing") })
        InternalDocs.installAvail = { true }; u = open(a, "tiwari://privacy"); assertTrue("key: switch + optional note", bl(u).any { it.optString("q") == "priv.share" } && bl(u).any { it.toString().contains("optional") })
        InternalDocs.installAvail = { InstallInfo.available() }
        // delete: selection alone changes nothing; the first tap only asks, the confirm control does it
        u = tap(a, u, "priv.del0", "1"); u = tap(a, u, "priv.del.ask", ""); assertTrue(bl(u).any { it.optString("q") == "priv.del.ok" })
        u = tap(a, u, "priv.del2", "0"); assertTrue("another tap cancels the confirm", bl(u).none { it.optString("q") == "priv.del.ok" })
        var cleared = 0L
        u = tap(a, u, "priv.del1", "1"); u = tap(a, u, "priv.del.ask", ""); InternalDocs.clearData = { cleared = it }; u = tap(a, u, "priv.del.ok", ""); assertTrue("cookies selected clears engine data", cleared != 0L)
        assertTrue(bl(u).none { it.optString("q") == "priv.del.ok" })
    }

    private fun cp(uri: String, perm: Int, value: Int): GeckoSession.PermissionDelegate.ContentPermission {
        val k = GeckoSession.PermissionDelegate.ContentPermission::class.java
        val c = k.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        for ((n, v) in listOf("uri" to uri, "privateMode" to false, "permission" to perm, "value" to value)) k.getDeclaredField(n).apply { isAccessible = true }.set(c, v)
        return c
    }
    @Test fun sitePermissionsListResetAndRefresh() {
        val a = act(); val item = cp("https://example.org/", GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION, GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW)
        var u = open(a, "tiwari://site-permissions")
        assertFalse("no list before the engine answers", bl(u).any { it.optString("q") == "perm.0" })
        InternalDocs.permCache = listOf(item); secJson = secureReady(a, "perms"); u = "secure://perms"   // a push-refresh round-trip: no entry, no draft clear
        assertTrue(bl(u).any { it.optString("q") == "perm.0" && it.toString().contains("example.org") })
        var reset: GeckoSession.PermissionDelegate.ContentPermission? = null
        InternalDocs.resetPerm = { reset = it }
        tap(a, u, "perm.0", ""); assertSame(item, reset)
        InternalDocs.clearDraft()
    }
    @Test fun settingsHubLinksOpenInTabPages() {
        val a = act(); val u = open(a, "tiwari://settings"); val rows = InternalDoc.parse(u)!!.getJSONArray("b").let { r -> (0 until r.length()).map { r.getJSONObject(it) } }.filter { it.optString("k") == "r" }
        assertTrue(rows.size >= 16)
        for (r in rows) { val addr = r.getString("a"); val o = act(); val v = open(o, addr); assertTrue("$addr is not an in-tab page", InternalDoc.isDocUrl(v) || v.startsWith("secure://")) }   // in-tab on either transport (doc page or secure Port)
    }
    @Test fun recentlyClosedListReopenAndClear() {
        val a = act(); ClosedTabs.current = listOf(ClosedTabs.Entry("A", "https://a.example/"), ClosedTabs.Entry("B", "https://b.example/"))
        var u = open(a, "tiwari://recently-closed"); assertTrue(bl(u).any { it.optString("q") == "closed.1" })
        u = tap(a, u, "closed.clear.ask", ""); assertEquals(2, ClosedTabs.current.size); assertTrue(bl(u).any { it.optString("q") == "closed.clear.ok" })
        u = tap(a, u, "closed.clear.ok", ""); assertTrue(ClosedTabs.current.isEmpty()); assertFalse(bl(u).any { it.optString("q").startsWith("closed.") })
        ClosedTabs.current = listOf(ClosedTabs.Entry("A", "https://a.example/"), ClosedTabs.Entry("B", "https://b.example/"))
        u = open(a, "tiwari://recently-closed"); u = tap(a, u, "closed.0", ""); assertEquals(listOf("https://b.example/"), ClosedTabs.current.map { it.url })
        ClosedTabs.clear()
    }
    @Test fun savedSessionsOpenAndDeleteAreTwoStep() {
        val a = act(); val pr = a.getSharedPreferences("tiwari", 0)
        pr.edit().putString("sessions", TabSessions.encode(listOf(TabSessions.Session("one", 1, listOf("https://a.example/")), TabSessions.Session("two", 2, listOf("https://b.example/"))))).commit()
        var u = open(a, "tiwari://sessions"); assertTrue(bl(u).any { it.optString("q") == "sess.del.1.ask" })
        u = tap(a, u, "sess.del.0.ask", ""); assertEquals(2, TabSessions.decode(pr.getString("sessions", null)).size); assertTrue(bl(u).any { it.optString("q") == "sess.del.0.ok" })
        u = tap(a, u, "sess.del.0.ok", ""); assertEquals(listOf("two"), TabSessions.decode(pr.getString("sessions", null)).map { it.name })
    }
    @Test fun historyListSearchRemoveAndClear() {
        val a = act(); LocalHistory.clear(a)
        LocalHistory.add(a, "https://alpha.example/", "Alpha"); LocalHistory.add(a, "https://beta.example/", "Beta"); LocalHistory.add(a, "https://beta.example/two", "Beta2"); LocalHistory.drain()
        var u = open(a, "tiwari://history"); assertTrue(bl(u).any { it.optString("q") == "hist.open.2" })
        assertTrue("day header with counts", bl(u).any { it.optString("k") == "h" && it.optString("x").contains("\u00B7") })
        u = tap(a, u, "hist.q", "alp"); assertTrue(bl(u).any { it.optString("q") == "hist.open.0" }); assertFalse(bl(u).any { it.optString("q") == "hist.open.1" }); assertTrue(bl(u).any { it.optString("q") == "hist.copyfound" })
        u = tap(a, u, "hist.more.0", ""); u = tap(a, u, "hist.rm.0", ""); assertEquals(2, LocalHistory.all(a).size)
        u = tap(a, u, "hist.q", ""); u = tap(a, u, "hist.more.0", ""); u = tap(a, u, "hist.host.0.ask", ""); assertEquals(2, LocalHistory.all(a).size)
        u = tap(a, u, "hist.host.0.ok", ""); assertTrue(LocalHistory.all(a).isEmpty())
        LocalHistory.add(a, "https://c.example/", "C"); LocalHistory.drain(); u = open(a, "tiwari://history")
        val dayAsk = bl(u).first { it.optString("q").startsWith("hist.day.") && it.optString("q").endsWith(".ask") }.getString("q")
        u = tap(a, u, dayAsk, ""); assertEquals(1, LocalHistory.all(a).size); u = tap(a, u, dayAsk.removeSuffix(".ask") + ".ok", ""); assertTrue(LocalHistory.all(a).isEmpty())
        LocalHistory.add(a, "https://d.example/", "D"); LocalHistory.drain(); u = open(a, "tiwari://history")
        u = tap(a, u, "hist.clr.3.ask", ""); assertEquals(1, LocalHistory.all(a).size); u = tap(a, u, "hist.clr.3.ok", ""); assertTrue(LocalHistory.all(a).isEmpty())
    }
    @Test fun historyExportWritesCsvThroughTheRealCallback() {
        val a = act(); LocalHistory.clear(a); LocalHistory.add(a, "https://alpha.example/", "Alpha"); LocalHistory.drain()
        val f = java.io.File(a.cacheDir, "h.csv"); a.writeHistoryCsv(android.net.Uri.fromFile(f))
        for (i in 0 until 50) { shadowOf(android.os.Looper.getMainLooper()).idle(); if (f.length() > 0) break; Thread.sleep(40) }
        assertTrue(f.readText().contains("alpha.example"))
    }
    @Test fun readLaterSortMoveAndRemove() {
        val a = act(); val pr = a.getSharedPreferences("tiwari", 0)
        BookmarkStore.put(pr, "readlater", listOf(Bookmarks.Entry("B", "https://b.example/"), Bookmarks.Entry("A", "https://a.example/")))
        var u = open(a, "tiwari://read-later"); assertTrue(bl(u).any { it.optString("q") == "rl.rm.1" })
        u = tap(a, u, "rl.sort", ""); assertEquals(1, pr.getInt("rl_sort", 0))
        val first = Bookmarks.sorted(Bookmarks.decode(pr.getString("readlater", null)), 1)[0].url
        u = tap(a, u, "rl.move.0", ""); assertEquals(1, Bookmarks.decode(pr.getString("readlater", null)).size); assertTrue(Bookmarks.decode(pr.getString("bookmarks", null)).any { it.url == first })
        u = tap(a, u, "rl.rm.0", ""); assertTrue(Bookmarks.decode(pr.getString("readlater", null)).isEmpty())
    }
    @Test fun downloadsListFilterRemoveAndClear() {
        val a = act(); val pr = a.getSharedPreferences("tiwari", 0)
        pr.edit().putString("dl_log", DownloadLog.encode(listOf(DownloadLog.Entry(11, "photo.jpg", 2), DownloadLog.Entry(12, "paper.pdf", 1)))).commit()
        var u = open(a, "tiwari://downloads"); assertTrue(bl(u).any { it.optString("q") == "dl.rm.11" } && bl(u).any { it.optString("q") == "dl.rm.12" })
        u = tap(a, u, "dl.q", "pap"); assertFalse(bl(u).any { it.optString("q") == "dl.rm.11" }); u = tap(a, u, "dl.q", "")
        u = tap(a, u, "dl.kind", "1"); assertTrue(bl(u).any { it.optString("q") == "dl.rm.11" }); assertFalse(bl(u).any { it.optString("q") == "dl.rm.12" })
        u = tap(a, u, "dl.rm.11", ""); assertEquals(listOf(12L), DownloadLog.decode(pr.getString("dl_log", null)).map { it.id })
        u = tap(a, u, "dl.clear.ask", ""); assertEquals(1, DownloadLog.decode(pr.getString("dl_log", null)).size); u = tap(a, u, "dl.clear.ok", ""); assertTrue(DownloadLog.decode(pr.getString("dl_log", null)).isEmpty())
    }
    @Test fun storageAndAppAccessPagesShowTheSameRowsAsTheAndroidScreens() {
        val a = act(); val saved = StorageActivity.measure; StorageActivity.measure = { StorageInfo.Size(2048, 3, false) }
        try { val u = open(a, "tiwari://app-storage"); val txt = InternalDoc.parse(u)!!.toString(); assertTrue(txt.contains("2") && bl(u).count { it.optString("k") == "r" } >= 2) } finally { StorageActivity.measure = saved }
        val u2 = open(a, "tiwari://app-access"); assertTrue(bl(u2).any { it.optString("q") == "aa.open" })
    }
    @Test fun downloadsAutoRefreshRunsOnlyWhileDownloadingAndPageIsCurrent() {
        val a = act(); val pr = a.getSharedPreferences("tiwari", 0)
        pr.edit().putString("dl_log", DownloadLog.encode(listOf(DownloadLog.Entry(21, "big.zip", 1)))).commit()
        open(a, "tiwari://downloads"); cur(a).url = "moz-extension://t/page.html?p=downloads"   // the downloads page is secure-transport now
        var redraws = 0; InternalDocs.redraw = { redraws++ }
        fun fake(status: Int) { InternalDocs.dlStates = { es -> es.map { InternalDocs.Dl(it, status, 10, 100, null) } } }
        fake(android.app.DownloadManager.STATUS_SUCCESSFUL); redraws = 0; a.downloadsTick(); assertEquals("no refresh when nothing is running", 0, redraws)
        fake(android.app.DownloadManager.STATUS_RUNNING); redraws = 0; a.downloadsTick(); assertEquals("secure redraw while running", 1, redraws)
        cur(a).url = "https://example.org/"; fake(android.app.DownloadManager.STATUS_RUNNING); redraws = 0; a.downloadsTick(); assertEquals("no refresh when the page is not current", 0, redraws)
        InternalDocs.redraw = null
    }
    @Test fun bookmarksSearchPinMoveRenameFolderAndRemove() {
        val a = act(); val pr = a.getSharedPreferences("tiwari", 0)
        BookmarkStore.put(pr, "bookmarks", listOf(Bookmarks.Entry("Alpha", "https://a.example/"), Bookmarks.Entry("Beta", "https://b.example/")))
        fun cur() = Bookmarks.decode(pr.getString("bookmarks", null))
        var u = open(a, "tiwari://bookmarks"); assertTrue(bl(u).any { it.optString("q") == "bm.open.1" })
        u = tap(a, u, "bm.q", "alp"); assertTrue(bl(u).any { it.optString("q") == "bm.copyfound" }); assertFalse(bl(u).any { it.optString("q") == "bm.open.1" })
        u = tap(a, u, "bm.more.0", ""); u = tap(a, u, "bm.rn.0", ""); u = tap(a, u, "bm.rn.0.go", "Alpha2"); assertTrue(cur().any { it.title == "Alpha2" })
        u = tap(a, u, "bm.pin.0", ""); assertEquals(1, Bookmarks.decodePins(pr.getString("bm_pins", null)).size)
        u = tap(a, u, "bm.mv.0", ""); u = tap(a, u, "bm.mv.0.new", "Work"); assertEquals("Work", cur().first { it.url == "https://a.example/" }.folder)
        assertEquals("pin follows the bookmark", 1, Bookmarks.decodePins(pr.getString("bm_pins", null)).size)
        u = tap(a, u, "bm.q", ""); assertTrue(bl(u).any { it.optString("q") == "bm.fo.0" })
        u = tap(a, u, "bm.fo.0", ""); u = tap(a, u, "bm.more.0", ""); u = tap(a, u, "bm.rm.0", ""); assertEquals(listOf("https://b.example/"), cur().map { it.url })
    }
    @Test fun notesAddEditDeleteKeepLongTextWholeAndRefuseBlank() {
        InternalDocs.sensitiveInTab = true; val a = act(); val pr = a.getSharedPreferences("tiwari", 0); pr.edit().remove("notes").commit()
        var u = open(a, "tiwari://notes")
        u = tap(a, u, "note.new", "   "); assertTrue(Notes.load(a).notes.isEmpty())
        val long = "Title line\n" + "x".repeat(15000)
        u = tap(a, u, "note.new", long); assertEquals(1, Notes.load(a).notes.size); assertEquals(long.trim(), Notes.load(a).notes[0].text)
        val id = Notes.load(a).notes[0].id
        u = tap(a, u, "note.edit.$id", ""); assertTrue(bl(u).any { it.optString("q") == "note.save.$id" && it.optString("v") == long.trim() })
        u = tap(a, u, "note.save.$id", "Short\nbody"); assertEquals("Short\nbody", Notes.load(a).notes[0].text)
        u = tap(a, u, "note.edit.$id", ""); u = tap(a, u, "note.save.$id", "  "); assertEquals("blank keeps the note", "Short\nbody", Notes.load(a).notes[0].text)
        u = tap(a, u, "note.del.$id.ask", ""); assertEquals(1, Notes.load(a).notes.size); u = tap(a, u, "note.del.$id.ok", ""); assertTrue(Notes.load(a).notes.isEmpty())
    }
    @Test fun noteTextStaysOutOfPersistedTabsHistoryAndOtherStoresAndWebPagesCannotDriveIt() {
        InternalDocs.sensitiveInTab = true; val a = act(); val pr = a.getSharedPreferences("tiwari", 0); pr.edit().remove("notes").remove("tabsUrls").commit(); LocalHistory.clear(a)
        val secret = "ZQ-NOTE-" + "k".repeat(300)
        var u = open(a, "tiwari://notes")
        u = tap(a, u, "note.new", secret); assertEquals(1, Notes.load(a).notes.size)
        val id = Notes.load(a).notes[0].id; u = tap(a, u, "note.edit.$id", ""); cur(a).url = u
        MainActivity::class.java.getDeclaredMethod("saveTabs").apply { isAccessible = true }.invoke(a)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertFalse("tab list saved without the note", (pr.getString("tabsUrls", "") ?: "").contains("ZQ-NOTE"))
        assertTrue("not in history", LocalHistory.all(a).none { it.url.contains("ZQ-NOTE") || it.title.contains("ZQ-NOTE") })
        val dir = java.io.File(a.applicationInfo.dataDir); val hits = dir.walkTopDown().filter { it.isFile && it.readText(Charsets.ISO_8859_1).contains("ZQ-NOTE") }.map { it.name }.toList()
        assertTrue("only the notes store holds the text: $hits", hits.all { it == "tiwari.xml" })
        // a web page cannot drive the note keys: the same action from an https page does nothing
        val before = Notes.load(a).notes.size; tap(a, "https://example.org/", "note.new", "injected"); assertEquals(before, Notes.load(a).notes.size)
        // length gates: note keys 20,100, every other key 800, malformed encoding is dropped
        assertNotNull(InternalDoc.actOf("tiwari://do?k=note.new&v=" + "a".repeat(20_100))); assertNull(InternalDoc.actOf("tiwari://do?k=note.new&v=" + "a".repeat(20_101)))
        assertNull(InternalDoc.actOf("tiwari://do?k=flag.reader&v=" + "a".repeat(801))); assertNull(InternalDoc.actOf("tiwari://do?k=bad key&v=1")); assertNull(InternalDoc.actOf("tiwari://other?k=a&v=1"))
        assertNotNull(InternalDoc.actOf("tiwari://do?k=note.new&v=%E0%A4%"))
    }
    @Test fun notesStayOnThePhoneScreenByDefault() { InternalDocs.sensitiveInTab = false; assertFalse(InternalDocs.has(InternalPages.Page.NOTES)) }
    @Test fun dinoOpensAsAnInTabGamePageWithAllLabelsAndNoAction() {
        val a = act(); val u = open(a, "tiwari://dino"); val j = InternalDoc.parse(u)!!
        val g = (0 until j.getJSONArray("b").length()).map { j.getJSONArray("b").getJSONObject(it) }.first { it.getString("k") == "gm" }
        assertEquals(8, g.getJSONArray("l").length()); assertTrue(g.getJSONArray("l").getString(0).contains("%1\$d")); assertTrue(InternalDocs.has(InternalPages.Page.DINO))
    }
}
