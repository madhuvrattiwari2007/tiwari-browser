package com.tiwari.browser

import android.content.Context
import com.tiwari.browser.InternalDoc.B
import com.tiwari.browser.InternalPages.Page

/** The content of each internal page shown inside the tab. A page that is not built here yet (null) still opens its Android screen as before. Values come from the same preferences the Settings screens use. */
object InternalDocs {
    val LICENSE_FILES = listOf("NOTICE.txt", "MPL-2.0.txt", "Apache-2.0.txt", "Android-SDK-License.txt", "Google-Play-Services-third-party-notices.txt", "Leptonica-license.txt", "libpng-LICENSE.txt", "IJG-libjpeg-9f-README.txt")
    fun nameOf(p: Page): String = p.name.lowercase()
    fun addrOf(p: Page): String = InternalPages.listed.firstOrNull { it.second == p }?.first ?: "tiwari://" + nameOf(p)
    /** True for pages that now open inside the tab. */
    /** Pages whose content is private text (notes). Their data would travel in the page address, which is not acceptable for release, so they stay on the phone screen until a message bridge that keeps the text out of the address is built and checked on a phone. Tests turn this on to exercise the page code. */
    @Volatile internal var sensitiveInTab = false
    /** Pages that take typed text or show private browsing data are built only when this is true (default Cfg.IN_TAB_USER_INPUT=false): their text would travel in the page's address hash, which the engine keeps in memory (back list, session state). When false the page opens as a short explanation and no draft, echo or result is built. Tests flip it and reset it. */
    @Volatile internal var userInputInTab = Cfg.IN_TAB_USER_INPUT
    private val SENSITIVE = setOf(Page.NOTES, Page.OFFLINE, Page.PASSGEN, Page.TABS)
    /** Pages that type or list the user's own text/addresses (history, bookmarks, read-later, recently closed, saved sessions, download names, reminders, site permission origins, blocked sites, homepage address). While userInputInTab is false they are NOT built in a tab at all: the address opens the phone screen instead, so none of that text enters a page address hash. (CALC, LINKCLEAN, QRCODE and STARTSITES have no phone screen: they build the explanation page, see userInputInTab.) */
    private val PRIVATE_DATA = setOf(Page.HISTORY, Page.BOOKMARKS, Page.READ_LATER, Page.CLOSED, Page.SESSIONS, Page.DOWNLOADS, Page.REMINDERS, Page.PERMS, Page.BLOCKED, Page.HOMEPAGE, Page.PRIVACY, Page.BROWSING)
    private fun gatedOff(p: Page) = p in PRIVATE_DATA && !userInputInTab
    /** Pages the secure Port may serve: their text goes only over the Port (memory), never in an address. Cfg.SECURE_PAGES ships this transport in every build; engine-side behavior is verified on a phone, not from source. */
    private val SECURE_OK = SENSITIVE + PRIVATE_DATA + setOf(Page.CALC, Page.LINKCLEAN, Page.QRCODE, Page.STARTSITES)
    fun secureServes(p: Page): Boolean = p in SECURE_OK
    fun has(p: Page): Boolean = (p in DONE && !gatedOff(p)) || (sensitiveInTab && p in SENSITIVE)
    private val DONE = setOf(Page.DINO, Page.LIST, Page.ABOUT, Page.ABOUTME, Page.CRASHES, Page.GUIDE, Page.TABSET, Page.ACCESS, Page.FLAGS, Page.AUTOFILL, Page.NOTIF, Page.DLSET, Page.BLOCKED, Page.SITES, Page.APPEARANCE, Page.HOMEPAGE, Page.LANG, Page.APPLANG, Page.BROWSING, Page.PRIVACY, Page.PERMS, Page.SETTINGS, Page.CLOSED, Page.SESSIONS, Page.HISTORY, Page.READ_LATER, Page.DOWNLOADS, Page.STORAGE, Page.APPACCESS, Page.BOOKMARKS, Page.REMINDERS, Page.TIDY, Page.DLRULES, Page.LINKCLEAN, Page.QRCODE, Page.CALC, Page.STARTSITES)

    /** A rejected text input keeps what the user typed for the redraw that follows until the next control tap or a new navigation. */
    @Volatile private var draft: Triple<String, String, Long>? = null
    internal fun draftSummaryForTest(): String = lcIn + qrIn + calcIn
    fun clearDraft() { lcIn = ""; qrIn = ""; calcIn = ""; tbMenuH = null; tbAuthGen++; tbGroupMenu = null; tbSel = null; tbCollapsed.clear(); tbPriv = false; tbQ = ""; pgCur = null; offQ = ""; offRead = null; offRecover = false; histQ = ""; histMore = null; bmQ = ""; bmFolder = null; bmMore = null; bmForm = null; noteEdit = null; dlQ = ""; dlKind = 0; permCache = null; permState = null; draft = null; java.util.Arrays.fill(delSel, false) }
    private fun draftField(i: Int): String = draft?.takeIf { it.first == "browse.bang.add" }?.second?.split('\u0001')?.getOrNull(i) ?: ""
    /** Two-step actions: the first tap names what it would change, a second control (key + ".ok") does it. Cleared by any other tap. */
    @Volatile private var pending: String? = null
    @Volatile private var pgCur: String? = null; @Volatile private var pgLen = 16; private val pgOn = booleanArrayOf(true, true, true, true, false)
    /** What the tabs page needs from the running browser. Tabs are named by an opaque handle that is looked up again on each tap. */
    interface TabsHost {
        class T(val h: Int, val title: String, val url: String, val host: String, val cur: Boolean, val pin: Boolean, val priv: Boolean, val gcol: Int, val gname: String, val gid: String = "")
        fun tabs(): List<T>
        fun thumb(h: Int): String?
        fun privAllowed(): Boolean
        fun open(h: Int); fun close(h: Int); fun pin(h: Int); fun newTab(priv: Boolean)
        fun closeMany(hs: List<Int>); fun setPinned(hs: List<Int>, pinned: Boolean); fun groupNew(hs: List<Int>, name: String, priv: Boolean); fun groupAdd(hs: List<Int>, gid: String)
        fun groups(priv: Boolean): List<Pair<String, String>>
        fun closeAll(priv: Boolean); fun dupCount(priv: Boolean): Int; fun closeDupes(priv: Boolean)
        fun canSort(site: Boolean, priv: Boolean): Boolean; fun sort(site: Boolean, priv: Boolean)
        fun siteGroupCount(): Pair<Int, Int>; fun groupBySite(); fun closedCount(): Int; fun reopenClosed()
        fun curInKind(priv: Boolean): Boolean; fun groupWithCurrent(name: String, priv: Boolean)
        fun bookmarkTabs(hs: List<Int>); fun shareTabs(hs: List<Int>): Boolean
        fun bookmarkAllCount(): Int; fun bookmarkAll(); fun linkCount(): Int; fun copyLinks(); fun shareLinks()
        fun canSaveSession(): Boolean; fun saveSession(name: String): Boolean; fun sessionCount(): Int
        /** Per-tab menu (the native long-press menu): id, label, needs-confirm. */
        fun tabMenu(h: Int): List<Triple<String, String, Boolean>>; fun tabDo(h: Int, id: String)
        fun authPrivate(done: () -> Unit)
        fun columns(): Int; fun renameGroup(gid: String, name: String); fun recolorGroup(gid: String); fun ungroup(gid: String)
        fun staleCount(age: Int): Int; fun closeStale(age: Int); fun clearHistoryAsk(); fun openAddr(addr: String)
    }
    @Volatile var tabsHost: TabsHost? = null
    @Volatile private var tbGroupMenu: String? = null; @Volatile private var tbSel: LinkedHashSet<Int>? = null; private val tbCollapsed = HashSet<String>(); @Volatile private var tbPriv = false; @Volatile private var tbQ = ""
    /** Set by the secure bridge: tells the open secure page to ask again. It carries no content. */
    @Volatile private var tbAuthGen = 0; @Volatile private var tbMenuH: Int? = null
    @Volatile var pushRefresh: (() -> Unit)? = null
    @Volatile var copySecret: ((String) -> Unit)? = null
    /** The generated password lives only here, in memory. Called when the secure page is left or its Port closes. */
    fun wipeSecure() { pgCur = null; tbAuthGen++; tbPriv = false; lcIn = ""; qrIn = ""; calcIn = "" }
    /** Test evidence only: true when no secure page state is held in memory. */
    fun secureStateEmpty(): Boolean = pgCur == null && !tbPriv && lcIn.isEmpty() && qrIn.isEmpty() && calcIn.isEmpty()
    fun authGen(): Int = tbAuthGen
    @Volatile private var lcIn = ""; @Volatile private var qrIn = ""; @Volatile private var calcIn = ""
    @Volatile private var offQ = ""; @Volatile private var offRead: String? = null; @Volatile private var offRecover = false
    @Volatile private var pendingBang: CustomBangs.Entry? = null
    /** Downloaded translate models, filled by the refresh control (the engine answers later); redraw asks the tab to rebuild. */
    @Volatile var modelCache: List<Triple<String, Boolean, Long>>? = null
    @Volatile var redraw: (() -> Unit)? = null
    /** Asks the app to show the Android location permission prompt (set by the main screen). */
    @Volatile var requestLocation: (() -> Unit)? = null
    /** Set by MainActivity: engine data clear (flags), private-tab-lock-off credential prompt, name tag refresh. */
    @Volatile var clearData: ((Long) -> Unit)? = null
    /** Saved site permissions (engine data): loaded by MainActivity's hook, shown here, reset one at a time. */
    @Volatile var permCache: List<org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission>? = null
    @Volatile var permState: String? = null
    @Volatile var curPrivate: () -> Boolean = { false }
    /** Reopen the closed tab at index i only when it still has this address; reopenAll opens every entry and empties the list. */
    @Volatile var closedReopen: ((Int, String) -> Unit)? = null
    @Volatile var copyLink: ((String) -> Unit)? = null
    @Volatile var copyLinks: ((List<String>) -> Unit)? = null
    @Volatile var openPriv: ((String) -> Unit)? = null
    @Volatile var shareLink: ((String) -> Unit)? = null
    @Volatile var exportCsv: (() -> Unit)? = null
    @Volatile private var histMore: String? = null
    class Dl(val e: DownloadLog.Entry, val status: Int, val done: Long, val total: Long, val src: String?)
    @Volatile var dlStates: ((List<DownloadLog.Entry>) -> List<Dl>)? = null
    @Volatile var dlAction: ((String, Long) -> Boolean)? = null   // "open" "share" "retry" "delete" -> true when it worked
    @Volatile var dlFolder: (() -> Unit)? = null
    @Volatile private var dlQ: String = ""
    @Volatile private var dlKind: Int = 0
    @Volatile var shareText: ((String) -> Unit)? = null
    @Volatile var bmImportFile: (() -> Unit)? = null
    @Volatile var bmExportFile: (() -> Unit)? = null
    @Volatile var bmPaste: (() -> Unit)? = null
    @Volatile private var bmQ: String = ""
    @Volatile private var bmFolder: String? = null
    @Volatile private var bmMore: String? = null    // "url|folder" of the entry whose menu is open
    @Volatile private var bmForm: String? = null    // "rename|url|folder", "addr|url|folder", "move|url|folder", "frename|path"
    @Volatile var copyNote: ((String) -> Unit)? = null
    @Volatile private var noteEdit: Long? = null   // id of the note open in the editor
    @Volatile var openUrl: ((String) -> Unit)? = null
    @Volatile private var histQ: String = ""
    @Volatile var sessionOpen: ((List<String>) -> Unit)? = null
    @Volatile var closedReopenAll: (() -> Unit)? = null
    @Volatile var loadPerms: (() -> Unit)? = null
    @Volatile var resetPerm: ((org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission) -> Unit)? = null
    @Volatile var authOff: (() -> Unit)? = null
    @Volatile var nameTag: (() -> Unit)? = null
    private val delSel = booleanArrayOf(false, false, false)
    @Volatile var installAvail: () -> Boolean = { InstallInfo.available() }
    class Made(val doc: InternalDoc.Doc, val acts: Map<String, (String) -> Unit>)
    fun build(c: Context, p: Page, addr: String): InternalDoc.Doc? = make(c, p, addr)?.doc
    /** Same page, but for the secure bridge (private pages allowed there only). */
    /** Marks the blocks added inside as ONE logical item (a label with its controls) so paging never splits it. The markers carry no content and are never sent to the page. */
    private inline fun MutableList<B>.item(block: () -> Unit) { add(B.Gs); block(); add(B.Ge) }
    fun buildSecure(c: Context, p: Page, addr: String): InternalDoc.Doc? = make(c, p, addr, true)?.doc
    fun actSecure(c: Context, p: Page, key: String, value: String): Boolean = p in SECURE_OK && act(c, p, key, value, true)
    /** Status and controls for the sunrise-to-sunset theme, shown only while it is the chosen theme. */
    private fun solarBlocks(c: Context, ch: (String, String, String?, List<String>, Int, (Int) -> Unit) -> B, bt: (String, String, String?, Boolean, () -> Unit) -> B): List<B> {
        if (Theme.choice(c) != "solar") return emptyList()
        val out = ArrayList<B>()
        val loc = SolarLocation.current(c)
        val zone = SolarLocation.zone(c)
        if (loc == null) {
            out.add(B.T(L.t(R.string.s_solar_off)))
            if (!SolarLocation.granted(c)) out.add(bt("look.solar.perm", L.t(R.string.s_solar_allow_btn), null, false) { requestLocation?.invoke() })
        } else {
            val now = System.currentTimeMillis()
            val day = SolarTheme.utcDayStart(now + zone.getOffset(now)) - 0L
            val rise = SolarTheme.sunrise(loc.first, loc.second, day); val set = SolarTheme.sunset(loc.first, loc.second, day)
            val f = java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT).apply { timeZone = zone }
            val stamp = java.text.SimpleDateFormat("d MMM HH:mm", java.util.Locale.ROOT).apply { timeZone = zone }
            out.add(B.T(if (rise == null || set == null) L.t(R.string.s_solar_polar) else L.f(R.string.sf_solar_status, f.format(java.util.Date(set)), f.format(java.util.Date(rise)), zone.id, stamp.format(java.util.Date(loc.third)))))
        }
        val ids = listOf("") + java.util.TimeZone.getAvailableIDs().filter { it.contains('/') && !it.startsWith("Etc/") && !it.startsWith("SystemV/") }.sorted()
        out.add(ch("look.tz", L.t(R.string.s_solar_tz), null, ids.mapIndexed { i, id -> if (i == 0) L.t(R.string.s_tz_auto) else id }, ids.indexOf(SolarLocation.tzId(c)).coerceAtLeast(0)) { SolarLocation.setTz(c, ids[it]) })
        return out
    }
    private fun prefs(c: Context) = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE)
    private fun make(c: Context, p: Page, addr: String, secure: Boolean = false): Made? {
        if ((p !in DONE && !((sensitiveInTab || secure) && p in SENSITIVE)) || (gatedOff(p) && !secure)) return null
        val acts = HashMap<String, (String) -> Unit>()
        fun tg(key: String, label: String, sub: String?, on: Boolean, set: (Boolean) -> Unit): B { acts[key] = { v -> set(v == "1") }; return B.Tg(key, label, sub, on) }
        fun ch(key: String, label: String, sub: String?, opts: List<String>, cur: Int, set: (Int) -> Unit): B { acts[key] = { v -> v.toIntOrNull()?.takeIf { it in opts.indices }?.let(set) }; return B.Ch(key, label, sub, opts, cur) }
        fun bt(key: String, label: String, sub: String?, danger: Boolean = false, run: () -> Unit): B { acts[key] = { _ -> run() }; return B.Bt(key, label, sub, danger) }
        fun ta(key: String, label: String, value: String, btn: String, run: (String) -> Unit): B { acts[key] = run; val d = draft; val shown = if (d != null && d.first == key) d.second else value; return B.Ta(key, label, shown, btn) }
        fun fm(key: String, label: String, fields: List<Triple<String, String, String>>, btn: String, run: (List<String>) -> Unit): B { acts[key] = { v -> run(v.split('\u0001')) }; return B.Fm(key, label, fields, btn) }
        fun inp(key: String, label: String, hint: String, value: String, btn: String, run: (String) -> Unit): B { acts[key] = run; val d = draft; val shown = if (d != null && d.first == key) d.second else value; return B.In(key, label, hint, shown, btn) }
        fun sys(i: android.content.Intent) { try { c.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { android.widget.Toast.makeText(c, L.t(R.string.s_could_not_open_notification_settings), android.widget.Toast.LENGTH_SHORT).show() } }
        L.ctx = c
        val dark = Theme.dark(c)
        fun doc(title: String, blocks: List<B>, search: String? = null) = InternalDoc.Doc(nameOf(p), addr, title, dark, blocks, search)
        val d: InternalDoc.Doc? = when (p) {
            Page.LIST -> doc(L.t(R.string.s_doc_urls_title), buildList {
                add(B.T(L.t(R.string.s_doc_urls_intro)))
                InternalPages.listed.forEach { add(B.Li(it.first, it.first)) }
                add(B.H(L.t(R.string.s_doc_chrome_title)))
                ChromeAddresses.openHosts.forEach { add(B.Li("chrome://$it", "chrome://$it")) }
            })
            Page.ABOUT -> {
                val pi = try { c.packageManager.getPackageInfo(c.packageName, 0) } catch (e: Exception) { null }
                val code = if (android.os.Build.VERSION.SDK_INT >= 28) pi?.longVersionCode else @Suppress("DEPRECATION") pi?.versionCode?.toLong()
                doc(L.t(R.string.s_about_tiwari_browser), listOf(
                    B.Row("Tiwari Browser", L.f(R.string.sf_version, (pi?.versionName ?: "?"), code.toString()), null),
                    B.Row(L.t(R.string.s_engine), L.t(R.string.s_geckoview_web_engine_not_chrome_pages), null),
                    B.Row(L.t(R.string.s_what_it_does), L.t(R.string.s_normal_and_private_tabs_with_tab), null),
                    B.Row(L.t(R.string.s_privacy), L.t(R.string.s_browsing_history_stays_on_this_phone), null),
                    B.Row(L.t(R.string.s_tab_restarts), L.t(R.string.s_tab_restarts_sub), "chrome://crashes"),
                    B.Row(L.t(R.string.s_about_tiwari), L.t(R.string.s_about_me_and_tiwari_browser), "tiwari://about-me"),
                    B.H(L.t(R.string.s_opensource_licenses)),
                    B.T(L.t(R.string.s_web_engine_geckoview_mozilla_public_lice))) +
                    LICENSE_FILES.map { B.Row(it, null, "tiwari://license?f=$it") } +
                    listOf(B.T(L.t(R.string.s_not_tested_yet_on_every_phone))))
            }
            Page.ABOUTME -> {
                val me = try { c.assets.open("about_me.txt").bufferedReader().readText().trim() } catch (e: Exception) { "" }
                val ph = c.resources.getIdentifier("about_photo", "drawable", c.packageName)
                doc(L.t(R.string.s_about_tiwari), buildList {
                    if (ph != 0 || me.isNotEmpty()) {
                        add(B.H(L.t(R.string.s_about_owner)))
                        if (ph != 0) add(B.Photo("about_photo.jpg", L.t(R.string.s_owner_photo)))
                        if (me.isNotEmpty()) add(B.Pre(null, me))
                    }
                    add(B.H(L.t(R.string.s_about_tiwari_browser)))
                    add(B.Row(L.t(R.string.s_about_tiwari_browser), L.t(R.string.s_version_and_what_this_browser_does), "tiwari://version"))
                })
            }
            Page.CRASHES -> {
                Diag.noteExits(c.applicationContext)
                doc(L.t(R.string.s_tab_restarts), listOf(B.T(L.t(R.string.s_tab_restarts_sub)), B.Pre(null, Diag.text(c)), bt("crashes.clear", L.t(R.string.s_clear_log), null, true) { Diag.clear(c) }))
            }
            Page.PRIVACY -> { val pr = prefs(c)
                val ck = Cfg.cookieChosen(c) ?: try { MainActivity.runtime?.settings?.contentBlocking?.cookieBehavior } catch (e: Exception) { null }
                val secure = try { c.getSystemService(android.app.KeyguardManager::class.java)?.isDeviceSecure == true } catch (e: Exception) { false }
                val hm = Cfg.https(c)
                fun ex(bit: Int, t: Int) = tg("priv.ex$bit", L.t(t), L.t(R.string.s_bl_sub) + Cfg.statusNote("blocklists", Cfg.extraOn(c, bit)), Cfg.extraOn(c, bit)) { Cfg.setExtra(c, bit, it) }
                val names = listOf(L.t(R.string.s_browsing_history_on_this_phone), L.t(R.string.s_cookies_and_site_data_signs_you), L.t(R.string.s_cached_images_and_files))
                val origs = BookmarkStore.originals(pr); val bad = BookmarkStore.unreadable(pr)
                doc(L.t(R.string.s_data_and_privacy), buildList {
                    add(B.Row(L.t(R.string.s_private_tabs), L.t(R.string.s_not_saved_to_history_on_this), null))
                    add(inp("priv.name", L.t(R.string.s_your_name), L.t(R.string.s_your_name), pr.getString("name", "") ?: "", L.t(R.string.s_save)) { v -> pr.edit().putString("name", v.trim().take(30)).apply(); nameTag?.invoke() })
                    if (installAvail()) add(tg("priv.share", L.t(R.string.s_share_phone_model), L.t(R.string.s_model_switch_note_sub), InstallInfo.enabled(c)) { InstallInfo.setEnabled(c, it) })
                    add(B.Row(L.t(R.string.s_history_on_this_phone), L.t(R.string.s_view_or_clear), "tiwari://history"))
                    add(B.H(L.t(R.string.s_delete_browsing_data)))
                    names.forEachIndexed { i, n -> add(tg("priv.del$i", n, null, delSel[i]) { delSel[i] = it }) }
                    add(bt("priv.del.ask", L.t(R.string.s_delete_browsing_data), L.t(R.string.s_choose_what_to_delete_history_cookies), true) { pending = "priv.del" })
                    if (pending == "priv.del") add(bt("priv.del.ok", if (delSel[1]) L.t(R.string.s_deleting_cookies_and_site_data_signs) + " - " + L.t(R.string.s_delete) else L.t(R.string.s_delete), if (delSel.none { it }) L.t(R.string.s_nothing_selected) else null, true) {
                        pending = null
                        if (delSel.none { it }) { android.widget.Toast.makeText(c, L.t(R.string.s_nothing_selected), android.widget.Toast.LENGTH_SHORT).show() } else {
                            if (delSel[0]) LocalHistory.clear(c)
                            if (delSel[1] || delSel[2]) ClosedTabs.clear()
                            var f = 0L
                            if (delSel[1]) f = f or org.mozilla.geckoview.StorageController.ClearFlags.COOKIES or org.mozilla.geckoview.StorageController.ClearFlags.DOM_STORAGES or org.mozilla.geckoview.StorageController.ClearFlags.AUTH_SESSIONS
                            if (delSel[2]) f = f or org.mozilla.geckoview.StorageController.ClearFlags.ALL_CACHES
                            if (f != 0L) clearData?.invoke(f) else android.widget.Toast.makeText(c, L.t(R.string.s_history_deleted), android.widget.Toast.LENGTH_SHORT).show()
                            java.util.Arrays.fill(delSel, false)
                        } })
                    add(B.Row(L.t(R.string.s_privacy_guide), L.t(R.string.s_a_short_check_of_the_privacy), "tiwari://privacy-guide"))
                    if (origs.isNotEmpty()) {
                        add(B.H(L.t(R.string.s_bm_orig_title))); add(B.T(L.t(R.string.s_bm_orig_sub))); add(B.Pre(null, origs.joinToString("\n\n----\n\n")))
                        add(bt("priv.orig.copy", L.t(R.string.s_note_copy), null) { (c.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("bookmarks", origs.joinToString("\n\n----\n\n"))); android.widget.Toast.makeText(c, L.t(R.string.s_copied), android.widget.Toast.LENGTH_SHORT).show() })
                        if (bad > 0) { add(bt("priv.orig.fix.ask", L.t(R.string.s_bm_repair), null, true) { pending = "priv.orig.fix" })
                            if (pending == "priv.orig.fix") add(bt("priv.orig.fix.ok", L.f(R.string.sf_bm_repair_confirm, bad), L.t(R.string.s_bm_repair), true) { pending = null; android.widget.Toast.makeText(c, L.t(if (BookmarkStore.repair(pr)) R.string.s_bm_repaired else R.string.s_bm_save_blocked), android.widget.Toast.LENGTH_LONG).show() }) }
                    }
                    add(B.H(L.t(R.string.s_privacy)))
                    add(ch("priv.cookie", L.t(R.string.s_thirdparty_cookies), null, Cfg.cookieNames.toList(), Cfg.cookieValues.indexOf(ck ?: -1).coerceAtLeast(0)) { Cfg.setCookie(c, Cfg.cookieValues[it]) })
                    add(tg("priv.dnt", L.t(R.string.s_send_global_privacy_control), L.t(R.string.s_sends_the_global_privacy_control_signal), Cfg.dnt(c)) { Cfg.setDnt(c, it) })
                    add(tg("priv.strip", L.t(R.string.s_strip_tracking_params), L.t(R.string.s_strip_tracking_params_sub), Cfg.stripParams(c)) { Cfg.setStripParams(c, it) })
                    add(tg("priv.social", L.t(R.string.s_block_social_trackers), L.t(R.string.s_block_social_trackers_sub), Cfg.socialBlock(c)) { Cfg.setSocialBlock(c, it) })
                    add(tg("priv.fonts", L.t(R.string.s_load_web_fonts), L.t(R.string.s_load_web_fonts_sub), Cfg.webFonts(c)) { Cfg.setWebFonts(c, it) })
                    add(tg("priv.bounce", L.t(R.string.s_bounce_title), L.t(R.string.s_bounce_sub), Cfg.bounce(c)) { Cfg.setBounce(c, it) })
                    add(tg("priv.fp", L.t(R.string.s_block_fingerprinting), L.t(R.string.s_block_fingerprinting_sub), Cfg.fingerprint(c)) { Cfg.setFingerprint(c, it) })
                    add(ex(org.mozilla.geckoview.ContentBlocking.AntiTracking.CRYPTOMINING, R.string.s_bl_crypto)); add(ex(org.mozilla.geckoview.ContentBlocking.AntiTracking.FINGERPRINTING, R.string.s_bl_fp)); add(ex(org.mozilla.geckoview.ContentBlocking.AntiTracking.EMAIL, R.string.s_bl_email))
                    add(tg("priv.img", L.t(R.string.s_img_title), L.t(R.string.s_img_sub) + Cfg.statusNote("images", Cfg.imagesOff(c)), Cfg.imagesOff(c)) { Cfg.setImagesOff(c, it) })
                    add(tg("priv.preload", L.t(R.string.s_stop_preloading_pages), L.t(R.string.s_preload_sub) + Cfg.statusNote("preload", Cfg.preloadOff(c)), Cfg.preloadOff(c)) { Cfg.setPreloadOff(c, it) })
                    add(tg("priv.lock", L.t(R.string.s_lock_private_tabs_when_you_leave), if (secure) L.t(R.string.s_asks_for_your_phone_screen_lock) else if (Cfg.lockPrivate(c)) L.t(R.string.s_this_phone_has_no_screen_lock) else L.t(R.string.s_needs_a_screen_lock_pin_pattern), Cfg.lockPrivate(c)) { on ->
                        if (on) { if (!secure) android.widget.Toast.makeText(c, L.t(R.string.s_set_a_screen_lock_on_the), android.widget.Toast.LENGTH_LONG).show() else Cfg.setLockPrivate(c, true) } else authOff?.invoke() })
                    add(B.H(L.t(R.string.s_security)))
                    add(ch("priv.https", L.t(R.string.s_secure_connections_https), when (hm) { 2 -> L.t(R.string.s_on_for_all_tabs_sites_without); 1 -> L.t(R.string.s_on_for_private_tabs_only); else -> L.t(R.string.s_off_sites_open_as_typed) }, listOf(L.t(R.string.s_off), L.t(R.string.s_private_tabs_only), L.t(R.string.s_all_tabs)), hm.coerceIn(0, 2)) { Cfg.setHttps(c, it) })
                    add(ch("priv.dns", L.t(R.string.s_secure_dns), (if (Cfg.dns(c) == 0) L.t(R.string.s_dns_phone) else Cfg.dnsProviders[Cfg.dns(c) - 1].first + ". " + L.t(R.string.s_dns_pick_note)) + Cfg.statusNote("dns", Cfg.dns(c) != 0), listOf(L.t(R.string.s_off)) + Cfg.dnsProviders.map { it.first }, Cfg.dns(c)) { Cfg.setDns(c, it) })   // same choice and wording as the Android Settings screen; only a tap by the user changes it, and the status note says whether the engine confirmed it
                    add(tg("priv.jit", L.t(R.string.s_javascript_optimization), L.t(R.string.s_jit_sub) + Cfg.statusNote("jit", Cfg.jitOff(c)), !Cfg.jitOff(c)) { Cfg.setJitOff(c, !it) })
                    add(B.Row(L.t(R.string.s_safe_browsing), SbStatus.read(), null))
                    // Password leak check: NOT on this page. A typed password (or its hash) must not travel through the page's internal link, so this opens the phone-native dialog instead.
                    add(bt("priv.pw.native", L.t(R.string.s_pw_check), L.t(R.string.s_pw_check_native_sub)) { try { c.startActivity(android.content.Intent(c, SettingsActivity::class.java).putExtra("page", "privacy").putExtra("dlg", "pw").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { } })
                    add(B.T(L.t(R.string.s_pw_check_note)))
                    add(B.H(L.t(R.string.s_not_available_in_this_build)))
                    add(B.Row(L.t(R.string.s_access_payment_methods), L.t(R.string.s_not_available_this_browser_engine_has), null))
                    add(B.T(L.f(R.string.sf_install_note, if (installAvail()) L.t(R.string.s_install_optional) + " " + L.t(if (InstallInfo.enabled(c)) R.string.s_install_state_on else R.string.s_install_state_off) else L.t(R.string.s_install_unavailable))))
                }) }
            Page.PERMS -> {
                if (permCache == null && permState == null) loadPerms?.invoke()
                fun nm(x: Int) = when (x) { 0 -> L.t(R.string.s_location); 1 -> L.t(R.string.s_notifications); 2 -> L.t(R.string.s_persistent_storage); 4, 5 -> L.t(R.string.s_autoplay); 7 -> L.t(R.string.s_tracking_exceptions); 8 -> L.t(R.string.s_crosssite_storage); else -> L.t(R.string.s_other) }
                fun vl(v: Int) = when (v) { 1 -> L.t(R.string.s_allowed); 2 -> L.t(R.string.s_blocked); else -> L.t(R.string.s_ask) }
                val items = (permCache ?: emptyList()).filter { !it.privateMode && it.permission != org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE && it.permission != org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE }
                doc(L.t(R.string.s_saved_site_permissions), buildList {
                    add(B.T(L.t(R.string.s_site_permissions_tap_to_reset_to)))
                    when {
                        permState != null -> add(B.T(permState!!))
                        permCache == null -> add(B.T(L.t(R.string.s_open_a_tab_first)))
                        items.isEmpty() -> add(B.T(L.t(R.string.s_no_saved_site_permissions)))
                        else -> items.forEachIndexed { i, it -> add(bt("perm.$i", (android.net.Uri.parse(it.uri).host ?: it.uri), nm(it.permission) + " - " + vl(it.value)) { resetPerm?.invoke(it); permCache = null; permState = null }) }
                    }
                    add(bt("perm.reload", L.t(R.string.s_refresh), null) { permCache = null; permState = null; loadPerms?.invoke() })
                })
            }
            Page.SETTINGS -> doc(L.t(R.string.s_settings), listOf(
                B.Row(L.t(R.string.s_data_and_privacy), null, "tiwari://privacy"), B.Row(L.t(R.string.s_privacy_guide), null, "tiwari://privacy-guide"),
                B.Row(L.t(R.string.s_site_settings), null, "tiwari://site-settings"), B.Row(L.t(R.string.s_saved_site_permissions), null, "tiwari://site-permissions"),
                B.Row(L.t(R.string.s_appearance), null, "tiwari://appearance"), B.Row(L.t(R.string.s_home_button), null, "tiwari://homepage"),
                B.Row(L.t(R.string.s_browsing), null, "tiwari://browsing"), B.Row(L.t(R.string.s_tabs_and_tab_groups), null, "tiwari://tab-settings"),
                B.Row(L.t(R.string.s_downloads), null, "tiwari://download-settings"), B.Row(L.t(R.string.s_notifications), null, "tiwari://notifications"),
                B.Row(L.t(R.string.s_autofill_and_passwords), null, "tiwari://autofill"), B.Row(L.t(R.string.s_accessibility), null, "tiwari://accessibility"),
                B.Row(L.t(R.string.s_languages), null, "tiwari://languages"), B.Row(L.t(R.string.s_app_language), null, "tiwari://app-language"),
                B.Row(L.t(R.string.s_flags_title), null, "tiwari://flags"), B.Row(L.t(R.string.s_about_tiwari_browser), null, "tiwari://version")))
            Page.DINO -> doc(L.t(R.string.s_runner_title), listOf(B.Game(listOf(L.t(R.string.sf_runner_score), L.t(R.string.s_runner_hint), L.t(R.string.s_runner_hint_run), L.t(R.string.s_runner_over), L.t(R.string.s_runner_paused), L.t(R.string.s_runner_jump), L.t(R.string.s_runner_pause), L.t(R.string.s_runner_resume)))))
            Page.OFFLINE -> { val st = OfflineStore(java.io.File(c.filesDir, "offline")); val l = st.list()
                fun fb(b: Long) = if (b >= 1_000_000) String.format(java.util.Locale.getDefault(), "%.1f MB", b / 1_000_000.0) else String.format(java.util.Locale.getDefault(), "%d KB", (b + 999) / 1000)
                val df = java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault())
                fun host(u: String) = try { java.net.URI(u).host?.removePrefix("www.") ?: u } catch (e: Exception) { u }
                doc(L.t(R.string.s_off_title), buildList {
                    if (curPrivate()) { add(B.T(L.t(R.string.s_not_saved_to_history))); return@buildList }
                    if (l.unreadable) {
                        add(B.T(L.t(R.string.s_off_unreadable), true))
                        add(bt("off.recover", L.t(R.string.s_off_recover), null) { offRecover = !offRecover })
                        if (offRecover) { val r = st.recovery(); add(B.Pre("index.json", r.indexText)); r.files.forEach { f -> add(B.Pre(f.first + " (" + f.second + " B)", st.readRecovered(f.first) ?: L.t(R.string.s_off_gone))) } }
                        add(bt("off.reset.ask", L.t(R.string.s_off_reset), null, true) { pending = "off.reset" })
                        if (pending == "off.reset") add(bt("off.reset.ok", L.t(R.string.s_off_reset_warn), L.t(R.string.s_delete), true) { pending = null; if (st.clear()) { offRecover = false } })
                        return@buildList
                    }
                    val reading = offRead?.let { id -> l.items.firstOrNull { it.id == id } }
                    if (reading != null) {
                        val body = st.readText(reading)
                        add(bt("off.back", L.t(R.string.s_back), null) { offRead = null })
                        add(B.T(L.f(R.string.sf_off_saved_on, df.format(java.util.Date(reading.savedAt)))))
                        if (reading.gated) add(B.T(L.t(R.string.s_reader_gated_note)))
                        if (body.isNullOrBlank()) add(B.T(L.t(R.string.s_off_gone), true)) else add(B.Rd(ReaderTool.pickTitle(reading.title, reading.url), ReaderTool.paragraphs(body), Cfg.textScale(c)))
                        if (reading.url.startsWith("https://") || reading.url.startsWith("http://")) add(bt("off.orig", L.t(R.string.s_off_open_orig), reading.url) { openUrl?.invoke(reading.url) })
                        add(bt("off.del.ask", L.t(R.string.s_delete), null, true) { pending = "off.del" })
                        if (pending == "off.del") add(bt("off.del.ok", L.t(R.string.s_off_delete_q), L.t(R.string.s_delete), true) { pending = null; if (st.delete(reading.id) || st.find(reading.url) == null) offRead = null })
                        return@buildList
                    }
                    add(B.T(L.t(R.string.s_off_sub)))
                    add(B.T(L.f(R.string.sf_off_stats, l.items.size, fb(st.diskBytes()), fb(OfflineStore.MAX_TOTAL_BYTES.toLong()))))
                    val left = st.leftovers()
                    if (left.isNotEmpty()) {
                        add(B.T(L.f(R.string.sf_off_leftover, left.size, fb(left.sumOf { it.second })), true))
                        add(bt("off.left.ask", L.t(R.string.s_off_leftover_delete), null, true) { pending = "off.left" })
                        if (pending == "off.left") add(bt("off.left.ok", L.f(R.string.sf_off_leftover_q, left.size), L.t(R.string.s_delete), true) { pending = null; st.deleteLeftovers() })
                    }
                    add(inp("off.search", L.t(R.string.s_off_search_hint), L.t(R.string.s_off_search_hint), offQ, L.t(R.string.s_search)) { v -> offQ = OfflineSearch.clean(v) })
                    val q = OfflineSearch.clean(offQ)
                    val hits = if (q.length >= OfflineSearch.MIN) OfflineSearch.run(l.items, { st.readText(it) }, q) else null
                    if (q.isNotEmpty() && hits == null) add(B.T(L.t(R.string.s_off_search_short)))
                    if (hits != null) add(B.T(if (hits.isEmpty()) L.t(R.string.s_off_search_none) else L.f(R.string.sf_off_search_n, hits.size)))
                    if (hits == null && l.items.isEmpty()) add(B.T(L.t(R.string.s_off_none)))
                    val shown = hits?.map { it.item to it.snippet } ?: l.items.map { it to "" }
                    shown.forEach { (it0, sn) -> item { add(bt("off.read." + it0.id, it0.title.ifBlank { host(it0.url) }, host(it0.url) + "  \u2022  " + df.format(java.util.Date(it0.savedAt)) + "  \u2022  " + fb(it0.bytes.toLong()) + (if (sn.isNotBlank()) "\n" + sn else "")) { offRead = it0.id }) }}
                    if (hits == null && l.items.isNotEmpty()) {
                        add(bt("off.all.ask", L.t(R.string.s_off_delete_all), null, true) { pending = "off.all" })
                        if (pending == "off.all") add(bt("off.all.ok", L.f(R.string.sf_off_delete_all_q, l.items.size), L.t(R.string.s_delete), true) { pending = null; st.clear() })
                    }
                }) }
            Page.PASSGEN -> {
                run {   // the phone screen has no private-tab restriction, so none here
                    val pools = PasswordGen.pools(pgOn[0], pgOn[1], pgOn[2], pgOn[3], pgOn[4])
                    if (pgCur == null && pools.isNotEmpty()) pgCur = PasswordGen.make(pgLen, pools, PasswordGen.secure)
                    doc(L.t(R.string.s_pg_title), buildList {
                        add(B.Pre(null, if (pools.isEmpty()) L.t(R.string.s_pg_e_none) else pgCur ?: L.t(R.string.s_pg_e_fail)))
                        add(bt("pg.gen", L.t(R.string.s_pg_gen), null) { pgCur = null })
                        add(bt("pg.copy", L.t(R.string.s_pg_copy), null) { pgCur?.let { copySecret?.invoke(it) } })
                        add(ch("pg.len", L.f(R.string.sf_pg_len, pgLen), null, (PasswordGen.MIN..PasswordGen.MAX).map { it.toString() }, pgLen - PasswordGen.MIN) { i -> pgLen = i + PasswordGen.MIN; pgCur = null })
                        listOf(R.string.s_pg_lower, R.string.s_pg_upper, R.string.s_pg_digits, R.string.s_pg_symbols, R.string.s_pg_noamb).forEachIndexed { i, r ->
                            add(tg("pg.opt.$i", L.t(r), null, pgOn[i]) { on -> pgOn[i] = on; pgCur = null }) }
                        add(B.T(L.t(R.string.s_pg_note)))
                    })
                }
            }
            Page.TABS -> { val h = tabsHost
                if (h == null) doc(L.t(R.string.s_tabs), listOf(B.T(L.t(R.string.s_no_tabs))))
                else { val all = h.tabs(); val nN = all.count { !it.priv }; val nP = all.count { it.priv }
                    if (tbPriv && !h.privAllowed()) tbPriv = false
                    doc(L.t(R.string.s_tabs), buildList {
                        add(bt("tabs.seg.0", L.f(R.string.sf_tabs_n, nN), null) { tbPriv = false })
                        if (privateSegmentVisible(nP)) add(bt("tabs.seg.1", L.f(R.string.sf_private_n, nP), null) { if (h.privAllowed()) tbPriv = true else { val g = ++tbAuthGen; h.authPrivate { if (g == tbAuthGen && h.privAllowed()) { tbPriv = true; pushRefresh?.invoke() } } } })
                        add(bt("tabs.new", if (tbPriv) L.t(R.string.s_new_private_tab) else L.t(R.string.s_new_tab), null) { h.newTab(tbPriv) })
                        add(inp("tabs.q", L.t(R.string.s_search_your_tabs), L.t(R.string.s_search_your_tabs), tbQ, L.t(R.string.s_search)) { v -> tbQ = v.take(200) })
                        val q = tbQ.trim().lowercase()
                        val list = all.filter { it.priv == tbPriv && TabTools.tabMatches(it.title, it.url, it.priv, q) }.sortedByDescending { it.pin }
                        if (tbSel == null) {
                            val kind = all.filter { it.priv == tbPriv }
                            if (h.curInKind(tbPriv)) add(inp("tabs.gcur", L.t(R.string.s_new_group_with_this_tab), L.t(R.string.s_group_name), "", L.t(R.string.s_save)) { v -> val n = v.trim().take(60); if (n.isNotEmpty()) h.groupWithCurrent(n, tbPriv) })
                            if (!tbPriv && h.closedCount() > 0) add(bt("tabs.reopen", L.t(R.string.s_reopen_closed_tab), null) { h.reopenClosed() })
                            if (kind.isNotEmpty()) {
                                add(bt("tabs.closeall.ask", L.t(R.string.s_close_all_tabs), null, true) { pending = "tabs.closeall" })
                                if (pending == "tabs.closeall") { val v = kind.count { !it.pin }; val pn = kind.size - v
                                    if (v == 0) add(B.T(L.t(R.string.s_close_all_keeps_pinned))) else add(bt("tabs.closeall.ok", L.f(if (tbPriv) R.string.sf_close_all_private_n else R.string.sf_close_all_normal_n, v) + (if (pn > 0) "\n" + L.t(R.string.s_close_all_keeps_pinned) else ""), L.t(R.string.s_close_all), true) { pending = null; h.closeAll(tbPriv) }) }
                            }
                            val dn = h.dupCount(tbPriv)
                            if (dn > 0) { add(bt("tabs.dupes.ask", L.t(R.string.s_close_duplicate_tabs), null) { pending = "tabs.dupes" })
                                if (pending == "tabs.dupes") add(bt("tabs.dupes.ok", L.f(R.string.sf_close_duplicates_n, dn), L.t(R.string.s_close), true) { pending = null; h.closeDupes(tbPriv) }) }
                            if (h.canSort(true, tbPriv)) add(bt("tabs.sort.site", L.t(R.string.s_sort_by_site), null) { h.sort(true, tbPriv) })
                            if (h.canSort(false, tbPriv)) add(bt("tabs.sort.title", L.t(R.string.s_sort_by_title), null) { h.sort(false, tbPriv) })
                            val sg = h.siteGroupCount()
                            if (!tbPriv && sg.first > 0) { add(bt("tabs.gsite.ask", L.t(R.string.s_group_by_site), null) { pending = "tabs.gsite" })
                                if (pending == "tabs.gsite") add(bt("tabs.gsite.ok", L.f(R.string.sf_group_by_site_q, sg.first, sg.second), L.t(R.string.s_group_by_site_go)) { pending = null; h.groupBySite() }) }
                            if (!tbPriv && h.bookmarkAllCount() > 0) { add(bt("tabs.bmall.ask", L.t(R.string.s_bookmark_all_tabs), null) { pending = "tabs.bmall" })
                                if (pending == "tabs.bmall") add(bt("tabs.bmall.ok", L.f(R.string.sf_bookmark_all_tabs_q, h.bookmarkAllCount()), L.t(R.string.s_save)) { pending = null; h.bookmarkAll() }) }
                            if (!tbPriv && kind.isNotEmpty() && h.linkCount() > 0) { add(bt("tabs.links.copy", L.t(R.string.s_copy_all_tab_links), null) { h.copyLinks() }); add(bt("tabs.links.share", L.t(R.string.s_share_all_tab_links), null) { h.shareLinks() }) }
                            if (!tbPriv && h.canSaveSession()) add(inp("tabs.sess.save", L.t(R.string.s_save_session), L.t(R.string.s_group_name), "", L.t(R.string.s_save)) { v -> val n = v.trim().take(30); if (n.isNotEmpty()) h.saveSession(n) })
                            if (!tbPriv && h.sessionCount() > 0) add(bt("tabs.sess.open", L.t(R.string.s_saved_sessions), null) { h.openAddr("tiwari://sessions") })
                            if (!tbPriv && kind.size > 1) listOf(R.string.s_age_1h, R.string.s_age_6h, R.string.s_age_1d).forEachIndexed { ai, ar -> val n = h.staleCount(ai)
                                if (n > 0) { add(bt("tabs.stale.$ai.ask", L.t(R.string.s_close_unused_tabs) + ": " + L.t(ar), null, true) { pending = "tabs.stale.$ai" })
                                    if (pending == "tabs.stale.$ai") add(bt("tabs.stale.$ai.ok", L.f(R.string.sf_close_unused_q, n, L.t(ar)), L.t(R.string.s_close), true) { pending = null; h.closeStale(ai) }) } }
                            if (!tbPriv) add(bt("tabs.hist", L.t(R.string.s_clear_browsing_history), null, true) { h.clearHistoryAsk() })
                            add(bt("tabs.settings", L.t(R.string.s_settings), null) { h.openAddr("tiwari://settings") })
                            val vict = list.filter { !it.pin }
                            if (q.isNotEmpty() && vict.isNotEmpty()) { add(bt("tabs.cm.ask", L.f(R.string.sf_close_matching, vict.size), null, true) { pending = "tabs.cm" })
                                if (pending == "tabs.cm") add(bt("tabs.cm.ok", L.f(R.string.sf_close_matching, vict.size), L.t(R.string.s_close), true) { pending = null; h.closeMany(vict.map { it.h }) }) }
                        }
                        val sel = tbSel; val handles = list.map { it.h }
                        list.forEach { t -> acts["tab.open.${t.h}"] = { _ -> val cs = tbSel; if (cs != null) { if (!cs.remove(t.h)) cs.add(t.h) } else h.open(t.h) }; acts["tab.close.${t.h}"] = { _ -> tbSel?.remove(t.h); h.close(t.h) }; acts["tab.pin.${t.h}"] = { _ -> h.pin(t.h) }; acts["tab.menu.${t.h}"] = { _ -> tbMenuH = if (tbMenuH == t.h) null else t.h } }
                        fun cards(l: List<TabsHost.T>) = B.Tc(cols = h.columns(), cards = l.map { t -> B.Tc.Card("tab.${t.h}", t.title.ifBlank { L.t(R.string.s_new_tab) }, if (t.priv) L.t(R.string.s_private_tab) else t.host, h.thumb(t.h) ?: "", t.cur, t.pin, t.gcol, t.gname, sel?.contains(t.h) == true) })
                        tbMenuH?.let { mh -> if (list.none { it.h == mh }) tbMenuH = null }
                        tbMenuH?.let { mh ->
                            val mt = list.first { it.h == mh }
                            add(B.H(mt.title.ifBlank { L.t(R.string.s_new_tab) }))
                            h.tabMenu(mh).forEach { (id, label, danger) ->
                                if (!danger) add(bt("tabs.tm.$mh.$id", label, null) { tbMenuH = null; h.tabDo(mh, id) })
                                else { add(bt("tabs.tm.$mh.$id.ask", label, null, true) { pending = "tabs.tm.$mh.$id" })
                                    if (pending == "tabs.tm.$mh.$id") add(bt("tabs.tm.$mh.$id.ok", label, L.t(R.string.s_close), true) { pending = null; tbMenuH = null; h.tabDo(mh, id) }) }
                            }
                        }
                        if (sel != null) {
                            sel.retainAll(handles.toSet())
                            add(B.T(L.f(R.string.sf_selected_n, sel.size)))
                            add(bt("tabs.sel.all", L.t(R.string.s_select_all), null) { tbSel?.let { it.clear(); it.addAll(handles) } })
                            add(bt("tabs.sel.inv", L.t(R.string.s_invert_selection), null) { tbSel?.let { cs -> val keep = handles.filter { it !in cs }; cs.clear(); cs.addAll(keep) } })
                            if (sel.isNotEmpty()) {
                                add(bt("tabs.sel.site", L.t(R.string.s_select_same_site), null) { tbSel?.let { cs -> val hosts = list.filter { it.h in cs }.map { it.host }.toSet(); cs.addAll(list.filter { it.host in hosts && it.host.isNotEmpty() }.map { it.h }) } })
                                add(bt("tabs.sel.close.ask", L.t(R.string.s_close_selected), null, true) { pending = "tabs.sel.close" })
                                if (pending == "tabs.sel.close") add(bt("tabs.sel.close.ok", L.f(R.string.sf_close_selected_n, sel.size), L.t(R.string.s_close), true) { pending = null; tbSel?.let { cs -> h.closeMany(cs.toList()); cs.clear() }; tbSel = null })
                                add(bt("tabs.sel.bm", L.t(R.string.s_bookmark_tabs), null) { if (tbPriv) pending = "tabs.sel.bm" else tbSel?.let { cs -> h.bookmarkTabs(cs.toList()); cs.clear(); tbSel = null } })
                                if (pending == "tabs.sel.bm" && tbPriv) add(bt("tabs.sel.bm.ok", L.t(R.string.s_private_bookmark_warn), L.t(R.string.s_save)) { pending = null; tbSel?.let { cs -> h.bookmarkTabs(cs.toList()); cs.clear(); tbSel = null } })
                                add(bt("tabs.sel.share", L.t(R.string.s_share_tabs), null) { if (tbPriv) pending = "tabs.sel.share" else tbSel?.let { cs -> h.shareTabs(cs.toList()); cs.clear(); tbSel = null } })
                                if (pending == "tabs.sel.share" && tbPriv) add(bt("tabs.sel.share.ok", L.t(R.string.s_private_share_warn), L.t(R.string.s_share_tabs)) { pending = null; tbSel?.let { cs -> h.shareTabs(cs.toList()); cs.clear(); tbSel = null } })
                                add(bt("tabs.sel.pin", L.t(R.string.s_pin_tabs), null) { tbSel?.let { cs -> h.setPinned(cs.toList(), true); cs.clear() }; tbSel = null })
                                if (list.any { it.h in sel && it.pin }) add(bt("tabs.sel.unpin", L.t(R.string.s_unpin_tabs), null) { tbSel?.let { cs -> h.setPinned(cs.toList(), false); cs.clear() }; tbSel = null })
                                add(inp("tabs.sel.gnew", L.t(R.string.s_add_tabs_to_new_group), L.t(R.string.s_group_name), "", L.t(R.string.s_save)) { v -> val n = v.trim().take(60); if (n.isNotEmpty()) tbSel?.let { cs -> h.groupNew(cs.toList(), n, tbPriv); cs.clear(); tbSel = null } })
                                h.groups(tbPriv).forEach { (gid, gn) -> add(bt("tabs.sel.gadd.$gid", L.t(R.string.s_add_to_existing_group) + ": " + gn, null) { tbSel?.let { cs -> h.groupAdd(cs.toList(), gid); cs.clear(); tbSel = null } }) }
                            }
                            add(bt("tabs.sel.done", L.t(R.string.s_done), null) { tbSel = null })
                        } else if (list.isNotEmpty()) add(bt("tabs.select", L.t(R.string.s_select_tabs), null) { tbSel = LinkedHashSet() })
                        if (list.isEmpty()) add(B.T(L.t(if (q.isEmpty()) (if (tbPriv) R.string.s_no_private_tabs else R.string.s_no_tabs) else R.string.s_no_tabs)))
                        val gids = list.map { it.gid }.filter { it.isNotEmpty() }.distinct()
                        gids.forEach { gid -> val gl = list.filter { it.gid == gid }; val open = gid !in tbCollapsed
                            add(bt("tabs.col.$gid", (if (open) "\u25BE  " else "\u25B8  ") + gl[0].gname + "  (" + gl.size + ")", null) { if (!tbCollapsed.remove(gid)) tbCollapsed.add(gid) })
                            if (open) add(bt("tabs.gmenu.$gid", L.t(R.string.s_group_options), null) { tbGroupMenu = if (tbGroupMenu == gid) null else gid })
                            if (tbGroupMenu == gid) {
                                add(inp("tabs.grename.$gid", L.t(R.string.s_rename_group), L.t(R.string.s_group_name), gl[0].gname, L.t(R.string.s_save)) { v -> val n = v.trim().take(30); if (n.isNotEmpty()) h.renameGroup(gid, n) })
                                val free = list.filter { it.gid.isEmpty() }
                                if (free.isEmpty()) add(B.T(L.t(R.string.s_no_ungrouped_tabs)))
                                else { add(B.H(L.t(R.string.s_add_tab_to_group)))
                                    free.forEach { ft -> add(bt("tabs.gadd.$gid.${ft.h}", ft.title.ifBlank { L.t(R.string.s_new_tab) }, if (ft.priv) L.t(R.string.s_private_tab) else ft.host) { h.groupAdd(listOf(ft.h), gid) }) } }
                                add(bt("tabs.gcolor.$gid", L.t(R.string.s_change_colour), null) { h.recolorGroup(gid) })
                                add(bt("tabs.gungroup.$gid.ask", L.t(R.string.s_ungroup_tabs_tabs_stay_open), null, true) { pending = "tabs.gungroup.$gid" })
                                if (pending == "tabs.gungroup.$gid") add(bt("tabs.gungroup.$gid.ok", L.t(R.string.s_ungroup_tabs_tabs_stay_open), L.t(R.string.s_close), true) { pending = null; tbGroupMenu = null; h.ungroup(gid) })
                            }
                            if (open) add(cards(gl)) }
                        val free = list.filter { it.gid.isEmpty() }; if (free.isNotEmpty()) add(cards(free))
                    }) } }
            Page.CLOSED -> doc(L.t(R.string.s_recent_closed), buildList {
                val l = ClosedTabs.current
                when {
                    curPrivate() -> add(B.T(L.t(R.string.s_not_saved_to_history)))
                    l.isEmpty() -> add(B.T(L.t(R.string.s_nothing_to_clear)))
                    else -> {
                        add(bt("closed.all", L.f(R.string.sf_reopen_all, l.size), null) { closedReopenAll?.invoke() })
                        add(bt("closed.clear.ask", L.t(R.string.s_clear_closed_list), null, true) { pending = "closed.clear" })
                        if (pending == "closed.clear") add(bt("closed.clear.ok", L.t(R.string.s_clear_closed_list) + " (" + l.size + ")", null, true) { pending = null; ClosedTabs.clear() })
                        l.forEachIndexed { i, e -> item { add(bt("closed.$i", e.title.ifBlank { e.url }, e.url) { closedReopen?.invoke(i, e.url) }) }}
                    }
                }
            })
            Page.SESSIONS -> { val pr = prefs(c); doc(L.t(R.string.s_saved_sessions), buildList {
                val l = TabSessions.decode(pr.getString("sessions", null))
                when {
                    curPrivate() -> add(B.T(L.t(R.string.s_not_saved_to_history)))
                    l.isEmpty() -> add(B.T(L.t(R.string.s_nothing_to_clear)))
                    else -> l.forEachIndexed { i, se -> item {
                        val n = se.urls.take(20).size
                        add(bt("sess.open.$i.ask", se.name, L.f(R.string.sf_session_pages, se.urls.size)) { pending = "sess.open.$i" })
                        if (pending == "sess.open.$i") add(bt("sess.open.$i.ok", L.f(R.string.sf_open_all_q, n), L.t(R.string.s_open)) { pending = null; sessionOpen?.invoke(se.urls.take(20)) })
                        add(bt("sess.del.$i.ask", L.t(R.string.s_delete) + " - " + se.name, null, true) { pending = "sess.del.$i" })
                        if (pending == "sess.del.$i") add(bt("sess.del.$i.ok", L.t(R.string.s_delete) + " " + se.name + "?", null, true) { pending = null
                            if (BackupGuard.blocked(pr)) android.widget.Toast.makeText(c, L.t(R.string.s_bk_pending), android.widget.Toast.LENGTH_LONG).show()
                            else pr.edit().putString("sessions", TabSessions.encode(TabSessions.remove(TabSessions.decode(pr.getString("sessions", null)), se.name))).apply() })
                    }}
                }
            })}
            Page.HISTORY -> doc(L.t(R.string.s_history), buildList {
                TestEvidence.log("hist_build curPriv=" + (if (curPrivate()) "1" else "0"))   // run-48 diagnosis: which branch the served page took (TEST_BUILD only; TestEvidence.log no-ops on release)
                if (curPrivate()) add(B.T(L.t(R.string.s_no_history_on_this_phone_private)))
                else {
                    val all = LocalHistory.all(c); val hit = LocalHistory.filter(all, histQ)
                    TestEvidence.log("hist_build entries=" + all.size + " hits=" + hit.size)   // counts only, never content
                    val zone = java.time.ZoneId.systemDefault(); val now = System.currentTimeMillis(); val H = 3600_000L; val D = 86_400_000L
                    add(inp("hist.q", L.t(R.string.s_search_history), L.t(R.string.s_search_history), histQ, L.t(R.string.s_search_history)) { histQ = it.trim(); histMore = null })
                    add(bt("hist.export", L.t(R.string.s_history_export), L.t(R.string.s_history_export_desc)) { exportCsv?.invoke() })
                    val opts = listOf(L.t(R.string.s_clear_last_hour) to { LocalHistory.clearSince(c, now - H); Unit }, L.t(R.string.s_clear_last_day) to { LocalHistory.clearSince(c, now - D); Unit },
                        L.t(R.string.s_clear_older_30) to { LocalHistory.removeOlderThan(c, now - 30L * D); Unit }, L.t(R.string.s_clear_everything) to { LocalHistory.clear(c); Unit })
                    opts.forEachIndexed { i, o ->
                        add(bt("hist.clr.$i.ask", L.t(R.string.s_clear) + " - " + o.first, null, true) { pending = "hist.clr.$i" })
                        if (pending == "hist.clr.$i") add(bt("hist.clr.$i.ok", L.t(R.string.s_clear_browsing_history_6926) + ": " + o.first, null, true) { pending = null; o.second() })
                    }
                    add(B.T(L.t(if (all.isEmpty()) R.string.s_no_history_on_this_phone_private else R.string.s_stored_on_this_phone_only_private)))
                    val top = if (histQ.isBlank()) ListTools.topHosts(all.map { it.url }, 6) else emptyList()
                    if (top.isNotEmpty()) { add(B.T(L.t(R.string.s_most_visited)))
                        top.forEachIndexed { i, (host, cnt) -> add(bt("hist.site.$i", host + " \u00b7 " + cnt, L.f(R.string.sf_filter_by_site, host)) { histQ = host; histMore = null }) } }
                    when {
                        all.isEmpty() -> {}
                        hit.isEmpty() -> add(B.T(L.t(R.string.s_no_matches)))
                        else -> {
                            if (histQ.isNotBlank()) { val urls = TabTools.openAllUrls(hit.map { it.url }, Int.MAX_VALUE)
                                add(bt("hist.copyfound", L.t(R.string.s_copy_these_links), L.f(R.string.sf_pages_found, hit.size)) { copyLinks?.invoke(urls) }) }
                            var lastDay = Long.MIN_VALUE
                            hit.take(100).forEachIndexed { i, it ->
                                val dk0 = ListTools.dayKey(it.ts, zone)
                                if (dk0 != lastDay) { lastDay = dk0
                                    val dd = ListTools.dayDiff(it.ts, now, zone); val st = ListTools.dayStats(hit.map { h -> h.ts to h.url }, dk0, zone)
                                    val nm = (if (dd == 0L) L.t(R.string.s_today) else if (dd == 1L) L.t(R.string.s_yesterday) else java.text.SimpleDateFormat("EEE, dd MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(it.ts)))
                                    add(B.H(nm + "  \u00B7  " + L.f(R.string.sf_day_stats, st.first, st.second)))
                                    val (from, to) = ListTools.dayBounds(it.ts, zone); val inDay = all.filter { h -> h.ts >= from && h.ts < to }
                                    val dayUrls = TabTools.openAllUrls(inDay.map { h -> h.url }, Int.MAX_VALUE)
                                    add(bt("hist.day.$dk0.copy", L.t(R.string.s_copy_these_links) + " (" + dayUrls.size + ")", null) { copyLinks?.invoke(dayUrls) })
                                    add(bt("hist.day.$dk0.ask", L.t(R.string.s_delete_this_day), null, true) { pending = "hist.day.$dk0" })
                                    if (pending == "hist.day.$dk0") add(bt("hist.day.$dk0.ok", L.f(R.string.sf_delete_day_q, inDay.size, nm), L.t(R.string.s_delete_this_day), true) { pending = null; LocalHistory.removeBetween(c, from, to) })
                                }
                                item { add(bt("hist.open.$i", it.title.ifBlank { it.url }, it.url) { openUrl?.invoke(it.url) })
                                add(bt("hist.more.$i", "\u22EF", null) { histMore = if (histMore == it.url + "|" + it.ts) null else it.url + "|" + it.ts })
                                if (histMore == it.url + "|" + it.ts) {
                                    val host = LocalHistory.hostOf(it.url)
                                    add(bt("hist.nt.$i", L.t(R.string.s_open_in_new_tab), null) { sessionOpen?.invoke(listOf(it.url)) })
                                    add(bt("hist.pt.$i", L.t(R.string.s_open_in_private_tab), null) { openPriv?.invoke(it.url) })
                                    add(bt("hist.cp.$i", L.t(R.string.s_copy_link), null) { copyLink?.invoke(it.url) })
                                    add(bt("hist.sh.$i", L.t(R.string.s_share_link), null) { shareLink?.invoke(it.url) })
                                    add(bt("hist.bm.$i", L.t(R.string.s_add_bookmark), null) { val bp = prefs(c)
                                        if (BookmarkStore.put(bp, "bookmarks", Bookmarks.add(Bookmarks.decode(bp.getString("bookmarks", null)), Bookmarks.Entry(it.title, it.url)))) android.widget.Toast.makeText(c, L.t(R.string.s_bookmark_saved), android.widget.Toast.LENGTH_SHORT).show() })
                                    add(bt("hist.rl.$i", L.t(R.string.s_save_link_later), null) { val bp = prefs(c)
                                        if (BookmarkStore.put(bp, "readlater", Bookmarks.add(Bookmarks.decode(bp.getString("readlater", null)), Bookmarks.Entry(it.title, it.url)))) android.widget.Toast.makeText(c, L.t(R.string.s_read_later_saved), android.widget.Toast.LENGTH_SHORT).show() })
                                    add(bt("hist.rm.$i", L.t(R.string.s_history_remove_entry), null, true) { histMore = null; LocalHistory.removeEntry(c, it.url, it.ts) })
                                    if (host != null) { add(bt("hist.host.$i.ask", L.f(R.string.sf_delete_site_history, host), null, true) { pending = "hist.host.$i" })
                                        if (pending == "hist.host.$i") add(bt("hist.host.$i.ok", L.f(R.string.sf_delete_site_history_q, LocalHistory.countHost(c, host), host), L.t(R.string.s_delete), true) { pending = null; histMore = null; LocalHistory.removeHost(c, host) }) }
                                }
                            }}
                        }
                    }
                }
            })
            Page.READ_LATER -> { val pr = prefs(c); doc(L.f(R.string.sf_read_later_n, Bookmarks.decode(pr.getString("readlater", null)).size), buildList {
                val raw = Bookmarks.decode(pr.getString("readlater", null))
                if (curPrivate()) add(B.T(L.t(R.string.s_not_saved_to_history)))
                else if (raw.isEmpty()) add(B.T(L.t(R.string.s_nothing_to_clear)))
                else {
                    val mode = pr.getInt("rl_sort", 0)
                    if (raw.size > 1) add(bt("rl.sort", L.f(R.string.sf_sort_by, L.t(when (mode) { 1 -> R.string.s_sort_oldest; 2 -> R.string.s_sort_az; 3 -> R.string.s_sort_site; else -> R.string.s_sort_newest })), null) { pr.edit().putInt("rl_sort", (mode + 1) % 4).apply() })
                    val urls = TabTools.openAllUrls(raw.map { it.url }, 10)
                    if (urls.size > 1) { add(bt("rl.all.ask", L.t(R.string.s_open_all_bookmarks), null) { pending = "rl.all" })
                        if (pending == "rl.all") add(bt("rl.all.ok", L.f(R.string.sf_open_all_rl_q, urls.size), L.t(R.string.s_open)) { pending = null; sessionOpen?.invoke(urls) }) }
                    Bookmarks.sorted(raw, mode).forEachIndexed { i, e -> item {
                        add(bt("rl.open.$i", e.title.ifBlank { e.url }, e.url) { openUrl?.invoke(e.url) })
                        add(bt("rl.tab.$i", L.t(R.string.s_open_in_new_tab), null) { sessionOpen?.invoke(listOf(e.url)) })
                        add(bt("rl.copy.$i", L.t(R.string.s_copy_link), null) { copyLink?.invoke(e.url) })
                        add(bt("rl.move.$i", L.t(R.string.s_move_to_bookmarks), null) { val (b, l) = TabTools.readLaterToBookmarks(Bookmarks.decode(pr.getString("bookmarks", null)), Bookmarks.decode(pr.getString("readlater", null)), e.url)
                            if (BookmarkStore.put(pr, "bookmarks", b) && BookmarkStore.put(pr, "readlater", l)) android.widget.Toast.makeText(c, L.t(R.string.s_bookmark_saved), android.widget.Toast.LENGTH_SHORT).show() })
                        add(bt("rl.rm.$i", L.t(R.string.s_delete), null, true) { BookmarkStore.put(pr, "readlater", Bookmarks.remove(Bookmarks.decode(pr.getString("readlater", null)), e.url)) })
                    }}
                }
            }) }
            Page.DOWNLOADS -> { val pr = prefs(c); doc(L.t(R.string.s_downloads), buildList {
                add(B.T(L.t(R.string.s_files_downloaded_in_normal_tiwari_browse)))
                val log = DownloadLog.decode(pr.getString("dl_log", null))
                val sortMode = pr.getInt("dl_sort", 0)
                add(inp("dl.q", L.t(R.string.s_search_downloads), L.t(R.string.s_search_downloads), dlQ, L.t(R.string.s_search_downloads)) { dlQ = it.trim() })
                add(bt("dl.sort", L.f(R.string.sf_sort_by, L.t(when (sortMode) { 1 -> R.string.s_sort_oldest; 2 -> R.string.s_sort_az; else -> R.string.s_sort_newest })), null) { pr.edit().putInt("dl_sort", (sortMode + 1) % 3).apply() })
                add(bt("dl.kind", L.f(R.string.sf_type_filter, L.t(when (dlKind) { 1 -> R.string.s_type_images; 2 -> R.string.s_type_videos; 3 -> R.string.s_type_audio; 4 -> R.string.s_type_docs; 5 -> R.string.s_type_archives; else -> R.string.s_type_all })), null) { dlKind = (dlKind + 1) % 6 })
                if (log.isNotEmpty()) { add(bt("dl.clear.ask", L.t(R.string.s_clear_download_list), L.t(R.string.s_clear_download_list_sub), true) { pending = "dl.clear" })
                    if (pending == "dl.clear") add(bt("dl.clear.ok", L.t(R.string.s_clear) + " (" + log.size + ")", L.t(R.string.s_clear_download_list_sub), true) { pending = null; pr.edit().remove("dl_log").apply() }) }
                add(bt("dl.folder", L.t(R.string.s_open_downloads_folder), null) { dlFolder?.invoke() })
                add(bt("dl.refresh", L.t(R.string.s_refresh), null) { })
                val entries = DownloadLog.sorted(DownloadLog.byKind(DownloadLog.filter(log, dlQ), dlKind), sortMode)
                val states = dlStates?.invoke(entries) ?: entries.map { Dl(it, -1, 0, -1, null) }
                add(bt("dl.failed", L.t(R.string.s_clear_failed_downloads), null) {
                    val bad = (dlStates?.invoke(log) ?: emptyList()).filter { it.status == -1 || it.status == android.app.DownloadManager.STATUS_FAILED }.map { it.e.id }.toSet()
                    if (bad.isEmpty()) android.widget.Toast.makeText(c, L.t(R.string.s_nothing_to_clear), android.widget.Toast.LENGTH_SHORT).show()
                    else pr.edit().putString("dl_log", DownloadLog.encode(DownloadLog.dropIds(log, bad))).apply() })
                fun size(b: Long): String = if (b < 1024) "$b B" else if (b < 1048576) "%.0f KB".format(b / 1024.0) else if (b < 1073741824) "%.1f MB".format(b / 1048576.0) else "%.2f GB".format(b / 1073741824.0)
                if (states.isEmpty()) add(B.T(L.t(if (dlQ.isNotBlank()) R.string.s_no_matches else R.string.s_no_downloads_yet)))
                else {
                    add(B.T(L.f(R.string.sf_downloads_summary, states.size, size(states.filter { it.status == android.app.DownloadManager.STATUS_SUCCESSFUL }.sumOf { maxOf(0L, it.done) }))))
                    for (d in states) { item { val id = d.e.id
                        val st = when (d.status) {
                            android.app.DownloadManager.STATUS_SUCCESSFUL -> L.f(R.string.sf_complete, size(d.done))
                            android.app.DownloadManager.STATUS_FAILED -> L.t(R.string.s_failed)
                            android.app.DownloadManager.STATUS_PAUSED -> "Paused" + if (d.total > 0) " \u00b7 " + (d.done * 100 / d.total) + "%" else ""
                            android.app.DownloadManager.STATUS_PENDING -> "Waiting\u2026"
                            android.app.DownloadManager.STATUS_RUNNING -> "Downloading" + if (d.total > 0) " \u00b7 " + (d.done * 100 / d.total) + "%" else " \u00b7 " + size(d.done)
                            else -> L.t(R.string.s_removed_or_no_longer_available) }
                        add(B.Row(d.e.name, st, null))
                        if (d.status == android.app.DownloadManager.STATUS_SUCCESSFUL) { add(bt("dl.open.$id", L.t(R.string.s_open), null) { if (dlAction?.invoke("open", id) != true) android.widget.Toast.makeText(c, L.t(R.string.s_could_not_open_this_file), android.widget.Toast.LENGTH_SHORT).show() })
                            add(bt("dl.share.$id", L.t(R.string.s_share_file), null) { if (dlAction?.invoke("share", id) != true) android.widget.Toast.makeText(c, L.t(R.string.s_could_not_open_this_file), android.widget.Toast.LENGTH_SHORT).show() }) }
                        if (d.status == android.app.DownloadManager.STATUS_FAILED) add(bt("dl.retry.$id", L.t(R.string.s_try_again), null) { if (dlAction?.invoke("retry", id) != true) android.widget.Toast.makeText(c, L.t(R.string.s_download_failed), android.widget.Toast.LENGTH_SHORT).show() })
                        if (d.src != null && Bookmarks.valid(d.src)) add(bt("dl.copy.$id", L.t(R.string.s_copy_link), null) { copyLink?.invoke(d.src) })
                        add(bt("dl.rm.$id", L.t(R.string.s_remove_from_list_keep_file), null) { pr.edit().putString("dl_log", DownloadLog.encode(DownloadLog.remove(DownloadLog.decode(pr.getString("dl_log", null)), id))).apply() })
                        if (d.status != -1) { add(bt("dl.del.$id.ask", L.t(R.string.s_delete_file), null, true) { pending = "dl.del.$id" })
                            if (pending == "dl.del.$id") add(bt("dl.del.$id.ok", L.f(R.string.sf_delete_file_q, d.e.name), L.t(R.string.s_delete), true) { pending = null
                                android.widget.Toast.makeText(c, L.t(if (dlAction?.invoke("delete", id) == true) R.string.s_file_deleted else R.string.s_could_not_delete_file), android.widget.Toast.LENGTH_SHORT).show() }) }
                    }}
                }
            }) }
            Page.STORAGE -> { val pr = prefs(c); doc(L.t(R.string.s_st_title), buildList {
                add(B.T(L.t(R.string.s_st_intro)))
                fun sized(title: String, sz: StorageInfo.Size?, note: Int) { add(B.Row(title, if (sz == null) L.t(R.string.s_st_unreadable) else L.f(if (sz.partial) R.string.sf_st_size_partial else R.string.sf_st_size, StorageInfo.format(sz.bytes), sz.files), null)); add(B.T(L.t(note))) }
                sized(L.t(R.string.s_st_files), try { StorageActivity.measure(c.filesDir) } catch (e: Exception) { null }, R.string.s_st_files_note)
                sized(L.t(R.string.s_st_cache), try { StorageActivity.measure(c.cacheDir) } catch (e: Exception) { null }, R.string.s_st_cache_note)
                add(B.H(L.t(R.string.s_st_lists)))
                try {
                    add(B.T(L.f(R.string.sf_st_notes, Notes.load(c).notes.size))); add(B.T(L.f(R.string.sf_st_readlater, Bookmarks.decode(pr.getString("readlater", null)).size)))
                    add(B.T(L.f(R.string.sf_st_blocked, BlockSites.decode(pr.getString("blocked_sites", null)).size))); add(B.T(L.f(R.string.sf_st_reminders, Reminders.load(c).size)))
                } catch (e: Exception) { add(B.T(L.t(R.string.s_st_unreadable))) }
                add(B.T(L.t(R.string.s_st_footer)))
            }) }
            Page.APPACCESS -> doc(L.t(R.string.s_aa_title), buildList {
                add(B.T(L.t(R.string.s_aa_intro)))
                val rows = AppAccessActivity.source(c)
                if (rows == null) add(B.T(L.t(R.string.s_aa_unreadable)))
                else rows.forEach { r -> add(B.Row(AppAccess.short(r.name), L.t(AppAccess.stateText(r.state)) + (AppAccess.purpose(r.name)?.let { w -> "\n" + L.t(w) } ?: ""), null)) }
                add(bt("aa.open", L.t(R.string.s_aa_open_android), null) { sys(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", c.packageName, null))) })
                add(bt("aa.refresh", L.t(R.string.s_refresh), null) { })
            })
            Page.BOOKMARKS -> { val pr = prefs(c); doc(L.t(R.string.s_bookmarks), buildList {
                fun cur() = Bookmarks.decode(pr.getString("bookmarks", null))
                fun put(l: List<Bookmarks.Entry>) = BookmarkStore.put(pr, "bookmarks", l)
                val all = cur()
                if (all.isEmpty()) { add(B.T(L.t(R.string.s_no_bookmarks_yet)))
                    add(bt("bm.paste", L.t(R.string.s_paste_links), null) { bmPaste?.invoke() }); add(bt("bm.import", L.t(R.string.s_bm_import_file), null) { bmImportFile?.invoke() })
                } else {
                    add(bt("bm.share", L.t(R.string.s_share_bookmarks), null) { shareText?.invoke(TabTools.bookmarksText(cur())) })
                    add(bt("bm.copyall", L.t(R.string.s_copy_all_links), null) { copyLinks?.invoke(TabTools.linksOnly(cur())) })
                    add(bt("bm.paste", L.t(R.string.s_paste_links), null) { bmPaste?.invoke() }); add(bt("bm.import", L.t(R.string.s_bm_import_file), null) { bmImportFile?.invoke() })
                    add(bt("bm.export", L.t(R.string.s_bm_export_file), null) { bmExportFile?.invoke() })
                    val openUrls = TabTools.openAllUrls(all.map { it.url }, 10)
                    add(bt("bm.all.ask", L.t(R.string.s_open_all_bookmarks), null) { pending = "bm.all" })
                    if (pending == "bm.all") add(bt("bm.all.ok", L.f(R.string.sf_open_all_q, openUrls.size), L.t(R.string.s_open)) { pending = null; sessionOpen?.invoke(openUrls) })
                    val dup = all.size - TabTools.withoutRepeatsIn(all).size
                    if (dup > 0) { add(bt("bm.dup.ask", L.t(R.string.s_remove_dup_bm), null, true) { pending = "bm.dup" })
                        if (pending == "bm.dup") add(bt("bm.dup.ok", L.f(R.string.sf_remove_dup_bm_q, dup), L.t(R.string.s_delete), true) { pending = null; put(TabTools.withoutRepeatsIn(cur())) }) }
                    add(inp("bm.q", L.t(R.string.s_search_bookmarks), L.t(R.string.s_search_bookmarks), bmQ, L.t(R.string.s_search_bookmarks)) { bmQ = it.trim(); bmMore = null })
                    val mode = pr.getInt("bm_sort", 0)
                    add(bt("bm.sort", L.f(R.string.sf_sort_by, L.t(when (mode) { 1 -> R.string.s_sort_oldest; 2 -> R.string.s_sort_az; 3 -> R.string.s_sort_site; else -> R.string.s_sort_newest })), null) { pr.edit().putInt("bm_sort", (mode + 1) % 4).apply() })
                    val pins = Bookmarks.decodePins(pr.getString("bm_pins", null)); val searching = bmQ.isNotBlank(); val folder = bmFolder
                    val scope = if (searching) all else Bookmarks.directIn(all, folder)
                    val shown = Bookmarks.pinnedFirst(Bookmarks.sorted(Bookmarks.filter(scope, bmQ), mode), pins)
                    val kids = if (searching) emptyList() else Bookmarks.childFolders(all, folder)
                    if (!searching && folder != null) add(bt("bm.up", "\u2039 " + L.t(R.string.s_bm_all), folder) { bmFolder = folder.substringBeforeLast(" / ", "").ifEmpty { null } })
                    kids.forEachIndexed { i, (path, n) -> item {
                        add(bt("bm.fo.$i", "\uD83D\uDCC1 " + path.substringAfterLast(" / "), L.f(R.string.sf_bm_n, n)) { bmFolder = path; bmMore = null })
                        add(bt("bm.fr.$i", L.t(R.string.s_bm_rename_folder) + " - " + path.substringAfterLast(" / "), null) { bmForm = "frename|$path" })
                        if (bmForm == "frename|$path") add(fm("bm.fr.$i.go", L.t(R.string.s_bm_rename_folder), listOf(Triple(L.t(R.string.s_bm_folder_hint), "", path)), L.t(R.string.s_save)) { v -> bmForm = null
                            val nl = Bookmarks.renameFolder(cur(), path, v[0])
                            if (nl == null && Bookmarks.cleanFolder(v[0]).isNotEmpty()) android.widget.Toast.makeText(c, L.t(R.string.s_bm_move_exists), android.widget.Toast.LENGTH_LONG).show()
                            else if (nl != null && put(nl) && bmFolder != null && (bmFolder == path || bmFolder!!.startsWith("$path / "))) bmFolder = null })
                        add(bt("bm.fd.$i.ask", L.t(R.string.s_bm_remove_folder_btn) + " - " + path.substringAfterLast(" / "), null, true) { pending = "bm.fd.$i" })
                        if (pending == "bm.fd.$i") add(bt("bm.fd.$i.ok", L.f(R.string.sf_bm_folder_remove_q, path, Bookmarks.countIn(cur(), path)), L.t(R.string.s_bm_remove_folder_btn), true) { pending = null
                            val rf = Bookmarks.removeFolderOnly(cur(), path)
                            if (rf == null) android.widget.Toast.makeText(c, L.t(R.string.s_bm_move_exists), android.widget.Toast.LENGTH_LONG).show()
                            else if (put(rf) && bmFolder != null && (bmFolder == path || bmFolder!!.startsWith("$path / "))) bmFolder = null })
                    }}
                    if (shown.isEmpty() && (searching || kids.isEmpty())) add(B.T(L.t(R.string.s_no_matches)))
                    if (searching && shown.isNotEmpty()) { val urls = TabTools.openAllUrls(shown.map { it.url }, Int.MAX_VALUE)
                        add(bt("bm.copyfound", L.t(R.string.s_copy_these_links), L.f(R.string.sf_pages_found, shown.size)) { copyLinks?.invoke(urls) })
                        add(bt("bm.delfound.ask", L.t(R.string.s_delete_these), null, true) { pending = "bm.delfound" })
                        if (pending == "bm.delfound") add(bt("bm.delfound.ok", L.f(R.string.sf_delete_these_q, shown.size), L.t(R.string.s_delete), true) { pending = null; put(Bookmarks.removePlacements(cur(), shown.map { Bookmarks.key(it.url, it.folder) }.toSet())) }) }
                    shown.forEachIndexed { i, e -> item {
                        val key = e.url + "|" + e.folder; val pinned = Bookmarks.pinKey(e) in pins; val host = TabTools.hostOf(e.url)
                        add(bt("bm.open.$i", (if (pinned) "\u2605 " else "") + e.title.ifBlank { e.url }, e.url) { openUrl?.invoke(e.url) })
                        add(bt("bm.more.$i", "\u22EF", null) { bmMore = if (bmMore == key) null else key; bmForm = null })
                        if (bmMore == key) {
                            add(bt("bm.nt.$i", L.t(R.string.s_open_in_new_tab), null) { sessionOpen?.invoke(listOf(e.url)) })
                            add(bt("bm.cp.$i", L.t(R.string.s_copy_link), null) { copyLink?.invoke(e.url) })
                            add(bt("bm.rn.$i", L.t(R.string.s_rename_bookmark), null) { bmForm = "rename|$key" })
                            if (bmForm == "rename|$key") add(fm("bm.rn.$i.go", L.t(R.string.s_rename_bookmark), listOf(Triple(L.t(R.string.s_rename_bookmark), "", e.title)), L.t(R.string.s_save)) { v -> bmForm = null; put(Bookmarks.renameAt(cur(), e.url, e.folder, v[0])) })
                            if (!curPrivate()) { add(bt("bm.sh.$i", L.t(R.string.s_share_link), null) { shareText?.invoke(e.url) }); add(bt("bm.pt.$i", L.t(R.string.s_open_in_private_tab), null) { openPriv?.invoke(e.url) }) }
                            add(bt("bm.pin.$i", L.t(if (pinned) R.string.s_unpin_bookmark else R.string.s_pin_bookmark), null) { val p = Bookmarks.decodePins(pr.getString("bm_pins", null)); pr.edit().putString("bm_pins", Bookmarks.encodePins(if (Bookmarks.pinKey(e) in p) p - Bookmarks.pinKey(e) else p + Bookmarks.pinKey(e))).apply() })
                            add(bt("bm.ad.$i", L.t(R.string.s_edit_address), null) { bmForm = "addr|$key" })
                            if (bmForm == "addr|$key") add(fm("bm.ad.$i.go", L.t(R.string.s_edit_address), listOf(Triple(L.t(R.string.s_edit_address), "", e.url)), L.t(R.string.s_save)) { v -> bmForm = null
                                val nl = Bookmarks.retargetAt(cur(), e.url, e.folder, v[0]); if (nl == null) android.widget.Toast.makeText(c, L.t(R.string.s_address_not_saved), android.widget.Toast.LENGTH_SHORT).show() else put(nl) })
                            add(bt("bm.mv.$i", L.t(R.string.s_bm_move_folder), null) { bmForm = "move|$key" })
                            if (bmForm == "move|$key") {
                                fun move(to: String) { val nl = Bookmarks.moveAt(cur(), e.url, e.folder, to)
                                    if (nl == null) android.widget.Toast.makeText(c, L.t(R.string.s_bm_move_exists), android.widget.Toast.LENGTH_LONG).show() else if (put(nl)) {
                                        val ps = Bookmarks.decodePins(pr.getString("bm_pins", null)); val ok = Bookmarks.pinKey(e); val nk = Bookmarks.pinKey(Bookmarks.Entry("", e.url).withFolder(to))
                                        if (ok in ps && ok != nk) pr.edit().putString("bm_pins", Bookmarks.encodePins(ps - ok + nk)).apply() }
                                    bmForm = null; bmMore = null }
                                add(bt("bm.mv.$i.top", L.t(R.string.s_bm_top_level), null) { move("") })
                                Bookmarks.allFolders(cur()).forEachIndexed { j, f -> add(bt("bm.mv.$i.f$j", f, null) { move(f) }) }
                                add(fm("bm.mv.$i.new", L.t(R.string.s_bm_new_folder), listOf(Triple(L.t(R.string.s_bm_folder_hint), "", "")), L.t(R.string.s_save)) { v -> val path = Bookmarks.cleanFolder(v[0]); if (path.isNotEmpty()) move(path) else bmForm = null })
                            }
                            if (host != null) { val hostUrls = TabTools.openAllUrls(cur().filter { TabTools.hostOf(it.url) == host }.map { it.url }, 10)
                                add(bt("bm.hall.$i.ask", L.f(R.string.sf_open_site_bm, host, Bookmarks.countHost(cur(), host)), null) { pending = "bm.hall.$i" })
                                if (pending == "bm.hall.$i") add(bt("bm.hall.$i.ok", L.f(R.string.sf_open_all_q, hostUrls.size), L.t(R.string.s_open)) { pending = null; sessionOpen?.invoke(hostUrls) })
                                add(bt("bm.hdel.$i.ask", L.f(R.string.sf_delete_site_bookmarks, host, Bookmarks.countHost(cur(), host)), null, true) { pending = "bm.hdel.$i" })
                                if (pending == "bm.hdel.$i") add(bt("bm.hdel.$i.ok", L.f(R.string.sf_delete_site_bookmarks, host, Bookmarks.countHost(cur(), host)), L.t(R.string.s_delete), true) { pending = null; bmMore = null; put(Bookmarks.removeHost(cur(), host)) }) }
                            add(bt("bm.rm.$i", L.t(R.string.s_remove_bookmark), null, true) { bmMore = null; put(Bookmarks.removeAt(cur(), e.url, e.folder)) })
                        }
                    }}
                }
            }) }
            Page.NOTES -> doc(L.t(R.string.s_notes), buildList {
                fun refuse(key: String, text: String, r: Notes.Put?) { draft = Triple(key, text, 0L)
                    val msg = when (r) { Notes.Put.Blank -> R.string.s_note_empty_kept; Notes.Put.Full -> R.string.s_notes_full; Notes.Put.TooLong -> R.string.s_note_too_long; else -> if (Notes.restorePending(c)) R.string.s_bk_pending else R.string.s_notes_save_blocked }
                    android.widget.Toast.makeText(c, L.t(msg), android.widget.Toast.LENGTH_LONG).show() }
                if (curPrivate()) { add(B.T(L.t(R.string.s_notes_normal_only))); return@buildList }
                val loaded = Notes.load(c); val items = loaded.notes
                if (loaded.unreadable > 0) add(B.T(L.f(R.string.sf_notes_unreadable, loaded.unreadable)))
                if (Notes.originals(c).isNotEmpty()) { add(B.T(L.t(R.string.s_notes_orig_note))); add(B.Pre(null, Notes.originals(c).joinToString("\n\n----\n\n"))); add(bt("note.orig.copy", L.t(R.string.s_note_copy), null) { copyNote?.invoke(Notes.originals(c).joinToString("\n\n----\n\n")) }) }
                add(B.T(L.t(if (items.isEmpty()) R.string.s_notes_empty else R.string.s_notes_info)))
                add(ta("note.new", L.t(R.string.s_note_add), "", L.t(R.string.s_save)) { v -> val r = Notes.put(Notes.load(c).notes, null, v, System.currentTimeMillis())
                    if (r is Notes.Put.Ok && Notes.save(c, r.notes)) {} else refuse("note.new", v, r as? Notes.Put) })
                val fmt = java.text.SimpleDateFormat("dd MMM HH:mm", java.util.Locale.getDefault())
                items.forEach { n -> item {
                    add(bt("note.edit.${n.id}", n.title(), (n.preview().takeIf { it.isNotEmpty() }?.let { it + "\n" } ?: "") + fmt.format(java.util.Date(n.ts))) { noteEdit = if (noteEdit == n.id) null else n.id })
                    if (noteEdit == n.id) {
                        add(ta("note.save.${n.id}", L.t(R.string.s_notes), n.text, L.t(R.string.s_save)) { v -> val r = Notes.put(Notes.load(c).notes, n.id, v, System.currentTimeMillis())
                            if (r is Notes.Put.Ok && Notes.save(c, r.notes)) noteEdit = null else refuse("note.save.${n.id}", v, r as? Notes.Put) })
                        add(bt("note.copy.${n.id}", L.t(R.string.s_note_copy), null) { copyNote?.invoke(n.text) })
                        add(bt("note.del.${n.id}.ask", L.t(R.string.s_delete), null, true) { pending = "note.del.${n.id}" })
                        if (pending == "note.del.${n.id}") add(bt("note.del.${n.id}.ok", L.t(R.string.s_note_delete_q), L.t(R.string.s_delete), true) { pending = null
                            if (Notes.save(c, Notes.remove(Notes.load(c).notes, n.id))) noteEdit = null else android.widget.Toast.makeText(c, L.t(if (Notes.restorePending(c)) R.string.s_bk_pending else R.string.s_notes_save_blocked), android.widget.Toast.LENGTH_LONG).show() })
                    }
                }}
            })
            Page.GUIDE -> {
                val ck = Cfg.cookieChosen(c)
                doc(L.t(R.string.s_privacy_guide), listOf(
                    B.Row(L.t(R.string.s_thirdparty_cookies), if (ck == null) L.t(R.string.s_ck_engine_default) else Cfg.cookieLabel(ck), "tiwari://privacy"),
                    B.Row(L.t(R.string.s_secure_connections_https), when (Cfg.https(c)) { 2 -> L.t(R.string.s_on_for_all_tabs); 1 -> L.t(R.string.s_on_for_private_tabs); else -> L.t(R.string.s_off) }, "tiwari://privacy"),
                    B.Row(L.t(R.string.s_global_privacy_control), if (Cfg.dnt(c)) L.t(R.string.s_on) else L.t(R.string.s_off), "tiwari://privacy"),
                    B.Row(L.t(R.string.s_autofill_and_passwords), if (Cfg.autofill(c)) L.t(R.string.s_your_phones_password_manager_can_fill) else L.t(R.string.s_autofill_off), "tiwari://autofill"),
                    B.T(L.t(R.string.s_this_guide_only_shows_what_this))))
            }
            Page.TABSET -> doc(L.t(R.string.s_tabs_and_tab_groups), listOf(
                tg("tabs.restore", L.t(R.string.s_reopen_tabs_when_the_app_starts), L.t(R.string.s_normal_tabs_come_back_after_the), Cfg.restoreTabs(c)) { Cfg.setRestoreTabs(c, it) },
                B.T(L.t(R.string.s_tab_groups_open_the_tabs_screen)), B.Row(L.t(R.string.s_tabs_and_tab_groups), null, "tiwari://tabs")))
            Page.ACCESS -> { val sc = Cfg.textScale(c)
                doc(L.t(R.string.s_accessibility), listOf(
                    ch("access.scale", L.t(R.string.s_page_text_size), L.f(R.string.sf_text_scale_note, sc), Cfg.textScales.map { "$it%" }, Cfg.textScales.indexOf(sc).coerceAtLeast(0)) { Cfg.setTextScale(c, Cfg.textScales[it]) },
                    tg("access.autofont", L.t(R.string.s_follow_phone_font_size), L.t(R.string.s_uses_the_font_size_chosen_in), Cfg.autoFont(c)) { Cfg.setAutoFont(c, it) },
                    tg("access.zoom", L.t(R.string.s_allow_zoom_on_every_page), L.t(R.string.s_pinch_to_zoom_even_where_a), Cfg.forceZoom(c)) { Cfg.setForceZoom(c, it) },
                    tg("access.dtz", L.t(R.string.s_double_tap_zoom), L.t(R.string.s_double_tap_zoom_sub), Cfg.doubleTapZoom(c)) { Cfg.setDoubleTapZoom(c, it) },
                    tg("access.inzoom", L.t(R.string.s_stop_input_zoom), L.t(R.string.s_stop_input_zoom_sub), !Cfg.inputAutoZoom(c)) { Cfg.setInputAutoZoom(c, !it) },
                    B.T(L.t(R.string.s_text_changes_apply_to_pages_you)))) }
            Page.FLAGS -> {
                val items = listOf(Flags.READER to R.string.s_reader_view, Flags.ALOUD to R.string.s_read_aloud, Flags.SHOT to R.string.s_fullpage_shot, Flags.REFRESH to R.string.s_auto_refresh, Flags.BLOCK to R.string.s_block_this_site, Flags.SPEED to R.string.s_video_speed)
                doc(L.t(R.string.s_flags_title), buildList {
                    add(B.T(L.t(R.string.s_experiments_note)))
                    items.forEach { (id, res) -> add(tg("flag.$id", L.t(res), L.t(R.string.s_xf_sub), Flags.on(c, id)) { Flags.setPref(c, id, it) }) }
                    add(bt("flags.reset", L.t(R.string.s_flags_reset_short), null) { Flags.resetPref(c) })
                }, L.t(R.string.s_flags_search))
            }
            Page.AUTOFILL -> { val svc = AutofillProbe.serviceOn(c)
                doc(L.t(R.string.s_autofill_and_passwords), listOf(
                    tg("autofill.on", L.t(R.string.s_autofill_in_tiwari_browser), L.t(R.string.s_lets_your_phones_autofill_service_offer), Cfg.autofill(c)) { Cfg.setAutofill(c, it) },
                    bt("autofill.svc", L.t(R.string.s_phone_autofill_service), if (svc) L.t(R.string.s_a_service_is_on_tap_to) else L.t(R.string.s_no_service_is_on_tap_to)) { sys(android.content.Intent(android.provider.Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE).setData(android.net.Uri.parse("package:" + c.packageName))) },
                    B.T(L.t(R.string.s_passwords_stay_in_your_phones_password)))) }
            Page.NOTIF -> doc(L.t(R.string.s_notifications), listOf(
                bt("notif.sys", L.t(R.string.s_download_notifications), L.t(R.string.s_tiwari_browser_only_posts_a_notice)) { sys(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, c.packageName)) },
                B.T(L.t(R.string.s_websites_cannot_send_notifications_in_th))))
            Page.DLSET -> doc(L.t(R.string.s_downloads), listOf(
                tg("dl.ask", L.t(R.string.s_ask_before_downloading), L.t(R.string.s_shows_the_file_name_and_asks), Cfg.askDownload(c)) { Cfg.setAskDownload(c, it) },
                B.Row(L.t(R.string.s_tiwari_downloads_list), L.t(R.string.s_files_downloaded_in_normal_tabs_from), "tiwari://downloads"),
                bt("dl.sys", L.t(R.string.s_phone_downloads_folder), L.t(R.string.s_opens_this_phones_downloads_list)) { sys(android.content.Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS)) }))
            Page.REMINDERS -> { val now = System.currentTimeMillis()
                val l = Reminders.load(c); val tf = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT)
                fun snooze(e: Reminders.Item, due: Long) { val r = Reminders.put(Reminders.load(c), e.url, e.title, due); if (r is Reminders.Put.Ok && Reminders.save(c, r.list)) { Reminders.disarm(c, e.id); Reminders.arm(c, r.item) } }
                doc(L.f(R.string.sf_reminders_n, l.size), buildList {
                    add(B.T(L.t(R.string.s_remind_note)))
                    if (l.isEmpty()) add(B.T(L.t(R.string.s_rem_empty)))
                    l.forEach { e -> item {
                        add(bt("rem.open.${e.id}", e.title.ifBlank { e.url }, L.f(if (e.due <= now) R.string.sf_remind_due else R.string.sf_remind_at, tf.format(java.util.Date(e.due))) + "\n" + e.url) { openUrl?.invoke(e.url) })
                        add(bt("rem.s1.${e.id}", L.t(R.string.s_rem_snooze_1h), null) { snooze(e, System.currentTimeMillis() + 3_600_000L) })
                        add(bt("rem.s2.${e.id}", L.t(R.string.s_rem_snooze_tomorrow), null) { snooze(e, Reminders.choices(System.currentTimeMillis())[2].due) })
                        add(bt("rem.del.${e.id}", L.t(R.string.s_delete), null, true) { Reminders.disarm(c, e.id); Reminders.save(c, Reminders.remove(Reminders.load(c), e.id)) })
                    }}
                    if (l.size > 1) { add(bt("rem.all.ask", L.t(R.string.s_rem_delete_all), null, true) { pending = "rem.all" })
                        if (pending == "rem.all") add(bt("rem.all.ok", L.f(R.string.sf_rem_delete_all_q, l.size), L.t(R.string.s_delete), true) { pending = null; Reminders.load(c).forEach { Reminders.disarm(c, it.id) }; Reminders.save(c, emptyList()) }) }
                }) }
            Page.TIDY -> { val pr = prefs(c); val dNow = HistoryTidy.days(c)
                val all = if (curPrivate()) emptyList() else LocalHistory.all(c); val oldest = all.minOfOrNull { it.ts }
                val df = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM)
                doc(L.t(R.string.s_tidy_title), buildList {
                    add(B.T(L.t(R.string.s_tidy_note)))
                    add(ch("tidy.days", L.t(R.string.s_tidy_keep), null, HistoryTidy.DAYS.map { if (it == 0) L.t(R.string.s_tidy_off) else L.f(R.string.sf_tidy_days, it) }, HistoryTidy.DAYS.indexOf(dNow).coerceAtLeast(0)) { HistoryTidy.setDays(c, HistoryTidy.DAYS[it]) })
                    add(tg("tidy.start.hist", L.t(R.string.s_cos_hist), L.t(R.string.s_cos_hist_sub), HistoryTidy.startHistory(c)) { HistoryTidy.setStartHistory(c, it) })
                    add(tg("tidy.start.dl", L.t(R.string.s_cos_dl), L.t(R.string.s_cos_dl_sub), HistoryTidy.startDownloads(c)) { HistoryTidy.setStartDownloads(c, it) })
                    add(B.T(if (oldest == null) L.t(R.string.s_tidy_none) else L.f(R.string.sf_tidy_stats, all.size, df.format(java.util.Date(oldest)))))
                    if (dNow > 0) {
                        val n = HistoryTidy.countOlder(c, dNow)
                        if (n == 0) add(B.T(L.t(R.string.s_tidy_nothing)))
                        else { add(bt("tidy.now.ask", L.f(R.string.sf_tidy_now, n, dNow), null, true) { pending = "tidy.now" })
                            if (pending == "tidy.now") add(bt("tidy.now.ok", L.f(R.string.sf_tidy_now_q, n, dNow), L.t(R.string.s_delete), true) { pending = null; HistoryTidy.run(c) }) }
                    }
                }) }
            Page.DLRULES -> { val pr = prefs(c)
                doc(L.t(R.string.s_dlr_title), listOf(B.T(L.t(R.string.s_dlr_note)),
                    tg("dlr.wifi", L.t(R.string.s_dlr_wifi), L.t(R.string.s_dlr_wifi_sub), DownloadRules.wifiOnly(pr)) { DownloadRules.setWifiOnly(pr, it) },
                    tg("dlr.roam", L.t(R.string.s_dlr_roam), L.t(R.string.s_dlr_roam_sub), DownloadRules.noRoaming(pr)) { DownloadRules.setNoRoaming(pr, it) })) }
            Page.LINKCLEAN -> if (!userInputInTab && !secure) doc(L.t(R.string.s_lc_title), listOf(B.T(L.t(R.string.s_gate_note)))) else { val inUrl = lcIn; val ok = inUrl.startsWith("https://") || inUrl.startsWith("http://")
                val out = if (ok) LinkClean.clean(inUrl) else ""; val gone = if (ok) LinkClean.removed(inUrl) else emptyList()
                doc(L.t(R.string.s_lc_title), buildList {
                    add(B.T(L.t(R.string.s_lc_note)))
                    add(inp("lc.in", L.t(R.string.s_lc_field), "https://", "", L.t(R.string.s_lc_clean)) { v -> lcIn = v.trim().take(2000) })
                    if (inUrl.isNotEmpty() && !ok) add(B.T(L.t(R.string.s_lc_bad)))
                    if (ok) {
                        add(B.T(if (gone.isEmpty()) L.t(R.string.s_lc_none) else L.f(R.string.sf_lc_removed, gone.size, gone.joinToString(", "))))
                        add(B.T(out))
                        add(bt("lc.copy", L.t(R.string.s_copy_link), null) { copyLink?.invoke(out) })
                        add(bt("lc.open", L.t(R.string.s_open_in_new_tab), null) { openUrl?.invoke(out) })
                        add(bt("lc.clear", L.t(R.string.s_lc_clear), null) { lcIn = "" })
                    }
                }) }
            Page.QRCODE -> if (!userInputInTab && !secure) doc(L.t(R.string.s_qr_title), listOf(B.T(L.t(R.string.s_gate_note)))) else { val inUrl = qrIn; val ok = Bookmarks.valid(inUrl) && (inUrl.startsWith("https://") || inUrl.startsWith("http://"))
                val svg = if (ok) Qr.svgDataUri(inUrl) else null
                doc(L.t(R.string.s_qr_title), buildList {
                    add(B.T(L.t(R.string.s_qr_note)))
                    add(inp("qr.in", L.t(R.string.s_lc_field), "https://", "", L.t(R.string.s_qr_make)) { v -> qrIn = v.trim() })
                    if (inUrl.isNotEmpty() && !ok) add(B.T(L.t(R.string.s_lc_bad)))
                    else if (ok && svg == null) add(B.T(L.t(R.string.s_qr_long)))
                    if (svg != null) { add(B.QrImg(svg, L.t(R.string.s_qr_alt))); add(B.T(inUrl)); add(bt("qr.clear", L.t(R.string.s_lc_clear), null) { qrIn = "" }) }
                }) }
            Page.CALC -> if (!userInputInTab && !secure) doc(L.t(R.string.s_calc_title), listOf(B.T(L.t(R.string.s_gate_note)))) else { val q = calcIn; val r = if (q.isBlank()) null else (Calc.eval(q) ?: Convert.eval(q))
                doc(L.t(R.string.s_calc_title), buildList {
                    add(B.T(L.t(R.string.s_calc_note)))
                    add(inp("calc.in", L.t(R.string.s_calc_field), "12*(3+4)  /  5 km to miles", "", L.t(R.string.s_calc_go)) { v -> calcIn = v.trim() })
                    if (q.isNotEmpty()) { if (r == null) add(B.T(L.t(R.string.s_calc_bad))) else { add(B.H(r)); add(bt("calc.copy", L.t(R.string.s_calc_copy), null) { copyNote?.invoke(r) }); add(bt("calc.clear", L.t(R.string.s_lc_clear), null) { calcIn = "" }) } }
                }) }
            Page.STARTSITES -> if (!userInputInTab && !secure) doc(L.t(R.string.s_ss_title), listOf(B.T(L.t(R.string.s_gate_note)))) else { val priv = curPrivate()
                val pins = if (priv) emptyList() else LocalHistory.pinnedSites(c); val shown = if (priv) emptyList() else LocalHistory.topSites(c, 10); val hid = if (priv) emptyList() else LocalHistory.hiddenSites(c).sorted()
                doc(L.t(R.string.s_ss_title), buildList {
                    add(B.T(L.t(R.string.s_ss_note)))
                    if (priv) { add(B.T(L.t(R.string.s_not_saved_to_history))); return@buildList }
                    add(inp("ss.pin", L.t(R.string.s_ss_pin), "https://", "", L.t(R.string.s_ss_pin_btn)) { v -> if (!LocalHistory.pinSite(c, v)) android.widget.Toast.makeText(c, L.t(R.string.s_ss_pin_no), android.widget.Toast.LENGTH_LONG).show() })
                    add(B.H(L.f(R.string.sf_ss_shown, shown.size)))
                    if (shown.isEmpty()) add(B.T(L.t(R.string.s_ss_none)))
                    shown.forEachIndexed { i, (h, o) ->
                        add(B.Row(h + (if (pins.any { it.first == h }) "  \u00b7  " + L.t(R.string.s_ss_pinned) else ""), o, null))
                        if (pins.any { it.first == h }) add(bt("ss.unpin.$i", L.f(R.string.sf_ss_unpin, h), null) { LocalHistory.unpinSite(c, h) })
                        add(bt("ss.hide.$i", L.f(R.string.sf_ss_hide, h), null) { LocalHistory.hideSite(c, h) })
                    }
                    if (hid.isNotEmpty()) { add(B.H(L.f(R.string.sf_ss_hidden, hid.size)))
                        hid.forEachIndexed { i, h -> add(bt("ss.show.$i", L.f(R.string.sf_ss_restore, h), null) { LocalHistory.unhideSite(c, h) }) }
                        if (hid.size > 1) add(bt("ss.showall", L.t(R.string.s_ss_restore_all), null) { LocalHistory.unhideAll(c) }) }
                }) }
            Page.BLOCKED -> { val pr = prefs(c); val list = BlockSites.decode(pr.getString("blocked_sites", null))
                fun save(l: List<String>) { if (BackupGuard.blocked(pr)) android.widget.Toast.makeText(c, L.t(R.string.s_bk_pending), android.widget.Toast.LENGTH_LONG).show() else pr.edit().putString("blocked_sites", BlockSites.encode(l)).apply() }
                doc(L.f(R.string.sf_blocked_n, list.size), buildList {
                    add(inp("blocked.add", L.t(R.string.s_block_this_site), "example.com", "", L.t(R.string.s_add_a_site)) { v ->
                        val nl = BlockSites.add(list, v)
                        if (nl != null) save(nl) else android.widget.Toast.makeText(c, L.t(R.string.s_site_already_blocked), android.widget.Toast.LENGTH_SHORT).show() })
                    list.forEach { h -> add(bt("blocked.rm." + h.toByteArray().joinToString("") { "%02x".format(it) }, h, L.t(R.string.s_remove_from_list), true) { BlockSites.remove(list, h)?.let { save(it) } }) }
                }) }
            Page.SITES -> { val pr = prefs(c)
                val names = listOf(L.t(R.string.s_autoplay_o_default), L.t(R.string.s_autoplay_o_muted), L.t(R.string.s_autoplay_o_all))
                doc(L.t(R.string.s_site_settings), listOf(
                    tg("sites.js", L.t(R.string.s_javascript), L.t(R.string.s_off_breaks_most_sites_applies_to), Cfg.jsOn(c)) { Cfg.setJsOn(c, it) },
                    ch("sites.autoplay", L.t(R.string.s_autoplay), L.t(R.string.s_autoplay_note), names, Autoplay.IDS.indexOf(Autoplay.valid(pr.getString("autoplay", null)))) { pr.edit().putString("autoplay", Autoplay.IDS[it]).apply() },
                    B.Row(L.t(R.string.s_saved_site_permissions), L.t(R.string.s_sites_you_allowed_or_blocked_location), "tiwari://site-permissions"),
                    B.Row(L.t(R.string.s_blocked_sites), L.f(R.string.sf_blocked_n, BlockSites.decode(pr.getString("blocked_sites", null)).size), "tiwari://blocked-sites"))) }
            Page.APPEARANCE -> { val pr = prefs(c)
                val themeIds = listOf("system", "light", "dark", "auto", "solar")
                val themeNames = listOf(L.t(R.string.s_system_default), L.t(R.string.s_light), L.t(R.string.s_dark), L.t(R.string.s_dark_at_night), L.t(R.string.s_theme_solar))
                val webNames = listOf(L.t(R.string.s_system_default), L.t(R.string.s_light), L.t(R.string.s_dark))
                val accKeys = Look.ACCENTS.map { it.first }
                fun accName(k: String) = L.t(when (k) { "teal" -> R.string.s_accent_teal; "rose" -> R.string.s_accent_rose; "orange" -> R.string.s_accent_orange; "green" -> R.string.s_accent_green; else -> R.string.s_accent_indigo })
                doc(L.t(R.string.s_appearance), (listOf(
                    ch("look.theme", L.t(R.string.s_theme), null, themeNames, themeIds.indexOf(Theme.choice(c)).coerceAtLeast(0)) { Theme.set(c, themeIds[it]); if (themeIds[it] == "solar" && !SolarLocation.granted(c)) requestLocation?.invoke() },
                    ch("look.web", L.t(R.string.s_website_appearance), L.t(R.string.s_website_appearance_sub), webNames, WebScheme.IDS.indexOf(WebScheme.valid(pr.getString("web_scheme", null))).coerceAtLeast(0)) { pr.edit().putString("web_scheme", WebScheme.IDS[it]).apply() },
                    ch("look.look", L.t(R.string.s_look), L.t(R.string.s_look_sub), listOf(L.t(R.string.s_look_fresh), L.t(R.string.s_look_classic)), if (Look.fresh(c)) 0 else 1) { Look.set(c, if (it == 0) "fresh" else "classic") },
                    ch("look.accent", L.t(R.string.s_accent_colour), null, accKeys.map { accName(it) }, accKeys.indexOf(Look.accentChoice(c)).coerceAtLeast(0)) { Look.setAccent(c, accKeys[it]) },
                    ch("look.cols", L.t(R.string.s_tab_grid_columns), null, listOf(1, 2, 3).map { L.f(R.string.sf_n_columns, it) }, TabTools.gridColumns(pr.getInt("grid_cols", 2)) - 1) { pr.edit().putInt("grid_cols", it + 1).apply() },
                    ) + solarBlocks(c, ::ch, ::bt) + B.T(L.t(R.string.s_theme_and_colour_changes_restyle)))) }
            Page.HOMEPAGE -> { val hp = Cfg.homepage(c)
                val bgs = listOf(R.string.s_bg_default, R.string.s_bg_sunset, R.string.s_bg_ocean, R.string.s_bg_forest, R.string.s_bg_graphite).map { L.t(it) }
                doc(L.t(R.string.s_home_button), listOf(
                    inp("home.url", L.t(R.string.s_home_button_opens), "https://example.com", hp, L.t(R.string.s_save)) { v ->
                        val t = v.trim()
                        if (t.isEmpty() || Cfg.validHomepage(t)) Cfg.setHomepage(c, t) else { draft = Triple("home.url", v, System.currentTimeMillis()); android.widget.Toast.makeText(c, L.t(R.string.s_enter_a_full_http_or_https), android.widget.Toast.LENGTH_LONG).show() } },
                    bt("home.default", L.t(R.string.s_tiwari_start_page), null) { Cfg.setHomepage(c, "") },
                    ch("home.style", L.t(R.string.s_start_page_style), null, listOf(L.t(R.string.s_new_start_page), L.t(R.string.s_classic_start_page)), if (Cfg.homeStyle(c) == "old") 1 else 0) { Cfg.setHomeStyle(c, if (it == 1) "old" else "") },
                    ch("home.bg", L.t(R.string.s_start_bg), L.t(R.string.s_start_bg_note), bgs, Cfg.startBg(c)) { Cfg.setStartBg(c, it) })) }
            Page.LANG -> { val cur = Cfg.langIds.indexOf(Cfg.lang(c)).coerceAtLeast(0)
                doc(L.t(R.string.s_languages), listOf(
                    B.Row(L.t(R.string.s_app_language), AppLang.items.firstOrNull { it.tag == AppLang.current() }?.native ?: L.t(R.string.s_system_default_lang), "tiwari://app-language"),
                    ch("lang.pref", L.t(R.string.s_preferred_languages), L.t(R.string.s_websites_that_offer_these_languages_will), Cfg.langNames.toList(), cur) { Cfg.setLang(c, Cfg.langIds[it]) })) }
            Page.APPLANG -> { val all = listOf(AppLang.Item("", L.t(R.string.s_system_default_lang), L.t(R.string.s_system_default_lang))) + AppLang.items
                val curTag = AppLang.current()
                doc(L.t(R.string.s_app_language), listOf(
                    ch("applang.pick", L.t(R.string.s_app_language), L.t(R.string.s_app_language_sub), all.map { it.native + if (it.tag.isEmpty()) "" else " - " + it.english }, all.indexOfFirst { it.tag == curTag }.coerceAtLeast(0)) { AppLang.set(all[it].tag) })) }
            Page.BROWSING -> { val pr = prefs(c)
                val engId = pr.getString("engine", null) ?: "google"
                val engNames = Engines.list.map { it.name } + L.t(R.string.s_custom_search_address_dots)
                val engIds = Engines.list.map { it.id } + "custom"
                val dec = CustomBangs.decode(pr.getString(CustomBangs.PREF, null))
                fun refused() = android.widget.Toast.makeText(c, L.t(if (BackupGuard.blocked(pr)) R.string.s_bk_pending else R.string.s_cb_e_refused), android.widget.Toast.LENGTH_LONG).show()
                fun toast(id: Int) = android.widget.Toast.makeText(c, L.t(id), android.widget.Toast.LENGTH_LONG).show()
                doc(L.t(R.string.s_browsing), buildList {
                    add(ch("browse.engine", L.t(R.string.s_search_engine), L.f(R.string.sf_engine_note, Engines.label(pr.getString("engine", null), pr.getString("engineCustom", null))), engNames, engIds.indexOf(engId).coerceAtLeast(0)) { i ->
                        if (engIds[i] != "custom") pr.edit().putString("engine", engIds[i]).apply() else if (Engines.validCustom(pr.getString("engineCustom", "") ?: "")) pr.edit().putString("engine", "custom").apply() })
                    add(inp("browse.custom", L.t(R.string.s_custom_search_address), "https://example.com/search?q=%s", pr.getString("engineCustom", "") ?: "", L.t(R.string.s_save)) { v ->
                        val t = v.trim()
                        if (Engines.validCustom(t)) pr.edit().putString("engine", "custom").putString("engineCustom", t).apply()
                        else { draft = Triple("browse.custom", v, 0L); android.widget.Toast.makeText(c, "Needs https and exactly one %s", android.widget.Toast.LENGTH_LONG).show() } })
                    add(tg("browse.desktop", L.t(R.string.s_desktop_site_for_new_tabs), L.t(R.string.s_applies_to_tabs_you_open_from), pr.getBoolean("desktopDefault", false)) { pr.edit().putBoolean("desktopDefault", it).apply() })
                    add(tg("browse.keepon", L.t(R.string.s_keep_screen_on), L.t(R.string.s_keep_screen_on_sub), Cfg.keepScreenOn(c)) { Cfg.setKeepScreenOn(c, it) })
                    add(tg("browse.bgmedia", L.t(R.string.s_bgmedia_title), L.t(R.string.s_bgmedia_sub), Cfg.bgMedia(c)) { Cfg.setBgMedia(c, it); if (!it) MediaCtl.endAll(c) })
                    // Translate models: the list comes from the engine, so it is loaded on request.
                    add(B.H(L.t(R.string.s_translate_models)))
                    add(B.T(L.t(R.string.s_translate_models_sub)))
                    add(bt("browse.tm.refresh", L.t(R.string.s_tm_refresh), null) { try { Translate.downloadedModels { all -> modelCache = all; redraw?.invoke() } } catch (e: Exception) { } })
                    val have = modelCache?.filter { it.second && it.first.isNotEmpty() && it.first != "en" }
                    if (have != null && have.isEmpty()) add(B.T(L.t(R.string.s_translate_models_none)))
                    have?.forEach { (code, _, sz) ->
                        val nm = TranslateUi.name(code); val key = "browse.tm." + code.filter { it.isLetterOrDigit() || it == '-' }
                        add(bt("$key.ask", nm + TranslateTool.formatSize(sz).let { if (it.isEmpty()) "" else " - $it" }, L.t(R.string.s_translate_delete), true) { pending = key })
                        if (pending == key) add(bt("$key.ok", L.f(R.string.sf_translate_delete_q, nm), L.t(R.string.s_translate_delete), true) { Translate.deleteLanguage(code) { ok -> if (ok) { modelCache = modelCache?.filter { it.first != code }; redraw?.invoke() } } })
                    }
                    // Search shortcuts (!key): one line "key | name | https://...%s", then a confirm that names the site receiving the typed words.
                    add(B.H(L.t(R.string.s_cb_title)))
                    add(B.T(L.f(R.string.sf_cb_builtin, Bangs.list.joinToString(", ") { it.key })))
                    if (dec.unreadable) add(B.T(L.t(R.string.s_cb_unreadable)))
                    add(fm("browse.bang.add", L.t(R.string.s_cb_add), listOf(
                        Triple(L.t(R.string.s_cb_key_hint), "", pendingBang?.key ?: draftField(0)),
                        Triple(L.t(R.string.s_cb_name_hint), "", pendingBang?.name ?: draftField(1)),
                        Triple(L.t(R.string.s_cb_tpl_hint), "", pendingBang?.template ?: draftField(2))), L.t(R.string.s_save)) { f ->
                        if (dec.unreadable) refused() else {
                            val key = CustomBangs.cleanKey(f.getOrElse(0) { "" }); val name = f.getOrElse(1) { "" }.trim(); val tpl = f.getOrElse(2) { "" }.trim()
                            val err = CustomBangs.check(key, name, tpl, dec.list)
                            if (err != null) { draft = Triple("browse.bang.add", f.joinToString("\u0001"), 0L); pendingBang = null; toast(when (err) { CustomBangs.Err.KEY -> R.string.s_cb_e_key; CustomBangs.Err.NAME -> R.string.s_cb_e_name; CustomBangs.Err.TEMPLATE -> R.string.s_cb_e_tpl; CustomBangs.Err.FULL -> R.string.s_cb_e_full }) }
                            else pendingBang = CustomBangs.Entry(key, name, tpl) } })
                    pendingBang?.let { e -> add(bt("browse.bang.add.ok", L.f(R.string.sf_cb_save_q, e.key, CustomBangs.hostOf(e.template) ?: ""), null) {
                        if (!dec.unreadable && CustomBangs.put(pr, listOf(e) + dec.list)) { toast(R.string.s_cb_saved); pendingBang = null } else refused() }) }
                    if (dec.list.isEmpty() && !dec.unreadable) add(B.T(L.t(R.string.s_cb_none)))
                    dec.list.forEach { e ->
                        val key = "browse.bang." + e.key
                        add(bt("$key.ask", "!" + e.key + "  " + e.name, CustomBangs.hostOf(e.template) ?: "", true) { pending = key })
                        if (pending == key) add(bt("$key.ok", L.f(R.string.sf_cb_delete_q, e.key), L.t(R.string.s_delete), true) {
                            if (CustomBangs.put(pr, CustomBangs.decode(pr.getString(CustomBangs.PREF, null)).list.filter { it.key != e.key })) { toast(R.string.s_cb_deleted); pending = null } else refused() })
                    }
                    if (dec.list.isNotEmpty()) {
                        add(bt("browse.bangs.copy", L.t(R.string.s_cb_copy), null) { val raw = pr.getString(CustomBangs.PREF, null) ?: ""; if (raw.isNotEmpty()) { (c.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("shortcuts", raw)); toast(R.string.s_copied) } })
                        add(bt("browse.bangs.ask", L.t(R.string.s_cb_clear), null, true) { pending = "browse.bangs" })
                        if (pending == "browse.bangs") add(bt("browse.bangs.ok", L.t(R.string.s_cb_clear_q), L.t(R.string.s_delete), true) { if (CustomBangs.clear(pr)) { toast(R.string.s_cb_deleted); pending = null } else refused() })
                    }
                }) }
            else -> null
        }
        return d?.let { Made(it, acts) }
    }

    /** A control tap for a page. True when the key belongs to that page and was applied. The engine settings are re-applied after each change, as the Settings screens do. */
    fun act(c: Context, p: Page, key: String, value: String, secure: Boolean = false): Boolean {
        val f = make(c, p, "", secure)?.acts?.get(key) ?: return false
        draft = null
        val keep = key.endsWith(".ask") || key.endsWith(".ok") || key == "browse.bang.add"
        if (!keep) { pending = null; pendingBang = null }
        f(value)
        try { MainActivity.runtime?.let { Cfg.apply(c, it) } } catch (e: Exception) { }
        return true
    }
}
