package com.tiwari.browser

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.mozilla.geckoview.ContentBlocking
import java.net.HttpURLConnection
import java.net.URL
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoView
import java.net.URLEncoder
import kotlin.concurrent.thread

/** The app's two normal start pages (asset URLs; hash params allowed). The private start page is separate. */
internal fun isStartPageUrl(u: String?) = u != null && (u.startsWith("resource://android/assets/home.html") || u.startsWith("resource://android/assets/home_old.html"))
internal fun isPrivStartUrl(u: String?) = u != null && u.startsWith("resource://android/assets/home_private.html")
/** Which start-page asset a stored style picks: "old" = classic, anything else (incl. "") = new. */
/** True when this start-page URL is the file the stored style picks. */
internal fun startPageMatchesStyle(u: String?, style: String) = u != null && u.startsWith("resource://android/assets/" + startPageFile(style))
internal fun startPageFile(style: String) = if (style == "old") "home_old.html" else "home.html"

class MainActivity : AppCompatActivity() {
    class Tab(val session: GeckoSession, val priv: Boolean) { var url = ""; @Volatile var secOk: Boolean? = null; @Volatile var sec: CertInfo? = null; var scrollY = 0; var title = L.t(R.string.s_new_tab); var canBack = false; var canFwd = false; var desktop = false; val blocks = BlockCounter(); var lazy: String? = null; var group: String? = null; var pinned = false; @Volatile var hist: HistJump.Snap? = null; val fg = FailGuard(); @Volatile var lastUsed = System.currentTimeMillis(); @Volatile var state: GeckoSession.SessionState? = null }
    private val tabs = ArrayList<Tab>().also { openTabs = it }
    class Group(val id: String, var name: String, var color: Int, val priv: Boolean)
    private val groups = ArrayList<Group>()
    private val collapsed = HashSet<String>()
    private val groupColors = intArrayOf(0xFF4F46E5.toInt(), 0xFFE53935.toInt(), 0xFF2E7D32.toInt(), 0xFFF9A825.toInt(), 0xFF00897B.toInt(), 0xFF8E24AA.toInt())
    private lateinit var cur: Tab
    private val session get() = cur.session
    private lateinit var progressBar: android.widget.ProgressBar
    private lateinit var urlBox: EditText
    private var privateMode = false
    private var lastNormalTab: Tab? = null
    @Volatile private var pendingRestartToast = false   // the normal tab last shown, so closing the last private tab can return to what he was actually using
    private val prefs by lazy { getSharedPreferences("tiwari", Context.MODE_PRIVATE) }
    private val SHARE_PICKED_ACTION get() = packageName + ".SHARE_PICKED"

    private val settingsLauncher = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        afterSettings()
        when (r.data?.getStringExtra("action")) {
            "downloads" -> showDownloads()
            "name" -> askName { }
            "history" -> historyLauncher.launch(android.content.Intent(this, HistoryActivity::class.java))
            "googleacct" -> { val u = "https://myaccount.google.com/"; if (!cur.priv) cur.session.loadUri(u) else newTab(false, u) }
            "googlesignin" -> { val u = "https://accounts.google.com/ServiceLogin?hl=en"; if (!cur.priv) cur.session.loadUri(u) else newTab(false, u) }
            "clear" -> { val fl = r.data?.getLongExtra("flags", 0L) ?: 0L
                if (fl != 0L) { runtime?.storageController?.clearData(fl); if (AccountInfo.clearsLogin(fl, org.mozilla.geckoview.StorageController.ClearFlags.COOKIES)) invalidateAccount(); Toast.makeText(this, L.t(R.string.s_browsing_data_deleted), Toast.LENGTH_SHORT).show() } }
        }
    }
    private val formPrompts by lazy { FormPromptUi(this) }
    private var pendingFile: Pair<GeckoSession.PromptDelegate.FilePrompt, org.mozilla.geckoview.GeckoResult<GeckoSession.PromptDelegate.PromptResponse>>? = null
    private val filePicker = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { res ->
        val pf = pendingFile; pendingFile = null
        if (pf != null) {
            val (p, r) = pf
            val d = res.data
            val uris = ArrayList<android.net.Uri>()
            if (res.resultCode == RESULT_OK && d != null) {
                d.data?.let { uris.add(it) }
                d.clipData?.let { c -> for (k in 0 until c.itemCount) uris.add(c.getItemAt(k).uri) }
            }
            r.complete(if (uris.isEmpty()) p.dismiss() else p.confirm(this, uris.toTypedArray()))
        }
    }
    /** Bookmarks file: save to a place the user picks, or read one (Chrome/Firefox export). Nothing is read or written until the user picks a file. */
    private val bkExport = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) { val text = backupText()
            Thread {
                val ok = try { contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null } catch (e: Exception) { false }
                runOnUiThread { Toast.makeText(this, L.t(if (ok) R.string.s_bk_saved else R.string.s_bk_file_failed), Toast.LENGTH_LONG).show() }
            }.start() }
    }
    private val bkImport = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) Thread {
            val text: String? = try { contentResolver.openInputStream(uri)?.use { s ->
                val bo = java.io.ByteArrayOutputStream(); val buf = ByteArray(16384); var tot = 0
                while (tot <= BackupFile.MAX_BYTES) { val n = s.read(buf); if (n < 0) break; bo.write(buf, 0, n); tot += n }
                if (bo.size() > BackupFile.MAX_BYTES) "\u0000TOOBIG" else String(bo.toByteArray(), Charsets.UTF_8) } } catch (e: Exception) { null }
            runOnUiThread { if (text == null) Toast.makeText(this, L.t(R.string.s_bk_file_failed), Toast.LENGTH_LONG).show() else onBackupText(text, text == "\u0000TOOBIG") }
        }.start()
    }
    private val bmExport = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/html")) { uri ->
        if (uri != null) {
            val text = BookmarkFile.export(Bookmarks.decode(prefs.getString("bookmarks", null))); val n = Bookmarks.decode(prefs.getString("bookmarks", null)).size
            Thread {
                val ok = try { contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null } catch (e: Exception) { false }
                runOnUiThread { Toast.makeText(this, if (ok) L.f(R.string.sf_bm_exported, n) else L.t(R.string.s_bm_file_failed), Toast.LENGTH_SHORT).show() }
            }.start()
        }
    }
    private val bmImport = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) Thread {
            var bmTooBig = false
            val found = try {
                contentResolver.openInputStream(uri)?.use { s ->
                    val bo = java.io.ByteArrayOutputStream(); val buf = ByteArray(16384); var tot = 0
                    while (tot <= BookmarkFile.MAX_BYTES) { val n = s.read(buf); if (n < 0) break; bo.write(buf, 0, n); tot += n }
                    val b = bo.toByteArray()
                    if (b.size > BookmarkFile.MAX_BYTES) emptyList<Bookmarks.Entry>().also { bmTooBig = true } else BookmarkFile.parse(String(b, Charsets.UTF_8), BookmarkFile.MAX_RECORDS + 1)
                }
            } catch (e: Exception) { null }
            runOnUiThread {
                if (bmTooBig) { Toast.makeText(this, L.t(R.string.s_bm_import_toobig), Toast.LENGTH_LONG).show(); return@runOnUiThread }
                if (found == null) { Toast.makeText(this, L.t(R.string.s_bm_file_failed), Toast.LENGTH_SHORT).show(); return@runOnUiThread }
                if (found.size > BookmarkFile.MAX_RECORDS) { Toast.makeText(this, L.t(R.string.s_bm_import_toobig), Toast.LENGTH_LONG).show(); return@runOnUiThread }   // whole file refused, nothing imported
                val existing0 = Bookmarks.decode(prefs.getString("bookmarks", null)); val add = BookmarkFile.fresh(existing0, found)
                if (add.isEmpty()) Toast.makeText(this, L.t(R.string.s_bm_none_in_file), Toast.LENGTH_SHORT).show()
                else if (existing0.size + add.size > Bookmarks.MAX) Toast.makeText(this, L.f(R.string.sf_bm_import_over, add.size, (Bookmarks.MAX - existing0.size).coerceAtLeast(0)), Toast.LENGTH_LONG).show()   // never a partial import
                else android.app.AlertDialog.Builder(this).setMessage(L.f(R.string.sf_add_links_q, add.size))
                    .setPositiveButton(L.t(R.string.s_save)) { _, _ ->
                        val now = Bookmarks.decode(prefs.getString("bookmarks", null)); val again = BookmarkFile.fresh(now, add)
                        val bmOk = if (now.size + again.size > Bookmarks.MAX) { Toast.makeText(this, L.f(R.string.sf_bm_import_over, again.size, (Bookmarks.MAX - now.size).coerceAtLeast(0)), Toast.LENGTH_LONG).show(); false } else BookmarkStore.put(prefs, "bookmarks", again + now)
                        if (bmOk) Toast.makeText(this, L.f(R.string.sf_links_added, again.size), Toast.LENGTH_SHORT).show() }
                    .setNegativeButton(L.t(R.string.s_cancel), null).show()
            }
        }.start()
    }
    private val historyLauncher = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        val u = r.data?.getStringExtra("url")
        if (r.data?.getStringExtra("action") == "open" && u != null) { if (!cur.priv) cur.session.loadUri(u) else newTab(false, u) }
        if (r.data?.getStringExtra("action") == "newtab" && u != null) newTab(false, u)
        if (r.data?.getStringExtra("action") == "newprivtab" && u != null && Bookmarks.valid(u)) newTab(true, u)
    }
    private fun openSettings() = settingsLauncher.launch(android.content.Intent(this, SettingsActivity::class.java).putExtra("acct", if (acct is AccountInfo.Result.One || acct === AccountInfo.Result.Several) 1 else 0))

    companion object {
        /** True once this launch has had its start-up clean-up decision. Reset when the user leaves the app (the activity finishes), so reopening it later in the same process counts as a new start; rotation and other re-creation do not. */
        @Volatile internal var startCleanHandled = false
        var runtime: GeckoRuntime? = null
        @Volatile var openTabs: List<Tab> = emptyList()
        /** Closes every private session so their (memory-only) data is discarded. Called when the task is swiped away. */
        fun discardPrivate() { try { openTabs.filter { it.priv }.forEach { it.session.close() } } catch (e: Exception) { } }
    }

    private var lastLook: String? = null
    override fun onResume() {
        BookmarkStore.onBlocked = { r -> run { android.widget.Toast.makeText(this, L.t(when (r) { BookmarkStore.UNREADABLE -> R.string.s_bm_unreadable_blocked; BookmarkStore.FULL -> R.string.s_bm_full; BookmarkStore.PENDING -> R.string.s_bk_pending; else -> R.string.s_bm_save_blocked }), android.widget.Toast.LENGTH_LONG).show() } }   // shown at once; callers only show success after BookmarkStore.put returns true
        if (pipLeft) { pipLeft = false; pipTab = null }   // came back (expanded), not dismissed
        super.onResume(); L.ctx = this; if (Theme.choice(this) == "auto") Theme.apply(this)   // re-check the clock when coming back
        armNightSwitch()
        applyKeepOn()
        val lookNow = Look.fresh(this).toString() + "|" + Cfg.startBg(this)
        if (lastLook != null && lastLook != lookNow && ::cur.isInitialized && !cur.priv && cur.lazy == null && isStartPageUrl(cur.url)) { try { cur.session.loadUri(homeUrl()) } catch (e: Exception) { } }   // Look changed in Settings: redraw an open start page now
        lastLook = lookNow
        if (::cur.isInitialized && cur.lazy != null) switchTo(cur)   // a tab whose process died in the background reloads only now, on return
        if (pendingRestartToast) { pendingRestartToast = false; if (::cur.isInitialized) Toast.makeText(this, L.t(R.string.s_tab_restarted), Toast.LENGTH_SHORT).show() }
    }

    // Remembers which app HE picks in the system Share sheet (count per app, this phone only) for the menu's quick-share icon.
    private val sharePickedReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: Context, i: android.content.Intent) {
            val cn = if (android.os.Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(android.content.Intent.EXTRA_CHOSEN_COMPONENT, android.content.ComponentName::class.java)
                else @Suppress("DEPRECATION") i.getParcelableExtra(android.content.Intent.EXTRA_CHOSEN_COMPONENT)
            if (cn != null) bumpShareCount(cn.flattenToShortString())
        }
    }
    private fun shareCounts(): org.json.JSONObject = try { org.json.JSONObject(prefs.getString("shareCounts", null) ?: "{}") } catch (e: Exception) { org.json.JSONObject() }
    private fun bumpShareCount(flat: String) {
        val o = shareCounts(); o.put(flat, o.optInt(flat, 0) + 1)
        prefs.edit().putString("shareCounts", o.toString()).apply()
    }
    /** The app he has shared to most often; null when he has not shared yet or it is gone from the phone. */
    private fun topShareTarget(): android.content.ComponentName? {
        val o = shareCounts(); var best: String? = null; var bestN = 0
        val it = o.keys(); while (it.hasNext()) { val k = it.next(); val n = o.optInt(k, 0); if (n > bestN) { bestN = n; best = k } }
        val flat = best ?: return null
        val cn = android.content.ComponentName.unflattenFromString(flat) ?: return null
        return try { packageManager.getActivityInfo(cn, 0); cn } catch (e: Exception) { o.remove(flat); prefs.edit().putString("shareCounts", o.toString()).apply(); null }
    }

    override fun onCreate(b: Bundle?) {
        TestEvidence.identity()
        if (Cfg.DIAG_FLAG_OFF) { check(Cfg.TEST_BUILD && BuildConfig.DEBUG); showDiagBanner() }   // diagnostic flag-off build only: fail closed outside a debug test build, and say so on screen
        Translate.engineSupported { ok -> translateOk = ok }
        Theme.apply(this); Look.applyAccentTheme(this)
        InstallInfo.resume(this)
        try { Reminders.rearm(this) } catch (e: Exception) { }
        // History retention / clear-on-start: once per fresh launch (not on rotation or other re-creation), synchronously and before the tabs are restored, so no page of this session is written first and then wiped.
        if (!startCleanHandled && b == null) try { HistoryTidy.run(applicationContext) } catch (e: Exception) { }   // a restored session (saved state present) is a continuation, not a start
        startCleanHandled = true
        try { if (recoverRestoreJournal()) Toast.makeText(this, L.t(R.string.s_bk_recovered), Toast.LENGTH_LONG).show() } catch (e: Exception) { }
        try { showJournalDialog() } catch (e: Exception) { }
        try { startService(android.content.Intent(this, TaskWatch::class.java)) } catch (e: Exception) { }
        super.onCreate(b)
        L.ctx = this
        try { registerReceiver(sharePickedReceiver, android.content.IntentFilter(SHARE_PICKED_ACTION), Context.RECEIVER_NOT_EXPORTED) } catch (e: Exception) { }
        setContentView(R.layout.main)
        // One-time consent gate for the phone-model note: nothing is sent before an explicit choice (InstallInfo).
        if (InstallInfo.available() && !InstallInfo.decided(this)) {
            android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_share_phone_model)).setMessage(InstallInfo.EXPLAIN).setCancelable(false)
                .setPositiveButton(L.t(R.string.s_allow)) { _, _ -> InstallInfo.decide(this, true) }
                .setNegativeButton(L.t(R.string.s_dont_allow)) { _, _ -> InstallInfo.decide(this, false) }.show()
        }
        askSolarLocationOnce()
        LocalHistory.prewarm(applicationContext)   // warm the start-page top-sites cache off the UI thread
        // Recents label: set explicitly (the launcher entry keeps its own short label "Tiwari").
        try {
            @Suppress("DEPRECATION")
            setTaskDescription(if (android.os.Build.VERSION.SDK_INT >= 33) android.app.ActivityManager.TaskDescription.Builder().setLabel("Tiwari Browser").build() else android.app.ActivityManager.TaskDescription("Tiwari Browser"))
        } catch (e: Exception) { }
        findViewById<androidx.swiperefreshlayout.widget.SwipeRefreshLayout>(R.id.srl).apply {
            setColorSchemeColors(Look.accentFill(this@MainActivity))
            // Pull-to-refresh only when the page is scrolled to its very top. Gecko keeps all other gestures.
            setOnChildScrollUpCallback { _, _ -> !::cur.isInitialized || cur.scrollY > 0 || !(findViewById<TGeckoView>(R.id.gecko)?.pullOk ?: false) }
            setOnRefreshListener { if (::cur.isInitialized) { if (!refreshDoc(cur)) cur.session.reload(); if (InternalDoc.isDocUrl(cur.url)) isRefreshing = false } else isRefreshing = false }
            contentDescription = L.t(R.string.s_pull_down_to_refresh)
        }
        urlBox = findViewById(R.id.url)
        try { findViewById<GeckoView>(R.id.gecko).setAutofillEnabled(Cfg.autofill(this)) } catch (e: Exception) { }
        progressBar = findViewById(R.id.progress)
        progressBar.progressTintList = android.content.res.ColorStateList.valueOf(Look.accentFill(this))
        (findViewById<android.view.View>(R.id.tabs).background?.mutate() as? android.graphics.drawable.GradientDrawable)?.setStroke(px(2), Look.accentFill(this))
        if (runtime == null) {
            val cb = ContentBlocking.Settings.Builder()
                .antiTracking(Cfg.AT_BASE)
                .build()
            runtime = GeckoRuntime.create(this, GeckoRuntimeSettings.Builder().contentBlocking(cb).build())
            Cfg.apply(this, runtime!!)
            // A page (YouTube, etc.) asks for landscape or portrait through screen.orientation.lock; the engine passes Android's own orientation constants. Nothing is forced when the page does not ask.
            runtime!!.orientationController.delegate = object : org.mozilla.geckoview.OrientationController.OrientationDelegate {
                override fun onOrientationLock(orientation: Int): org.mozilla.geckoview.GeckoResult<org.mozilla.geckoview.AllowOrDeny> {
                    runOnUiThread { fsOri.pageLock(orientation) }
                    return org.mozilla.geckoview.GeckoResult.fromValue(org.mozilla.geckoview.AllowOrDeny.ALLOW)
                }
                override fun onOrientationUnlock() { runOnUiThread { fsOri.pageUnlock() } }
            }
            if (BuildConfig.UBLOCK) installUblock()
            installAccountCheck()
            secureBridge.install(runtime!!)
            installSpeed()
        }
        restoreTabs()
        askNotificationOnce()
        Diag.noteExits(applicationContext)
        findViewById<android.view.View>(R.id.menu).setOnClickListener { showMenu() }
        findViewById<android.view.View>(R.id.tabs).setOnClickListener { showTabs() }
        findViewById<android.view.View>(R.id.tabs).setOnLongClickListener { v ->   // quick actions on the tab counter
            if (!::cur.isInitialized) return@setOnLongClickListener true
            val pm = android.widget.PopupMenu(this, v)
            pm.menu.add(0, 1, 0, L.t(if (privateMode) R.string.s_new_private_tab else R.string.s_new_tab))
            if (!privateMode) pm.menu.add(0, 2, 1, L.t(R.string.s_new_private_tab))
            pm.menu.add(0, 3, 2, L.t(R.string.s_close_tab))
            pm.setOnMenuItemClickListener { mi -> when (mi.itemId) { 1 -> newTab(privateMode); 2 -> newTab(true); 3 -> { thumbs.remove(cur); closeTab(cur) } }; true }
            pm.show(); true }
        findViewById<android.view.View>(R.id.micBtn).setOnClickListener { startVoiceSearch() }
        findViewById<android.view.View>(R.id.camBtn).setOnClickListener { startCameraSearch() }
        urlBox.setOnFocusChangeListener { _, f -> focusUi(f); if (f) loadSuggestData() else hideSuggest() }
        urlBox.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) { refreshSuggest() }
        })
        findViewById<android.view.View>(R.id.plusBtn).setOnClickListener { newTab(privateMode) }
        findViewById<android.view.View>(R.id.plusBtn).setOnLongClickListener { newTab(true); true }   // long-press: new private tab
        findViewById<android.view.View>(R.id.homeBtn).setOnClickListener { session.loadUri(if (cur.priv) privHomeUrl() else (Cfg.homepage(this).takeIf { it.isNotEmpty() } ?: homeUrl())) }
        findViewById<android.view.View>(R.id.siteBtn).setOnClickListener { showPageInfo() }

        // left/right swipe anywhere on the top bar (except the three-dot button) switches tabs; taps keep working.
        // The detector must sit on each child: touches a child consumes never reach the bar's own listener. It never
        // consumes an event (always false), so every button, the tab counter and the address field behave exactly as before.
        val swipeGd = android.view.GestureDetector(this, object : android.view.GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: android.view.MotionEvent?, e2: android.view.MotionEvent, vx: Float, vy: Float): Boolean {
                if (e1 == null || !::cur.isInitialized) return false
                val dx = e2.x - e1.x; val dy = e2.y - e1.y
                if (!swipeSwitchOk(dx, dy, vx, px(48), 600)) return false
                if (urlBox.hasFocus()) return false   // while editing the address, horizontal swipes belong to the text field (actual limitation, stated)
                val vis = tabs.filter { it.priv == privateMode }
                val i = vis.indexOf(cur); val next = vis.getOrNull(i + if (dx < 0) 1 else -1) ?: return false
                smoothSwitchTo(next)
                return false
            }
        })
        listOf(R.id.topbar, R.id.homeBtn, R.id.urlFrame, R.id.url, R.id.siteBtn, R.id.plusBtn, R.id.tabs).forEach {
            findViewById<android.view.View>(it).setOnTouchListener { _, ev -> swipeGd.onTouchEvent(ev); false }
        }   // R.id.menu deliberately excluded: the three-dot button never switches tabs
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { goBackOrClose(true) }
        })
        urlBox.setOnKeyListener { _, k, e ->
            if (k == android.view.KeyEvent.KEYCODE_ENTER && e.action == android.view.KeyEvent.ACTION_DOWN) {
                android.util.Log.i("TIWARI", "enter key in address bar"); load(urlBox.text.toString()); true
            } else false
        }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { v, insets ->
            val b = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars() or androidx.core.view.WindowInsetsCompat.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            androidx.core.view.WindowInsetsCompat.CONSUMED
        }
        urlBox.setOnEditorActionListener { _, a, e ->
            val enterKey = e != null && e.keyCode == android.view.KeyEvent.KEYCODE_ENTER && e.action == android.view.KeyEvent.ACTION_DOWN
            if (a == EditorInfo.IME_ACTION_GO || enterKey) { load(urlBox.text.toString()); true } else false
        }
        BookmarkStore.KEYS.forEach { BookmarkStore.ensureCopy(prefs, it) }   // damaged or partly unreadable lists: keep an exact copy before anything can rewrite them
        handleIntent(intent)
        watchKeyboard()
        if (!prefs.getBoolean("asked", false)) { prefs.edit().putBoolean("asked", true).apply(); if (prefs.getString("name", null) == null) askName { } }   // first opening: ask for a local label once
    }

    // uBlock Origin from Mozilla's add-on site (signed, free). Installed once, kept in the profile.
    private fun installUblock() {
        val wc = runtime!!.webExtensionController
        wc.promptDelegate = object : org.mozilla.geckoview.WebExtensionController.PromptDelegate {
            override fun onInstallPromptRequest(
                extension: org.mozilla.geckoview.WebExtension,
                permissions: Array<String>,
                origins: Array<String>,
                dataCollection: Array<String>
            ): org.mozilla.geckoview.GeckoResult<org.mozilla.geckoview.WebExtension.PermissionPromptResponse>? {
                val ok = extension.id == "uBlock0@raymondhill.net"
                return org.mozilla.geckoview.GeckoResult.fromValue(
                    org.mozilla.geckoview.WebExtension.PermissionPromptResponse(ok, false, false))
            }
        }
        wc.list().then({ list ->
            if (list == null || list.none { it.id == "uBlock0@raymondhill.net" })
                wc.install("https://addons.mozilla.org/firefox/downloads/file/5034826/ublock_origin-1.75.0.xpi",
                    org.mozilla.geckoview.WebExtensionController.INSTALLATION_METHOD_MANAGER)
            else org.mozilla.geckoview.GeckoResult.fromValue(null)
        }, { org.mozilla.geckoview.GeckoResult.fromValue(null) })
    }

    // Google account avatar: a built-in extension asks accounts.google.com which account is signed in and passes the raw answer here.
    // Held in memory only; validated by AccountInfo; cleared on any failure so a stale avatar never shows as signed in.
    @Volatile private var acct: AccountInfo.Result = AccountInfo.Result.None
    private val secureBridge = SecureBridge({ if (::cur.isInitialized) cur.session else null }) { m, reply -> runOnUiThread { reply(if (m.kind == "doc") SecureDocs.handle(this, m) else SecureNotes.handle(this, m)) } }
    private fun installAccountCheck() {
        try {
            val wc = runtime!!.webExtensionController
            wc.ensureBuiltIn("resource://android/assets/avatar/", "avatar@tiwari.local").then({ ext ->
                ext?.setMessageDelegate(object : org.mozilla.geckoview.WebExtension.MessageDelegate {
                    override fun onConnect(port: org.mozilla.geckoview.WebExtension.Port) {
                        if (port.name != "tiwariAccount" || port.sender.webExtension.id != "avatar@tiwari.local" || port.sender.environmentType != org.mozilla.geckoview.WebExtension.MessageSender.ENV_TYPE_EXTENSION) { port.disconnect(); return }
                        acctPort = port
                        port.setDelegate(object : org.mozilla.geckoview.WebExtension.PortDelegate {
                            override fun onPortMessage(message: Any, p: org.mozilla.geckoview.WebExtension.Port) {
                                if (p !== acctPort) return
                                val r = AccountInfo.fromMinimal(message as? org.json.JSONObject)
                                val now = android.os.SystemClock.elapsedRealtime()
                                val next = AccountInfo.next(acct, r, now - lastVerifiedAt)
                                if (r !== AccountInfo.Result.Invalid) lastVerifiedAt = now
                                if (next != acct) { acct = next; runOnUiThread { try { if (::cur.isInitialized && !cur.priv && isStartPageUrl(cur.url)) cur.session.loadUri(homeUrl()) } catch (e: Exception) {} } }
                            }
                            override fun onDisconnect(p: org.mozilla.geckoview.WebExtension.Port) { if (p === acctPort) acctPort = null }
                        })
                        requestAccountCheck()
                    }
                }, "tiwariAccount")
                org.mozilla.geckoview.GeckoResult.fromValue(null)
            }, { org.mozilla.geckoview.GeckoResult.fromValue(null) })
        } catch (e: Exception) { }
    }
    private var acctPort: org.mozilla.geckoview.WebExtension.Port? = null
    private var lastAcctCheck = 0L
    private var lastVerifiedAt = -1L
    private var pendingAcctCheck = false
    /** The one delayed check. It runs only while the app is on screen and the open tab is a normal tab; it is dropped on app stop, sign-out or cookie delete. */
    private val pendingRun = Runnable { pendingAcctCheck = false; if (appVisible && ::cur.isInitialized && !cur.priv) requestAccountCheck() }
    private fun dropPendingAcctCheck() { pendingAcctCheck = false; try { window.decorView.removeCallbacks(pendingRun) } catch (e: Exception) { } }
    @Volatile private var appVisible = false
    /** Asks the extension to check once. At most one check per minute. Only on app start, start page opening, or after a Google sign-in/account page finished loading. While the Sign in button shows, one throttled request is kept and run when the minute is over; no loop. */
    private fun requestAccountCheck() {
        val p = acctPort ?: return
        val now = android.os.SystemClock.elapsedRealtime()
        val wait = if (lastAcctCheck == 0L) 0L else AccountInfo.CHECK_GAP_MS - (now - lastAcctCheck)
        if (wait > 0) {
            if (acct !is AccountInfo.Result.One && acct !== AccountInfo.Result.Several && !pendingAcctCheck) {
                pendingAcctCheck = true
                window.decorView.postDelayed(pendingRun, wait + 300)
            }
            return
        }
        lastAcctCheck = now
        try { p.postMessage(org.json.JSONObject().put("c", "check")) } catch (e: Exception) { }
    }
    /** The web login is known to be ending (cookies deleted, or a Google sign-out page): forget the avatar now and show Sign in. */
    private fun invalidateAccount() {
        acct = AccountInfo.Result.None; lastVerifiedAt = -1L; dropPendingAcctCheck()
        try { if (::cur.isInitialized && !cur.priv && isStartPageUrl(cur.url)) cur.session.loadUri(homeUrl()) } catch (e: Exception) { }
    }
    private fun avatarParam(): String {
        val cur0 = acct
        if (cur0 === AccountInfo.Result.Unknown) return "&u=1"
        if (cur0 === AccountInfo.Result.Several) return "&a=" + android.util.Base64.encodeToString("{\"i\":\"\\u2022\"}".toByteArray(), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)
        val a = cur0 as? AccountInfo.Result.One ?: return ""
        val o = org.json.JSONObject().put("i", AccountInfo.initial(a.email)); if (a.photo != null) o.put("p", a.photo)
        return "&a=" + android.util.Base64.encodeToString(o.toString().toByteArray(), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)
    }
    // Start page URL carrying the most-visited sites from local history in the fragment (normal tabs only; nothing preset, nothing from cookies)
    /** Page texts for the two start pages, passed in the URL hash so they follow the app language. Keys match data-t in the HTML. */
    private fun pageText(): String {
        val o = org.json.JSONObject()
        mapOf("ph" to R.string.h_ph, "vs" to R.string.s_voice_search, "sp" to R.string.s_search_with_photo, "gp" to R.string.h_gp, "ga" to R.string.h_ga, "si" to R.string.h_si,
            "pt" to R.string.h_pt, "hi" to R.string.h_hi, "ns" to R.string.h_ns, "rm" to R.string.h_rm, "ra" to R.string.h_ra, "gaa" to R.string.h_gaa).forEach { (k, v) -> o.put(k, getString(v)) }
        return android.util.Base64.encodeToString(o.toString().toByteArray(Charsets.UTF_8), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)
    }
    private fun privHomeUrl() = "resource://android/assets/home_private.html#t=" + pageText()

    /** The internal page a restored/reloaded tab address belongs to, from a saved tiwari:// address or a live secure-extension URL (base-independent: the base is unknown before the extension installs). */
    private fun pageOfRestored(t: Tab): InternalPages.Page? =
        if (t.url.startsWith("tiwari://") || t.url.startsWith("chrome://")) InternalPages.resolve(t.url) ?: (ChromeAddresses.resolve(t.url) as? ChromeAddresses.Result.Open)?.page
        else securePageOf(t.url)

    /** Reload of a tab after a content-process death or the first show of a lazy restored tab. Secure pages go through the secure transport with a bounded readiness wait; no session-state/address-hash/native fallback for them. */
    private fun loadRestored(t: Tab, st: GeckoSession.SessionState?) {
        val pg = pageOfRestored(t)
        if (pg != null && Cfg.SECURE_PAGES && InternalDocs.secureServes(pg) && (!t.priv || pg == InternalPages.Page.PASSGEN)) { secureRestoreWhenReady(t, pg, st, 8); return }
        if (st != null) t.session.restoreState(st) else if (t.url.isNotEmpty()) t.session.loadUri(restoredUrl(t))
    }
    private fun secureRestoreWhenReady(t: Tab, pg: InternalPages.Page, st: GeckoSession.SessionState?, left: Int) {
        if (t !in tabs) return
        val u = secureUrlFor(secureBridge.pageUrl, pg)
        if (u != null) { t.lazy = null; if (st != null) t.session.restoreState(st) else t.session.loadUri(u); return }
        if (left <= 0) {
            if (t === cur) { t.lazy = null; secureOpenFailed(pg) }   // visible tab: explicit failure with retry
            else t.lazy = InternalDocs.addrOf(pg)   // background tab: stay unloaded; selecting it tries again (no blank, no silent native)
            return
        }
        urlBox.postDelayed({ secureRestoreWhenReady(t, pg, st, left - 1) }, 250)
    }

    /** On restore, an open start page comes back in the CURRENT style (with fresh top sites), not the URL frozen when it was saved. */
    private fun restoredUrl(t: Tab): String = when {
        isStartPageUrl(t.url) -> homeUrl(t.desktop)
        isPrivStartUrl(t.url) -> privHomeUrl()
        t.url.startsWith("tiwari://") || t.url.startsWith("chrome://") -> {
            val pg = InternalPages.resolve(t.url) ?: (ChromeAddresses.resolve(t.url) as? ChromeAddresses.Result.Open)?.page
            when {
                pg != null && Cfg.SECURE_PAGES && InternalDocs.secureServes(pg) -> if (t.priv && pg != InternalPages.Page.PASSGEN) privHomeUrl() else t.url   // secure pages load through the secure transport (loadRestored), never the address-hash doc page; a private tab never holds one (pass generator excepted)
                pg != null -> InternalDocs.build(this, pg, t.url)?.let { InternalDoc.url(it) } ?: homeUrl(t.desktop)
                else -> homeUrl(t.desktop)
            }
        }
        else -> t.url
    }
    private fun homeUrl(dk: Boolean = ::cur.isInitialized && cur.desktop): String {
        val sites = LocalHistory.topSites(this, 10)   // start page recent-apps bar: up to 10, scrolls sideways
        val d = (if (Theme.dark(this)) "d=1" else "d=0") + (if (Look.fresh(this)) "&l=1" else "") + (if (dk) "&dk=1" else "") + (if (Cfg.startBg(this) > 0 && Cfg.homeStyle(this) != "old") "&bg=" + Cfg.startBg(this) else "")
        val page = startPageFile(Cfg.homeStyle(this))
        if (sites.isEmpty()) return "resource://android/assets/" + page + "#" + d + avatarParam() + "&t=" + pageText()
        val a = org.json.JSONArray(); sites.forEach { a.put(org.json.JSONObject().put("h", it.first).put("u", it.second)) }
        return "resource://android/assets/" + page + "#" + d + avatarParam() + "&s=" + android.util.Base64.encodeToString(a.toString().toByteArray(), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING) + "&t=" + pageText()
    }
    // Site permissions, asked only when a page requests them (per request, nothing stored). Android's own prompt follows for camera, microphone and location.
    private var androidPermCb: ((Boolean) -> Unit)? = null
    private val androidPermLauncher = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) { r ->
        androidPermCb?.invoke(r.isNotEmpty() && r.values.all { it }); androidPermCb = null }
    private fun siteHost(uri: String) = android.net.Uri.parse(uri).host ?: uri
    private val pendingAsks = mutableListOf<android.app.AlertDialog>()
    /** Names the page that asked; when an embedded frame asks on another page, both are shown. Answered exactly once; open dialogs are answered "deny" if the screen closes. */
    private fun askSite(what: String, origin: String, topUrl: String?, result: (Boolean) -> Unit) {
        val o = siteHost(origin); val t = topUrl?.let { android.net.Uri.parse(it).host }
        val who = if (t != null && t != o) "$o (embedded in $t)" else o
        var done = false
        fun fin(ok: Boolean) { if (!done) { done = true; result(ok) } }
        val dlg = AlertDialog.Builder(this).setTitle(L.f(R.string.sf_allow_who, who)).setMessage(L.f(R.string.sf_page_wants, what))
            .setPositiveButton(L.t(R.string.s_allow)) { _, _ -> fin(true) }.setNegativeButton(L.t(R.string.s_dont_allow)) { _, _ -> fin(false) }
            .setOnCancelListener { fin(false) }.setOnDismissListener { fin(false); pendingAsks.remove(it as android.app.AlertDialog) }.create()
        pendingAsks.add(dlg); dlg.show()
    }
    private fun topUrlOf(s: GeckoSession) = tabs.firstOrNull { it.session === s }?.url?.takeIf { it.startsWith("http") }
    private val locWin = LocWindow<Tab>()
    private val mediaGrants = MediaGrants<Tab>()
    @Volatile private var locHintAt = 0L
    private val sitePermissions = object : GeckoSession.PermissionDelegate {
        override fun onAndroidPermissionsRequest(s: GeckoSession, permissions: Array<out String>?, callback: GeckoSession.PermissionDelegate.Callback) {
            val need = (permissions ?: emptyArray()).filter { androidx.core.content.ContextCompat.checkSelfPermission(this@MainActivity, it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
            if (need.isEmpty()) { callback.grant(); return }
            androidPermCb = { ok -> if (ok) callback.grant() else callback.reject() }
            androidPermLauncher.launch(need.toTypedArray())
        }
        override fun onContentPermissionRequest(s: GeckoSession, perm: GeckoSession.PermissionDelegate.ContentPermission): org.mozilla.geckoview.GeckoResult<Int>? {
            return when (perm.permission) {
                GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> {
                    // Blocked unless the user chose "Use location on this site" in the page menu for THIS site (60 s window, memory only). Nothing is asked or stored on page load.
                    // Allowed only for the tab the user opened the window in, while it is still on that origin; the asking origin must be that same origin (a frame from another origin is denied).
                    if (!Cfg.SESSION_PERMISSIONS) {
                        // Older behaviour: ask each time with the site dialog (asking origin must match the page's origin; embedded frames are denied).
                        val tabOld = tabs.firstOrNull { it.session === s }
                        val asker = LocGate.origin(perm.thirdPartyOrigin ?: perm.uri)
                        if (asker == null || asker != LocGate.origin(tabOld?.url)) return org.mozilla.geckoview.GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
                        val res = org.mozilla.geckoview.GeckoResult<Int>()
                        runOnUiThread { askSite("location", perm.thirdPartyOrigin ?: perm.uri, topUrlOf(s)) { ok -> res.complete(if (ok) GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW else GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY) } }
                        return res
                    }
                    val tabNow = tabs.firstOrNull { it.session === s }
                    if (locWin.allows(tabNow, tabs, tabNow?.url, LocGate.origin(perm.thirdPartyOrigin ?: perm.uri), android.os.SystemClock.uptimeMillis())) return org.mozilla.geckoview.GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW)
                    val now = android.os.SystemClock.uptimeMillis()
                    if (now - locHintAt > 30_000) { locHintAt = now; runOnUiThread { Toast.makeText(this@MainActivity, L.t(R.string.s_loc_blocked_hint), Toast.LENGTH_LONG).show() } }
                    return org.mozilla.geckoview.GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
                }
                GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> org.mozilla.geckoview.GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
                GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE, GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE -> {
                    // The user's autoplay choice, normal tabs only. The default and private tabs keep the old reply (PROMPT).
                    val tabA = tabs.firstOrNull { it.session === s }
                    org.mozilla.geckoview.GeckoResult.fromValue(if (tabA == null || tabA.priv) GeckoSession.PermissionDelegate.ContentPermission.VALUE_PROMPT else Autoplay.reply(prefs.getString("autoplay", null), perm.permission) ?: GeckoSession.PermissionDelegate.ContentPermission.VALUE_PROMPT)
                }
                else -> org.mozilla.geckoview.GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_PROMPT)
            }
        }
        override fun onMediaPermissionRequest(s: GeckoSession, uri: String, video: Array<out GeckoSession.PermissionDelegate.MediaSource>?, audio: Array<out GeckoSession.PermissionDelegate.MediaSource>?, callback: GeckoSession.PermissionDelegate.MediaCallback) {
            val what = listOfNotNull(if (!video.isNullOrEmpty()) "camera" else null, if (!audio.isNullOrEmpty()) "microphone" else null).joinToString(" and ")
            if (what.isEmpty()) { callback.reject(); return }
            // Allowed once on this tab and site: not asked again until the tab closes or moves to another site (memory only; frames from other origins always ask).
            val kinds = setOfNotNull(if (!video.isNullOrEmpty()) "camera" else null, if (!audio.isNullOrEmpty()) "microphone" else null)
            val tabNow = tabs.firstOrNull { it.session === s }
            if (Cfg.SESSION_PERMISSIONS && mediaGrants.allows(tabNow, tabs, tabNow?.url, LocGate.origin(uri), kinds)) { callback.grant(video?.firstOrNull()?.id, audio?.firstOrNull()?.id); return }
            askSite(what, uri, topUrlOf(s)) { ok -> if (ok) { if (Cfg.SESSION_PERMISSIONS && tabNow != null && LocGate.origin(uri) == LocGate.origin(tabNow.url)) mediaGrants.grant(tabNow, tabNow.url, kinds); callback.grant(video?.firstOrNull()?.id, audio?.firstOrNull()?.id) } else callback.reject() }
        }
    }

    /** Android 10+ needs no storage permission for DownloadManager downloads to Downloads. On Android 8-9 the permission is asked here, only when a download starts. */
    private fun startDownload(u: android.net.Uri, name: String, priv: Boolean = false) {
        fun go() = try {
            val rq = android.app.DownloadManager.Request(u).setTitle(name)
                .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, name)
            DownloadRules.apply(rq, prefs)
            val id = (getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager).enqueue(rq)
            if (!priv) prefs.edit().putString("dl_log", DownloadLog.encode(DownloadLog.add(DownloadLog.decode(prefs.getString("dl_log", null)), DownloadLog.Entry(id, name, System.currentTimeMillis())))).apply()
            Toast.makeText(this, L.f(R.string.sf_downloading, name), Toast.LENGTH_SHORT).show()
        } catch (e: Exception) { Toast.makeText(this, L.t(R.string.s_download_failed), Toast.LENGTH_SHORT).show() }
        val perm = android.Manifest.permission.WRITE_EXTERNAL_STORAGE
        if (android.os.Build.VERSION.SDK_INT < 29 && androidx.core.content.ContextCompat.checkSelfPermission(this, perm) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            androidPermCb = { ok -> if (ok) go() else Toast.makeText(this, L.t(R.string.s_download_needs_storage_permission_on_thi), Toast.LENGTH_LONG).show() }
            androidPermLauncher.launch(arrayOf(perm))
        } else go()
    }

    private var camUri: android.net.Uri? = null
    private val camPermLauncher = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) launchCamera() else Toast.makeText(this, L.t(R.string.s_camera_permission_is_needed_to_take), Toast.LENGTH_LONG).show()
    }
    private val takePic = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.TakePicture()) { ok ->
        val u = camUri
        if (ok && u != null) showPhotoChoices(u)
    }
    /** After the photo: sent to Google Lens (web upload), results open in a new tab. The photo leaves the phone only here. */
    private fun showPhotoChoices(uri: android.net.Uri) {
        if (isFinishing || isDestroyed) return
        val f = camFile ?: return
        Toast.makeText(this, L.t(R.string.s_sending_photo_lens), Toast.LENGTH_SHORT).show()
        Thread {
            val r = try { LensUpload.pageDataUrl(f) } catch (e: Exception) { null }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (r != null) newTab(camWasPrivate, r) else Toast.makeText(this, L.t(R.string.s_google_lens_search_could_not_be), Toast.LENGTH_LONG).show()
            }
        }.start()
    }
    private var camFile: java.io.File? = null
    private var camWasPrivate = false
    private fun startCameraSearch() {
        camWasPrivate = ::cur.isInitialized && cur.priv
        if (checkSelfPermission(android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) launchCamera()
        else camPermLauncher.launch(android.Manifest.permission.CAMERA)
    }
    private fun launchCamera() {
        try {
            val dir = java.io.File(cacheDir, "shots").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
            val f = java.io.File.createTempFile("photo", ".jpg", dir)
            val u = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.files", f)
            camUri = u; camFile = f
            takePic.launch(u)
        } catch (e: Exception) { Toast.makeText(this, L.t(R.string.s_no_camera_app_found_on_this), Toast.LENGTH_LONG).show() }
    }

    private var recognizer: android.speech.SpeechRecognizer? = null
    private val micPermLauncher = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) listenNow() else Toast.makeText(this, L.t(R.string.s_microphone_permission_is_needed_for_voic), Toast.LENGTH_LONG).show()
    }
    /** Voice search: Android's microphone permission prompt (first use), then this app listens through the phone's speech recognition service. That service is the phone's own (usually Google) and may process the audio online. */
    private fun startVoiceSearch() {
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) listenNow()
        else micPermLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
    }
    private var micDlg: AlertDialog? = null
    private var voiceLangs: List<String>? = null
    /** Asks the phone's speech service which languages it reports. Result may be empty: some services do not answer. */
    private fun queryVoiceLangs(done: () -> Unit) {
        if (voiceLangs != null) { done(); return }
        try {
            sendOrderedBroadcast(android.speech.RecognizerIntent.getVoiceDetailsIntent(this), null, object : android.content.BroadcastReceiver() {
                override fun onReceive(c: Context?, i: android.content.Intent?) {
                    voiceLangs = try { getResultExtras(true).getStringArrayList(android.speech.RecognizerIntent.EXTRA_SUPPORTED_LANGUAGES) ?: emptyList() } catch (e: Exception) { emptyList() }
                    done()
                }
            }, null, android.app.Activity.RESULT_OK, null, null)
        } catch (e: Exception) { voiceLangs = emptyList(); done() }
    }
    private fun stopListening() {
        try { recognizer?.cancel(); recognizer?.destroy() } catch (e: Exception) { }
        recognizer = null
        try { micDlg?.dismiss() } catch (e: Exception) { }
        micDlg = null
    }
    override fun onStop() {
        if (pipLeft && !isInPictureInPictureMode) pipDismissed()
        appVisible = false; dropPendingAcctCheck()
        stopListening()
        if (!authInProgress) { privUnlocked = false; autoSkip = false; if (Cfg.lockPrivate(this) && tabs.any { it.priv }) { try { tabDialog?.dismiss(); sheet?.dismiss() } catch (e: Exception) { } } }
        super.onStop()
    }
    override fun onStart() {
        super.onStart()
        appVisible = true; autoTick()
        updateSecureFlag()
        if (!authInProgress && ::cur.isInitialized && cur.priv && lockOn() && !privUnlocked) { showCover(); if (!autoSkip) authenticate(null) }
    }

    // ---- private tab lock: Android screen lock (PIN/pattern/password) via the system's own confirm screen; no passwords handled here ----
    private var privUnlocked = false
    private fun privAllowedNow() = !(lockOn() && !privUnlocked)
    private var authInProgress = false
    private var autoSkip = false  // after Cancel, do not re-open the lock screen in a loop; the cover has Unlock / Go to normal tabs buttons
    private var afterAuth: (() -> Unit)? = null
    private var cover: android.view.View? = null
    /** The single history-recording gate for every committed navigation: normal tabs only, FailGuard suppresses
     *  addresses the engine just reported as failed. Extracted from the navigation delegate for direct host tests. */
    internal fun recordVisit(tab: Tab, url: String, now: Long = System.currentTimeMillis()) {
        if (!tab.priv && tab.fg.allowAdd(url, now)) LocalHistory.add(applicationContext, url, "")
    }
    private fun lockOn() = Cfg.lockPrivate(this) && tabs.any { it.priv }
    private val authLauncher = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        authInProgress = false
        if (r.resultCode == RESULT_OK) { privUnlocked = true; hideCover(); val a = afterAuth; afterAuth = null; a?.invoke() } else { afterAuth = null; autoSkip = true }
    }
    private fun authenticate(then: (() -> Unit)?) {
        afterAuth = then
        val km = getSystemService(android.app.KeyguardManager::class.java)
        val i = try { if (km?.isDeviceSecure == true) km.createConfirmDeviceCredentialIntent(L.t(R.string.s_unlock_private_tabs), L.t(R.string.s_use_your_phone_screen_lock)) else null } catch (e: Exception) { null }
        if (i == null) {
            // no phone screen lock: fail CLOSED. Private tabs stay locked; the user can go to normal tabs or set a phone screen lock.
            privUnlocked = false; showCover()
            Toast.makeText(this, L.t(R.string.s_private_tabs_are_locked_set_a), Toast.LENGTH_LONG).show()
            afterAuth = null; return
        }
        authInProgress = true
        try { authLauncher.launch(i) } catch (e: Exception) { authInProgress = false }
    }
    private fun showCover() {
        if (cover != null) return
        val c = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; gravity = android.view.Gravity.CENTER; setBackgroundColor(0xFF171724.toInt()); isClickable = true; isFocusable = true }
        c.addView(android.widget.TextView(this).apply { text = L.t(R.string.s_private_tabs_are_locked); textSize = 20f; setTextColor(0xFFFFFFFF.toInt()); gravity = android.view.Gravity.CENTER; setPadding(px(24), px(8), px(24), px(16)) })
        c.addView(android.widget.Button(this).apply { text = L.t(R.string.s_unlock); setOnClickListener { authenticate(null) } })
        c.addView(android.widget.Button(this).apply { text = L.t(R.string.s_go_to_normal_tabs); setOnClickListener {
            val n = normalReturnTab(); if (n != null) switchTo(n) else newTab(false); hideCover() } })
        (findViewById<android.view.ViewGroup>(android.R.id.content)).addView(c, android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT))
        cover = c
    }
    private fun hideCover() { cover?.let { (it.parent as? android.view.ViewGroup)?.removeView(it) }; cover = null }
    /** A private tab on screen is hidden from Recents and screenshots (the lock adds the credential gate on top). Same decision as applySecureFlag so the two never disagree. */
    private fun updateSecureFlag() = applySecureFlag()
    private fun afterSettings() {
        runtime?.let { Cfg.apply(this, it) }
        try { findViewById<GeckoView>(R.id.gecko).setAutofillEnabled(Cfg.autofill(this)) } catch (e: Exception) { }
        updateSecureFlag(); updateChrome()
        // a changed start-page style (New/Classic) must reach pages already open, not only new tabs
        tabs.toList().forEach { t ->
            try {
                if (isStartPageUrl(t.url)) t.session.loadUri(homeUrl(t.desktop))
                else if (isPrivStartUrl(t.url)) t.session.loadUri(privHomeUrl())
            } catch (e: Exception) { }
        }
    }

    // ---- tab groups ----
    private fun pruneGroups() { groups.removeAll { g -> tabs.none { it.group == g.id } } }
    /** Asks for a name and saves the open normal tabs as a session. A refused save (restore waiting) says why and asks again with the typed name. */
    internal fun askSaveSession(init: String) { askGroupName(init, L.t(R.string.s_save_session)) { n ->
                        val u = TabSessions.cleanUrls(tabs.filter { !it.priv }.map { it.url })
                        if (BackupGuard.blocked(prefs)) { Toast.makeText(this, L.t(R.string.s_bk_pending), Toast.LENGTH_LONG).show(); askSaveSession(n); return@askGroupName }
                        prefs.edit().putString("sessions", TabSessions.encode(TabSessions.add(TabSessions.decode(prefs.getString("sessions", null)), n, u, System.currentTimeMillis()))).apply()
                        Toast.makeText(this, L.f(R.string.sf_session_saved, u.size), Toast.LENGTH_SHORT).show() } 
    }
    private fun askGroupName(initial: String, title: String, ok: (String) -> Unit) {
        val et = EditText(this).apply { setText(initial); setSingleLine(); filters = arrayOf(android.text.InputFilter.LengthFilter(30)); setSelectAllOnFocus(true) }
        android.app.AlertDialog.Builder(this).setTitle(title).setView(et)
            .setPositiveButton(L.t(R.string.s_save)) { _, _ -> val n = et.text.toString().trim(); if (n.isNotEmpty()) ok(n) }.setNegativeButton(L.t(R.string.s_cancel), null).show()
    }
    private fun groupMenu(t: Tab, after: () -> Unit) {
        val labels = ArrayList<String>(); val acts = ArrayList<() -> Unit>()
        if (Bookmarks.valid(t.url)) { labels.add(L.t(R.string.s_duplicate_tab)); acts.add { newTab(t.priv, t.url); after() } }
        if (tabs.count { it.priv == t.priv } > 1) { labels.add(L.t(R.string.s_close_other_tabs)); acts.add { tabs.filter { it !== t && it.priv == t.priv && !it.pinned }.forEach { closeTab(it) }; switchTo(t); saveTabs(); after() } }
        run {
            val idx = tabs.indexOf(t)
            val victims = TabTools.sameSiteIndexes(tabs.map { TabTools.Item(it.url, it.pinned, it.priv) }, idx).map { tabs[it] }
            val host = TabTools.hostOf(t.url)
            if (host != null && victims.size >= 2) { labels.add(L.f(R.string.sf_close_site_tabs, host, victims.size)); acts.add { victims.forEach { closeTab(it) }; saveTabs(); after() } }
        }
        run {
            val its = tabs.map { TabTools.Item(it.url, it.pinned, it.priv) }; val idx = tabs.indexOf(t)
            val aft = TabTools.closeAround(its, idx, true).map { tabs[it] }; val bef = TabTools.closeAround(its, idx, false).map { tabs[it] }
            if (aft.isNotEmpty()) { labels.add(L.f(R.string.sf_close_after, aft.size)); acts.add { aft.forEach { closeTab(it) }; saveTabs(); after() } }
            if (bef.isNotEmpty()) { labels.add(L.f(R.string.sf_close_before, bef.size)); acts.add { bef.forEach { closeTab(it) }; saveTabs(); after() } }
            fun mv(toEnd: Boolean) { val ord = TabTools.moveTab(its, idx, toEnd); val snap = tabs.toList(); tabs.clear(); ord.forEach { tabs.add(snap[it]) }; saveTabs(); after() }
            val same = its.indices.filter { its[it].priv == t.priv }
            if (same.size > 1 && same.first() != idx) { labels.add(L.t(R.string.s_move_tab_start)); acts.add { mv(false) } }
            if (same.size > 1 && same.last() != idx) { labels.add(L.t(R.string.s_move_tab_end)); acts.add { mv(true) } }
        }
        if (!t.priv && Bookmarks.valid(t.url)) {   // normal tabs only: a private tab's address is not copied, shared or saved from here
            labels.add(L.t(R.string.s_copy_link)); acts.add { copyLink(t.url) }
            labels.add(L.t(R.string.s_share_link)); acts.add { shareLink(t.url) }
            labels.add(L.t(R.string.s_save_link_later)); acts.add { val bmOk = BookmarkStore.put(prefs, "readlater", Bookmarks.add(Bookmarks.decode(prefs.getString("readlater", null)), Bookmarks.Entry(t.title, t.url))); if (bmOk) Toast.makeText(this, L.t(R.string.s_read_later_saved), Toast.LENGTH_SHORT).show() }
        }
        labels.add(L.t(if (t.pinned) R.string.s_unpin_tab else R.string.s_pin_tab)); acts.add { t.pinned = !t.pinned; saveTabs(); after() }
        labels.add(L.t(if (MuteCtl.isMuted(t.session)) R.string.s_tab_unmute else R.string.s_tab_mute)); acts.add {
            Toast.makeText(this, L.t(when (MuteCtl.toggle(t.session)) { MuteCtl.Result.MUTED_NOW -> R.string.s_tab_muted; MuteCtl.Result.MUTE_PENDING -> R.string.s_tab_mute_pending; MuteCtl.Result.UNMUTED -> R.string.s_tab_unmuted }), Toast.LENGTH_LONG).show(); after() }
        labels.add(L.t(R.string.s_new_group_with_this_tab)); acts.add { SheetViews.newGroupDialog(this, Theme.dark(this), L.t(R.string.s_one_tab), groupColors) { n, c ->
            val id = "g" + System.currentTimeMillis(); groups.add(Group(id, n, c, t.priv)); t.group = id; saveTabs(); after() } }
        groups.filter { it.priv == t.priv && it.id != t.group }.forEach { g -> labels.add(L.f(R.string.sf_add_to_group, g.name)); acts.add { t.group = g.id; saveTabs(); after() } }
        if (t.group != null) { labels.add(L.t(R.string.s_remove_from_group)); acts.add { t.group = null; pruneGroups(); saveTabs(); after() } }
        android.app.AlertDialog.Builder(this).setTitle(t.title.ifBlank { L.t(R.string.s_tab) }).setItems(labels.toTypedArray()) { _, w -> acts[w]() }.show()
    }
    private fun groupHeaderMenu(g: Group, after: () -> Unit) {
        android.app.AlertDialog.Builder(this).setTitle(g.name).setItems(arrayOf(L.t(R.string.s_rename), L.t(R.string.s_change_colour), L.t(R.string.s_ungroup_tabs_tabs_stay_open))) { _, w ->
            when (w) {
                0 -> askGroupName(g.name, L.t(R.string.s_rename_group)) { n -> g.name = n; saveTabs(); after() }
                1 -> { g.color = groupColors[(groupColors.indexOf(g.color) + 1) % groupColors.size]; saveTabs(); after() }
                else -> {
                    val doUngroup = { tabs.filter { it.group == g.id }.forEach { it.group = null }; groups.remove(g); saveTabs(); after() }
                    if (prefs.getBoolean("ungroupDontAsk", false)) doUngroup()
                    else SheetViews.confirmUngroup(this, g.name) { dontAsk -> if (dontAsk) prefs.edit().putBoolean("ungroupDontAsk", true).apply(); doUngroup() }.show()
                }
            } }.show()
    }
    private fun listenNow() {
        if (!android.speech.SpeechRecognizer.isRecognitionAvailable(this)) { Toast.makeText(this, L.t(R.string.s_voice_search_is_not_available_on), Toast.LENGTH_LONG).show(); return }
        recognizer?.destroy()
        val r = android.speech.SpeechRecognizer.createSpeechRecognizer(this); recognizer = r
        val dark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val dp = resources.displayMetrics.density
        fun px(v: Int) = (v * dp).toInt()
        val bg = if (dark) 0xFF1C1C22.toInt() else 0xFFFFFFFF.toInt()
        val fg = if (dark) 0xFFEDEEF3.toInt() else 0xFF1B1D2A.toInt()
        val sub = if (dark) 0xFFA0A3B1.toInt() else 0xFF5F6368.toInt()
        val accent = Look.accent(this, dark)
        val halo = android.view.View(this).apply { background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor((accent and 0x00FFFFFF) or 0x33000000) } }
        val micBg = android.widget.FrameLayout(this).apply {
            background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(accent) }
            addView(android.widget.ImageView(context).apply { setImageResource(R.drawable.ic_mic); setColorFilter(0xFFFFFFFF.toInt()) }, android.widget.FrameLayout.LayoutParams(px(32), px(32), android.view.Gravity.CENTER))
        }
        val micBox = android.widget.FrameLayout(this).apply {
            addView(halo, android.widget.FrameLayout.LayoutParams(px(96), px(96), android.view.Gravity.CENTER))
            addView(micBg, android.widget.FrameLayout.LayoutParams(px(64), px(64), android.view.Gravity.CENTER))
        }
        val title = android.widget.TextView(this).apply { text = "Listening\u2026"; setTextColor(fg); textSize = 20f; typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = android.view.Gravity.CENTER }
        val heard = android.widget.TextView(this).apply { text = L.t(R.string.s_speak_now); setTextColor(sub); textSize = 16f; gravity = android.view.Gravity.CENTER; minLines = 2 }
        val chips = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER }
        val note = android.widget.TextView(this).apply { text = L.t(R.string.s_your_phones_speech_service_turns_the); setTextColor(sub); textSize = 11f; gravity = android.view.Gravity.CENTER }
        val cancel = android.widget.TextView(this).apply {
            text = L.t(R.string.s_cancel); setTextColor(accent); textSize = 15f; typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = android.view.Gravity.CENTER
            setPadding(px(24), px(12), px(24), px(12)); isClickable = true; contentDescription = L.t(R.string.s_cancel_voice_search)
        }
        val card = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL; gravity = android.view.Gravity.CENTER_HORIZONTAL
            setPadding(px(24), px(28), px(24), px(16))
            background = android.graphics.drawable.GradientDrawable().apply { setColor(bg); cornerRadius = 28f * dp }
            addView(micBox, android.widget.LinearLayout.LayoutParams(px(96), px(96)))
            addView(title, android.widget.LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(12) })
            addView(heard, android.widget.LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(8) })
            addView(chips, android.widget.LinearLayout.LayoutParams(-2, -2).apply { topMargin = px(12) })
            addView(note, android.widget.LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(12) })
            addView(cancel, android.widget.LinearLayout.LayoutParams(-2, -2).apply { topMargin = px(8) })
        }
        val dlg = AlertDialog.Builder(this).setView(card).setOnCancelListener { r.cancel() }.create()
        dlg.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0))
        cancel.setOnClickListener { try { r.cancel() } catch (e: Exception) { }; dlg.dismiss() }
        micDlg = dlg
        dlg.show()
        val chosen = prefs.getString("voiceLang", "") ?: ""
        fun fillChips() {
            val sup = voiceLangs ?: return
            val opts = mutableListOf("" to "Auto")
            for ((pre, label) in listOf("hi" to "\u0939\u093F\u0928\u094D\u0926\u0940", "en" to "English", "sa" to "\u0938\u0902\u0938\u094D\u0915\u0943\u0924\u092E\u094D")) {
                val tag = sup.firstOrNull { it.equals("$pre-IN", true) } ?: sup.firstOrNull { it.startsWith(pre, true) }
                if (tag != null) opts.add(tag to label)
            }
            if (opts.size < 2) return
            chips.removeAllViews()
            for ((tag, label) in opts) chips.addView(android.widget.TextView(this).apply {
                text = label; textSize = 13f; gravity = android.view.Gravity.CENTER; setPadding(px(14), px(7), px(14), px(7))
                val on = tag == chosen
                setTextColor(if (on) 0xFFFFFFFF.toInt() else fg)
                background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = 20f * dp; setColor(if (on) accent else (if (dark) 0xFF2A2A2E.toInt() else 0xFFECEDF3.toInt())) }
                contentDescription = L.f(R.string.sf_voice_language, label)
                setOnClickListener { if (tag != chosen) { prefs.edit().putString("voiceLang", tag).apply(); r.cancel(); dlg.dismiss(); listenNow() } }
            }, android.widget.LinearLayout.LayoutParams(-2, -2).apply { marginStart = px(4); marginEnd = px(4) })
        }
        queryVoiceLangs { if (dlg.isShowing) fillChips() }
        var lastPartial = ""
        r.setRecognitionListener(object : android.speech.RecognitionListener {
            override fun onResults(b: Bundle?) {
                dlg.dismiss()
                val list = b?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)
                val said = list?.firstOrNull { !it.isNullOrBlank() }?.trim()
                r.destroy(); if (recognizer === r) recognizer = null
                if (!said.isNullOrBlank()) load(said)
            }
            override fun onError(e: Int) {
                r.destroy(); if (recognizer === r) recognizer = null
                if (e == android.speech.SpeechRecognizer.ERROR_CLIENT) { dlg.dismiss(); return }
                // Nothing final came back but some words were heard: show them for review. Nothing is searched unless the user taps Search.
                if ((e == android.speech.SpeechRecognizer.ERROR_NO_MATCH || e == android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT) && lastPartial.isNotBlank() && dlg.isShowing) {
                    title.text = L.t(R.string.s_is_this_right); halo.visibility = android.view.View.INVISIBLE
                    val words = lastPartial
                    cancel.text = L.t(R.string.s_close)
                    val act = android.widget.LinearLayout(this@MainActivity).apply { gravity = android.view.Gravity.CENTER }
                    fun btn(t: String, on: Boolean, f: () -> Unit) = android.widget.TextView(this@MainActivity).apply {
                        text = t; textSize = 14f; typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = android.view.Gravity.CENTER; setPadding(px(20), px(10), px(20), px(10))
                        setTextColor(if (on) 0xFFFFFFFF.toInt() else fg)
                        background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = 22f * dp; setColor(if (on) accent else (if (dark) 0xFF2A2A2E.toInt() else 0xFFECEDF3.toInt())) }
                        setOnClickListener { f() }
                    }
                    act.addView(btn(L.t(R.string.s_try_again), false) { dlg.dismiss(); listenNow() }, android.widget.LinearLayout.LayoutParams(-2, -2).apply { marginEnd = px(8) })
                    act.addView(btn(L.t(R.string.s_search), true) { dlg.dismiss(); load(words) })
                    card.addView(act, card.indexOfChild(cancel), android.widget.LinearLayout.LayoutParams(-2, -2).apply { topMargin = px(8) })
                    return
                }
                dlg.dismiss()
                Toast.makeText(this@MainActivity, if (e == android.speech.SpeechRecognizer.ERROR_NO_MATCH || e == android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT) L.t(R.string.s_did_not_catch_that_try_again) else L.t(R.string.s_voice_search_failed), Toast.LENGTH_SHORT).show()
            }
            override fun onReadyForSpeech(p: Bundle?) { heard.text = L.t(R.string.s_speak_now) }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) { val k = (1f + (v.coerceIn(0f, 10f) / 10f) * 0.5f); halo.scaleX = k; halo.scaleY = k }
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() { title.text = "Searching\u2026" }
            override fun onPartialResults(b: Bundle?) {
                val t = b?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()
                if (!t.isNullOrBlank()) { lastPartial = t; heard.text = t; heard.setTextColor(fg) }
            }
            override fun onEvent(t: Int, b: Bundle?) {}
        })
        // Language: left to the phone's default (no hard-coded language). Web-search model suits short queries.
        r.startListening(android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            .apply { if (chosen.isNotEmpty()) putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, chosen) }
            .putExtra(android.speech.RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            .putExtra("android.speech.extra.SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS", 1800L)
            .putExtra("android.speech.extra.SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS", 1500L))
    }

    private fun newTab(priv: Boolean, startUrl: String? = null, existing: GeckoSession? = null, lazyUrl: String? = null): GeckoSession {
        val dd = prefs.getBoolean("desktopDefault", false)
        val sb = GeckoSessionSettings.Builder().usePrivateMode(priv)
        if (dd) sb.userAgentMode(GeckoSessionSettings.USER_AGENT_MODE_DESKTOP).viewportMode(GeckoSessionSettings.VIEWPORT_MODE_DESKTOP)
        val sess = existing ?: GeckoSession(sb.build())
        val tab = Tab(sess, priv)
        tab.desktop = dd
        if (!priv) speedExt?.let { attachSpeed(sess, it) }
        if (Cfg.SECURE_PAGES) secureBridge.attach(sess)
        sess.historyDelegate = object : GeckoSession.HistoryDelegate {      // only the back/forward list is used; visited-link answers stay as the engine default
            override fun onHistoryStateChange(s: GeckoSession, list: GeckoSession.HistoryDelegate.HistoryList) {
                tab.hist = try { HistJump.snap(list.map { it.uri ?: "" }, list.map { it.title ?: "" }, list.currentIndex) } catch (e: Exception) { null }
            }
        }
        sess.scrollDelegate = object : GeckoSession.ScrollDelegate { override fun onScrollChanged(s: GeckoSession, x: Int, y: Int) { tab.scrollY = y } }
        sess.selectionActionDelegate = SelSearch.Delegate(this,       // "Search with <engine>" in the selection bar: new tab of the same kind, plain search only
            { Engines.label(prefs.getString("engine", null), prefs.getString("engineCustom", null)) },
            { if (::cur.isInitialized && cur === tab) tab.url else "\u0000" },
            { q -> newTab(tab.priv, Engines.url(prefs.getString("engine", null), prefs.getString("engineCustom", null), q)) },
            { Toast.makeText(this, L.t(R.string.s_sel_toolong), Toast.LENGTH_LONG).show() },
            { body -> saveSelectionNote(body) }, { !tab.priv }, { Toast.makeText(this, L.t(R.string.s_sel_note_toolong), Toast.LENGTH_LONG).show() },
            { w -> confirmDefine(tab, w) }, { !tab.priv && Dictionary.live },
            { link -> confirmTextLink(tab, link) }, { !tab.priv },
            { r -> showQuantity(r) })   // "Save to Notes": normal tabs only, explicit tap
        sess.permissionDelegate = sitePermissions
        sess.mediaSessionDelegate = if (!priv) MediaCtl.delegate(applicationContext, sess, false) else MuteCtl.privateDelegate(sess)
        sess.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onFullScreen(s: GeckoSession, fullScreen: Boolean) {
                runOnUiThread { if (!::cur.isInitialized || s === cur.session) setFullscreenUi(fullScreen) }
            }
            override fun onExternalResponse(s: GeckoSession, response: org.mozilla.geckoview.WebResponse) {
                // downloads: hand the link to Android's DownloadManager (public Downloads folder); no cookies are forwarded
                runOnUiThread { try {
                    val u = android.net.Uri.parse(response.uri)
                    val pp = PdfSave.plan(response.uri, response.headers, java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date()))
                    if (pp is PdfSave.Plan.Save) handleViewerPdf(tab, response, pp.name)
                    else if (u.scheme == "http" || u.scheme == "https") {
                        try { response.body?.close() } catch (e: Exception) {}   // the download re-fetches by address; this stream is not used
                        val name = android.webkit.URLUtil.guessFileName(response.uri, null, null)
                        if (Cfg.askDownload(this@MainActivity)) { val nameBox = android.widget.EditText(this@MainActivity).apply { setText(name); setSingleLine(true); setSelection(0, name.substringBeforeLast('.', name).length) }
                            android.app.AlertDialog.Builder(this@MainActivity).setTitle(L.t(R.string.s_download_this_file))
                            .setMessage((u.host ?: "") + "\n" + L.t(R.string.s_dl_name_hint)).setView(nameBox)
                            .setPositiveButton(L.t(R.string.s_download)) { _, _ -> startDownload(u, DownloadRules.cleanName(nameBox.text.toString(), name), tab.priv) }.setNegativeButton(L.t(R.string.s_cancel), null).show() }
                        else startDownload(u, name, tab.priv)
                    } else { try { response.body?.close() } catch (e: Exception) {} }
                } catch (e: Exception) { try { response.body?.close() } catch (e2: Exception) {}; Toast.makeText(this@MainActivity, L.t(R.string.s_download_failed), Toast.LENGTH_SHORT).show() } }
            }
            override fun onContextMenu(s: GeckoSession, screenX: Int, screenY: Int, element: GeckoSession.ContentDelegate.ContextElement) {
                val link = element.linkUri?.takeIf { Bookmarks.valid(it) }
                val img = if (element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_IMAGE) element.srcUri?.takeIf { Bookmarks.valid(it) } else null
                if (link == null && img == null) return
                runOnUiThread { openSheet { card ->
                    val mute = if (privateMode || Theme.dark(this@MainActivity)) 0xFFB4B6C4.toInt() else 0xFF6B7280.toInt()
                    card.addView(sheetText((link ?: img!!).take(80), 13f, mute))
                    if (link != null) {
                        if (!tab.priv) card.addView(sheetRow("@ic_plus", L.t(R.string.s_open_in_new_tab), null, { newTab(false, link) }))
                        if (!tab.priv && Bookmarks.valid(link)) card.addView(sheetRow("@ic_plus", L.t(R.string.s_open_in_background), null, { sheet?.dismiss(); newTab(false, lazyUrl = link); saveTabs(); Toast.makeText(this@MainActivity, L.t(R.string.s_opened_in_background), Toast.LENGTH_SHORT).show() }))   // added as a background tab; it loads when first shown, same as a restored tab
                        card.addView(sheetRow("@ic_private", L.t(R.string.s_open_in_private_tab), null, { newTab(true, link) }))
                        card.addView(sheetRow("@ic_copy", L.t(R.string.s_copy_link), null, { copyLink(link) }))
                        if (LinkClean.hasTrackers(link)) card.addView(sheetRow("@ic_copy", L.t(R.string.s_copy_clean_link), null, { copyLink(LinkClean.clean(link)) }))
                        if (!tab.priv) card.addView(sheetRow("@ic_bookmark", L.t(R.string.s_bookmark_link), null, {
                            val bmOk = BookmarkStore.put(prefs, "bookmarks", Bookmarks.add(Bookmarks.decode(prefs.getString("bookmarks", null)), Bookmarks.Entry(element.title.orEmpty(), link)))
                            if (bmOk) Toast.makeText(this@MainActivity, L.t(R.string.s_bookmark_saved), Toast.LENGTH_SHORT).show() }))
                        card.addView(sheetRow("@ic_share", L.t(R.string.s_share_link), null, { shareLink(link) }))
                        if (!tab.priv) card.addView(sheetRow("@ic_history", L.t(R.string.s_save_link_later), null, {
                            val l0 = Bookmarks.decode(prefs.getString("readlater", null))
                            val bmOk = BookmarkStore.put(prefs, "readlater", Bookmarks.add(l0, Bookmarks.Entry(element.title.orEmpty(), link)))
                            if (bmOk) Toast.makeText(this@MainActivity, L.t(R.string.s_read_later_saved), Toast.LENGTH_SHORT).show() }))
                    }
                    if (img != null) {
                        card.addView(sheetRow("@ic_plus", L.t(R.string.s_open_image_in_new_tab), null, { newTab(tab.priv, img) }))
                        card.addView(sheetRow("@ic_download", L.t(R.string.s_save_image), null, { val u = android.net.Uri.parse(img); startDownload(u, android.webkit.URLUtil.guessFileName(img, null, null), tab.priv) }))
                        card.addView(sheetRow("@ic_copy", L.t(R.string.s_copy_image_address), null, { copyLink(img) }))
                        card.addView(sheetRow("@ic_share", L.t(R.string.s_share_image_address), null, { shareLink(img) }))
                        TabTools.cleanText(element.altText)?.let { tx -> card.addView(sheetRow("@ic_copy", L.t(R.string.s_copy_image_description), null, { copyLink(tx) })) }
                    }
                } }
            }
            override fun onCrash(s: GeckoSession) { recover(tab, "crash") }
            override fun onKill(s: GeckoSession) { recover(tab, "kill") }
            override fun onTitleChange(s: GeckoSession, title: String?) {
                if (!title.isNullOrBlank()) { tab.title = title; if (!tab.priv) LocalHistory.setTitle(applicationContext, tab.url, title) }
                if (title != null && title.startsWith("ADTEST")) android.util.Log.i("TIWARI", title)   // test page only
            }
        }
        sess.contentBlockingDelegate = object : ContentBlocking.Delegate {
            override fun onContentBlocked(s: GeckoSession, event: ContentBlocking.BlockEvent) {
                tab.blocks.onEvent(event.antiTrackingCategory, event.cookieBehaviorCategory, event.isBlocking)
                if (tab.url.startsWith("http://10.0.2.2")) android.util.Log.i("TIWARI", "blocked cat=" + event.antiTrackingCategory + " host=" + (android.net.Uri.parse(event.uri).host ?: "?"))
            }
        }
        sess.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onSecurityChange(s: GeckoSession, info: GeckoSession.ProgressDelegate.SecurityInformation) { tab.secOk = info.isSecure; tab.sec = try { CertInfo.from(info) } catch (_: Throwable) { null } }
            override fun onSessionStateChange(s: GeckoSession, st: GeckoSession.SessionState) { if (!tab.priv) { tab.state = st; if (isSecureUrl(tab.url, secureBridge.pageUrl)) TestEvidence.log("state_saved secure=true") } }   // kept in memory only, used to restore a tab after a content-process kill; TEST-BUILD evidence for secure pages only
            override fun onPageStart(s: GeckoSession, url: String) { tab.secOk = null; tab.sec = null; locWin.onPageStart(tab); if (readTab === tab) stopReading(); tab.blocks.onPageStart() }
            override fun onPageStop(s: GeckoSession, success: Boolean) { android.util.Log.i("TIWARI", "pagestop success=" + success + " priv=" + tab.priv); runOnUiThread { findViewById<androidx.swiperefreshlayout.widget.SwipeRefreshLayout>(R.id.srl)?.isRefreshing = false }
                if (success && !tab.priv) { val h = android.net.Uri.parse(tab.url).host; if (AccountInfo.isSignOutPage(h, android.net.Uri.parse(tab.url).path)) invalidateAccount(); if (h == "accounts.google.com" || h == "myaccount.google.com" || h == "www.google.com" || h == "google.com" || isStartPageUrl(tab.url)) requestAccountCheck() } }
            override fun onProgressChange(s: GeckoSession, progress: Int) {
                if (tab !== cur) return
                progressBar.progress = progress
                progressBar.visibility = if (progress in 1..99) android.view.View.VISIBLE else android.view.View.INVISIBLE
            }
        }
        sess.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onAlertPrompt(s: GeckoSession, p: GeckoSession.PromptDelegate.AlertPrompt): org.mozilla.geckoview.GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
                val r = org.mozilla.geckoview.GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                runOnUiThread { AlertDialog.Builder(this@MainActivity).setTitle(p.title ?: L.t(R.string.s_message_from_page)).setMessage(p.message)
                    .setPositiveButton(L.t(R.string.s_ok)) { _, _ -> r.complete(p.dismiss()) }.setOnCancelListener { r.complete(p.dismiss()) }.show() }
                return r
            }
            override fun onButtonPrompt(s: GeckoSession, p: GeckoSession.PromptDelegate.ButtonPrompt): org.mozilla.geckoview.GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
                val r = org.mozilla.geckoview.GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                runOnUiThread { AlertDialog.Builder(this@MainActivity).setTitle(p.title ?: L.t(R.string.s_confirm)).setMessage(p.message)
                    .setPositiveButton(L.t(R.string.s_ok)) { _, _ -> r.complete(p.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.POSITIVE)) }
                    .setNegativeButton(L.t(R.string.s_cancel)) { _, _ -> r.complete(p.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.NEGATIVE)) }
                    .setOnCancelListener { r.complete(p.dismiss()) }.show() }
                return r
            }
            override fun onTextPrompt(s: GeckoSession, p: GeckoSession.PromptDelegate.TextPrompt) = formPrompts.text(p)
            override fun onChoicePrompt(s: GeckoSession, p: GeckoSession.PromptDelegate.ChoicePrompt) = formPrompts.choice(p)
            override fun onColorPrompt(s: GeckoSession, p: GeckoSession.PromptDelegate.ColorPrompt) = formPrompts.color(p)
            override fun onDateTimePrompt(s: GeckoSession, p: GeckoSession.PromptDelegate.DateTimePrompt) = formPrompts.dateTime(p)
            override fun onFilePrompt(s: GeckoSession, p: GeckoSession.PromptDelegate.FilePrompt): org.mozilla.geckoview.GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
                // system file picker; only the file(s) the user picks are passed to the page
                val r = org.mozilla.geckoview.GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                pendingFile = Pair(p, r)
                val i = android.content.Intent(android.content.Intent.ACTION_GET_CONTENT).addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("*/*")
                if (p.type == GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE) i.putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, true)
                p.mimeTypes?.takeIf { it.isNotEmpty() && it.all { m -> m.contains("/") } }?.let { i.putExtra(android.content.Intent.EXTRA_MIME_TYPES, it) }
                runOnUiThread { try { filePicker.launch(i) } catch (e: Exception) { pendingFile = null; r.complete(p.dismiss()) } }
                return r
            }
        }
        sess.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLoadError(s: GeckoSession, uri: String?, error: org.mozilla.geckoview.WebRequestError): org.mozilla.geckoview.GeckoResult<String>? {
                tab.secOk = null; tab.sec = null
                android.util.Log.w("TIWARI", "loaderror code=" + error.code + " cat=" + error.category + " priv=" + tab.priv)   // no URL logged
                if (!tab.priv && uri != null) tab.fg.onError(uri, System.currentTimeMillis())?.let { t -> LocalHistory.dropFailed(applicationContext, uri, t - 1000) }   // a failed or blocked address is not a visited page
                // Returning null makes the engine drop the load without any page. Show a plain explanation instead (no way to continue, no script, no link).
                val page = try { ErrorPage.forError(error, uri, { L.t(it) }, { id, a -> L.f(id, a) }) } catch (e: Exception) { null }
                return if (page == null) null else org.mozilla.geckoview.GeckoResult.fromValue(page)
            }
            override fun onLoadRequest(s: GeckoSession, request: GeckoSession.NavigationDelegate.LoadRequest): org.mozilla.geckoview.GeckoResult<org.mozilla.geckoview.AllowOrDeny>? {
                // Sites the user blocked (Settings > Site settings > Blocked sites): checked first so they win over every redirect rule. Navigation only; local list.
                if (request.uri.startsWith("http") && BlockSites.isBlocked(request.uri, BlockSites.decode(prefs.getString("blocked_sites", null)))) {
                    runOnUiThread { Toast.makeText(this@MainActivity, L.t(R.string.s_site_blocked), Toast.LENGTH_LONG).show() }
                    return org.mozilla.geckoview.GeckoResult.fromValue(org.mozilla.geckoview.AllowOrDeny.DENY)
                }
                // Back/forward (or a restored history entry) landing on a start page of the NOT-chosen style: show the chosen one instead (normal tabs only; private start page is separate)
                if (!tab.priv && isStartPageUrl(request.uri) && !startPageMatchesStyle(request.uri, Cfg.homeStyle(this@MainActivity))) {
                    runOnUiThread { try { s.loadUri(homeUrl(tab.desktop)) } catch (e: Exception) { } }
                    return org.mozilla.geckoview.GeckoResult.fromValue(org.mozilla.geckoview.AllowOrDeny.DENY)
                }
                // tiwari:// links work only from the app's own start page (home.html); anything else is just denied
                if (request.uri.startsWith("tiwari://")) {
                    if (tab.url.startsWith("resource://android/assets/home")) runOnUiThread { startPageRequest(tab, s, request.uri) }
                    else if (InternalDoc.isDocUrl(tab.url)) runOnUiThread { internalDocRequest(tab, s, request.uri) }
                    return org.mozilla.geckoview.GeckoResult.fromValue(org.mozilla.geckoview.AllowOrDeny.DENY)
                }
                // Links for other apps (UPI/payment apps, phone, mail, SMS, intent://): the engine does not open these itself. Handed over only after a tap, never from a script on its own.
                val ext = ExternalLinks.parse(request.uri)
                if (ext != null) {
                    if (request.hasUserGesture) runOnUiThread { openExternal(s, ext) }
                    return org.mozilla.geckoview.GeckoResult.fromValue(org.mozilla.geckoview.AllowOrDeny.DENY)
                }
                return null
            }
            override fun onNewSession(s: GeckoSession, uri: String): org.mozilla.geckoview.GeckoResult<GeckoSession>? {
                // links that open a new window (target=_blank) become a new tab of the same kind (private stays private)
                val st = GeckoSessionSettings.Builder().usePrivateMode(tab.priv).build()
                return org.mozilla.geckoview.GeckoResult.fromValue(newTab(tab.priv, null, GeckoSession(st)))
            }
            override fun onCanGoBack(s: GeckoSession, can: Boolean) { tab.canBack = can; refreshNav() }
            override fun onCanGoForward(s: GeckoSession, can: Boolean) { tab.canFwd = can; refreshNav() }
            override fun onLocationChange(s: GeckoSession, url: String?, perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>, hasUserGesture: Boolean) {
                if (url != null && !url.startsWith("data:")) {   // the photo-search hand-off page carries the photo: never kept as the tab's address or in history
                    if (!CertInfo.sameOrigin(tab.url, url)) { tab.secOk = null; tab.sec = null }; tab.url = url   // security info belongs to one document: dropped on each address change, shown again only if the engine reports it afterwards
                    saveTabs()
                    updateNameTag()
                    if (tab === cur) { lastUrl = url; runOnUiThread { updateChrome(); urlBox.setText(InternalDoc.addressOf(url) ?: secureAddressOf(url, secureBridge.pageUrl) ?: if (url.startsWith("resource://")) "" else url) } }
                    if (tab === cur && InternalDoc.isDocUrl(url)) runOnUiThread { refreshDoc(tab) }
                    recordVisit(tab, url)
                }
            }
        }
        if (lazyUrl != null) { tab.url = lazyUrl; tab.lazy = lazyUrl; tabs.add(tab); return sess }   // restored background tab: opened and loaded only when first shown
        if (existing == null) sess.open(runtime!!)   // a session handed to Gecko for target=_blank must stay unopened
        tabs.add(tab)
        switchTo(tab)
        if (existing == null) sess.loadUri(startUrl ?: (if (priv) privHomeUrl() else homeUrl(prefs.getBoolean("desktopDefault", false))))
        return sess
    }

    /** Opens a link in another app. If that app is not installed: try any app that handles the link, then the page's own web address if it gave one, else say so. */
    private fun openExternal(s: GeckoSession, t: ExternalLinks.Target) {
        fun go(pkg: String?): Boolean = try {
            startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(t.uri)).addCategory(android.content.Intent.CATEGORY_BROWSABLE).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK).also { if (pkg != null) it.setPackage(pkg) }); true
        } catch (e: Exception) { false }
        if (go(t.pkg)) return
        if (t.pkg != null && go(null)) return
        if (t.fallback != null) { try { s.loadUri(t.fallback) } catch (e: Exception) { } } else Toast.makeText(this, L.t(R.string.s_no_app_for_link), Toast.LENGTH_LONG).show()
    }

    private fun recover(t: Tab, why: String) = runOnUiThread {
        Diag.add(applicationContext, "onGecko" + why.replaceFirstChar { it.uppercase() }, t.url, t.priv)   // local only, no URL text
        val loop = Diag.looping()
        // A background tab whose process died is NOT reopened here: reopening every dead session at once spikes
        // memory right after a kill and feeds the kill-restart loop. It is reloaded fresh when he returns to it.
        if (!reopenNow(::cur.isInitialized && t === cur, appVisible)) {
            // Dead session, app not showing it (background tab OR whole app in background): do NOT spawn a fresh
            // content process now. Reopening in the background is what restarted the kill-reopen loop and pushed a
            // "Tab restarted" toast over other apps. It reloads when he returns to it.
            t.state = null
            if (t.url.isNotEmpty()) t.lazy = t.url
            if (::cur.isInitialized && t === cur) pendingRestartToast = true   // one notice, on return, never over another app
            return@runOnUiThread
        }
        t.session.open(runtime!!)
        val st = t.state
        // the documented recovery: restore the tab's session state (history, scroll, form data); fall back to its address
        if (!loop) { loadRestored(t, st); if (isSecureUrl(t.url, secureBridge.pageUrl) || securePageOf(t.url) != null) TestEvidence.log("state_restore secure=true used_state=" + (st != null)) }
        else {
            // crash loop: no instant reload (that spins the kill-reopen loop), but never leave the visible tab blank.
            // Queue one delayed retry; if he switches away first, the lazy reload on switchTo handles it instead.
            if (t.url.isNotEmpty()) t.lazy = t.url
            findViewById<GeckoView>(R.id.gecko).postDelayed({
                if (::cur.isInitialized && cur === t && t.lazy != null) {
                    t.lazy = null
                    if (t.url.isNotEmpty()) loadRestored(t, null) else t.session.loadUri(if (t.priv) privHomeUrl() else homeUrl(t.desktop))
                }
            }, 5000)
        }
        if (t === cur) {
            urlBox.hint = if (loop) L.t(R.string.s_tab_stopped_reload_to_try_again) else L.t(R.string.s_tab_restarted)
            Toast.makeText(this, if (loop) L.t(R.string.s_tab_stopped_reload_to_try_again) else L.t(R.string.s_tab_restarted), Toast.LENGTH_SHORT).show()   // the address box is hidden on the start page
            // a notice, not a state: put the normal hint back after 6 s (unless it is the loop notice)
            if (!loop) urlBox.postDelayed({ if (::cur.isInitialized) urlBox.hint = if (cur.priv) L.t(R.string.s_private_tab) else L.t(R.string.s_search_or_enter_address) }, 6000)
        }
    }

    override fun onTrimMemory(level: Int) { Diag.lastTrim = level; super.onTrimMemory(level) }

    override fun onNewIntent(i: android.content.Intent) { super.onNewIntent(i); handleIntent(i) }

    /** Links opened from other apps (VIEW http/https) open in a new normal tab. */
    private fun handleIntent(i: android.content.Intent?) {
        // Launcher long-press shortcuts: a new empty tab, normal or private. Both only open a blank tab; nothing is read or sent.
        if (Cfg.TEST_BUILD && i?.action == "com.tiwari.browser.TEST_PROBE_RELOAD") { if (::cur.isInitialized && isSecureUrl(cur.url, secureBridge.pageUrl)) { TestEvidence.log("probe_reload_attempt"); cur.session.reload() } else TestEvidence.log("probe_reload_not_on_secure_page"); return }   // test build only: drops the extension page's Port without a Back navigation
        if (Cfg.TEST_BUILD && i?.action == "com.tiwari.browser.TEST_SEED_BIG_NOTES") { seedBigNotes(); return }   // test build only: three maximum-size synthetic notes for the byte-cap check
        if (Cfg.TEST_BUILD && i?.action == "com.tiwari.browser.TEST_SEED_NOTES") { seedSyntheticNotes(); return }   // test build only: synthetic notes for the paging check
        if (Cfg.TEST_BUILD && i?.action == "com.tiwari.browser.TEST_PROBE_STALE") { probeStaleSecure(); return }   // test build only: never in a release
        if (i?.action == "com.tiwari.browser.TEST_CLIP_CHECK") { clipCheck(); return }   // test build only: clipboard read-back, boolean and lengths only
        if (i?.action == "com.tiwari.browser.SHORTCUT_NEW_TAB") { newTab(false); return }
        if (i?.action == "com.tiwari.browser.SHORTCUT_PRIVATE_TAB") { newTab(true); return }
        if (i?.action == SearchWidget.ACTION) {   // home-screen search bar: an empty search, never the text of a page that was open
            if (i.getStringExtra("wt") != SearchWidget.token(this)) return   // not from our own widget: ignore
            // A fresh normal tab unless the current one is already a blank normal tab, so no open page's address is shown or selected and a private tab is left alone.
            if (!::cur.isInitialized || cur.priv || cur.url.isNotBlank()) newTab(false)
            urlBox.postDelayed({ if (::cur.isInitialized && !cur.priv && cur.url.isBlank()) { urlBox.setText(""); urlBox.requestFocus()
                (getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).showSoftInput(urlBox, 0) } }, 300)
            return
        }
        // Text shared from another app, or sent from the text-selection menu: always a new NORMAL tab, never the current page, never a private tab.
        val fromText = i?.action == android.content.Intent.ACTION_SEND || i?.action == android.content.Intent.ACTION_PROCESS_TEXT
        if (fromText && i != null) {
            if (i.flags and android.content.Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return   // re-launch from recents must not repeat it
            if (i.type?.startsWith("text/plain") != true) return
            val txt = if (i.action == android.content.Intent.ACTION_SEND) i.getCharSequenceExtra(android.content.Intent.EXTRA_TEXT) else i.getCharSequenceExtra(android.content.Intent.EXTRA_PROCESS_TEXT)
            when (val r = ShareIntake.parse(txt)) {
                is ShareIntake.Result.Open -> newTab(false, r.url)
                is ShareIntake.Result.Search -> newTab(false, Engines.url(prefs.getString("engine", null), prefs.getString("engineCustom", null), r.query))
                ShareIntake.Result.TooLong -> Toast.makeText(this, L.t(R.string.s_share_toolong), Toast.LENGTH_LONG).show()
                ShareIntake.Result.Refuse -> Toast.makeText(this, L.t(R.string.s_share_refused), Toast.LENGTH_LONG).show()
            }
            i.action = null   // handled once
            return
        }
        val d = i?.data
        if (i?.action == android.content.Intent.ACTION_VIEW && d != null && (d.scheme == "https" || d.scheme == "http")) {
            if (i.getBooleanExtra("tb_new_tab", false) || !::cur.isInitialized || cur.priv) newTab(false, d.toString()) else cur.session.loadUri(d.toString())
        }
    }

    private var restoring = false
    /** Normal tabs only: page addresses of open normal tabs and which one was selected, kept on this phone so they come back after the app is swiped away. Private tabs are never written. */
    private fun saveTabs() {
        if (restoring) return
        val normal = tabs.filter { !it.priv }
        val a = org.json.JSONArray()
        normal.forEach { a.put(if (it.url.startsWith("http://") || it.url.startsWith("https://")) it.url else ((InternalDoc.addressOf(it.url) ?: secureAddressOf(it.url, secureBridge.pageUrl))?.takeIf { x -> x.startsWith("tiwari://") && !x.startsWith("tiwari://license") || x.startsWith("chrome://") } ?: "")) }
        val gi = org.json.JSONArray(); normal.forEach { gi.put(it.group ?: "") }
        val pn = org.json.JSONArray(); normal.forEach { pn.put(it.pinned) }
        val used = normal.mapNotNull { it.group }.toSet()
        val gd = org.json.JSONArray(); groups.filter { !it.priv && it.id in used }.forEach { gd.put(org.json.JSONObject().put("id", it.id).put("name", it.name).put("color", it.color)) }
        val e = prefs.edit().putString("tabsUrls", a.toString()).putString("tabsGroups", gi.toString()).putString("tabsPinned", pn.toString()).putString("groupDefs", gd.toString())
        val sel = normal.indexOf(cur)
        if (sel >= 0) e.putInt("tabsSel", sel)   // while a private tab is shown, keep the last normal selection
        e.apply()
    }

    private fun restoreTabs() {
        var urls = listOf<String>()
        try { val a = org.json.JSONArray(prefs.getString("tabsUrls", "[]")); urls = (0 until a.length()).map { a.getString(it) } } catch (e: Exception) { }
        if (urls.isEmpty() || !Cfg.restoreTabs(this)) { newTab(false); return }
        restoring = true
        try { urls.forEach { u -> newTab(false, null, null, u) }   // all restored tabs wait unloaded; only the selected one loads
            try {
                val gd = org.json.JSONArray(prefs.getString("groupDefs", "[]"))
                for (k in 0 until gd.length()) { val o = gd.getJSONObject(k); groups.add(Group(o.getString("id"), o.getString("name"), o.getInt("color"), false)) }
                val gi = org.json.JSONArray(prefs.getString("tabsGroups", "[]")); val nt = tabs.filter { !it.priv }
                for (k in 0 until minOf(gi.length(), nt.size)) { val id = gi.getString(k); if (id.isNotEmpty() && groups.any { it.id == id }) nt[k].group = id }
            } catch (e: Exception) { }
            try { val pj = org.json.JSONArray(prefs.getString("tabsPinned", "[]")); val nt2 = tabs.filter { !it.priv }; for (k in 0 until minOf(pj.length(), nt2.size)) nt2[k].pinned = pj.getBoolean(k) } catch (e: Exception) { }
            val sel = prefs.getInt("tabsSel", 0).coerceIn(0, urls.size - 1)
            val normal = tabs.filter { !it.priv }; if (sel < normal.size) switchTo(normal[sel])
        } finally { restoring = false }
        saveTabs()
    }

    // Swipe tab switch without a visible jump: snapshot what is on screen, hold it on top while the new
    // tab's surface attaches underneath, then fade it out (120ms). The old pixels stay visible the whole time.
    // Any failure falls back to the plain instant switch. The overlay is always removed: by the fade, by the
    // next switch (any source), or by pause/destroy - it can never linger or leak across normal/private.
    @Volatile private var switching = false
    private var switchOverlay: android.view.View? = null
    private fun clearSwitchOverlay() {
        switchOverlay?.let { o -> (o.parent as? android.view.ViewGroup)?.removeView(o); o.animate().cancel() }
        switchOverlay = null
        switching = false
    }
    private fun smoothSwitchTo(next: Tab) {
        if (switching) { switchTo(next); return }
        val gv = findViewById<GeckoView>(R.id.gecko)
        val snap = try { gv.capturePixels() } catch (e: Exception) { null }
        if (snap == null) { switchTo(next); return }
        switching = true
        val handled = java.util.concurrent.atomic.AtomicBoolean(false)
        val fallback = Runnable { if (handled.compareAndSet(false, true)) { switching = false; switchTo(next) } }
        gv.postDelayed(fallback, 400)   // snapshot readback taking too long: switch plainly rather than feel stuck
        snap.then({ bmp ->
            runOnUiThread {
                if (!handled.compareAndSet(false, true)) return@runOnUiThread
                gv.removeCallbacks(fallback)
                if (bmp == null) { switching = false; switchTo(next); return@runOnUiThread }
                switchTo(next)   // clears any older overlay first; both steps land before the next frame
                val parent = gv.parent as android.view.ViewGroup
                val overlay = android.widget.ImageView(this)
                overlay.setImageBitmap(bmp)
                overlay.scaleType = android.widget.ImageView.ScaleType.FIT_START
                parent.addView(overlay, parent.indexOfChild(gv) + 1, android.view.ViewGroup.LayoutParams(gv.width, gv.height))
                overlay.x = gv.x; overlay.y = gv.y
                switchOverlay = overlay
                overlay.postDelayed({
                    overlay.animate().alpha(0f).setDuration(120).withEndAction {
                        if (switchOverlay === overlay) { (overlay.parent as? android.view.ViewGroup)?.removeView(overlay); switchOverlay = null; switching = false }
                    }.start()
                }, 250)   // give the engine a few frames to composite the new tab underneath
            }
            GeckoResult.fromValue<Any?>(null)
        }, {
            runOnUiThread { gv.removeCallbacks(fallback); if (handled.compareAndSet(false, true)) { switching = false; switchTo(next) } }
            GeckoResult.fromValue<Any?>(null)
        })
    }

    private fun switchTo(t: Tab) {
        if (pipGuardSwitch(t)) return
        run { val n = System.currentTimeMillis(); if (::cur.isInitialized) cur.lastUsed = n; t.lastUsed = n }
        if (readTab != null && readTab !== t) stopReading()
        clearSwitchOverlay()
        if (findBar != null && findSession !== t.session) hideFind()
        if (::cur.isInitialized && cur !== t) cur.session.setActive(false)   // background tabs stop rendering to save memory/battery
        if (fullscreenOn && ::cur.isInitialized && cur !== t) { try { cur.session.exitFullScreen() } catch (e: Exception) { }; setFullscreenUi(false) }
        cur = t
        applySecureFlag()   // before the (possibly private) session is activated/attached below: the window must already be protected when its first frame can appear
        t.lazy?.let { u -> t.lazy = null; if (!t.session.isOpen) t.session.open(runtime!!); if (u.isNotEmpty()) loadRestored(t, null) else t.session.loadUri(if (t.priv) privHomeUrl() else homeUrl(t.desktop)) }
        if (t.priv) MediaCtl.endAll(applicationContext)   // private tab in front: drop any media notification from a normal tab
        t.session.setActive(true)
        saveTabs()
        privateMode = t.priv
        if (!t.priv) lastNormalTab = t
        updateNameTag()
        findViewById<GeckoView>(R.id.gecko).setSession(t.session)
        urlBox.setText(InternalDoc.addressOf(t.url) ?: secureAddressOf(t.url, secureBridge.pageUrl) ?: t.url)
        if (InternalDoc.isDocUrl(t.url)) refreshDoc(t)
        progressBar.visibility = android.view.View.INVISIBLE
        applyChromeTheme()
        refreshNav()
        updateSecureFlag()
    }

    /** Top bar colours for the current tab kind and the UI theme (System/Light/Dark). */
    private fun applyChromeTheme() {
        if (!::cur.isInitialized) return
        val priv = cur.priv; val dark = priv || Theme.dark(this)
        findViewById<android.view.View>(R.id.topbar).setBackgroundColor(if (dark) Theme.pc(priv, 0xFF1F1F2E.toInt()) else 0xFFFFFFFF.toInt())
        urlBox.setBackgroundResource(if (dark) R.drawable.pill_private else R.drawable.pill)
        urlBox.setTextColor(if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt())
        urlBox.hint = if (priv) L.t(R.string.s_private_tab) else L.t(R.string.s_search_or_enter_address)
        urlBox.setHintTextColor(if (dark) 0xFFA0A3B1.toInt() else 0xFF80838F.toInt())
        findViewById<android.widget.TextView>(R.id.nameTag)?.setTextColor(if (dark) 0xFFA0A3B1.toInt() else 0xFF44485A.toInt())
        findViewById<android.view.View>(R.id.root)?.setBackgroundColor(if (dark) Theme.pc(priv, 0xFF1F1F2E.toInt()) else 0xFFFFFFFF.toInt())
        Theme.bars(window, dark)
    }

    // Android 13+: download-finished notices need the notification permission. Asked once, on first open, with the system prompt only. Never asked again, no app-made notices added.
    private val notifPerm = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
    private fun askNotificationOnce() {
        if (android.os.Build.VERSION.SDK_INT < 33 || prefs.getBoolean("notifAsked", false)) return
        prefs.edit().putBoolean("notifAsked", true).apply()
        if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            try { notifPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS) } catch (e: Exception) { }
        }
    }

    /** The toolbar texts come from layout and are set once; re-read them after the app language changes (this activity handles locale changes itself so tabs are not recreated). */
    private fun refreshChromeText() {
        L.ctx = this
        fun d(id: Int, s: Int) { try { findViewById<android.view.View>(id).contentDescription = getString(s) } catch (e: Exception) { } }
        d(R.id.homeBtn, R.string.s_home); d(R.id.siteBtn, R.string.s_page_info); d(R.id.micBtn, R.string.s_voice_search); d(R.id.camBtn, R.string.s_search_with_photo)
        d(R.id.plusBtn, R.string.s_new_tab); d(R.id.tabs, R.string.s_tabs); d(R.id.menu, R.string.s_menu)
        try { findViewById<android.widget.EditText>(R.id.url).hint = getString(R.string.s_search_or_enter_address) } catch (e: Exception) { }
    }

    override fun onConfigurationChanged(c: android.content.res.Configuration) {
        super.onConfigurationChanged(c)
        applyChromeTheme(); refreshNav(); refreshChromeText()
        // start pages show their texts in the app language: reload the ones that are open, in every tab
        if (!pipOn) tabs.toList().forEach { t ->
            try {
                if (isStartPageUrl(t.url)) t.session.loadUri(homeUrl(t.desktop))
                else if (isPrivStartUrl(t.url)) t.session.loadUri(privHomeUrl())
            } catch (e: Exception) { }
        }
    }

    /** While the address box is being edited, mic and camera sit inside it and Home, + and page info step aside. */
    private fun focusUi(f: Boolean) {
        val v = if (f) android.view.View.VISIBLE else android.view.View.GONE
        findViewById<android.view.View>(R.id.micBtn).visibility = v
        findViewById<android.view.View>(R.id.camBtn).visibility = v
        if (f) { listOf(R.id.homeBtn, R.id.plusBtn, R.id.siteBtn).forEach { findViewById<android.view.View>(it).visibility = android.view.View.GONE }
            urlBox.setPadding(urlBox.paddingLeft, urlBox.paddingTop, (88 * resources.displayMetrics.density).toInt(), urlBox.paddingBottom) }
        else { urlBox.setPadding(urlBox.paddingLeft, urlBox.paddingTop, (14 * resources.displayMetrics.density).toInt(), urlBox.paddingBottom)
            findViewById<android.view.View>(R.id.siteBtn).visibility = android.view.View.VISIBLE; updateChrome() }
    }

    /** On the start page the address box is hidden (the page has its own search); on websites it is shown so the site address stays visible. */
    /** FLAG_SECURE while the current tab is private or shows a secure-extension page; re-evaluated on every tab/page change via updateChrome, cleared as soon as neither holds. */
    /** DIAGNOSTIC flag-off build only (Cfg.DIAG_FLAG_OFF): an unmistakable red banner so nobody takes a screenshot of this build for the production screen. */
    private fun showDiagBanner() {
        if (!Cfg.DIAG_FLAG_OFF) return
        window.decorView.post {
            val t = android.widget.TextView(this); t.text = "DIAGNOSTIC TEST BUILD - FLAG_SECURE OFF - SYNTHETIC DATA ONLY"; t.setTextColor(0xFFFFFFFF.toInt()); t.setBackgroundColor(0xFFCC0000.toInt()); t.textSize = 11f; t.gravity = android.view.Gravity.CENTER
            (window.decorView as android.view.ViewGroup).addView(t, android.widget.FrameLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.Gravity.BOTTOM))
            TestEvidence.log("diag_banner shown")
        }
    }
    private fun applySecureFlag() { try { val on = ::cur.isInitialized && secureWindowOn(cur.priv, cur.url, secureBridge.pageUrl, Cfg.DIAG_FLAG_OFF); if (on) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE); TestEvidence.log("secure_flag applied=" + on + " window_has=" + ((window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE) != 0)) } catch (e: Exception) { } }
    private fun updateChrome() {
        applySecureFlag()
        if (!::cur.isInitialized) return
        val home = cur.url.startsWith("resource://android/assets/home") || cur.url.isEmpty()
        findViewById<android.view.View>(R.id.urlFrame).visibility = if (home) android.view.View.INVISIBLE else android.view.View.VISIBLE
        findViewById<android.view.View>(R.id.homeBtn).visibility = if (home && (cur.priv || Cfg.homepage(this).isEmpty())) android.view.View.GONE else android.view.View.VISIBLE
        findViewById<android.view.View>(R.id.plusBtn).visibility = if (home) android.view.View.GONE else android.view.View.VISIBLE
        val ink = if (cur.priv || Theme.dark(this)) 0xFFFFFFFF.toInt() else 0xFF2B2D3A.toInt()
        listOf(R.id.homeBtn, R.id.plusBtn, R.id.siteBtn).forEach { findViewById<android.widget.ImageView>(it).setColorFilter(ink) }
        listOf(R.id.micBtn, R.id.camBtn).forEach { findViewById<android.widget.ImageView>(it).setColorFilter(ink) }
    }

    /** Page info: only what the address itself shows. Not a security verdict. */
    /** Site controls: a panel attached under the address bar (not a separate window). Only states what the engine actually reports. */
    private fun showPageInfo() {
        val u = android.net.Uri.parse(cur.url)
        val host = u.host ?: L.t(R.string.s_page)
        openSheet(true) { card ->
            card.addView(sheetText(host, 15f, if (privateMode || Theme.dark(this)) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt(), true).apply { setPadding(px(8), px(8), px(8), px(4)) })
            val conn = when {
                u.scheme == "resource" -> L.t(R.string.s_this_is_a_page_inside_the)
                cur.secOk == true -> L.t(R.string.s_connection_is_secure_engine)
                u.scheme == "https" -> L.t(R.string.s_this_address_starts_with_https_that)
                else -> L.t(R.string.s_this_address_starts_with_http_which)
            }
            card.addView(sheetRow(if (cur.secOk == true) "@ic_lock" else "@ic_info", L.t(R.string.s_connection), conn, { }, subLines = 5))
            cur.sec?.takeIf { it.mixedApplies(cur.url) && (it.mixedActive || it.mixedPassive) }?.let { ci ->
                card.addView(sheetRow("@ic_info", L.t(R.string.s_mixed_title), L.t(R.string.s_mixed_body), { }, subLines = 4))
            }
            cur.sec?.takeIf { it.applies(cur.url, cur.secOk) }?.let { ci ->
                if (ci.hasCert()) {
                    val unk = L.t(R.string.s_cert_unknown)
                    val until = ci.notAfter?.let { java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(it)) } ?: unk
                    card.addView(sheetRow("@ic_lock", L.t(R.string.s_cert_title), L.f(R.string.sf_cert_body, ci.subject ?: unk, ci.issuer ?: unk, until), { }, subLines = 5))
                }
            }
            if (u.scheme == "https" || u.scheme == "http") {
                card.addView(sheetRow("@ic_delete", L.t(R.string.s_clear_this_sites_data), L.f(R.string.sf_clear_site_data_sub, host), { sheet?.dismiss(); confirmClearSiteData(host) }))
                card.addView(sheetRow("@ic_settings", L.t(R.string.s_permissions), L.t(R.string.s_permissions_asked_each_time), { }, subLines = 3))
            }
            if (!cur.title.isNullOrBlank() && cur.url.startsWith("http")) card.addView(sheetRow("@ic_info", L.t(R.string.s_about_this_page), cur.title, { }))
        }
    }
    private fun confirmClearSiteData(host: String) {
        android.app.AlertDialog.Builder(this).setTitle(L.f(R.string.sf_clear_site_data, host)).setMessage(L.t(R.string.s_clear_site_data_warn))
            .setPositiveButton(L.t(R.string.s_clear)) { _, _ ->
                try {
                    runtime?.storageController?.clearDataFromHost(host, org.mozilla.geckoview.StorageController.ClearFlags.ALL)
                    if (AccountInfo.clearsLogin(org.mozilla.geckoview.StorageController.ClearFlags.ALL, org.mozilla.geckoview.StorageController.ClearFlags.COOKIES)) invalidateAccount()
                    Toast.makeText(this, L.t(R.string.s_site_data_cleared), Toast.LENGTH_SHORT).show()
                } catch (e: Exception) { }
            }
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
    }

    private fun refreshNav() = runOnUiThread {
        findViewById<android.widget.TextView>(R.id.tabs).text = tabs.size.toString()
        updateChrome()
        val priv = privateMode; val dark = priv || Theme.dark(this)
        val on = if (dark) Theme.pc(priv, 0xFFFFFFFF.toInt()) else 0xFF2B2D3A.toInt(); val off = if (dark) Theme.pc(priv, 0x55FFFFFF.toInt()) else 0x442B2D3A
        findViewById<android.widget.ImageView>(R.id.menu).setColorFilter(on)
        findViewById<android.widget.TextView>(R.id.tabs).setTextColor(if (dark) Theme.pc(priv, 0xFFFFFFFF.toInt()) else Look.accentFill(this))
    }

    private val nightHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val nightTick = Runnable { armNightSwitch() }
    /** Saves the history list as a CSV to the place the user picks (same flow as the History screen). Nothing is written until they pick one. */
    internal fun writeHistoryCsv(uri: android.net.Uri) {
        val items = LocalHistory.all(this)
        Thread {
            val ok = try { contentResolver.openOutputStream(uri)?.use { it.write(HistoryExport.csv(items).toByteArray(Charsets.UTF_8)) } != null } catch (e: Exception) { false }
            runOnUiThread { Toast.makeText(this, if (ok) L.f(R.string.sf_history_exported, items.size) else L.t(R.string.s_history_export_failed), Toast.LENGTH_SHORT).show() }
        }.start()
    }
    private val histCsv = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv")) { uri -> if (uri != null) writeHistoryCsv(uri) }
    private val offAuth = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == RESULT_OK) { Cfg.setLockPrivate(this, false); InternalDocs.redraw?.invoke() }
        else Toast.makeText(this, L.t(R.string.s_lock_stays_on), Toast.LENGTH_SHORT).show() }
    private val solarPerm = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) armNightSwitch() else if (Theme.choice(this) == "solar") Toast.makeText(this, L.t(R.string.s_solar_denied), Toast.LENGTH_LONG).show()
    }
    /** One explanation, once, at the first start after this update; no repeat if the answer is no. */
    private fun askSolarLocationOnce() {
        if (prefs.getBoolean("solar_asked", false) || SolarLocation.granted(this)) return
        prefs.edit().putBoolean("solar_asked", true).apply()
        android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_solar_ask_title)).setMessage(L.t(R.string.s_solar_ask_msg))
            .setPositiveButton(L.t(R.string.s_allow)) { _, _ -> solarPerm.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION) }
            .setNegativeButton(L.t(R.string.s_solar_not_now), null).show()
    }
    /** "Dark at night" (fixed hours) re-checks at the next 7 pm / 7 am. "Sunrise to sunset" gets a fresh place fix while the app is open (on start/resume, then every 10 minutes and at each sunrise/sunset), never in the background. */
    private fun armNightSwitch() {
        nightHandler.removeCallbacks(nightTick)
        val choice = Theme.choice(this)
        if (choice == "solar") {
            SolarLocation.acquire(this) { Theme.apply(this) }
            Theme.apply(this)
            val st = SolarLocation.current(this)?.let { SolarTheme.state(it.first, it.second, System.currentTimeMillis()) }
            val wait = minOf(10 * 60_000L, st?.nextChangeMs?.let { it - System.currentTimeMillis() + 1000L } ?: Long.MAX_VALUE).coerceAtLeast(30_000L)
            nightHandler.postDelayed(nightTick, wait); return
        }
        if (choice != "auto") return
        Theme.apply(this)
        val c = java.util.Calendar.getInstance()
        nightHandler.postDelayed(nightTick, ThemeSchedule.msToNextSwitch(c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE), c.get(java.util.Calendar.SECOND)) + 1000L)
    }
    override fun onPause() {
        nightHandler.removeCallbacks(nightTick)
        hideSuggest()
        clearSwitchOverlay()   // app going away mid-switch: never leave a stale snapshot on screen
        super.onPause()
    }

    // Read aloud: page text (boilerplate removed) goes to the phone's own speech engine in pieces; nothing is sent by this app. Stops on a new page in that tab, on Stop, or when the app closes.
    private var tts: android.speech.tts.TextToSpeech? = null
    private var reading = false
    private var readTab: Tab? = null
    private fun stopReading() { reading = false; readTab = null; try { tts?.stop() } catch (_: Exception) { } }
    private fun startReading() {
        val t = cur; val session = t.session
        if (t.priv) return
        val ex = try { session.sessionPageExtractor } catch (e: Throwable) { null }
        if (ex == null) { Toast.makeText(this, L.t(R.string.s_nothing_to_read), Toast.LENGTH_SHORT).show(); return }
        ex.getPageContent(org.mozilla.geckoview.PageExtractionController.ContentParams(true, true)).accept({ text ->
            runOnUiThread {
                val parts = ReadAloud.chunks(text)
                if (parts.isEmpty() || isFinishing || isDestroyed) { Toast.makeText(this, L.t(R.string.s_nothing_to_read), Toast.LENGTH_SHORT).show(); return@runOnUiThread }
                ex.getPageMetadata().accept({ md -> runOnUiThread { speak(t, parts, ReadAloud.locale(md?.language)) } }, { runOnUiThread { speak(t, parts, null) } })
            }
        }, { runOnUiThread { Toast.makeText(this, L.t(R.string.s_nothing_to_read), Toast.LENGTH_SHORT).show() } })
    }
    private fun speak(t: Tab, parts: List<String>, loc: java.util.Locale?) {
        stopReading()
        var engine: android.speech.tts.TextToSpeech? = null
        engine = android.speech.tts.TextToSpeech(this) { st ->
            val e = engine
            if (st != android.speech.tts.TextToSpeech.SUCCESS || e == null || isFinishing || isDestroyed) { runOnUiThread { Toast.makeText(this, L.t(R.string.s_nothing_to_read), Toast.LENGTH_SHORT).show() }; return@TextToSpeech }
            if (!tabs.contains(t) || cur !== t || t.priv) { try { e.shutdown() } catch (_: Exception) { }; return@TextToSpeech }   // user left the tab while the engine started
            // Only an on-device voice is used: a voice that needs the network would send the page text to the speech provider. No offline voice for this language: nothing is read (no voice is downloaded or installed here).
            val want = loc ?: java.util.Locale.getDefault()
            val offline = try { e.voices?.filter { !it.isNetworkConnectionRequired && it.locale.language == want.language && !it.features.contains("notInstalled") } } catch (_: Exception) { null }
            val pick = offline?.let { v -> v.firstOrNull { it.locale == want } ?: v.firstOrNull() }
            if (pick == null || e.setVoice(pick) != android.speech.tts.TextToSpeech.SUCCESS || e.voice?.isNetworkConnectionRequired != false) {
                runOnUiThread { Toast.makeText(this, L.t(R.string.s_no_offline_voice), Toast.LENGTH_LONG).show() }; try { e.shutdown() } catch (_: Exception) { }; return@TextToSpeech }
            e.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onError(id: String?) { runOnUiThread { if (tts === e) stopReading() } }
                override fun onDone(id: String?) { if (id == "p${parts.size - 1}") runOnUiThread { if (tts === e) { reading = false; readTab = null } } }
            })
            reading = true; readTab = t
            parts.forEachIndexed { i, p -> e.speak(p, if (i == 0) android.speech.tts.TextToSpeech.QUEUE_FLUSH else android.speech.tts.TextToSpeech.QUEUE_ADD, null, "p$i") }
        }
        try { tts?.shutdown() } catch (_: Exception) { }
        tts = engine
    }

    override fun onDestroy() {
        if (isFinishing) startCleanHandled = false
        stopReading(); try { tts?.shutdown() } catch (_: Exception) { }
        clearSwitchOverlay()
        try { unregisterReceiver(sharePickedReceiver) } catch (e: Exception) { }
        stopListening()
        pendingAsks.toList().forEach { try { it.dismiss() } catch (_: Exception) { } }
        tabDialog?.dismiss(); thumbs.clear()
        if (isFinishing) discardPrivate()
        recognizer?.destroy()
        super.onDestroy()
    }

    private var fullscreenOn = false
    private val fsOri = FullscreenOrientation({ requestedOrientation }, { requestedOrientation = it })
    /** The screen stays on during page fullscreen (video) and, when he chose it in Settings, the whole time the browser is open. */
    private fun applyKeepOn() {
        if (fullscreenOn || Cfg.keepScreenOn(this)) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    /** Page/video fullscreen requested by the page: hide the address bar and the system bars; the back button leaves fullscreen first. */
    private fun setFullscreenUi(on: Boolean) {
        fullscreenOn = on
        // Fullscreen turns to landscape unless the page asked for its own orientation; leaving restores the previous setting.
        if (on) fsOri.enter() else fsOri.exit()
        TestEvidence.log("fullscreen " + (if (on) "on" else "off") + " requestedOrientation=" + requestedOrientation)
        // Pull-to-refresh must not catch swipes on the player.
        findViewById<androidx.swiperefreshlayout.widget.SwipeRefreshLayout>(R.id.srl)?.isEnabled = !on
        applyKeepOn()
        applyChromeHidden()
        val c = androidx.core.view.WindowInsetsControllerCompat(window, findViewById(R.id.root))
        if (on) { c.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE; c.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
        else c.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        updatePipButton()
    }
    /** Address bar and progress are hidden in page fullscreen and while the floating video window is up. */
    private fun applyChromeHidden() {
        val vis = if (fullscreenOn || pipOn) android.view.View.GONE else android.view.View.VISIBLE
        findViewById<android.view.View>(R.id.topbar).visibility = vis
        findViewById<android.view.View>(R.id.progress).visibility = vis
    }

    // ---- picture-in-picture: the user taps a small button on a playing fullscreen video in a normal tab; Android shows the floating window. Never automatic. ----
    private var pipOn = false
    private var pipPending = false                  // enter requested, system callback not seen yet
    private var pipTab: Tab? = null                 // the NORMAL tab that was playing when the user tapped PiP
    private var pipLeft = false                     // PiP window ended; waits to see whether the app came back (onResume) or was stopped (X)
    private var pipDeferred: Tab? = null            // a tab switch asked for while the floating window shows another tab's page
    /** While the window exists (or is about to), the window is the pip tab's page. A switch to any other tab (a private one most of all) must not show in it: the media is paused, the app is brought to the front, and the switch runs once the window is gone. */
    private fun pipGuardSwitch(t: Tab): Boolean {
        val pt = pipTab ?: return false
        if (!(pipOn || pipPending) || t === pt) return false
        pipDeferred = t
        PlayState.pause(pt.session)
        expandFromPip()
        return true
    }
    private fun expandFromPip() { try { startActivity(android.content.Intent(this, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)) } catch (e: Exception) { } }
    private fun runDeferredSwitch() { val d = pipDeferred ?: return; pipDeferred = null; if (d in tabs) switchTo(d) }
    private var pipBtn: android.widget.TextView? = null
    private fun pipFeature() = android.os.Build.VERSION.SDK_INT >= 26 && packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)
    private fun pipOsAllows(): Boolean = try {
        val ops = getSystemService(android.content.Context.APP_OPS_SERVICE) as android.app.AppOpsManager
        val m = ops.checkOpNoThrow(android.app.AppOpsManager.OPSTR_PICTURE_IN_PICTURE, android.os.Process.myUid(), packageName)
        m != android.app.AppOpsManager.MODE_IGNORED && m != android.app.AppOpsManager.MODE_ERRORED
    } catch (e: Exception) { true }   // unknown: let the system decide when we ask
    private fun updatePipButton() {
        val show = fullscreenOn && !pipOn && ::cur.isInitialized && !cur.priv && pipFeature()
        if (pipBtn == null && show) {
            val b = android.widget.TextView(this).apply {
                text = "PiP"; textSize = 13f; setTextColor(0xFFFFFFFF.toInt()); gravity = android.view.Gravity.CENTER; contentDescription = L.t(R.string.s_pip_desc)
                val d = resources.displayMetrics.density; setPadding((12 * d).toInt(), (8 * d).toInt(), (12 * d).toInt(), (8 * d).toInt())
                background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = 20 * d; setColor(0x99000000.toInt()) }
                setOnClickListener { enterPip() } }
            val d = resources.displayMetrics.density
            addContentView(b, android.widget.FrameLayout.LayoutParams(-2, -2, android.view.Gravity.TOP or android.view.Gravity.END).apply { topMargin = (48 * d).toInt(); marginEnd = (12 * d).toInt() })
            pipBtn = b
        }
        pipBtn?.visibility = if (show) android.view.View.VISIBLE else android.view.View.GONE
    }
    internal fun enterPip() {
        val t = cur
        val v = PipGate.check(pipFeature(), pipOsAllows(), fullscreenOn, t.priv, PlayState.isPlaying(t.session))
        val msg = when (v) {
            PipGate.Verdict.OK -> null
            PipGate.Verdict.UNSUPPORTED -> R.string.s_pip_e_unsupported
            PipGate.Verdict.DENIED -> R.string.s_pip_e_denied
            PipGate.Verdict.NOT_PLAYING -> R.string.s_pip_e_notplaying
            else -> R.string.s_pip_e_failed
        }
        if (msg != null) { Toast.makeText(this, L.t(msg), Toast.LENGTH_LONG).show(); return }
        try {
            tabDialog?.dismiss(); sheet?.dismiss(); hideSuggest()
            pipTab = t; pipPending = true
            val ok = enterPictureInPictureMode(android.app.PictureInPictureParams.Builder().setAspectRatio(android.util.Rational(16, 9)).build())
            if (!ok) { pipPending = false; pipTab = null; Toast.makeText(this, L.t(R.string.s_pip_e_failed), Toast.LENGTH_LONG).show() }
        } catch (e: Exception) { pipPending = false; pipTab = null; Toast.makeText(this, L.t(R.string.s_pip_e_failed), Toast.LENGTH_LONG).show() }
    }
    override fun onPictureInPictureModeChanged(isIn: Boolean, cfg: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isIn, cfg)
        pipPending = false
        if (isIn) {
            val pt = pipTab
            // Recheck what is really in the window: it must still be the normal tab the user tapped, in fullscreen. Otherwise nothing of another tab may stay there.
            if (pt == null || !::cur.isInitialized || cur !== pt || cur.priv || !fullscreenOn) { pt?.let { PlayState.pause(it.session) }; pipTab = null; pipOn = true; applyChromeHidden(); updatePipButton(); expandFromPip(); return }
            pipOn = true; pipLeft = false
            if (pipDeferred != null) { PlayState.pause(pt.session); expandFromPip() }
        } else {
            pipOn = false; pipLeft = true
            runDeferredSwitch()
        }
        applyChromeHidden(); updatePipButton()
    }
    /** The window was closed with its X (the app was stopped without coming back): that is a stop. Pause only that tab's media and leave fullscreen; no tab is closed or navigated. */
    private fun pipDismissed() {
        val pt = pipTab; pipTab = null; pipLeft = false
        if (pt != null) { PlayState.pause(pt.session); if (fullscreenOn && ::cur.isInitialized && cur === pt) { try { pt.session.exitFullScreen() } catch (e: Exception) { }; setFullscreenUi(false) } }
    }
    private var closedTabs: List<ClosedTabs.Entry> get() = ClosedTabs.current; set(v) { ClosedTabs.current = v }
    private fun closeTab(t: Tab) {
        autoRefresh.onTabClosed(t)
        printReqs[t]?.let { finishPrint(it) }
        Speed.detach(t.session)
        MediaCtl.tabClosed(applicationContext, t.session); MuteCtl.forget(t.session)
        if (readTab === t) stopReading()
        if (fullscreenOn && t === cur) setFullscreenUi(false)
        if (!t.priv) closedTabs = ClosedTabs.push(closedTabs, ClosedTabs.Entry(t.title, t.url))
        val i = tabs.indexOf(t); tabs.remove(t); thumbs.remove(t); try { t.session.close() } catch (e: Exception) { }
        if (lastNormalTab === t) lastNormalTab = null
        pruneGroups()
        if (tabs.isEmpty()) newTab(false) else if (t === cur) switchTo(tabs[pickAfterClose(tabs.map { it.priv }, i, t.priv, tabs.indexOf(lastNormalTab))]) else refreshNav()
        saveTabs()
    }

    /** Close every tab of one kind, only after the user confirms in the dialog. Normal ones land on the session's recently-closed list; private ones are gone for good. */
    /** Long-press Back or Forward: this tab's own page list (in memory only). A jump uses the engine's history navigation and is refused when the list changed since it was shown. */
    internal fun showHistoryJump() {
        if (!::cur.isInitialized) return
        val t0 = cur; val snap = t0.hist
        if (snap == null || snap.uris.size < 2) { Toast.makeText(this, L.t(R.string.s_hist_none), Toast.LENGTH_SHORT).show(); return }
        val dark = t0.priv || Theme.dark(this)
        val ink = if (dark) 0xFFEDEEF3.toInt() else 0xFF1B1C22.toInt(); val sub = if (dark) 0xFFA0A3B1.toInt() else 0xFF6B6F80.toInt()
        val col = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(px(20), px(4), px(20), px(4)) }
        lateinit var dlg: AlertDialog
        snap.uris.forEachIndexed { i, u ->
            val here = i == snap.idx
            col.addView(android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.VERTICAL; setPadding(0, px(8), 0, px(8))
                addView(android.widget.TextView(this@MainActivity).apply { text = (if (here) "\u25CF " else "") + HistJump.label(snap.titles[i], u); textSize = 15f; setTextColor(ink); maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END; if (here) setTypeface(typeface, android.graphics.Typeface.BOLD) })
                addView(android.widget.TextView(this@MainActivity).apply { text = HistJump.host(u); textSize = 12.5f; setTextColor(sub); maxLines = 1 })
                if (!here) setOnClickListener { dlg.dismiss(); jumpHistory(t0, snap, i) }
            })
        }
        val sv = android.widget.ScrollView(this).apply { addView(col) }
        sv.viewTreeObserver.addOnGlobalLayoutListener(object : android.view.ViewTreeObserver.OnGlobalLayoutListener { var n = 0; override fun onGlobalLayout() { if (n++ < 2) sv.scrollTo(0, maxOf(0, col.getChildAt(snap.idx).top - px(60))) } })   // open at the current page
        dlg = AlertDialog.Builder(this).setTitle(L.t(R.string.s_hist_title)).setView(sv).setNegativeButton(L.t(R.string.s_close), null).show()
    }
    internal fun jumpHistory(t0: Tab, shown: HistJump.Snap, row: Int): Boolean {
        val idx = HistJump.target(shown, row)
        if (idx == null || !::cur.isInitialized || cur !== t0 || !HistJump.same(shown, t0.hist)) { Toast.makeText(this, L.t(R.string.s_hist_changed), Toast.LENGTH_LONG).show(); return false }
        return try { t0.session.gotoHistoryIndex(idx); true } catch (e: Exception) { Toast.makeText(this, L.t(R.string.s_hist_changed), Toast.LENGTH_LONG).show(); false }
    }
    private fun goBackOrClose(fromSystem: Boolean) {
        if (findBar != null) { hideFind(); return }
        if (fullscreenOn) { try { session.exitFullScreen() } catch (e: Exception) { }; setFullscreenUi(false); return }
        if (cur.canBack) session.goBack()
        else if (tabs.size > 1) closeTab(cur)
        else if (fromSystem) moveTaskToBack(true)
    }

    // ---- Bottom sheets (menu and tabs): anchored directly above the bottom toolbar ----
    private var sheet: android.widget.PopupWindow? = null
    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun openSheet(top: Boolean = false, build: (android.widget.LinearLayout) -> Unit) {
        sheet?.dismiss()
        val priv = privateMode; val dark = priv || Theme.dark(this)
        val bg = if (dark) Theme.pc(priv, 0xFF262638.toInt()) else 0xFFFFFFFF.toInt()
        val card = SheetViews.card(this, priv, top)
        build(card)
        val dm = resources.displayMetrics
        val topW = minOf(px(300), dm.widthPixels - px(16))
        val topLoc = IntArray(2).also { findViewById<android.view.View>(R.id.topbar).getLocationOnScreen(it) }
        val topY = topLoc[1] + findViewById<android.view.View>(R.id.topbar).height
        val content: android.view.View = if (top) android.widget.ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(card) } else card
        var popH = android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        if (top) {
            card.measure(android.view.View.MeasureSpec.makeMeasureSpec(topW, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.UNSPECIFIED)
            popH = minOf(card.measuredHeight, dm.heightPixels - topY - px(16))   // scrolls when the screen is shorter than the menu
        }
        Motion.staggerPrep(card)
        val pw = android.widget.PopupWindow(content, if (top) topW else android.view.ViewGroup.LayoutParams.MATCH_PARENT, popH, true)
        pw.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        pw.isOutsideTouchable = true
        pw.elevation = px(16).toFloat()
        pw.animationStyle = android.R.style.Animation_InputMethod
        sheet = pw
        val root = findViewById<android.view.View>(R.id.root)
        if (top) {
            pw.showAtLocation(root, android.view.Gravity.TOP or android.view.Gravity.END, px(8), topY)
        } else pw.showAtLocation(root, android.view.Gravity.BOTTOM or android.view.Gravity.START, 0, root.paddingBottom)
        card.post { if (pw.isShowing) Motion.stagger(card) else Motion.staggerReset(card) }
    }

    private fun sheetText(t: String, sz: Float, col: Int, bold: Boolean = false) = SheetViews.text(this, t, sz, col, bold)

    private fun sheetRow(icon: String, label: String, sub: String?, onTap: () -> Unit, trailing: android.view.View? = null, danger: Boolean = false, subLines: Int = 2): android.view.View =
        SheetViews.row(this, privateMode, icon, label, sub, { sheet?.dismiss(); onTap() }, trailing, danger, subLines)

    // ---- Tab grid: full-screen, two columns, one kind (normal or private) at a time ----
    /** Small in-memory previews, never written to disk. Private-tab previews live only here and are dropped when that tab closes. */
    private val thumbs = object : LinkedHashMap<Tab, android.graphics.Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<Tab, android.graphics.Bitmap>?) = size > 24
    }
    private var tabDialog: android.app.Dialog? = null

    private fun showTabs() {
        // preview of the tab being left: captured from what is on screen right now (best effort; the grid opens either way)
        val show0 = { buildTabGrid(privateMode) }
        val shown = java.util.concurrent.atomic.AtomicBoolean(false)
        val show = { if (shown.compareAndSet(false, true)) show0() }   // open exactly once, even if capturePixels never answers (dead session)
        val t0 = cur; val url0 = t0.url
        findViewById<GeckoView>(R.id.gecko).postDelayed({ show() }, 350)
        try {
            findViewById<GeckoView>(R.id.gecko).capturePixels().accept({ bmp ->
                runOnUiThread {
                    // accept the pixels only if the same tab is still on screen showing the same page; otherwise drop them
                    if (bmp != null) {
                        if (::cur.isInitialized && cur === t0 && tabs.contains(t0) && t0.url == url0 && !url0.startsWith("resource://")) {
                            val w = 240; val h = (bmp.height * w / maxOf(1, bmp.width)).coerceAtLeast(1)
                            val scaled = android.graphics.Bitmap.createScaledBitmap(bmp, w, h, true)
                            thumbs[t0] = scaled.copy(android.graphics.Bitmap.Config.RGB_565, false)
                            if (scaled !== bmp) scaled.recycle()
                        }
                        bmp.recycle()
                    }
                    show()
                }
            }, { runOnUiThread { show() } })
        } catch (e: Exception) { show() }
    }

    /** Chrome-style group overlay (his reference screenshots): back arrow, colour dot, inline-editable title, add-tab (+) and overflow on top; the group's tabs as normal two-per-row cards below. Back/outside tap returns to the grid; onChange re-renders the grid behind. */
    private fun showGroupOverlay(g: Group, onPickTab: (Tab) -> Unit, onChange: () -> Unit) {
        val dark = Theme.dark(this)
        val ink = if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()
        val pageBg = if (dark) 0xFF171724.toInt() else 0xFFF8F8FC.toInt()
        val cardBg = if (dark) 0xFF262638.toInt() else 0xFFFFFFFF.toInt()
        val d = android.app.Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar)
        d.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        Theme.bars(d.window, dark)
        fun round(fill: Int, r: Int) = android.graphics.drawable.GradientDrawable().apply { setColor(fill); cornerRadius = px(r).toFloat() }
        lateinit var title: android.widget.EditText
        lateinit var body: android.widget.LinearLayout
        lateinit var refreshRef: () -> Unit
        val parts = SheetViews.groupOverlay(this, dark, g.name, g.color, onBack = { d.dismiss() },
            onAdd = { addTabToGroup(g) { refreshRef(); onChange() } },
            onMore = { groupHeaderMenu(g) { if (!groups.contains(g)) { d.dismiss(); onChange() } else { title.setText(g.name); refreshRef(); onChange() } } })
        title = parts.title; body = parts.body
        fun commitTitle() { val n = title.text.toString().trim(); if (n.isNotEmpty() && n != g.name) { g.name = n; saveTabs() } }
        title.setOnEditorActionListener { _, _, _ -> commitTitle(); true }
        title.setOnFocusChangeListener { _, has -> if (!has) commitTitle() }
        fun refresh() {
            commitTitle()
            body.removeAllViews()
            val members = tabs.filter { it.group == g.id }
            for (pair in members.chunked(2)) {
                val rowL = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.HORIZONTAL }
                for (k in 0 until 2) {
                    val t = pair.getOrNull(k)
                    if (t == null) { rowL.addView(android.view.View(this), android.widget.LinearLayout.LayoutParams(0, 1, 1f)); continue }
                    val card = SheetViews.groupMemberCard(this, dark, t.title.ifBlank { L.t(R.string.s_new_tab) }, thumbs[t],
                        if (t.priv) L.t(R.string.s_private_tab) else (android.net.Uri.parse(t.url).host ?: L.t(R.string.s_start_page)), t === cur,
                        onTap = { commitTitle(); d.dismiss(); onPickTab(t) },
                        onLong = { groupMenu(t) { if (tabs.none { it.group == g.id }) { pruneGroups(); d.dismiss(); onChange() } else { refresh(); onChange() } } },
                        onClose = { thumbs.remove(t); closeTab(t); if (tabs.none { it.group == g.id }) { pruneGroups(); d.dismiss(); onChange() } else { refresh(); onChange() } })
                    rowL.addView(card, android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(px(4), px(4), px(4), px(4)) })
                }
                body.addView(rowL)
            }
        }
        refreshRef = { refresh() }
        d.setOnDismissListener { commitTitle(); onChange() }
        d.addContentView(parts.root, android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT))
        refresh()
        d.show()
        d.window?.setLayout(resources.displayMetrics.widthPixels - px(24), (resources.displayMetrics.heightPixels * 0.82).toInt())   // floating card over the dimmed grid, like his reference
    }
    /** Pick one of the open tabs that sits outside every group and move it into g. */
    private fun addTabToGroup(g: Group, after: () -> Unit) {
        val free = tabs.filter { it.priv == g.priv && it.group == null }
        if (free.isEmpty()) { Toast.makeText(this, L.t(R.string.s_no_ungrouped_tabs), Toast.LENGTH_SHORT).show(); return }
        android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_add_tab_to_group))
            .setItems(free.map { it.title.ifBlank { L.t(R.string.s_new_tab) } }.toTypedArray()) { _, w -> free[w].group = g.id; saveTabs(); after() }
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
    }

    private fun buildTabGrid(showPrivate: Boolean) {
        if (showPrivate && lockOn() && !privUnlocked) { authenticate { buildTabGrid(true) }; return }
        tabDialog?.dismiss()
        val priv = showPrivate; val dark = priv || Theme.dark(this)
        val bg = if (dark) Theme.pc(priv, 0xFF171724.toInt()) else if (Look.fresh(this)) 0xFFF2F1FA.toInt() else 0xFFF8F8FC.toInt()
        val ink = if (dark) Theme.pc(priv, 0xFFFFFFFF.toInt()) else 0xFF1B1C22.toInt()
        val cardBg = if (dark) Theme.pc(priv, 0xFF262638.toInt()) else if (Look.fresh(this)) 0xFFE6E4F7.toInt() else 0xFFE9EAF0.toInt()
        val dlg = android.app.Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar)
        dlg.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(bg))
        Theme.bars(dlg.window, dark)
        if (showPrivate && Cfg.lockPrivate(this)) dlg.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        val col = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setBackgroundColor(bg) }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(col) { v, ins ->
            val s = ins.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars()); v.setPadding(0, s.top, 0, s.bottom); ins }
        fun round(fill: Int, r: Int) = android.graphics.drawable.GradientDrawable().apply { setColor(fill); cornerRadius = px(r).toFloat() }
        var selecting = false
        val selected = java.util.LinkedHashSet<Tab>()
        lateinit var gridRender: () -> Unit
        lateinit var selBar: SheetViews.SelBar
        lateinit var selAction: (Int) -> Unit
        val nNormal = tabs.count { !it.priv }; val nPriv = tabs.count { it.priv }
        val nKind = tabs.count { it.priv == showPrivate }
        val overflowBtn = SheetViews.tabOverflowButton(this, dark, priv, true) { v ->
            val pm = android.widget.PopupMenu(this, v)
            if (selecting) {
                // selection-mode menu (user's reference): actions apply to the SELECTED tabs of the shown kind only
                pm.menu.add(0, 10, 0, L.t(R.string.s_select_all))
                pm.menu.add(0, 11, 1, L.t(R.string.s_close_selected)).isEnabled = selected.isNotEmpty()
                pm.menu.add(0, 12, 2, L.t(R.string.s_add_tabs_to_new_group)).isEnabled = selected.isNotEmpty()
                pm.menu.add(0, 13, 3, L.t(R.string.s_bookmark_tabs)).isEnabled = selected.isNotEmpty()
                pm.menu.add(0, 14, 4, L.t(R.string.s_share_tabs)).isEnabled = selected.isNotEmpty()
                pm.menu.add(0, 15, 5, L.t(R.string.s_pin_tabs)).isEnabled = selected.isNotEmpty()
                pm.menu.add(0, 16, 1, L.t(R.string.s_invert_selection))
                pm.menu.add(0, 19, 1, L.t(R.string.s_select_same_site)).isEnabled = selected.isNotEmpty()
                if (groups.any { it.priv == showPrivate }) pm.menu.add(0, 18, 3, L.t(R.string.s_add_to_existing_group)).isEnabled = selected.isNotEmpty()
                if (selected.any { it.pinned }) pm.menu.add(0, 17, 6, L.t(R.string.s_unpin_tabs))
            } else {
                pm.menu.add(0, 1, 0, if (showPrivate) L.t(R.string.s_new_private_tab) else L.t(R.string.s_new_tab))
                if (!showPrivate) pm.menu.add(0, 2, 1, L.t(R.string.s_new_private_tab))   // new-private entry point stays even with no private tabs
                if (tabs.contains(cur) && cur.priv == showPrivate) pm.menu.add(0, 3, 2, L.t(R.string.s_new_group_with_this_tab))
                if (nKind > 0) pm.menu.add(0, 4, 3, L.t(R.string.s_select_tabs))
                if (!showPrivate) pm.menu.add(0, 5, 4, L.t(R.string.s_reopen_closed_tab)).isEnabled = closedTabs.isNotEmpty()   // closed-tab history is normal-only
                pm.menu.add(0, 6, 5, L.t(R.string.s_close_all_tabs)).isEnabled = nKind > 0
                if (nKind > 1) pm.menu.add(0, 9, 5, L.t(R.string.s_close_duplicate_tabs))
                if (!showPrivate && nKind > 1) pm.menu.add(0, 28, 5, L.t(R.string.s_close_unused_tabs))
                if (nKind > 1) { val its = tabs.map { TabTools.Item(it.url, it.pinned, it.priv) }; if (TabTools.sortBySite(its, showPrivate) != its.indices.toList()) pm.menu.add(0, 23, 4, L.t(R.string.s_sort_by_site)) }
                if (nKind > 1) { val its = tabs.map { TabTools.Item(it.url, it.pinned, it.priv) }; if (TabTools.sortByTitle(its, tabs.map { it.title }, showPrivate) != its.indices.toList()) pm.menu.add(0, 25, 4, L.t(R.string.s_sort_by_title)) }
                if (!showPrivate && TabTools.siteGroups(tabs.map { TabTools.Item(it.url, it.pinned, it.priv) }, tabs.map { it.group != null }, false).isNotEmpty()) pm.menu.add(0, 22, 4, L.t(R.string.s_group_by_site))
                if (!showPrivate && TabTools.notYetBookmarked(Bookmarks.decode(prefs.getString("bookmarks", null)), tabs.filter { !it.priv }.map { Bookmarks.Entry(it.title, it.url) }).isNotEmpty()) pm.menu.add(0, 24, 5, L.t(R.string.s_bookmark_all_tabs))
                if (!showPrivate && nKind > 0) { pm.menu.add(0, 20, 5, L.t(R.string.s_copy_all_tab_links)); pm.menu.add(0, 21, 5, L.t(R.string.s_share_all_tab_links)) }   // normal tabs only; private tab links are never listed
                if (!showPrivate && TabSessions.cleanUrls(tabs.filter { !it.priv }.map { it.url }).isNotEmpty()) pm.menu.add(0, 26, 6, L.t(R.string.s_save_session))
                if (!showPrivate && TabSessions.decode(prefs.getString("sessions", null)).isNotEmpty()) pm.menu.add(0, 27, 6, L.t(R.string.s_saved_sessions))
                if (!showPrivate) pm.menu.add(0, 7, 6, L.t(R.string.s_clear_browsing_history))   // truthful scope: history + start-page shortcuts, same as the main menu item
                pm.menu.add(0, 8, 7, L.t(R.string.s_settings))
            }
            pm.setOnMenuItemClickListener { mi ->
                when (mi.itemId) {
                    1 -> { dlg.dismiss(); newTab(showPrivate) }
                    2 -> { dlg.dismiss(); newTab(true) }
                    3 -> askGroupName("", L.t(R.string.s_group_name)) { n ->
                        val id = "g" + System.currentTimeMillis(); groups.add(Group(id, n, groupColors[groups.size % groupColors.size], showPrivate)); cur.group = id; saveTabs(); gridRender() }
                    4 -> { selecting = true; selected.clear(); gridRender() }
                    28 -> { val ages = arrayOf(L.t(R.string.s_age_1h), L.t(R.string.s_age_6h), L.t(R.string.s_age_1d))
                        AlertDialog.Builder(this).setTitle(L.t(R.string.s_close_unused_tabs)).setItems(ages) { _, w ->
                            val now = System.currentTimeMillis()
                            val picked = StaleTabs.pick(tabs.map { StaleTabs.Item(it.lastUsed, it.pinned, it.priv, it === cur) }, now, StaleTabs.AGES_MS[w]).map { tabs[it] }
                            if (picked.isEmpty()) Toast.makeText(this, L.t(R.string.s_no_unused_tabs), Toast.LENGTH_SHORT).show()
                            else AlertDialog.Builder(this).setMessage(L.f(R.string.sf_close_unused_q, picked.size, ages[w]))
                                .setPositiveButton(L.t(R.string.s_close)) { _, _ -> picked.forEach { closeTab(it) }; gridRender() }.setNegativeButton(L.t(R.string.s_cancel), null).show()
                        }.setNegativeButton(L.t(R.string.s_cancel), null).show() }
                    20 -> { val ls = TabTools.openAllUrls(tabs.filter { !it.priv }.map { it.url }, Int.MAX_VALUE)
                        (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("links", ls.joinToString("\n")))
                        Toast.makeText(this, L.f(R.string.sf_links_copied, ls.size), Toast.LENGTH_SHORT).show() }
                    21 -> { val ls = TabTools.openAllUrls(tabs.filter { !it.priv }.map { it.url }, Int.MAX_VALUE); if (ls.isNotEmpty()) shareText(ls.joinToString("\n")) }
                    5 -> { val (e, rest) = ClosedTabs.pop(closedTabs); closedTabs = rest; if (e != null) { dlg.dismiss(); newTab(false, e.url) } }
                    6 -> {
                        val victims = tabs.filter { it.priv == showPrivate && !it.pinned }   // pinned tabs survive Close all
                        val after = { if (tabs.none { it.priv == showPrivate } && tabs.any { it.priv == !showPrivate }) buildTabGrid(!showPrivate) else buildTabGrid(showPrivate) }
                        val pinnedN = nKind - victims.size
                        if (victims.isEmpty()) { }
                        else if (pinnedN == 0) SheetViews.confirmCloseAll(this, showPrivate, victims.size) { victims.forEach { closeTab(it) }; after() }
                        else android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_close_all_tabs))
                            .setMessage(L.f(if (showPrivate) R.string.sf_close_all_private_n else R.string.sf_close_all_normal_n, victims.size) + "\n\n" + L.t(R.string.s_close_all_keeps_pinned))
                            .setPositiveButton(L.t(R.string.s_close_all)) { _, _ -> victims.forEach { closeTab(it) }; after() }
                            .setNegativeButton(L.t(R.string.s_cancel), null).show()
                    }
                    7 -> confirmClearHistory()
                    9 -> {
                        val kind = tabs.filter { it.priv == showPrivate }
                        val dupes = TabTools.duplicateVictims(kind.map { TabTools.Item(it.url, it.pinned) }).map { kind[it] }
                        if (dupes.isEmpty()) Toast.makeText(this, L.t(R.string.s_no_duplicate_tabs), Toast.LENGTH_SHORT).show()
                        else SheetViews.confirmCloseDuplicates(this, dupes.size) { dupes.forEach { closeTab(it) }; buildTabGrid(showPrivate) }
                    }
                    24 -> {
                        val add = TabTools.notYetBookmarked(Bookmarks.decode(prefs.getString("bookmarks", null)), tabs.filter { !it.priv }.map { Bookmarks.Entry(it.title, it.url) })
                        if (add.isNotEmpty()) android.app.AlertDialog.Builder(this).setMessage(L.f(R.string.sf_bookmark_all_tabs_q, add.size))
                            .setPositiveButton(L.t(R.string.s_save)) { _, _ ->
                                var l = Bookmarks.decode(prefs.getString("bookmarks", null)); add.forEach { l = Bookmarks.add(l, it) }
                                val bmOk = BookmarkStore.put(prefs, "bookmarks", l); if (bmOk) Toast.makeText(this, L.t(R.string.s_bookmark_saved), Toast.LENGTH_SHORT).show() }
                            .setNegativeButton(L.t(R.string.s_cancel), null).show()
                    }
                    26 -> askSaveSession("")
                    27 -> showSessions()
                    25 -> {
                        val its = tabs.map { TabTools.Item(it.url, it.pinned, it.priv) }
                        val ord = TabTools.sortByTitle(its, tabs.map { it.title }, showPrivate); val snap = tabs.toList()
                        tabs.clear(); ord.forEach { tabs.add(snap[it]) }
                        saveTabs(); buildTabGrid(showPrivate)
                    }
                    23 -> {
                        val its = tabs.map { TabTools.Item(it.url, it.pinned, it.priv) }
                        val ord = TabTools.sortBySite(its, showPrivate); val snap = tabs.toList()
                        tabs.clear(); ord.forEach { tabs.add(snap[it]) }
                        saveTabs(); buildTabGrid(showPrivate)
                    }
                    22 -> {
                        val sg = TabTools.siteGroups(tabs.map { TabTools.Item(it.url, it.pinned, it.priv) }, tabs.map { it.group != null }, false)
                        if (sg.isNotEmpty()) android.app.AlertDialog.Builder(this).setMessage(L.f(R.string.sf_group_by_site_q, sg.size, sg.sumOf { it.second.size }))
                            .setPositiveButton(L.t(R.string.s_group_by_site_go)) { _, _ ->
                                val snap = tabs.toList()
                                TabTools.siteGroups(snap.map { TabTools.Item(it.url, it.pinned, it.priv) }, snap.map { it.group != null }, false).forEach { (host, idx) ->
                                    val id = "g" + System.currentTimeMillis() + "_" + groups.size
                                    groups.add(Group(id, host, groupColors[groups.size % groupColors.size], false)); idx.forEach { snap[it].group = id } }
                                saveTabs(); buildTabGrid(showPrivate) }
                            .setNegativeButton(L.t(R.string.s_cancel), null).show()
                    }
                    8 -> { dlg.dismiss(); openSettings() }
                    in 10..18 -> selAction(mi.itemId)
                }; true
            }
            pm.show()
        }   // three-dot tab options: Close all moved here per the user; single-card X closes only that card, never a bulk prompt
        val head = SheetViews.tabHeader(this, ink, cardBg, showPrivate, if (showPrivate) L.t(R.string.s_new_private_tab) else L.t(R.string.s_new_tab), L.f(R.string.sf_tabs_n, nNormal),
            if (privateSegmentVisible(nPriv)) L.f(R.string.sf_private_n, nPriv) else null, overflowBtn, { dlg.dismiss(); newTab(showPrivate) }, { buildTabGrid(false) }, { buildTabGrid(true) })
        col.addView(head)
        val search = android.widget.EditText(this).apply {
            hint = L.t(R.string.s_search_your_tabs); setHintTextColor(0xFF80838F.toInt()); setTextColor(ink); textSize = 16f; isSingleLine = true
            background = round(cardBg, if (Look.fresh(this@MainActivity)) 28 else 24); setPadding(px(20), 0, px(20), 0) }
        col.addView(search, android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, px(52)).apply { setMargins(px(12), px(6), px(12), px(8)) })
        val grid = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(px(8), 0, px(8), px(16)); Motion.gridTransition(this@MainActivity)?.let { layoutTransition = it } }
        val sv = android.widget.ScrollView(this).apply { addView(grid) }
        col.addView(sv, android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        fun render() {
            Motion.fade(selBar.view, selecting)
            if (selecting) selBar.count.text = L.f(R.string.sf_selected_n, selected.size)
            val q = search.text.toString().trim().lowercase()
            grid.layoutTransition = Motion.gridTransitionForSearch(this, q.isNotEmpty())
            grid.removeAllViews()
            val list = tabs.filter { it.priv == showPrivate && TabTools.tabMatches(it.title, it.url, it.priv, q) }.sortedByDescending { it.pinned }   // pinned tabs stay on top
            if (list.isEmpty()) grid.addView(android.widget.TextView(this).apply { text = if (q.isEmpty()) (if (showPrivate) L.t(R.string.s_no_private_tabs) else L.t(R.string.s_no_tabs)) else L.t(R.string.s_no_matching_tabs); setTextColor(0xFF80838F.toInt()); textSize = 16f; gravity = android.view.Gravity.CENTER; setPadding(0, px(48), 0, 0) })
            if (q.isNotEmpty() && !selecting) { val vict = list.filter { !it.pinned }
                if (vict.isNotEmpty()) grid.addView(android.widget.TextView(this).apply { text = L.f(R.string.sf_close_matching, vict.size); setTextColor(0xFFD93025.toInt()); textSize = 14f; setPadding(px(8), px(10), px(8), px(10)); isClickable = true
                    setOnClickListener { android.app.AlertDialog.Builder(this@MainActivity).setMessage(L.f(R.string.sf_close_matching, vict.size))
                        .setPositiveButton(L.t(R.string.s_close)) { _, _ -> vict.forEach { thumbs.remove(it); closeTab(it) }; saveTabs(); if (gridEmptyAfterClose(tabs.map { it.priv }, showPrivate)) dlg.dismiss() else render() }
                        .setNegativeButton(L.t(R.string.s_cancel), null).show() } }) }
            val gridCols = TabTools.gridColumns(prefs.getInt("grid_cols", 2))
            fun addRows(l: List<Tab>) { for (pair in l.chunked(gridCols)) {
                val row = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.HORIZONTAL }
                for (k in 0 until gridCols) {
                    val t = pair.getOrNull(k)
                    if (t == null) { row.addView(android.view.View(this), android.widget.LinearLayout.LayoutParams(0, 1, 1f)); continue }
                    val isCur = t === cur
                    val gcol = groups.firstOrNull { it.id == t.group }?.color
                    val card = SheetViews.tabCard(this, dark, priv, cardBg, if (Look.fresh(this)) 26 else 20, t.title.ifBlank { L.t(R.string.s_new_tab) }, t.pinned, isCur, gcol, selecting, selected.contains(t), thumbs[t],
                        if (t.priv) L.t(R.string.s_private_tab) else (android.net.Uri.parse(t.url).host ?: L.t(R.string.s_start_page))) { thumbs.remove(t); closeTab(t); if (gridEmptyAfterClose(tabs.map { it.priv }, showPrivate)) dlg.dismiss() else render() }
                    card.apply {
                        isClickable = true; isFocusable = true
                        contentDescription = (if (t.priv) "Private tab: " else "Tab: ") + t.title + (if (isCur) ", current" else "")
                        setOnClickListener { if (selecting) { if (selected.contains(t)) selected.remove(t) else selected.add(t); render() } else { dlg.dismiss(); switchTo(t) } }
                        setOnLongClickListener { groupMenu(t) { render() }; true }
                        if (!selecting) SwipeDismiss.attach(this) { thumbs.remove(t); closeTab(t); if (gridEmptyAfterClose(tabs.map { it.priv }, showPrivate)) dlg.dismiss() else render() }
                    }
                    row.addView(card, android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(px(4), px(4), px(4), px(4)) })
                }
                grid.addView(row)
            } }
            var groupTileRow: android.widget.LinearLayout? = null
            fun flushGroupTileRow() { groupTileRow?.let { r -> if (r.childCount == 1) r.addView(android.view.View(this), android.widget.LinearLayout.LayoutParams(0, 1, 1f)) }; groupTileRow = null }
            for (g in groups.filter { it.priv == showPrivate }) {
                val gl = list.filter { it.group == g.id }; if (gl.isEmpty()) continue
                val open = !collapsed.contains(g.id)
                val h = android.widget.TextView(this).apply {
                    text = (if (open) "\u25BE  " else "\u25B8  ") + g.name + "  (" + gl.size + ")"; setTextColor(0xFFFFFFFF.toInt()); textSize = 15f; setTypeface(typeface, android.graphics.Typeface.BOLD)
                    background = round(g.color, 14); setPadding(px(14), px(10), px(14), px(10)); isClickable = true; isFocusable = true
                    contentDescription = L.f(R.string.sf_group_desc, g.name, gl.size, L.t(if (open) R.string.s_expanded else R.string.s_collapsed))
                    setOnClickListener { if (open) collapsed.add(g.id) else collapsed.remove(g.id); render() }
                    setOnLongClickListener { groupHeaderMenu(g) { render() }; true } }
                if (open) {
                    flushGroupTileRow()
                    grid.addView(h, android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(px(4), px(8), px(4), px(4)) })
                    addRows(gl)
                } else {
                    // collapsed group: Chrome-style colour tile that takes ONE normal card slot - packed two per row like tab cards
                    val tile = SheetViews.groupCard(this, dark, priv, g.name, g.color, gl.size,
                        gl.take(4).map { thumbs[it] },
                        gl.take(4).map { if (it.priv) L.t(R.string.s_private_tab) else (android.net.Uri.parse(it.url).host ?: L.t(R.string.s_start_page)) },
                        onClick = { showGroupOverlay(g, { t -> dlg.dismiss(); switchTo(t) }, { render() }) },
                        onLongClick = { groupHeaderMenu(g) { render() } }).apply {
                        contentDescription = L.f(R.string.sf_group_desc, g.name, gl.size, L.t(R.string.s_collapsed)) }
                    val row = groupTileRow ?: android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.HORIZONTAL }.also { grid.addView(it, android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT)); groupTileRow = it }
                    row.addView(tile, android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(px(4), px(4), px(4), px(4)) })
                    if (row.childCount == 2) groupTileRow = null
                }
            }
            flushGroupTileRow()   // odd tile out: keep the empty half aligned
            addRows(list.filter { t -> t.group == null || groups.none { it.id == t.group } })
        }
        selBar = SheetViews.selectionBar(this, dark, priv, onDone = { selecting = false; selected.clear(); render() })
        selBar.view.visibility = android.view.View.GONE
        col.addView(selBar.view, 2)
        gridRender = { render() }
        selAction = { id ->
            when (id) {
                10 -> { selected.clear(); tabs.filter { it.priv == showPrivate }.forEach { selected.add(it) }; render() }
                11 -> android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_close_selected)).setMessage(L.f(R.string.sf_close_selected_n, selected.size))
                    .setPositiveButton(L.t(R.string.s_close)) { _, _ -> selected.toList().forEach { closeTab(it) }; selected.clear(); selecting = false
                        if (gridEmptyAfterClose(tabs.map { it.priv }, showPrivate)) dlg.dismiss() else render() }
                    .setNegativeButton(L.t(R.string.s_cancel), null).show()
                12 -> askGroupName("", L.t(R.string.s_group_name)) { n ->
                    val gid = "g" + System.currentTimeMillis(); groups.add(Group(gid, n, groupColors[groups.size % groupColors.size], showPrivate))
                    selected.forEach { it.group = gid }; selected.clear(); selecting = false; saveTabs(); render() }
                18 -> { val gs = groups.filter { it.priv == showPrivate }
                    android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_add_to_existing_group)).setItems(gs.map { it.name }.toTypedArray()) { _, w ->
                        selected.forEach { it.group = gs[w].id }; selected.clear(); selecting = false; pruneGroups(); saveTabs(); render() }.show() }
                13 -> {   // bookmark selected: private addresses get an explicit warning first (privacy boundary)
                    val go = {
                        var l = Bookmarks.decode(prefs.getString("bookmarks", null)); var n = 0
                        selected.filter { Bookmarks.valid(it.url) }.forEach { l = Bookmarks.add(l, Bookmarks.Entry(it.title, it.url)); n++ }
                        val bmOk = BookmarkStore.put(prefs, "bookmarks", l)
                        if (bmOk) Toast.makeText(this, L.f(R.string.sf_bookmarks_saved_n, n), Toast.LENGTH_SHORT).show()
                        selected.clear(); selecting = false; render() }
                    if (showPrivate) android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_bookmark_tabs)).setMessage(L.t(R.string.s_private_bookmark_warn))
                        .setPositiveButton(L.t(R.string.s_save)) { _, _ -> go() }.setNegativeButton(L.t(R.string.s_cancel), null).show()
                    else go()
                }
                14 -> {   // share selected: system composer only, nothing auto-sent; private addresses warned first
                    val text = selected.map { it.url }.filter { it.startsWith("https://") || it.startsWith("http://") }.joinToString("\n")
                    val go = { startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text), L.t(R.string.s_share_tabs))) }
                    if (text.isNotEmpty()) {
                        if (showPrivate) android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_share_tabs)).setMessage(L.t(R.string.s_private_share_warn))
                            .setPositiveButton(L.t(R.string.s_share_tabs)) { _, _ -> go() }.setNegativeButton(L.t(R.string.s_cancel), null).show()
                        else go()
                    }
                }
                15 -> { selected.forEach { it.pinned = true }; selected.clear(); selecting = false; saveTabs(); render() }
                16 -> { val flip = TabTools.invertSelection(tabs.filter { it.priv == showPrivate }, selected.toSet()); selected.clear(); selected.addAll(flip); render() }
                19 -> { val more = TabTools.selectSameSite(tabs.filter { it.priv == showPrivate }, selected.toSet()) { it.url }; selected.clear(); selected.addAll(more); render() }
                17 -> { selected.forEach { it.pinned = false }; selected.clear(); selecting = false; saveTabs(); render() }
            }
        }
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) { render() }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        render()
        dlg.setContentView(col)
        dlg.window?.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
        dlg.setOnDismissListener { if (tabDialog === dlg) tabDialog = null }
        tabDialog = dlg
        dlg.show(); Theme.bars(dlg.window, dark)
        TabGridTransition.animateIn(col)   // fade + gentle zoom, Chrome-referenced smoothness; parameters pinned by TabGridTransitionTest
    }

    private var dlDialog: android.app.Dialog? = null
    /** Own Downloads list: only downloads TIWARI started (ids saved locally). State is read from Android's DownloadManager; files stay in the phone's Downloads folder. */
    private fun showDownloads() {
        val dark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val dp = resources.displayMetrics.density
        fun px(v: Int) = (v * dp).toInt()
        val bg = if (dark) 0xFF101010.toInt() else 0xFFF8F8FD.toInt()
        val fg = if (dark) 0xFFEDEEF3.toInt() else 0xFF1B1D2A.toInt()
        val sub = if (dark) 0xFFA0A3B1.toInt() else 0xFF5F6368.toInt()
        val accent = Look.accent(this, dark)
        val cardBg = if (dark) 0xFF1C1C20.toInt() else 0xFFFFFFFF.toInt()
        val dlg = android.app.Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar)
        val col = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setBackgroundColor(bg); setPadding(px(16), px(16), px(16), px(8)) }
        val head = android.widget.LinearLayout(this).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
        head.addView(android.widget.TextView(this).apply { text = L.t(R.string.s_downloads); setTextColor(fg); textSize = 24f; typeface = android.graphics.Typeface.DEFAULT_BOLD }, android.widget.LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(android.widget.ImageView(this).apply { setImageResource(R.drawable.ic_close); setColorFilter(fg); setPadding(px(10), px(10), px(10), px(10)); contentDescription = L.t(R.string.s_close_downloads); setOnClickListener { dlg.dismiss() } }, android.widget.LinearLayout.LayoutParams(px(44), px(44)))
        col.addView(head)
        col.addView(android.widget.TextView(this).apply { text = L.t(R.string.s_files_downloaded_in_normal_tiwari_browse); setTextColor(sub); textSize = 12f; setPadding(0, px(4), 0, px(12)) })
        val list = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL }
        var rr: () -> Unit = {}
        var lastSig = ""
        var dlQuery = ""
        var dlKind = 0
        val dlSearch = android.widget.EditText(this).apply { setSingleLine(); hint = L.t(R.string.s_search_downloads); setTextColor(fg); setHintTextColor(sub); textSize = 14f
            addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(x: android.text.Editable?) { dlQuery = x?.toString() ?: ""; lastSig = "-"; rr() }
                override fun beforeTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {} }) }
        col.addView(dlSearch)
        fun dlSortLabel() = L.f(R.string.sf_sort_by, L.t(when (prefs.getInt("dl_sort", 0)) { 1 -> R.string.s_sort_oldest; 2 -> R.string.s_sort_az; else -> R.string.s_sort_newest }))
        col.addView(android.widget.TextView(this).apply { text = dlSortLabel(); setTextColor(accent); textSize = 13f; setPadding(px(4), px(8), px(4), px(8))
            setOnClickListener { prefs.edit().putInt("dl_sort", (prefs.getInt("dl_sort", 0) + 1) % 3).apply(); text = dlSortLabel(); lastSig = "-"; rr() } })
        fun dlKindLabel() = L.f(R.string.sf_type_filter, L.t(when (dlKind) { 1 -> R.string.s_type_images; 2 -> R.string.s_type_videos; 3 -> R.string.s_type_audio; 4 -> R.string.s_type_docs; 5 -> R.string.s_type_archives; else -> R.string.s_type_all }))
        col.addView(android.widget.TextView(this).apply { text = dlKindLabel(); setTextColor(accent); textSize = 13f; setPadding(px(4), px(4), px(4), px(8))
            setOnClickListener { dlKind = (dlKind + 1) % 6; text = dlKindLabel(); lastSig = "-"; rr() } })
        col.addView(android.widget.TextView(this).apply { text = L.t(R.string.s_clear_download_list); setTextColor(accent); textSize = 14f; setPadding(0, px(4), 0, px(12)); contentDescription = L.t(R.string.s_clear_download_list_sub)
            setOnClickListener {
                if (DownloadLog.decode(prefs.getString("dl_log", null)).isNotEmpty()) android.app.AlertDialog.Builder(this@MainActivity).setTitle(L.t(R.string.s_clear_download_list))
                    .setMessage(L.t(R.string.s_clear_download_list_sub))
                    .setPositiveButton(L.t(R.string.s_clear)) { _, _ -> prefs.edit().remove("dl_log").apply(); rr() }
                    .setNegativeButton(L.t(R.string.s_cancel), null).show() } })
        col.addView(android.widget.TextView(this).apply { text = L.t(R.string.s_open_downloads_folder); setTextColor(accent); textSize = 14f; setPadding(0, 0, 0, px(8))
            setOnClickListener { try { startActivity(android.content.Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (x: Exception) { Toast.makeText(this@MainActivity, L.t(R.string.s_could_not_open_this_file), Toast.LENGTH_SHORT).show() } } })
        val dm0 = getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
        col.addView(android.widget.TextView(this).apply { text = L.t(R.string.s_clear_failed_downloads); setTextColor(accent); textSize = 14f; setPadding(0, 0, 0, px(12))
            setOnClickListener {
                // list only: entries whose download failed, or that Android no longer has, leave the list; no file is touched
                val all = DownloadLog.decode(prefs.getString("dl_log", null))
                val bad = all.filter { e ->
                    var st = -1
                    try { dm0.query(android.app.DownloadManager.Query().setFilterById(e.id)).use { c -> if (c.moveToFirst()) st = c.getInt(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_STATUS)) } } catch (x: Exception) { }
                    st == -1 || st == android.app.DownloadManager.STATUS_FAILED }.map { it.id }.toSet()
                if (bad.isEmpty()) Toast.makeText(this@MainActivity, L.t(R.string.s_nothing_to_clear), Toast.LENGTH_SHORT).show()
                else { prefs.edit().putString("dl_log", DownloadLog.encode(DownloadLog.dropIds(all, bad))).apply(); lastSig = "-"; rr() } } })
        col.addView(android.widget.ScrollView(this).apply { addView(list) }, android.widget.LinearLayout.LayoutParams(-1, 0, 1f))
        val dm = getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        fun size(b: Long): String = if (b < 1024) "$b B" else if (b < 1048576) "%.0f KB".format(b / 1024.0) else if (b < 1073741824) "%.1f MB".format(b / 1048576.0) else "%.2f GB".format(b / 1073741824.0)
        fun render() {
            val entries = DownloadLog.sorted(DownloadLog.byKind(DownloadLog.filter(DownloadLog.decode(prefs.getString("dl_log", null)), dlQuery), dlKind), prefs.getInt("dl_sort", 0))
            // Android's DownloadManager is queried once per entry, and the rows are rebuilt only when something actually changed - the 1s poll then costs almost nothing.
            val states = entries.map { e ->
                var status = -1; var done = 0L; var total = -1L
                try { dm.query(android.app.DownloadManager.Query().setFilterById(e.id)).use { c -> if (c.moveToFirst()) {
                    status = c.getInt(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_STATUS))
                    done = c.getLong(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    total = c.getLong(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_TOTAL_SIZE_BYTES)) } } } catch (x: Exception) { }
                Triple(status, longArrayOf(done, total), e)
            }
            val running = states.any { it.first == android.app.DownloadManager.STATUS_RUNNING || it.first == android.app.DownloadManager.STATUS_PENDING }
            val sig = states.joinToString(";") { "${it.third.id}|${it.first}|${it.second[0]}|${it.second[1]}" }
            if (sig == lastSig && list.childCount > 0) { if (running) handler.postDelayed({ if (dlg.isShowing) render() }, 1000); return }
            lastSig = sig
            list.removeAllViews()
            if (entries.isEmpty()) { list.addView(android.widget.TextView(this).apply { text = L.t(if (dlQuery.isNotBlank()) R.string.s_no_matches else R.string.s_no_downloads_yet); setTextColor(sub); textSize = 15f; setPadding(0, px(24), 0, 0) }); return }
            run {
                val okBytes = states.filter { it.first == android.app.DownloadManager.STATUS_SUCCESSFUL }.sumOf { maxOf(0L, it.second[0]) }
                list.addView(android.widget.TextView(this).apply { text = L.f(R.string.sf_downloads_summary, states.size, size(okBytes)); setTextColor(sub); textSize = 13f; setPadding(px(4), px(2), 0, px(8)) })
            }
            for ((status, bytes, e) in states) {
                val done = bytes[0]; val total = bytes[1]
                val state = when (status) {
                    android.app.DownloadManager.STATUS_SUCCESSFUL -> L.f(R.string.sf_complete, size(done))
                    android.app.DownloadManager.STATUS_FAILED -> L.t(R.string.s_failed)
                    android.app.DownloadManager.STATUS_PAUSED -> "Paused" + if (total > 0) " \u00b7 " + (done * 100 / total) + "%" else ""
                    android.app.DownloadManager.STATUS_PENDING -> "Waiting\u2026"
                    android.app.DownloadManager.STATUS_RUNNING -> "Downloading" + if (total > 0) " \u00b7 " + (done * 100 / total) + "%" else " \u00b7 " + size(done)
                    else -> L.t(R.string.s_removed_or_no_longer_available)
                }
                val row = android.widget.LinearLayout(this).apply {
                    orientation = android.widget.LinearLayout.VERTICAL; setPadding(px(16), px(12), px(16), px(12))
                    background = android.graphics.drawable.GradientDrawable().apply { setColor(cardBg); cornerRadius = (if (Look.fresh(this@MainActivity)) 22f else 18f) * dp }
                }
                row.addView(android.widget.TextView(this).apply { text = e.name; setTextColor(fg); textSize = 15f; maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.MIDDLE 
                    setOnLongClickListener {
                        val src = try { dm.query(android.app.DownloadManager.Query().setFilterById(e.id)).use { c -> if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_URI)) else null } } catch (x: Exception) { null }
                        if (src != null && Bookmarks.valid(src)) android.app.AlertDialog.Builder(this@MainActivity).setTitle(e.name).setItems(arrayOf(L.t(R.string.s_copy_link))) { _, _ -> copyLink(src) }.show()
                        true } })
                row.addView(android.widget.TextView(this).apply { text = state; setTextColor(if (status == android.app.DownloadManager.STATUS_FAILED) 0xFFD93025.toInt() else sub); textSize = 12f; setPadding(0, px(4), 0, 0) })
                if (status == android.app.DownloadManager.STATUS_RUNNING || status == android.app.DownloadManager.STATUS_PAUSED) row.addView(android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; progress = if (total > 0) (done * 100 / total).toInt() else 0; isIndeterminate = total <= 0; progressTintList = android.content.res.ColorStateList.valueOf(accent) }, android.widget.LinearLayout.LayoutParams(-1, px(6)).apply { topMargin = px(8) })
                val actions = android.widget.LinearLayout(this).apply { gravity = android.view.Gravity.END }
                val actions2 = android.widget.LinearLayout(this).apply { gravity = android.view.Gravity.END }   // second line: keeps all four actions readable in long languages
                if (status == android.app.DownloadManager.STATUS_SUCCESSFUL) actions.addView(android.widget.TextView(this).apply { text = L.t(R.string.s_open); setTextColor(accent); textSize = 13f; typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(px(12), px(8), px(12), px(4)); contentDescription = L.f(R.string.sf_open_name, e.name)
                    setOnClickListener {
                        try {
                            val uri = dm.getUriForDownloadedFile(e.id); val mime = dm.getMimeTypeForDownloadedFile(e.id)
                            if (uri == null) throw IllegalStateException()
                            startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri, mime ?: "*/*").addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (x: Exception) { Toast.makeText(this@MainActivity, L.t(R.string.s_could_not_open_this_file), Toast.LENGTH_SHORT).show() }
                    } })
                if (status == android.app.DownloadManager.STATUS_FAILED) actions.addView(android.widget.TextView(this).apply { text = L.t(R.string.s_try_again); setTextColor(accent); textSize = 13f; setPadding(px(12), px(8), px(12), px(4)); contentDescription = L.t(R.string.s_try_again) + ": " + e.name
                    setOnClickListener {
                        val src = try { dm.query(android.app.DownloadManager.Query().setFilterById(e.id)).use { c -> if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_URI)) else null } } catch (x: Exception) { null }
                        if (src != null && Bookmarks.valid(src)) {
                            // same address and name; the failed entry leaves the list, the new one is added by startDownload
                            prefs.edit().putString("dl_log", DownloadLog.encode(DownloadLog.dropIds(DownloadLog.decode(prefs.getString("dl_log", null)), setOf(e.id)))).apply()
                            try { dm.remove(e.id) } catch (x: Exception) { }
                            startDownload(android.net.Uri.parse(src), e.name); lastSig = "-"; rr()
                        } else Toast.makeText(this@MainActivity, L.t(R.string.s_download_failed), Toast.LENGTH_SHORT).show() } })
                if (status == android.app.DownloadManager.STATUS_SUCCESSFUL) actions.addView(android.widget.TextView(this).apply { text = L.t(R.string.s_share_file); setTextColor(accent); textSize = 13f; setPadding(px(12), px(8), px(12), px(4)); contentDescription = L.t(R.string.s_share_file) + ": " + e.name
                    setOnClickListener {
                        try {
                            val uri = dm.getUriForDownloadedFile(e.id); val mime = dm.getMimeTypeForDownloadedFile(e.id)
                            if (uri == null) throw IllegalStateException()
                            startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType(mime ?: "*/*").putExtra(android.content.Intent.EXTRA_STREAM, uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), null).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION))
                        } catch (x: Exception) { Toast.makeText(this@MainActivity, L.t(R.string.s_could_not_open_this_file), Toast.LENGTH_SHORT).show() }
                    } })
                actions2.addView(android.widget.TextView(this).apply { text = L.t(R.string.s_remove_from_list_keep_file); setTextColor(sub); textSize = 13f; setPadding(px(12), px(8), px(12), px(4)); contentDescription = L.f(R.string.sf_remove_name, e.name)
                    setOnClickListener { prefs.edit().putString("dl_log", DownloadLog.encode(DownloadLog.remove(DownloadLog.decode(prefs.getString("dl_log", null)), e.id))).apply(); render() } })
                if (status != -1) actions2.addView(android.widget.TextView(this).apply { text = L.t(R.string.s_delete_file); setTextColor(0xFFD93025.toInt()); textSize = 13f; typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(px(12), px(8), px(4), px(4)); contentDescription = L.t(R.string.s_delete_file) + ": " + e.name
                    setOnClickListener {
                        android.app.AlertDialog.Builder(this@MainActivity).setTitle(L.t(R.string.s_delete_file)).setMessage(L.f(R.string.sf_delete_file_q, e.name))
                            .setPositiveButton(L.t(R.string.s_delete)) { _, _ ->
                                val n = try { dm.remove(e.id) } catch (x: Exception) { 0 }
                                val next = DownloadLog.afterDelete(DownloadLog.decode(prefs.getString("dl_log", null)), e.id, n)
                                if (next != null) { prefs.edit().putString("dl_log", DownloadLog.encode(next)).apply(); Toast.makeText(this@MainActivity, L.t(R.string.s_file_deleted), Toast.LENGTH_SHORT).show(); lastSig = ""; render() }
                                else Toast.makeText(this@MainActivity, L.t(R.string.s_could_not_delete_file), Toast.LENGTH_SHORT).show() }
                            .setNegativeButton(L.t(R.string.s_cancel), null).show() } })
                row.addView(actions); if (actions2.childCount > 0) row.addView(actions2)
                list.addView(row, android.widget.LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = px(10) })
            }
            if (running) handler.postDelayed({ if (dlg.isShowing) render() }, 1000)
        }
        rr = { render() }
        render()
        dlg.setContentView(col)
        dlg.window?.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
        dlg.setOnDismissListener { handler.removeCallbacksAndMessages(null); if (dlDialog === dlg) dlDialog = null }
        dlDialog = dlg
        dlg.show(); Theme.bars(dlg.window, dark)
    }


    // Address-bar suggestions: normal tabs only, from this phone's bookmarks and history. Private tabs show none.
    private var suggestPop: android.widget.PopupWindow? = null
    private var sugHist: List<Suggest.Src> = emptyList()
    private fun hideSuggest() { try { suggestPop?.dismiss() } catch (e: Exception) { }; suggestPop = null }
    private fun loadSuggestData() {
        if (privateMode) { sugHist = emptyList(); return }
        val ctx = applicationContext
        Thread { try { val h = LocalHistory.all(ctx).map { Suggest.Src(it.title, it.url) }; runOnUiThread { sugHist = h; refreshSuggest() } } catch (e: Exception) { } }.start()
    }
    private fun refreshSuggest() {
        if (!::cur.isInitialized || privateMode || !urlBox.hasFocus()) { hideSuggest(); return }
        val typed = urlBox.text.toString()
        if (typed == cur.url) { hideSuggest(); return }
        val bms = Bookmarks.decode(prefs.getString("bookmarks", null)).map { Suggest.Src(it.title, it.url) }
        val tabHits = Suggest.tabMatches(typed, tabs.withIndex().filter { !it.value.priv }.map { Suggest.TabSrc(it.value.title, it.value.url, it.index) }, tabs.indexOf(cur))
        val openKeys = tabHits.map { Suggest.key(it.url) }.toSet()
        val hits = Suggest.match(typed, bms, sugHist, 4 + openKeys.size).filter { Suggest.key(it.url) !in openKeys }.take(4)
        val sum = (Calc.eval(typed) ?: Convert.eval(typed))?.let { typed.trim() to it }
        if (hits.isEmpty() && sum == null && tabHits.isEmpty()) { hideSuggest(); return }
        val bar = findViewById<android.view.View>(R.id.topbar)
        val list = SheetViews.suggestionList(this, false, hits, sum, { r -> hideSuggest(); (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("result", r)); Toast.makeText(this, L.t(R.string.s_copied), Toast.LENGTH_SHORT).show() }, tabHits, { i -> hideSuggest(); urlBox.clearFocus(); tabs.getOrNull(i)?.let { switchTo(it) } }) { u -> hideSuggest(); load(u) }
        hideSuggest()
        val pw = android.widget.PopupWindow(list, bar.width, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, false)
        pw.isOutsideTouchable = false; pw.inputMethodMode = android.widget.PopupWindow.INPUT_METHOD_NOT_NEEDED; pw.elevation = px(10).toFloat()
        try { pw.showAsDropDown(bar, 0, px(2)); suggestPop = pw } catch (e: Exception) { }
    }

    /** A tiwari:// link or form submit that came from the app's own start page (the caller has already checked the page is the start page). */
    internal fun startPageRequest(tab: Tab, s: GeckoSession, uri: String) {
        when (uri) {
            "tiwari://private" -> newTab(true)
            "tiwari://signin" -> if (!tab.priv) s.loadUri("https://accounts.google.com/ServiceLogin?hl=en")
            "tiwari://acctcheck" -> if (!tab.priv) requestAccountCheck()
            "tiwari://account" -> if (!tab.priv) s.loadUri("https://myaccount.google.com/")
            "tiwari://voice" -> if (!tab.priv) startVoiceSearch()
            "tiwari://camera" -> startCameraSearch()
            "tiwari://history" -> if (!tab.priv) historyLauncher.launch(android.content.Intent(this@MainActivity, HistoryActivity::class.java))
            else -> if (uri.startsWith("tiwari://search")) {
                val q = android.net.Uri.parse(uri).getQueryParameter("q")?.trim()
                if (!q.isNullOrEmpty()) startPageSearch(tab, s, q)
            } else if (uri.startsWith("tiwari://hidesite")) {
                // long-pressed start-page shortcut's remove button: hide that host, then redraw the start page
                val h = android.net.Uri.parse(uri).getQueryParameter("h")?.trim()
                if (!tab.priv && !h.isNullOrEmpty() && h.length <= 100 && h.matches(Regex("[A-Za-z0-9.-]+"))) {
                    LocalHistory.hideSite(applicationContext, h)
                    s.loadUri(homeUrl(tab.desktop))
                }
            } else if (uri.startsWith("tiwari://order")) {
                // start-page shortcut dragged left/right into a new spot: persist the shown order, then redraw
                val h = android.net.Uri.parse(uri).getQueryParameter("h")
                if (!tab.priv && !h.isNullOrEmpty() && h.length <= 500) {
                    LocalHistory.setSiteOrder(applicationContext, h.split(","))
                    s.loadUri(homeUrl(tab.desktop))
                }
            }
        }
    }

    /** The start page's own search box: a TIWARI/Chrome-style address typed there opens the app's screen (same as the address bar); anything else is searched or loaded as before. */
    internal fun startPageSearch(tab: Tab, s: GeckoSession, q: String) {
        if (InternalPages.resolve(q) != null || ChromeAddresses.resolve(q) != null || q.lowercase().startsWith("tiwari://")) { if (::cur.isInitialized && tab === cur) load(q); return }   // a page that is not on screen never opens an app screen
        s.loadUri(if (q.contains("://")) q else if (q.contains(".") && !q.contains(" ")) "https://$q" else Engines.url(prefs.getString("engine", null), prefs.getString("engineCustom", null), q))
    }

    private fun load(input: String) {
        hideSuggest()
        urlBox.clearFocus()
        (getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).hideSoftInputFromWindow(urlBox.windowToken, 0)
        val t = input.trim()
        InternalPages.resolve(t)?.let { pg -> urlBox.setText(""); openInternal(pg, t); return }
        ChromeAddresses.resolve(t)?.let { r -> urlBox.setText(""); when (r) {
            is ChromeAddresses.Result.Open -> openInternal(r.page, t)
            is ChromeAddresses.Result.Unsupported -> Toast.makeText(this, L.t(R.string.s_addr_unknown), Toast.LENGTH_LONG).show() }; return }   // Chrome-only pages: nothing is opened or loaded; the user is told so
        if (t.lowercase().startsWith("tiwari://")) { Toast.makeText(this, L.t(R.string.s_addr_unknown), Toast.LENGTH_LONG).show(); return }   // an address TIWARI does not have: say so, load nothing
        val bang = Bangs.resolve(t, if (t.startsWith("!")) CustomBangs.load(prefs) else emptyList())
        val u = if (bang != null) bang
            else if (t.contains("://")) t
            else if (t.contains(".") && !t.contains(" ")) "https://$t"
            else Engines.url(prefs.getString("engine", null), prefs.getString("engineCustom", null), t)
        session.loadUri(u)
    }

    @Volatile private var lastUrl: String = ""
    /** The normal tab to return to from private mode: the one last shown, else the latest-created one. */
    private fun normalReturnTab(): Tab? {
        val i = pickReturnNormal(tabs.map { it.priv }, tabs.indexOf(lastNormalTab))
        return tabs.getOrNull(i)
    }

    private fun showMenu() {
        fun sw(checked: Boolean) = androidx.appcompat.widget.SwitchCompat(this).apply { isChecked = checked; Look.tintSwitch(this@MainActivity, this, Theme.dark(this@MainActivity)); isClickable = false; isFocusable = false; importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO }
        openSheet(true) { card ->
            val priv = privateMode; val dark = priv || Theme.dark(this); val ink = if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()
            val nav = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.HORIZONTAL }
            fun nb(sym: String, desc: String, enabled: Boolean, act: () -> Unit) = android.widget.ImageView(this).apply {
                setImageResource(resources.getIdentifier(sym, "drawable", packageName)); setPadding(px(13), px(13), px(13), px(13)); contentDescription = desc
                setColorFilter(if (enabled) ink else (ink and 0x00FFFFFF) or 0x55000000); isClickable = enabled; isFocusable = enabled
                if (enabled) setOnClickListener { sheet?.dismiss(); act() }
                if (sym == "ic_back" || sym == "ic_fwd") { isLongClickable = true; setOnLongClickListener { sheet?.dismiss(); showHistoryJump(); true } }
                nav.addView(this, android.widget.LinearLayout.LayoutParams(0, px(46), 1f)) }
            nb("ic_back", L.t(R.string.s_back), cur.canBack || tabs.size > 1) { goBackOrClose(false) }
            nb("ic_fwd", L.t(R.string.s_forward), cur.canFwd) { session.goForward() }
            nb("ic_refresh", L.t(R.string.s_refresh), true) { if (!refreshDoc(cur)) session.reload() }
            card.addView(nav)
            // menu rows grouped in threes/fours with a thin rule between groups; dividers appear only between non-empty groups
            var rowsSinceDiv = 0
            fun r(v: android.view.View) { card.addView(v); rowsSinceDiv++ }
            fun div() { if (rowsSinceDiv > 0) { card.addView(SheetViews.divider(this, privateMode)); rowsSinceDiv = 0 } }
            div()
            r(sheetRow("@ic_plus", L.t(R.string.s_new_tab), null, { newTab(privateMode) }))
            r(sheetRow("@ic_tabs", L.f(R.string.sf_tabs_count, tabs.size), L.t(R.string.s_switch_or_close_tabs), { showTabs() }))
            if (privateMode) r(sheetRow("@ic_return", L.t(R.string.s_back_to_normal_tab), L.t(R.string.s_leave_private_browsing), {
                val n = normalReturnTab(); if (n != null) switchTo(n) else newTab(false) }))
            else r(sheetRow("@ic_private", L.t(R.string.s_new_private_tab), L.t(R.string.s_not_saved_to_history), { newTab(true) }))
            if (!privateMode && closedTabs.isNotEmpty()) r(sheetRow("@ic_return", L.t(R.string.s_reopen_closed_tab), L.t(R.string.s_only_this_session_not_saved), { val (e, rest) = ClosedTabs.pop(closedTabs); closedTabs = rest; if (e != null) newTab(false, e.url) }))
            div()
            val pageUrl = cur.url
            if (!privateMode) r(sheetRow("@ic_bookmark", L.t(R.string.s_bookmarks), L.t(R.string.s_saved_on_this_phone_only), { showBookmarks() }))
            if (!privateMode && Bookmarks.valid(pageUrl)) {
                val saved = Bookmarks.has(Bookmarks.decode(prefs.getString("bookmarks", null)), pageUrl)
                r(sheetRow("@ic_plus", if (saved) L.t(R.string.s_remove_bookmark) else L.t(R.string.s_add_bookmark), null, { toggleBookmark(pageUrl, cur.title) }))
            }
            if (!privateMode) r(sheetRow("@ic_history", L.t(R.string.s_history), L.t(R.string.s_pages_opened_on_this_phone), { historyLauncher.launch(android.content.Intent(this, HistoryActivity::class.java)) }))
            r(sheetRow("@ic_download", L.t(R.string.s_downloads), L.t(R.string.s_normaltab_downloads_made_in_tiwari_brows), { showDownloads() }))
            div()
            if (Bookmarks.valid(pageUrl)) {
                r(sheetRow("@ic_share", L.t(R.string.s_share_link), null, { shareLink(pageUrl) }, quickShareView(pageUrl)))
                r(sheetRow("@ic_search", L.t(R.string.s_find_in_page), null, { sheet?.dismiss(); showFind() }))
            }
            r(sheetRow("@ic_desktop", L.t(R.string.s_desktop_site), if (cur.desktop) L.t(R.string.s_on_for_this_tab) else L.t(R.string.s_off_for_this_tab), { toggleDesktop() }, sw(cur.desktop)))
            div()
            r(sheetRow("@ic_settings", L.t(R.string.s_settings), L.t(R.string.s_data_and_privacy_browsing), { openSettings() }))
            r(sheetRow("@ic_more", L.t(R.string.s_more), L.t(R.string.s_more_sub), { showMoreMenu() }))
        }
    }

    /** The rest of the page menu: nothing was removed from it, it is only moved behind "More" so the first menu stays short. */
    private fun showMoreMenu() {
        fun sw(checked: Boolean) = androidx.appcompat.widget.SwitchCompat(this).apply { isChecked = checked; Look.tintSwitch(this@MainActivity, this, Theme.dark(this@MainActivity)); isClickable = false; isFocusable = false; importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO }
        openSheet(true) { card ->
            val priv = privateMode; val dark = priv || Theme.dark(this); val ink = if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()
            var rowsSinceDiv = 0
            fun r(v: android.view.View) { card.addView(v); rowsSinceDiv++ }
            fun div() { if (rowsSinceDiv > 0) { card.addView(SheetViews.divider(this, privateMode)); rowsSinceDiv = 0 } }
            val pageUrl = cur.url
            r(sheetRow("@ic_back", L.t(R.string.s_menu), null, { showMenu() }))
            div()
            if (!privateMode && closedTabs.size > 1) r(sheetRow("@ic_history", L.t(R.string.s_recent_closed), L.f(R.string.sf_recent_closed_sub, closedTabs.size), { sheet?.dismiss(); showRecentlyClosed() }))
            if (!privateMode) { val n = Bookmarks.decode(prefs.getString("readlater", null)).size; if (n > 0) r(sheetRow("@ic_history", L.f(R.string.sf_read_later_n, n), null, { sheet?.dismiss(); showReadLater() })) }
            if (!privateMode) r(sheetRow("@ic_plus", L.t(R.string.s_notes), L.t(R.string.s_saved_on_this_phone_only), { sheet?.dismiss(); startActivity(android.content.Intent(this, NotesActivity::class.java)) }))
            if (!privateMode && Reminders.load(this).isNotEmpty()) r(sheetRow("@ic_history", L.f(R.string.sf_reminders_n, Reminders.load(this).size), null, { sheet?.dismiss(); showReminders() }))
            div()
            if (Cfg.SESSION_PERMISSIONS) LocGate.origin(cur.url)?.let { o -> val h = siteHost(cur.url); r(sheetRow("@ic_pin", L.t(R.string.s_use_location_now), h, {
                locWin.grant(cur, cur.url, android.os.SystemClock.uptimeMillis()); sheet?.dismiss()
                Toast.makeText(this, L.f(R.string.sf_location_on_for, h), Toast.LENGTH_LONG).show() })) }
            if (Flags.on(this, Flags.ALOUD) && !cur.priv && Bookmarks.valid(cur.url)) r(sheetRow("@ic_speaker", if (reading) L.t(R.string.s_stop_reading) else L.t(R.string.s_read_aloud), null, { sheet?.dismiss(); if (reading) stopReading() else startReading() }))
            if (Flags.on(this, Flags.BLOCK) && !privateMode) BlockSites.hostOf(cur.url)?.takeIf { cur.url.startsWith("http") }?.let { h -> r(sheetRow("@ic_close", L.t(R.string.s_block_this_site), h, { sheet?.dismiss()
                AlertDialog.Builder(this).setTitle(L.t(R.string.s_block_this_site)).setMessage(L.f(R.string.sf_block_site_q, h))
                    .setPositiveButton(L.t(R.string.s_block_this_site)) { _, _ ->
                        val cur0 = BlockSites.decode(prefs.getString("blocked_sites", null))
                        val nl = BlockSites.add(cur0, h)
                        if (nl != null && BackupGuard.blocked(prefs)) { Toast.makeText(this, L.t(R.string.s_bk_pending), Toast.LENGTH_LONG).show(); return@setPositiveButton }
                        if (nl != null) prefs.edit().putString("blocked_sites", BlockSites.encode(nl)).apply()
                        Toast.makeText(this, if (nl != null) L.t(R.string.s_site_blocked) else if (cur0.contains(h)) L.t(R.string.s_site_already_blocked) else L.t(R.string.s_blocked_list_full), Toast.LENGTH_SHORT).show() }
                    .setNegativeButton(L.t(R.string.s_cancel), null).show() })) }
            if (Flags.on(this, Flags.READER) && ReaderTool.offer(cur.priv, cur.url) == ReaderTool.Offer.OFFER) r(sheetRow("@ic_reader", L.t(R.string.s_reader_view), L.t(R.string.s_reader_view_sub), { sheet?.dismiss(); openReader() }))
            if (ReaderTool.offer(cur.priv, cur.url) == ReaderTool.Offer.OFFER) r(sheetRow("@ic_copy", L.t(R.string.s_copy_page_text), null, { sheet?.dismiss(); copyPageText() }))
            if (ReaderTool.offer(cur.priv, cur.url) == ReaderTool.Offer.OFFER) r(sheetRow("@ic_bookmark", L.t(R.string.s_off_save), null, { sheet?.dismiss(); TestEvidence.log("menu_offline_save"); saveOffline(false) }))
            if (SpeedTool.isWebUrl(cur.url)) { r(sheetRow("@ic_up", L.t(R.string.s_go_top), null, { sheet?.dismiss(); try { cur.session.panZoomController.scrollToTop() } catch (_: Throwable) { } }))
                r(sheetRow("@ic_down", L.t(R.string.s_go_bottom), null, { sheet?.dismiss(); try { cur.session.panZoomController.scrollToBottom() } catch (_: Throwable) { } })) }
            if (Flags.on(this, Flags.SPEED) && !cur.priv && SpeedTool.isWebUrl(cur.url) && speedExt != null) r(sheetRow("@ic_speed", L.t(R.string.s_video_speed), L.t(R.string.s_video_speed_sub), { sheet?.dismiss(); pickVideoSpeed() }))
            if (speedExt != null && !cur.priv && SpeedTool.isWebUrl(cur.url)) r(sheetRow("@ic_dark", L.t(R.string.s_night_mode), L.t(R.string.s_night_sub), { sheet?.dismiss(); pickNight() }))
            if (Flags.on(this, Flags.REFRESH) && SpeedTool.isWebUrl(cur.url)) r(sheetRow("@ic_refresh", L.t(R.string.s_auto_refresh), autoRefresh.seconds(cur)?.let { autoLabel(it) } ?: L.t(R.string.s_auto_refresh_off), { sheet?.dismiss(); chooseAutoRefresh() }))
            if (translateOk && !cur.priv && SpeedTool.isWebUrl(cur.url)) r(sheetRow("@ic_reader", L.t(R.string.s_translate_local), L.t(R.string.s_translate_local_sub), { sheet?.dismiss(); translateFlow() }))
            if (Bookmarks.valid(pageUrl)) {
                if (!privateMode) r(sheetRow("@ic_translate", L.t(R.string.s_translate_page), L.t(R.string.s_translate_page_sub), { sheet?.dismiss(); translatePage(pageUrl) }))
                if (!privateMode && !cur.priv) r(sheetRow("@ic_history", L.t(R.string.s_archive_row), L.t(R.string.s_archive_row_sub), { sheet?.dismiss(); archiveFlow(pageUrl) }))
                if (Flags.on(this, Flags.SHOT) && ShotTool.offer(cur.priv, cur.url) == ShotTool.Offer.OFFER) r(sheetRow("@ic_camera", L.t(R.string.s_fullpage_shot), L.t(R.string.s_fullpage_shot_sub), { sheet?.dismiss(); takeFullPageShot() }))
                if (OcrText.offered(cur.priv, cur.url)) r(sheetRow("@ic_camera", L.t(R.string.s_ocr_row), L.t(R.string.s_ocr_row_sub), { sheet?.dismiss(); confirmOcr(cur) }))
                if (PrintPage.offered(cur.priv, cur.url)) r(sheetRow("@ic_share", L.t(R.string.s_print_row), L.t(R.string.s_print_row_sub), { sheet?.dismiss(); confirmPrint(cur) }))
                if (!privateMode) r(sheetRow("@ic_download", L.t(R.string.s_save_as_pdf), L.t(R.string.s_made_on_this_phone_not_uploaded), { savePdf() }))
                if (!privateMode) { r(shieldsRow()) }
            }
            div()
            if (Bookmarks.valid(pageUrl)) {
                r(sheetRow("@ic_open_app", L.t(R.string.s_open_in_another_app), null, { sheet?.dismiss(); openElsewhere(pageUrl) }))
                r(sheetRow("@ic_copy", L.t(R.string.s_copy_link), null, { copyLink(pageUrl) }))
                TabTools.titleAndLink(cur.title, pageUrl)?.let { tl -> r(sheetRow("@ic_copy", L.t(R.string.s_copy_title_link), null, { copyLink(tl) })) }
                TabTools.markdownLink(cur.title, pageUrl)?.let { ml -> r(sheetRow("@ic_copy", L.t(R.string.s_copy_markdown_link), null, { copyLink(ml) })) }
                TabTools.hostOf(pageUrl)?.let { h -> r(sheetRow("@ic_copy", L.t(R.string.s_copy_site_name), h, { copyLink(h) })) }
                if (LinkClean.hasTrackers(pageUrl)) r(sheetRow("@ic_copy", L.t(R.string.s_copy_clean_link), null, { copyLink(LinkClean.clean(pageUrl)) }))
                r(sheetRow("@ic_share", L.t(R.string.s_show_qr), null, { sheet?.dismiss(); showQr(pageUrl) }))
                if (!privateMode) {
                    val later = Bookmarks.decode(prefs.getString("readlater", null))
                    val inList = Bookmarks.has(later, pageUrl)
                    r(sheetRow("@ic_bookmark", L.t(if (inList) R.string.s_remove_read_later else R.string.s_read_later), null, {
                        val l0 = Bookmarks.decode(prefs.getString("readlater", null))
                        val bmOk = BookmarkStore.put(prefs, "readlater", if (inList) Bookmarks.remove(l0, pageUrl) else Bookmarks.add(l0, Bookmarks.Entry(cur.title, pageUrl)))
                        if (!inList && bmOk) Toast.makeText(this, L.t(R.string.s_read_later_saved), Toast.LENGTH_SHORT).show() }))
                }
                if (!privateMode) r(sheetRow("@ic_plus", L.t(R.string.s_add_to_home), L.t(R.string.s_add_to_home_sub), { sheet?.dismiss(); addToHome(pageUrl, cur.title) }))
                if (Reminders.offered(cur.priv, cur.url)) r(sheetRow("@ic_history", L.t(R.string.s_remind_row), L.t(R.string.s_remind_row_sub), { sheet?.dismiss(); remindPage(cur) }))
            }
            div()
            if (!privateMode) r(sheetRow("@ic_download", L.t(R.string.s_bk_row), L.t(R.string.s_bk_row_sub), { sheet?.dismiss(); showBackupSheet() }))
            if (!privateMode) {
                div()
                r(sheetRow("@ic_delete", L.t(R.string.s_clear_browsing_history), L.t(R.string.s_history_and_start_page_shortcuts), { sheet?.dismiss(); confirmClearHistory() }, danger = true))
            }
        }
    }


    /** Saved sessions: tap a row to open its pages in new tabs (after a confirm), the cross deletes the session. Pages already open are opened again, nothing is closed. */
    private fun showSessions() {
        openSheet(false) { card ->
            val dark = Theme.dark(this); val ink = if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()
            card.addView(sheetText(L.t(R.string.s_saved_sessions), 20f, ink, true))
            TabSessions.decode(prefs.getString("sessions", null)).forEach { s ->
                val x = android.widget.ImageView(this).apply { setImageResource(R.drawable.ic_close); setColorFilter(ink); setPadding(px(10), px(10), px(10), px(10)); contentDescription = L.t(R.string.s_delete); isClickable = true; isFocusable = true
                    setOnClickListener { if (BackupGuard.blocked(prefs)) { Toast.makeText(this@MainActivity, L.t(R.string.s_bk_pending), Toast.LENGTH_LONG).show(); return@setOnClickListener }; prefs.edit().putString("sessions", TabSessions.encode(TabSessions.remove(TabSessions.decode(prefs.getString("sessions", null)), s.name))).apply(); sheet?.dismiss(); if (TabSessions.decode(prefs.getString("sessions", null)).isNotEmpty()) showSessions() } }
                card.addView(sheetRow("@ic_plus", s.name, L.f(R.string.sf_session_pages, s.urls.size), {
                    android.app.AlertDialog.Builder(this).setMessage(L.f(R.string.sf_open_all_q, s.urls.take(20).size)).setPositiveButton(L.t(R.string.s_open)) { _, _ -> sheet?.dismiss(); s.urls.take(20).forEach { newTab(false, it) } }
                        .setNegativeButton(L.t(R.string.s_cancel), null).show() }, x))
            }
        }
    }

    private fun currentBackupLists() = BackupFile.Lists(Notes.load(this).notes, Bookmarks.decode(prefs.getString("readlater", null)), BlockSites.decode(prefs.getString("blocked_sites", null)), CustomBangs.load(prefs), TabSessions.decode(prefs.getString("sessions", null)))
    internal fun backupText(): String = BackupFile.build(currentBackupLists(), System.currentTimeMillis())
    /** Backup and restore: five of the user's own lists in one plain file. Normal side only; every step is an explicit tap. */
    internal fun showBackupSheet() {
        openSheet(false) { card ->
            val dark = Theme.dark(this); val ink = if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()
            card.addView(sheetText(L.t(R.string.s_bk_title), 20f, ink, true))
            card.addView(sheetText(L.t(R.string.s_bk_what), 13f, ink, false).apply { maxLines = 8; ellipsize = null; setPadding(0, 0, 0, px(8)) })
            card.addView(sheetRow("@ic_download", L.t(R.string.s_bk_save_row), null, { sheet?.dismiss(); confirmBackupSave() }))
            card.addView(sheetRow("@ic_plus", L.t(R.string.s_bk_restore_row), L.t(R.string.s_bk_restore_sub), { sheet?.dismiss(); try { bkImport.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) } catch (e: Exception) { Toast.makeText(this, L.t(R.string.s_bk_file_failed), Toast.LENGTH_SHORT).show() } }, subLines = 4))
            if (prefs.getString("restore_undo", null) != null) card.addView(sheetRow("@ic_return", L.t(R.string.s_bk_undo_row), L.t(R.string.s_bk_undo_sub), { sheet?.dismiss(); confirmUndoRestore() }, subLines = 4))
        }
    }
    internal fun confirmBackupSave() {
        val l = currentBackupLists()
        if (l.notes.isEmpty() && l.later.isEmpty() && l.blocked.isEmpty() && l.bangs.isEmpty() && l.sessions.isEmpty()) { Toast.makeText(this, L.t(R.string.s_bk_nothing), Toast.LENGTH_SHORT).show(); return }
        android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_bk_save_row)).setMessage(L.f(R.string.sf_bk_warn, l.notes.size, l.later.size, l.blocked.size, l.bangs.size, l.sessions.size))
            .setPositiveButton(L.t(R.string.s_bk_choose_place)) { _, _ ->
                val name = "tiwari-backup-" + java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date()) + ".json"
                try { bkExport.launch(name) } catch (e: Exception) { Toast.makeText(this, L.t(R.string.s_bk_file_failed), Toast.LENGTH_SHORT).show() } }
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
    }
    /** A chosen file: read strictly, then show exactly what would be added. Nothing changes until Add is tapped. */
    internal fun onBackupText(text: String, tooBig: Boolean = false) {
        when (val r = if (tooBig) BackupFile.Parsed.Refused(BackupFile.Reason.TOO_BIG) else BackupFile.parse(text)) {
            is BackupFile.Parsed.Refused -> Toast.makeText(this, L.t(when (r.reason) { BackupFile.Reason.TOO_BIG -> R.string.s_bk_toobig; BackupFile.Reason.NOT_A_BACKUP -> R.string.s_bk_notbackup; BackupFile.Reason.NEWER_VERSION -> R.string.s_bk_newer; BackupFile.Reason.TOO_MANY -> R.string.s_bk_toomany; else -> R.string.s_bk_damaged }), Toast.LENGTH_LONG).show()
            is BackupFile.Parsed.Ok -> {
                val p = BackupFile.plan(r.lists, currentBackupLists())
                if (p.over != null) { Toast.makeText(this, L.t(R.string.s_bk_over), Toast.LENGTH_LONG).show(); return }
                if (p.total() == 0) { Toast.makeText(this, L.t(R.string.s_bk_none_new), Toast.LENGTH_LONG).show(); return }
                android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_bk_restore_row)).setMessage(L.f(R.string.sf_bk_add_q, p.notes.size, p.later.size, p.blocked.size, p.bangs.size, p.sessions.size, p.skipped) + bkBehaviour(p))
                    .setPositiveButton(L.t(R.string.s_bk_add)) { _, _ -> applyBackup(r.lists) }.setNegativeButton(L.t(R.string.s_cancel), null).show()
            }
        }
    }
    /** The parts of a restore that change how browsing works, named in the dialog: blocked sites will stop opening and shortcut words will start working. */
    private fun bkBehaviour(p: BackupFile.Plan): String {
        val sb = StringBuilder()
        if (p.blocked.isNotEmpty()) sb.append("\n\n").append(L.t(R.string.s_bk_blocked_head)).append("\n").append(p.blocked.joinToString("\n"))
        if (p.bangs.isNotEmpty()) sb.append("\n\n").append(L.t(R.string.s_bk_bangs_head)).append("\n").append(p.bangs.joinToString("\n") { "!" + it.key + "  " + it.name + "  " + it.template })
        return sb.toString()
    }
    private val bkKeys get() = listOf("notes", "readlater", "blocked_sites", CustomBangs.PREF, "sessions", "restore_undo")
    /** True when a failed restore could not be fully put back right away; the journal then stays and the next start finishes it. */
    internal var bkRollbackPending = false
    /** Writes all five lists as one step: if anything is refused or fails, every list is put back exactly as it was and false is returned. */
    /** Test hook only: runs after the notes were written, to prove a later failure puts everything back. */
    internal var bkAfterNotes: (() -> Boolean)? = null
    private fun writeLists(t: BackupFile.Lists, undoRecord: String?): Boolean {
        bkRollbackPending = false
        // A journal that is still here belongs to an earlier cut-off restore. Put that right first; if that cannot be done, write nothing and keep it untouched.
        if (prefs.getString("restore_journal", null) != null) { if (!recoverRestoreJournal()) { bkRollbackPending = true; return false }; Toast.makeText(this, L.t(R.string.s_bk_recovered), Toast.LENGTH_LONG).show() }
        if (Notes.load(this).unreadable > 0 || Bookmarks.unreadableCount(prefs.getString("readlater", null)) > 0 || CustomBangs.decode(prefs.getString(CustomBangs.PREF, null)).unreadable) return false
        val raw = bkKeys.associateWith { prefs.getString(it, null) }
        // Journal first: the old text of every list is kept until the last write is done, so a crash or kill in the middle is put right at the next start.
        val j = org.json.JSONObject(); raw.forEach { (k, v) -> j.put(k, v ?: org.json.JSONObject.NULL) }
        if (!prefs.edit().putString("restore_journal", j.toString()).commit()) { if (!prefs.edit().remove("restore_journal").commit()) showJournalDialog(); return false }
        bkWriting = true; BackupGuard.writing = true
        try {
        val ok = try { Notes.save(this, t.notes) && (bkAfterNotes?.invoke() ?: true) && BookmarkStore.put(prefs, "readlater", t.later) &&
            prefs.edit().putString("blocked_sites", BlockSites.encode(t.blocked)).commit() && CustomBangs.put(prefs, t.bangs) &&
            prefs.edit().putString("sessions", TabSessions.encode(t.sessions)).commit() &&
            prefs.edit().apply { if (undoRecord == null) remove("restore_undo") else putString("restore_undo", undoRecord) }.commit() } catch (e: Exception) { false }
        if (!ok) { if (!putBackJournal(raw)) { bkRollbackPending = true; showJournalDialog(); return false } }
        if (!prefs.edit().remove("restore_journal").commit()) { bkRollbackPending = true; showJournalDialog() }
        return ok
        } finally { bkWriting = false; BackupGuard.writing = false }
    }
    private var bkWriting = false
    private var journalDialog: android.app.AlertDialog? = null
    /** A journal that could not be applied blocks the screen with one question until it is settled, so no ordinary edit can happen while it waits: Try again, or keep the lists as they are now (explicit, drops the saved copy). */
    internal fun showJournalDialog() {
        if (prefs.getString("restore_journal", null) == null) return
        if (journalDialog?.isShowing == true) return
        journalDialog = android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_bk_stuck_title)).setMessage(L.t(R.string.s_bk_stuck_msg)).setCancelable(false)
            .setPositiveButton(L.t(R.string.s_bk_stuck_retry)) { _, _ -> if (recoverRestoreJournal()) { Toast.makeText(this, L.t(R.string.s_bk_recovered), Toast.LENGTH_LONG).show() } else showJournalDialog() }
            .setNegativeButton(L.t(R.string.s_bk_stuck_keep)) { _, _ -> if (!prefs.edit().remove("restore_journal").commit()) showJournalDialog() }.show()
    }
    private fun putBackJournal(raw: Map<String, String?>): Boolean { val e = prefs.edit(); raw.forEach { (k, v) -> if (v == null) e.remove(k) else e.putString(k, v) }; return e.commit() }
    /** At start: if a restore or undo was cut off (crash, kill), the lists are put back exactly as they were before it began. Returns true when that happened. */
    internal fun recoverRestoreJournal(): Boolean {
        val txt = prefs.getString("restore_journal", null) ?: return false
        val raw = try { val j = org.json.JSONObject(txt); bkKeys.associateWith { if (j.isNull(it)) null else j.getString(it) } } catch (e: Exception) { return false }
        bkWriting = true
        try { if (!putBackJournal(raw)) { showJournalDialog(); return false }
            if (!prefs.edit().remove("restore_journal").commit()) { showJournalDialog(); return false } } finally { bkWriting = false }
        return true
    }
    /** Adds what is missing. The plan is worked out again against the lists as they are now. Nothing is deleted or replaced; all five lists are written together or not at all, and what was added is remembered so "Undo last restore" can take exactly that back. */
    internal fun applyBackup(file: BackupFile.Lists) {
        val now = currentBackupLists(); val p = BackupFile.plan(file, now)
        if (p.over != null) { Toast.makeText(this, L.t(R.string.s_bk_over), Toast.LENGTH_LONG).show(); return }
        if (Notes.load(this).unreadable > 0 || Bookmarks.unreadableCount(prefs.getString("readlater", null)) > 0 || CustomBangs.decode(prefs.getString(CustomBangs.PREF, null)).unreadable) { Toast.makeText(this, L.t(R.string.s_bk_unreadable), Toast.LENGTH_LONG).show(); return }
        val rec = BackupFile.build(BackupFile.addedRecord(p, null), System.currentTimeMillis())
        if (rec.length > BackupFile.MAX_BYTES) { Toast.makeText(this, L.t(R.string.s_bk_over), Toast.LENGTH_LONG).show(); return }
        if (!writeLists(BackupFile.applied(now, p), rec)) { Toast.makeText(this, L.t(if (bkRollbackPending) R.string.s_bk_rollback_pending else R.string.s_bk_failed_nochange), Toast.LENGTH_LONG).show(); return }
        Toast.makeText(this, L.f(R.string.sf_bk_done, p.total()), Toast.LENGTH_LONG).show()
    }
    internal fun confirmUndoRestore() {
        val rec = (BackupFile.parse(prefs.getString("restore_undo", null) ?: "") as? BackupFile.Parsed.Ok)?.lists
        if (rec == null || BackupFile.recordSize(rec) == 0) { Toast.makeText(this, L.t(R.string.s_bk_undo_none), Toast.LENGTH_SHORT).show(); return }
        android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_bk_undo_row)).setMessage(L.f(R.string.sf_bk_undo_q, rec.notes.size, rec.later.size, rec.blocked.size, rec.bangs.size, rec.sessions.size))
            .setPositiveButton(L.t(R.string.s_bk_undo_do)) { _, _ ->
                val left = BackupFile.withoutRecord(currentBackupLists(), rec)
                if (!writeLists(left, null)) { Toast.makeText(this, L.t(if (bkRollbackPending) R.string.s_bk_rollback_pending else R.string.s_bk_failed_nochange), Toast.LENGTH_LONG).show(); return@setPositiveButton }
                Toast.makeText(this, L.t(R.string.s_bk_undone), Toast.LENGTH_LONG).show() }
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
    }
    private fun remindTime(t: Long) = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(t))
    /** Asks when, then keeps the page address and time on this phone and sets one inexact alarm. Normal tabs only; nothing is saved until a time is tapped. */
    internal fun remindPage(t: Tab) {
        if (!Reminders.offered(t.priv, t.url)) return
        val url = t.url; val title = t.title; val now = System.currentTimeMillis(); val cs = Reminders.choices(now)
        val labs = cs.map { c -> L.t(when (c.code) { 0 -> R.string.s_remind_1h; 1 -> R.string.s_remind_3h; else -> R.string.s_remind_tomorrow }) + "  \u00b7  " + remindTime(c.due) }
        android.app.AlertDialog.Builder(this).setCustomTitle(android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(px(24), px(20), px(24), px(8)); val ink = if (Theme.dark(this@MainActivity)) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()
            addView(android.widget.TextView(this@MainActivity).apply { text = L.t(R.string.s_remind_pick); textSize = 20f; setTextColor(ink); setTypeface(typeface, android.graphics.Typeface.BOLD) })
            addView(android.widget.TextView(this@MainActivity).apply { text = Reminders.host(url); textSize = 15f; setTextColor(ink) })
            addView(android.widget.TextView(this@MainActivity).apply { text = L.t(R.string.s_remind_pick_note); textSize = 13f; setTextColor(ink); setPadding(0, px(8), 0, 0) }) }).setItems(labs.toTypedArray()) { _, w ->
            if (cur !== t || t.url != url) { Toast.makeText(this, L.t(R.string.s_ocr_page_changed_act), Toast.LENGTH_SHORT).show(); return@setItems }
            when (val r = Reminders.put(Reminders.load(this), url, title, cs[w].due)) {
                is Reminders.Put.Full -> Toast.makeText(this, L.t(R.string.s_remind_full), Toast.LENGTH_LONG).show()
                is Reminders.Put.NotPage -> { }
                is Reminders.Put.Ok -> {
                    if (!Reminders.save(this, r.list)) { Toast.makeText(this, L.t(R.string.s_remind_save_failed), Toast.LENGTH_LONG).show(); return@setItems }
                    val armed = Reminders.arm(this, r.item)
                    Toast.makeText(this, if (armed) L.f(R.string.sf_remind_set, remindTime(r.item.due)) else L.t(R.string.s_remind_alarm_failed), Toast.LENGTH_LONG).show()
                    if (armed && !getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()) Toast.makeText(this, L.t(R.string.s_remind_notifs_off), Toast.LENGTH_LONG).show()
                }
            } }.setNegativeButton(L.t(R.string.s_cancel), null).show()
    }
    /** Reminders on this phone, soonest first. Tap opens the page in this tab; the cross cancels it. */
    internal fun showReminders() {
        openSheet(false) { card ->
            val dark = Theme.dark(this); val ink = if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt(); val now = System.currentTimeMillis()
            card.addView(sheetText(L.f(R.string.sf_reminders_n, Reminders.load(this).size), 20f, ink, true))
            card.addView(sheetText(L.t(R.string.s_remind_note), 13f, ink, false).apply { maxLines = 8; ellipsize = null; setPadding(0, 0, 0, px(8)) })
            Reminders.load(this).forEach { e ->
                val x = android.widget.ImageView(this).apply { setImageResource(R.drawable.ic_close); setColorFilter(ink); setPadding(px(10), px(10), px(10), px(10)); contentDescription = L.t(R.string.s_delete); isClickable = true; isFocusable = true
                    setOnClickListener { Reminders.disarm(this@MainActivity, e.id); Reminders.save(this@MainActivity, Reminders.remove(Reminders.load(this@MainActivity), e.id)); sheet?.dismiss(); if (Reminders.load(this@MainActivity).isNotEmpty()) showReminders() } }
                card.addView(sheetRow("@ic_history", e.title.ifBlank { e.url }, L.f(if (e.due <= now) R.string.sf_remind_due else R.string.sf_remind_at, remindTime(e.due)) + "\n" + e.url, { sheet?.dismiss(); session.loadUri(e.url) }, x))
            }
        }
    }

    /** Pages saved with "Save for later" (normal tabs only, on this phone). Tapping a row opens it in this tab and keeps it in the list; the cross removes it. */
    private fun showReadLater() {
        openSheet(false) { card ->
            val dark = Theme.dark(this); val ink = if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()
            card.addView(sheetText(L.f(R.string.sf_read_later_n, Bookmarks.decode(prefs.getString("readlater", null)).size), 20f, ink, true))
            if (Bookmarks.decode(prefs.getString("readlater", null)).size > 1) card.addView(sheetRow("@ic_history", L.f(R.string.sf_sort_by, L.t(when (prefs.getInt("rl_sort", 0)) { 1 -> R.string.s_sort_oldest; 2 -> R.string.s_sort_az; 3 -> R.string.s_sort_site; else -> R.string.s_sort_newest })), null, {
                prefs.edit().putInt("rl_sort", (prefs.getInt("rl_sort", 0) + 1) % 4).apply(); sheet?.dismiss(); showReadLater() }))
            Bookmarks.sorted(Bookmarks.decode(prefs.getString("readlater", null)), prefs.getInt("rl_sort", 0)).forEach { e ->
                val x = android.widget.ImageView(this).apply { setImageResource(R.drawable.ic_close); setColorFilter(ink); setPadding(px(10), px(10), px(10), px(10)); contentDescription = L.t(R.string.s_delete); isClickable = true; isFocusable = true
                    setOnClickListener { val bmOk = BookmarkStore.put(prefs, "readlater", Bookmarks.remove(Bookmarks.decode(prefs.getString("readlater", null)), e.url)); sheet?.dismiss(); if (Bookmarks.decode(prefs.getString("readlater", null)).isNotEmpty()) showReadLater() } }
                card.addView(sheetRow("@ic_history", e.title.ifBlank { e.url }, e.url, { sheet?.dismiss(); session.loadUri(e.url) }, x).also { v -> v.setOnLongClickListener {
                    val labs = listOf(L.t(R.string.s_open_in_new_tab), L.t(R.string.s_copy_link), L.t(R.string.s_move_to_bookmarks))
                    android.app.AlertDialog.Builder(this).setTitle(e.title.ifBlank { e.url }).setItems(labs.toTypedArray()) { _, w ->
                        when (w) {
                            0 -> { sheet?.dismiss(); newTab(false, e.url) }
                            1 -> copyLink(e.url)
                            2 -> { val (b, l) = TabTools.readLaterToBookmarks(Bookmarks.decode(prefs.getString("bookmarks", null)), Bookmarks.decode(prefs.getString("readlater", null)), e.url)
                                val bmOk = BookmarkStore.put(prefs, "bookmarks", b) && BookmarkStore.put(prefs, "readlater", l); sheet?.dismiss(); if (bmOk) Toast.makeText(this, L.t(R.string.s_bookmark_saved), Toast.LENGTH_SHORT).show() }
                        } }.show(); true } })
            }
            if (TabTools.openAllUrls(Bookmarks.decode(prefs.getString("readlater", null)).map { it.url }, 10).size > 1) card.addView(sheetRow("@ic_plus", L.t(R.string.s_open_all_bookmarks), null, {
                val urls = TabTools.openAllUrls(Bookmarks.decode(prefs.getString("readlater", null)).map { it.url }, 10)
                android.app.AlertDialog.Builder(this).setMessage(L.f(R.string.sf_open_all_rl_q, urls.size))
                    .setPositiveButton(L.t(R.string.s_open)) { _, _ -> sheet?.dismiss(); urls.forEach { newTab(false, it) } }
                    .setNegativeButton(L.t(R.string.s_cancel), null).show() }))
            if (Bookmarks.decode(prefs.getString("readlater", null)).isNotEmpty()) card.addView(sheetRow("@ic_share", L.t(R.string.s_copy_all_links), null, {
                val ls = TabTools.linksOnly(Bookmarks.decode(prefs.getString("readlater", null))); if (ls.isNotEmpty()) copyLinks(ls) }))
            run { val all = Bookmarks.decode(prefs.getString("readlater", null)); val dup = all.size - TabTools.withoutRepeats(all).size
                if (dup > 0) card.addView(sheetRow("@ic_delete", L.t(R.string.s_remove_dup_rl), null, {
                    android.app.AlertDialog.Builder(this).setMessage(L.f(R.string.sf_remove_dup_rl_q, dup))
                        .setPositiveButton(L.t(R.string.s_delete)) { _, _ -> val bmOk = BookmarkStore.put(prefs, "readlater", TabTools.withoutRepeats(Bookmarks.decode(prefs.getString("readlater", null)))); sheet?.dismiss() }
                        .setNegativeButton(L.t(R.string.s_cancel), null).show() }, danger = true)) }
            card.addView(sheetRow("@ic_delete", L.t(R.string.s_clear_read_later), null, {
                android.app.AlertDialog.Builder(this).setMessage(L.t(R.string.s_clear_read_later_q))
                    .setPositiveButton(L.t(R.string.s_delete)) { _, _ -> if (BackupGuard.blocked(prefs)) Toast.makeText(this, L.t(R.string.s_bk_pending), Toast.LENGTH_LONG).show() else { prefs.edit().remove("readlater").apply(); sheet?.dismiss() } }
                    .setNegativeButton(L.t(R.string.s_cancel), null).show() }, danger = true))
        }
    }


    /** The page address as a QR code on screen, for another phone's camera. Made on this phone; the address is not sent anywhere. */
    private fun showQr(url: String) {
        val v = SheetViews.qrView(this, privateMode, url)
        if (v == null) { Toast.makeText(this, L.t(R.string.s_qr_too_long), Toast.LENGTH_SHORT).show(); return }
        openSheet(false) { card -> card.addView(v) }
    }

    /** The tabs closed in this session (newest first, up to 10), each reopened on its own. Memory only, cleared with history. */
    private fun showRecentlyClosed() {
        openSheet(false) { card ->
            val dark = Theme.dark(this); val ink = if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()
            card.addView(sheetText(L.t(R.string.s_recent_closed), 20f, ink, true))
            card.addView(sheetRow("@ic_return", L.f(R.string.sf_reopen_all, closedTabs.size), null, { sheet?.dismiss(); val all = closedTabs; closedTabs = emptyList(); all.reversed().forEach { newTab(false, it.url) } }))
            card.addView(sheetRow("@ic_delete", L.t(R.string.s_clear_closed_list), null, { sheet?.dismiss(); closedTabs = emptyList() }, danger = true))
            closedTabs.forEachIndexed { i, e ->
                card.addView(sheetRow("@ic_history", e.title.ifBlank { e.url }, e.url, {
                    sheet?.dismiss(); val cur0 = closedTabs; if (i < cur0.size && cur0[i].url == e.url) { closedTabs = ClosedTabs.removeAt(cur0, i); newTab(false, e.url) } }))
            }
        }
    }

    private fun toggleBookmark(url: String, title: String) {
        val l = Bookmarks.decode(prefs.getString("bookmarks", null))
        val saved = Bookmarks.has(l, url)
        val places = l.count { it.url == url }
        if (saved && places > 1) {   // saved in several folders: never silently remove them all
            android.app.AlertDialog.Builder(this).setMessage(L.f(R.string.sf_bm_remove_all_q, places))
                .setPositiveButton(L.t(R.string.s_delete)) { _, _ -> val ok = BookmarkStore.put(prefs, "bookmarks", Bookmarks.remove(Bookmarks.decode(prefs.getString("bookmarks", null)), url)); if (ok) Toast.makeText(this, L.t(R.string.s_bookmark_removed), Toast.LENGTH_SHORT).show() }
                .setNegativeButton(L.t(R.string.s_cancel), null).show(); return
        }
        val bmOk = BookmarkStore.put(prefs, "bookmarks", if (saved) Bookmarks.remove(l, url) else Bookmarks.add(l, Bookmarks.Entry(title, url)))
        if (bmOk) Toast.makeText(this, L.t(if (saved) R.string.s_bookmark_removed else R.string.s_bookmark_saved), Toast.LENGTH_SHORT).show()
    }

    /** Paste links from the clipboard into the bookmarks: runs only from a tap, shows a confirm dialog first, never partial. */
    internal fun pasteBookmarkLinks() {
                val clip = (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).primaryClip
                val txt = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(this).toString() else ""
                val cur0 = Bookmarks.decode(prefs.getString("bookmarks", null))
                val add = if (txt.length > 1_000_000) null else TabTools.parseLinks(txt, Bookmarks.MAX + 1).let { f -> if (f.size > Bookmarks.MAX) null else TabTools.importable(cur0, f, Int.MAX_VALUE) }
                if (add == null) Toast.makeText(this, L.t(R.string.s_bm_import_toobig), Toast.LENGTH_LONG).show()   // too much text: refused, nothing imported
                else if (add.isEmpty()) Toast.makeText(this, L.t(R.string.s_no_new_links), Toast.LENGTH_SHORT).show()
                else if (cur0.size + add.size > Bookmarks.MAX) Toast.makeText(this, L.f(R.string.sf_bm_import_over, add.size, (Bookmarks.MAX - cur0.size).coerceAtLeast(0)), Toast.LENGTH_LONG).show()   // never a partial import
                else android.app.AlertDialog.Builder(this).setMessage(L.f(R.string.sf_add_links_q, add.size))
                    .setPositiveButton(L.t(R.string.s_save)) { _, _ ->
                        val now = Bookmarks.decode(prefs.getString("bookmarks", null)); val again = TabTools.importable(now, add, Int.MAX_VALUE)
                        val bmOk = if (now.size + again.size > Bookmarks.MAX) { Toast.makeText(this, L.f(R.string.sf_bm_import_over, again.size, (Bookmarks.MAX - now.size).coerceAtLeast(0)), Toast.LENGTH_LONG).show(); false } else BookmarkStore.put(prefs, "bookmarks", again + now)
                        if (bmOk) Toast.makeText(this, L.f(R.string.sf_links_added, again.size), Toast.LENGTH_SHORT).show(); InternalDocs.redraw?.invoke() }
                    .setNegativeButton(L.t(R.string.s_cancel), null).show()     }
    private fun showBookmarks() {
        openSheet(false) { card ->
            val all = Bookmarks.decode(prefs.getString("bookmarks", null))
            val dark = Theme.dark(this); val ink = if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()
            card.addView(sheetText(L.t(R.string.s_bookmarks), 20f, ink, true))
            fun pasteRow() = sheetRow("@ic_copy", L.t(R.string.s_paste_links), null, {
                val clip = (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).primaryClip
                val txt = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(this).toString() else ""
                val cur0 = Bookmarks.decode(prefs.getString("bookmarks", null))
                val add = if (txt.length > 1_000_000) null else TabTools.parseLinks(txt, Bookmarks.MAX + 1).let { f -> if (f.size > Bookmarks.MAX) null else TabTools.importable(cur0, f, Int.MAX_VALUE) }
                if (add == null) Toast.makeText(this, L.t(R.string.s_bm_import_toobig), Toast.LENGTH_LONG).show()   // too much text: refused, nothing imported
                else if (add.isEmpty()) Toast.makeText(this, L.t(R.string.s_no_new_links), Toast.LENGTH_SHORT).show()
                else if (cur0.size + add.size > Bookmarks.MAX) Toast.makeText(this, L.f(R.string.sf_bm_import_over, add.size, (Bookmarks.MAX - cur0.size).coerceAtLeast(0)), Toast.LENGTH_LONG).show()   // never a partial import
                else android.app.AlertDialog.Builder(this).setMessage(L.f(R.string.sf_add_links_q, add.size))
                    .setPositiveButton(L.t(R.string.s_save)) { _, _ ->
                        val now = Bookmarks.decode(prefs.getString("bookmarks", null)); val again = TabTools.importable(now, add, Int.MAX_VALUE)
                        val bmOk = if (now.size + again.size > Bookmarks.MAX) { Toast.makeText(this, L.f(R.string.sf_bm_import_over, again.size, (Bookmarks.MAX - now.size).coerceAtLeast(0)), Toast.LENGTH_LONG).show(); false } else BookmarkStore.put(prefs, "bookmarks", again + now)
                        if (bmOk) Toast.makeText(this, L.f(R.string.sf_links_added, again.size), Toast.LENGTH_SHORT).show(); sheet?.dismiss(); showBookmarks() }
                    .setNegativeButton(L.t(R.string.s_cancel), null).show() })
            fun importFileRow() = sheetRow("@ic_plus", L.t(R.string.s_bm_import_file), null, { sheet?.dismiss(); try { bmImport.launch(arrayOf("text/html", "text/plain", "*/*")) } catch (e: Exception) { Toast.makeText(this, L.t(R.string.s_bm_file_failed), Toast.LENGTH_SHORT).show() } })
            if (all.isEmpty()) { card.addView(sheetText(L.t(R.string.s_no_bookmarks_yet), 14f, if (dark) 0xFFB4B6C4.toInt() else 0xFF6B7280.toInt())); card.addView(pasteRow()); card.addView(importFileRow()); return@openSheet }
            card.addView(sheetRow("@ic_share", L.t(R.string.s_share_bookmarks), null, { shareText(TabTools.bookmarksText(Bookmarks.decode(prefs.getString("bookmarks", null)))) }))
            card.addView(sheetRow("@ic_share", L.t(R.string.s_copy_all_links), null, {
                val ls = TabTools.linksOnly(Bookmarks.decode(prefs.getString("bookmarks", null)))
                (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("links", ls.joinToString("\n")))
                Toast.makeText(this, L.f(R.string.sf_links_copied, ls.size), Toast.LENGTH_SHORT).show() }))
            card.addView(pasteRow())
            card.addView(importFileRow())
            card.addView(sheetRow("@ic_share", L.t(R.string.s_bm_export_file), null, { sheet?.dismiss(); try { bmExport.launch("tiwari-bookmarks.html") } catch (e: Exception) { Toast.makeText(this, L.t(R.string.s_bm_file_failed), Toast.LENGTH_SHORT).show() } }))
            card.addView(sheetRow("@ic_plus", L.t(R.string.s_open_all_bookmarks), null, {
                val urls = TabTools.openAllUrls(Bookmarks.decode(prefs.getString("bookmarks", null)).map { it.url }, 10)
                android.app.AlertDialog.Builder(this).setMessage(L.f(R.string.sf_open_all_q, urls.size))
                    .setPositiveButton(L.t(R.string.s_open)) { _, _ -> urls.forEach { newTab(false, it) } }
                    .setNegativeButton(L.t(R.string.s_cancel), null).show() }))
            run { val all = Bookmarks.decode(prefs.getString("bookmarks", null)); val dup = all.size - TabTools.withoutRepeatsIn(all).size
                if (dup > 0) card.addView(sheetRow("@ic_delete", L.t(R.string.s_remove_dup_bm), null, {
                    android.app.AlertDialog.Builder(this).setMessage(L.f(R.string.sf_remove_dup_bm_q, dup))
                        .setPositiveButton(L.t(R.string.s_delete)) { _, _ -> val bmOk = BookmarkStore.put(prefs, "bookmarks", TabTools.withoutRepeatsIn(Bookmarks.decode(prefs.getString("bookmarks", null)))); sheet?.dismiss() }
                        .setNegativeButton(L.t(R.string.s_cancel), null).show() }, danger = true)) }
            val q = android.widget.EditText(this).apply { setSingleLine(); hint = L.t(R.string.s_search_bookmarks); setTextColor(ink) }
            fun sortLabel() = L.f(R.string.sf_sort_by, L.t(when (prefs.getInt("bm_sort", 0)) { 1 -> R.string.s_sort_oldest; 2 -> R.string.s_sort_az; 3 -> R.string.s_sort_site; else -> R.string.s_sort_newest }))
            val sortRow = android.widget.TextView(this).apply { text = sortLabel(); textSize = 13f; setTextColor(Look.accent(this@MainActivity, dark)); setPadding(px(8), px(8), px(8), px(4)); contentDescription = L.t(R.string.s_sort_bookmarks) }
            val list = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL }
            val sv = android.widget.ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(list) }
            var curFolder: String? = null
            fun folderMenu(path: String, after: () -> Unit) {
                val labs = arrayOf(L.t(R.string.s_bm_rename_folder), L.t(R.string.s_bm_remove_folder_only))
                android.app.AlertDialog.Builder(this).setTitle(path).setItems(labs) { _, w ->
                    if (w == 0) {
                        val et = EditText(this).apply { setText(path); setSingleLine(); filters = arrayOf(android.text.InputFilter.LengthFilter(Bookmarks.MAX_FOLDER)); setSelectAllOnFocus(true); hint = L.t(R.string.s_bm_folder_hint) }
                        android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_bm_rename_folder)).setView(et).setPositiveButton(L.t(R.string.s_save)) { _, _ ->
                            val nl = Bookmarks.renameFolder(Bookmarks.decode(prefs.getString("bookmarks", null)), path, et.text.toString())
                            if (nl == null && Bookmarks.cleanFolder(et.text.toString()).isNotEmpty()) Toast.makeText(this, L.t(R.string.s_bm_move_exists), Toast.LENGTH_LONG).show()
                            else if (nl != null && BookmarkStore.put(prefs, "bookmarks", nl)) { if (curFolder != null && (curFolder == path || curFolder!!.startsWith("$path / "))) curFolder = null }
                            after() }.setNegativeButton(L.t(R.string.s_cancel), null).show()
                    } else android.app.AlertDialog.Builder(this).setMessage(L.f(R.string.sf_bm_folder_remove_q, path, Bookmarks.countIn(Bookmarks.decode(prefs.getString("bookmarks", null)), path)))
                        .setPositiveButton(L.t(R.string.s_bm_remove_folder_btn)) { _, _ ->
                            val rf = Bookmarks.removeFolderOnly(Bookmarks.decode(prefs.getString("bookmarks", null)), path)
                            if (rf == null) Toast.makeText(this, L.t(R.string.s_bm_move_exists), Toast.LENGTH_LONG).show()
                            else if (BookmarkStore.put(prefs, "bookmarks", rf) && curFolder != null && (curFolder == path || curFolder!!.startsWith("$path / "))) curFolder = null
                            after() }.setNegativeButton(L.t(R.string.s_cancel), null).show() }.show()
            }
            fun movePlacement(url: String, from: String, to: String): Boolean {
                val nl = Bookmarks.moveAt(Bookmarks.decode(prefs.getString("bookmarks", null)), url, from, to)
                if (nl == null) { Toast.makeText(this, L.t(R.string.s_bm_move_exists), Toast.LENGTH_LONG).show(); return false }
                if (!BookmarkStore.put(prefs, "bookmarks", nl)) return false
                val pins = Bookmarks.decodePins(prefs.getString("bm_pins", null)); val ok = Bookmarks.pinKey(Bookmarks.Entry("", url).withFolder(from)); val nk = Bookmarks.pinKey(Bookmarks.Entry("", url).withFolder(to))
                if (ok in pins && ok != nk) prefs.edit().putString("bm_pins", Bookmarks.encodePins(pins - ok + nk)).apply()   // the pin follows the bookmark
                return true
            }
            fun moveDialog(url: String, from: String, after: () -> Unit) {
                val cur = Bookmarks.decode(prefs.getString("bookmarks", null)); val fs = Bookmarks.allFolders(cur)
                val items = (listOf(L.t(R.string.s_bm_top_level)) + fs + listOf(L.t(R.string.s_bm_new_folder))).toTypedArray()
                android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_bm_move_folder)).setItems(items) { _, w ->
                    if (w == items.size - 1) {
                        val et = EditText(this).apply { setSingleLine(); filters = arrayOf(android.text.InputFilter.LengthFilter(Bookmarks.MAX_FOLDER)); hint = L.t(R.string.s_bm_folder_hint) }
                        android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_bm_new_folder)).setView(et).setPositiveButton(L.t(R.string.s_save)) { _, _ ->
                            val path = Bookmarks.cleanFolder(et.text.toString())
                            if (path.isNotEmpty()) movePlacement(url, from, path)
                            after() }.setNegativeButton(L.t(R.string.s_cancel), null).show()
                    } else { movePlacement(url, from, if (w == 0) "" else fs[w - 1]); after() } }.show()
            }
            fun fill() {
                list.removeAllViews()
                val pins = Bookmarks.decodePins(prefs.getString("bm_pins", null))
                val allNow = Bookmarks.decode(prefs.getString("bookmarks", null)); val searching = q.text.isNotBlank()
                val scope = if (searching) allNow else Bookmarks.directIn(allNow, curFolder)   // searching looks in every folder; otherwise the open folder shows its own bookmarks and its subfolders
                val shown = Bookmarks.pinnedFirst(Bookmarks.sorted(Bookmarks.filter(scope, q.text.toString()), prefs.getInt("bm_sort", 0)), pins)
                val kids = if (searching) emptyList() else Bookmarks.childFolders(allNow, curFolder)
                if (!searching && curFolder != null) list.addView(sheetRow("@ic_bookmark", "\u2039 " + L.t(R.string.s_bm_all), curFolder, { curFolder = curFolder!!.substringBeforeLast(" / ", "").ifEmpty { null }; fill() }))
                kids.forEach { (path, n) -> list.addView(sheetRow("@ic_bookmark", "\uD83D\uDCC1 " + path.substringAfterLast(" / "), L.f(R.string.sf_bm_n, n), { curFolder = path; fill() }).also { v -> v.setOnLongClickListener { folderMenu(path) { fill() }; true } }) }
                if (shown.isEmpty() && (searching || kids.isEmpty())) list.addView(sheetText(L.t(R.string.s_no_matches), 14f, if (dark) 0xFFB4B6C4.toInt() else 0xFF6B7280.toInt()))
                if (q.text.isNotBlank() && shown.isNotEmpty()) {
                    val urls = TabTools.openAllUrls(shown.map { it.url }, Int.MAX_VALUE)
                    list.addView(android.widget.LinearLayout(this).apply { gravity = android.view.Gravity.CENTER_VERTICAL; setPadding(px(8), px(4), px(8), px(4))
                        addView(android.widget.TextView(this@MainActivity).apply { text = L.f(R.string.sf_pages_found, shown.size); textSize = 13f; setTextColor(if (dark) 0xFFB4B6C4.toInt() else 0xFF6B7280.toInt()); layoutParams = android.widget.LinearLayout.LayoutParams(0, -2, 1f) })
                        addView(android.widget.TextView(this@MainActivity).apply { text = L.t(R.string.s_copy_these_links); textSize = 13f; setTextColor(Look.accent(this@MainActivity, dark)); setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(px(10), px(10), px(4), px(10))
                            setOnClickListener { copyLinks(urls) } })
                        addView(android.widget.TextView(this@MainActivity).apply { text = L.t(R.string.s_delete_these); textSize = 13f; setTextColor(0xFFE5484D.toInt()); setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(px(10), px(10), px(4), px(10))
                            setOnClickListener { android.app.AlertDialog.Builder(this@MainActivity).setMessage(L.f(R.string.sf_delete_these_q, shown.size))
                                .setPositiveButton(L.t(R.string.s_delete)) { _, _ -> val bmOk = BookmarkStore.put(prefs, "bookmarks", Bookmarks.removePlacements(Bookmarks.decode(prefs.getString("bookmarks", null)), shown.map { Bookmarks.key(it.url, it.folder) }.toSet())); fill() }
                                .setNegativeButton(L.t(R.string.s_cancel), null).show() } }) })
                }
                shown.forEach { e ->
                    val x = android.widget.TextView(this).apply { text = "\u2715"; textSize = 16f; setTextColor(ink); setPadding(px(14), px(10), px(14), px(10)); contentDescription = L.t(R.string.s_remove_bookmark)
                        setOnClickListener { val bmOk = BookmarkStore.put(prefs, "bookmarks", Bookmarks.removeAt(Bookmarks.decode(prefs.getString("bookmarks", null)), e.url, e.folder)); fill() } }
                    list.addView(sheetRow("@ic_history", (if (Bookmarks.pinKey(e) in pins) "\u2605 " else "") + e.title, e.url, { session.loadUri(e.url) }, x).also { v -> v.setOnLongClickListener {
                        val siteHost = TabTools.hostOf(e.url)
                        val labs = (listOf(L.t(R.string.s_open_in_new_tab), L.t(R.string.s_copy_link), L.t(R.string.s_rename_bookmark)) + (if (privateMode) emptyList() else listOf(L.t(R.string.s_share_link), L.t(R.string.s_open_in_private_tab))) + (siteHost?.let { listOf(L.f(R.string.sf_delete_site_bookmarks, it, Bookmarks.countHost(Bookmarks.decode(prefs.getString("bookmarks", null)), it))) } ?: emptyList()) + (siteHost?.let { h -> if (Bookmarks.countHost(Bookmarks.decode(prefs.getString("bookmarks", null)), h) > 1) listOf(L.f(R.string.sf_open_site_bm, h, Bookmarks.countHost(Bookmarks.decode(prefs.getString("bookmarks", null)), h))) else emptyList() } ?: emptyList())) + listOf(L.t(if (e.url in pins) R.string.s_unpin_bookmark else R.string.s_pin_bookmark), L.t(R.string.s_edit_address), L.t(R.string.s_bm_move_folder))
android.app.AlertDialog.Builder(this).setTitle(e.title.ifBlank { e.url })
                            .setItems(labs.toTypedArray()) { _, w ->
                                if (w == labs.size - 1) {
                                    moveDialog(e.url, e.folder) { fill() }
                                } else if (w == labs.size - 3) {
                                    val p = Bookmarks.decodePins(prefs.getString("bm_pins", null)); prefs.edit().putString("bm_pins", Bookmarks.encodePins(if (Bookmarks.pinKey(e) in p) p - Bookmarks.pinKey(e) else p + Bookmarks.pinKey(e))).apply(); fill()
                                } else if (w == labs.size - 2) {
                                    val et = EditText(this).apply { setText(e.url); setSingleLine(); setSelectAllOnFocus(true) }
                                    android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_edit_address)).setView(et)
                                        .setPositiveButton(L.t(R.string.s_save)) { _, _ ->
                                            val nl = Bookmarks.retargetAt(Bookmarks.decode(prefs.getString("bookmarks", null)), e.url, e.folder, et.text.toString())
                                            if (nl == null) Toast.makeText(this, L.t(R.string.s_address_not_saved), Toast.LENGTH_SHORT).show() else { val bmOk = BookmarkStore.put(prefs, "bookmarks", nl); fill() } }
                                        .setNegativeButton(L.t(R.string.s_cancel), null).show()
                                } else if (siteHost != null && w == (if (privateMode) 4 else 6)) {
                                    val urls = TabTools.openAllUrls(Bookmarks.decode(prefs.getString("bookmarks", null)).filter { TabTools.hostOf(it.url) == siteHost }.map { it.url }, 10)
                                    android.app.AlertDialog.Builder(this).setMessage(L.f(R.string.sf_open_all_q, urls.size))
                                        .setPositiveButton(L.t(R.string.s_open)) { _, _ -> urls.forEach { newTab(false, it) } }
                                        .setNegativeButton(L.t(R.string.s_cancel), null).show()
                                } else if (siteHost != null && w == (if (privateMode) 3 else 5)) {
                                    android.app.AlertDialog.Builder(this).setMessage(L.f(R.string.sf_delete_site_bookmarks, siteHost, Bookmarks.countHost(Bookmarks.decode(prefs.getString("bookmarks", null)), siteHost)))
                                        .setPositiveButton(L.t(R.string.s_delete)) { _, _ -> val bmOk = BookmarkStore.put(prefs, "bookmarks", Bookmarks.removeHost(Bookmarks.decode(prefs.getString("bookmarks", null)), siteHost)); fill() }
                                        .setNegativeButton(L.t(R.string.s_cancel), null).show()
                                } else when (w) {
                                    3 -> shareText(e.url)
                                    4 -> { sheet?.dismiss(); newTab(true, e.url) }
                                    0 -> { sheet?.dismiss(); newTab(privateMode, e.url) }
                                    1 -> copyLink(e.url)
                                    2 -> {
                                        val et = EditText(this).apply { setText(e.title); setSingleLine(); filters = arrayOf(android.text.InputFilter.LengthFilter(200)); setSelectAllOnFocus(true) }
                                        android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_rename_bookmark)).setView(et)
                                            .setPositiveButton(L.t(R.string.s_save)) { _, _ -> val bmOk = BookmarkStore.put(prefs, "bookmarks", Bookmarks.renameAt(Bookmarks.decode(prefs.getString("bookmarks", null)), e.url, e.folder, et.text.toString())); fill() }
                                            .setNegativeButton(L.t(R.string.s_cancel), null).show() } } }.show(); true } })
                }
            }
            q.addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(x: android.text.Editable?) { fill() }
                override fun beforeTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {}
            })
            card.addView(q)
            card.addView(sortRow)
            sortRow.setOnClickListener { prefs.edit().putInt("bm_sort", (prefs.getInt("bm_sort", 0) + 1) % 4).apply(); sortRow.text = sortLabel(); fill() }
            card.addView(sv, android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, minOf(px(380), (resources.displayMetrics.heightPixels * 0.5f).toInt())))
            fill()
        }
    }

    private var findBar: android.view.View? = null
    private var findSession: GeckoSession? = null

    private fun hideFind() {
        findBar?.let { Motion.fadeOutRemove(it) }; findBar = null
        try { findSession?.finder?.clear() } catch (e: Exception) { }
        findSession = null
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_UNSPECIFIED)
    }

    /** Find in page, done by the engine on this phone. A bar on the page, not a dialog: it stays open until closed, so Next/Previous keep the match in view. The words typed are not saved or sent anywhere. */
    private fun showFind() {
        hideFind()
        val tabSession = session
        findSession = tabSession
        try { tabSession.finder.setDisplayFlags(GeckoSession.FINDER_DISPLAY_HIGHLIGHT_ALL) } catch (e: Exception) { }
        val fb = SheetViews.findBar(this, cur.priv, L.t(R.string.s_find_in_page), L.t(R.string.s_find_previous), L.t(R.string.s_find_next), L.t(R.string.s_close), L.t(R.string.s_find_match_case), L.t(R.string.s_find_whole_word))
        var fCase = false; var fWord = false
        fun paintTog(v: android.widget.TextView, on: Boolean) { v.setTextColor(if (on) Look.accentFill(this) else 0xFF8A8D99.toInt()); v.alpha = if (on) 1f else 0.8f; v.isSelected = on }
        paintTog(fb.matchCase, false); paintTog(fb.wholeWord, false)
        fun run(back: Boolean) {
            val q = fb.field.text.toString()
            if (q.isEmpty()) { try { tabSession.finder.clear() } catch (e: Exception) { }; fb.info.text = ""; return }
            try { tabSession.finder.find(q, (if (back) GeckoSession.FINDER_FIND_BACKWARDS else 0) or (if (fCase) GeckoSession.FINDER_FIND_MATCH_CASE else 0) or (if (fWord) GeckoSession.FINDER_FIND_WHOLE_WORD else 0)).accept({ r ->
                runOnUiThread { fb.info.text = if (r == null || !r.found) L.t(R.string.s_no_matches) else L.f(R.string.sf_find_count, r.current, r.total) } }, { }) } catch (e: Exception) { }
        }
        fb.field.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(x: android.text.Editable?) { run(false) }
            override fun beforeTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        fb.field.setOnEditorActionListener { _, _, _ -> run(false); true }
        fb.matchCase.setOnClickListener { fCase = !fCase; paintTog(fb.matchCase, fCase); run(false) }
        fb.wholeWord.setOnClickListener { fWord = !fWord; paintTog(fb.wholeWord, fWord); run(false) }
        fb.next.setOnClickListener { run(false) }
        fb.prev.setOnClickListener { run(true) }
        fb.close.setOnClickListener { hideFind() }
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        (findViewById<android.view.ViewGroup>(android.R.id.content)).addView(fb.view, android.widget.FrameLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.Gravity.BOTTOM))
        findBar = fb.view
        Motion.fadeIn(fb.view)
        fb.field.requestFocus()
        (getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).showSoftInput(fb.field, 0)
    }

    /** Hands the page address to another app the user picks (system chooser). Only when tapped; http/https only. */
    private fun openElsewhere(url: String) {
        if (!Bookmarks.valid(url)) return
        if (!::cur.isInitialized || !cur.priv) { chooseApp(url); return }
        val t0 = cur; val url0 = url
        AlertDialog.Builder(this).setMessage(L.t(R.string.s_priv_handoff_q)).setNegativeButton(L.t(R.string.s_cancel), null)
            .setPositiveButton(L.t(R.string.s_priv_handoff_go)) { _, _ -> openElsewhereChecked(t0, url0) }.show()
    }
    /** After the private-tab confirm: the same tab must still be selected on the same address, otherwise nothing is handed off. */
    internal fun openElsewhereChecked(t0: Tab, url0: String): Boolean {
        if (!::cur.isInitialized || cur !== t0 || t0.url != url0 || !Bookmarks.valid(url0)) { Toast.makeText(this, L.t(R.string.s_off_stale), Toast.LENGTH_LONG).show(); return false }
        chooseApp(url0); return true
    }
    private fun chooseApp(url: String) {
        try { startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)), L.t(R.string.s_open_in_another_app))) } catch (e: Exception) { }
    }

    /** Opens Google Translate on the current page; only when he taps it. The page address goes to Google for translation. */
    /** Asks first, every time. Nothing is sent until the user confirms, and then only the cleaned address, by opening archive.org in a new tab. */
    private fun archiveFlow(url: String) {
        if (privateMode || cur.priv) return
        val c = ArchiveLink.clean(url)
        if (c == null) { Toast.makeText(this, L.t(R.string.s_archive_refused), Toast.LENGTH_LONG).show(); return }
        val t0 = cur
        android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_archive_title)).setMessage(L.f(R.string.sf_archive_body, c))
            .setNegativeButton(L.t(R.string.s_cancel), null)
            .setPositiveButton(L.t(R.string.s_archive_go)) { _, _ -> if (!privateMode && !t0.priv) try { newTab(false, ArchiveLink.target(c)) } catch (_: Exception) { } }
            .show()
    }
    private fun translatePage(url: String) {
        if (privateMode) return
        val u = android.net.Uri.parse(url); if (u.scheme != "https" && u.scheme != "http") return
        try { newTab(false, "https://translate.google.com/translate?sl=auto&tl=" + java.util.Locale.getDefault().language + "&u=" + java.net.URLEncoder.encode(url, "UTF-8")) } catch (e: Exception) { }
    }
    private fun confirmClearHistory() {
        android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_clear_browsing_history_6926)).setMessage(L.t(R.string.s_clear_history_detail))
            .setPositiveButton(L.t(R.string.s_clear)) { _, _ -> LocalHistory.clear(applicationContext); Toast.makeText(this, L.t(R.string.s_history_cleared), Toast.LENGTH_SHORT).show() }
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
    }

    private fun shareText(text: String) {
        try { startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text), null)) } catch (e: Exception) { }
    }
    /** Asks the launcher to pin a shortcut that opens this page in a new tab. The launcher shows its own confirmation. Not offered in private tabs. */
    private fun addToHome(url: String, title: String) {
        if (!Bookmarks.valid(url)) return
        try {
            if (!androidx.core.content.pm.ShortcutManagerCompat.isRequestPinShortcutSupported(this)) { Toast.makeText(this, L.t(R.string.s_shortcut_unsupported), Toast.LENGTH_LONG).show(); return }
            val label = title.ifBlank { android.net.Uri.parse(url).host ?: url }.take(40)
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).setClass(this, MainActivity::class.java).putExtra("tb_new_tab", true)
            val info = androidx.core.content.pm.ShortcutInfoCompat.Builder(this, "page" + url.hashCode()).setShortLabel(label).setLongLabel(label)
                .setIcon(androidx.core.graphics.drawable.IconCompat.createWithResource(this, R.mipmap.ic_launcher)).setIntent(intent).build()
            if (androidx.core.content.pm.ShortcutManagerCompat.requestPinShortcut(this, info, null)) Toast.makeText(this, L.t(R.string.s_shortcut_asked), Toast.LENGTH_LONG).show()
            else Toast.makeText(this, L.t(R.string.s_shortcut_unsupported), Toast.LENGTH_LONG).show()
        } catch (e: Exception) { Toast.makeText(this, L.t(R.string.s_shortcut_unsupported), Toast.LENGTH_LONG).show() }
    }

    private fun shareLink(url: String) {
        try {
            val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, url)
            val pi = android.app.PendingIntent.getBroadcast(this, 7, android.content.Intent(SHARE_PICKED_ACTION).setPackage(packageName), android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_MUTABLE)
            startActivity(android.content.Intent.createChooser(send, null, pi.intentSender))
        } catch (e: Exception) { }
    }
    /** Quick share: straight into the app he uses most for sharing; he still picks the recipient and sends himself. */
    private fun quickShare(url: String) {
        val cn = topShareTarget() ?: return shareLink(url)
        try {
            startActivity(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, url).setComponent(cn))
            bumpShareCount(cn.flattenToShortString())
        } catch (e: Exception) { shareLink(url) }
    }
    /** Trailing app icon on the Share row once he has shared at least once. */
    private fun quickShareView(url: String): android.view.View? {
        val cn = topShareTarget() ?: return null
        val pm = packageManager
        val icon = try { pm.getActivityIcon(cn) } catch (e: Exception) { return null }
        val label = try { pm.getActivityInfo(cn, 0).loadLabel(pm).toString() } catch (e: Exception) { "" }
        return android.widget.ImageView(this).apply {
            setImageDrawable(icon); contentDescription = L.f(R.string.sf_share_via, label)
            setPadding(px(8), px(8), px(8), px(8)); isClickable = true; isFocusable = true
            val tv = android.util.TypedValue(); context.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true); setBackgroundResource(tv.resourceId)
            setOnClickListener { sheet?.dismiss(); quickShare(url) }
            layoutParams = android.widget.LinearLayout.LayoutParams(px(40), px(40))
        }
    }

    private fun copyLinks(urls: List<String>) {
        (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("links", urls.joinToString("\n")))
        Toast.makeText(this, L.f(R.string.sf_links_copied, urls.size), Toast.LENGTH_SHORT).show()
    }
    private fun copyLink(url: String) {
        (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("link", url))
        Toast.makeText(this, L.t(R.string.s_link_copied), Toast.LENGTH_SHORT).show()
    }

    /** Page to PDF, made by the engine on this phone and saved to Downloads. Nothing is uploaded. Normal tabs only, only when the user taps it. */
    /** Whole scrollable page as one PNG in Downloads, on this phone only. Dropped if the user leaves that tab or page while it captures (the engine captures what is on screen). Off for private tabs. */
    private fun takeFullPageShot() {
        if (!::cur.isInitialized || cur.priv) return
        val t0 = cur; val url0 = t0.url; val name = ShotTool.fileNameFor(url0, System.currentTimeMillis())
        Toast.makeText(this, L.t(R.string.s_fullpage_shot), Toast.LENGTH_SHORT).show()
        Shot.capture(findViewById<TGeckoView>(R.id.gecko)) { bmp ->
            val same = ::cur.isInitialized && cur === t0 && t0.url == url0 && !isFinishing && !isDestroyed
            if (bmp == null || !same) { bmp?.recycle(); if (!isFinishing && !isDestroyed) Toast.makeText(this, L.t(R.string.s_shot_failed), Toast.LENGTH_LONG).show(); return@capture }
            Thread {
                val saved = Shot.save(applicationContext, bmp, name); bmp.recycle()
                runOnUiThread { if (!isFinishing && !isDestroyed) Toast.makeText(this, if (saved != null) L.f(R.string.sf_shot_saved, name) else L.t(R.string.s_shot_failed), Toast.LENGTH_LONG).show() }
            }.start()
        }
    }
    /** Reader view: the page's main text (engine extraction, plain text) in a native screen. Only on the user's tap, normal tabs only, nothing saved; closing it discards the text. Never loads page HTML. */
    /** Copies the page's main text (same extractor as Reader view) to the clipboard. Explicit tap, normal tabs only, nothing saved or sent. */
    private fun copyPageText() {
        if (!::cur.isInitialized || cur.priv) return
        val t0 = cur; val url0 = t0.url
        fun fail() { if (!isFinishing && !isDestroyed) Toast.makeText(this, L.t(R.string.s_reader_failed), Toast.LENGTH_LONG).show() }
        Reader.extract(t0.session) { raw ->
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (!::cur.isInitialized || cur !== t0 || t0.url != url0) return@runOnUiThread
                val text = if (raw == null) "" else ReaderTool.clean(raw)
                if (text.isBlank()) { fail(); return@runOnUiThread }
                (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("page", text))
                Toast.makeText(this, L.f(R.string.sf_page_text_copied, text.trim().split(Regex("\\s+")).size), Toast.LENGTH_SHORT).show()
            }
        }
    }
    // ---- Video speed (per tab, normal tabs only). The page-side script is bundled; nothing is stored and nothing leaves the phone. ----
    private var speedExt: org.mozilla.geckoview.WebExtension? = null
    private var speedPending: Pair<GeckoSession, Double>? = null
    private var speedHit = false
    private var speedReplies = 0; private var speedFound = 0
    private fun installSpeed() {
        try {
            Speed.install(runtime!!, { tabs.filter { !it.priv }.map { it.session } }) { ext -> speedExt = ext; runOnUiThread { tabs.filter { !it.priv }.forEach { attachSpeed(it.session, ext) } } }
        } catch (e: Exception) { }
    }
    private fun attachSpeed(sess: GeckoSession, ext: org.mozilla.geckoview.WebExtension) {
        Speed.attach(sess, ext, { on, ok -> runOnUiThread { nightAck(sess, on, ok) } }) { rate, media, ok -> runOnUiThread { speedAck(sess, rate, media, ok) } }
    }
    /** Replies from the page's frames are added up. Success is shown only when an element read the requested speed back; this is the page's own value, a site may still change it later. */
    private fun speedAck(sess: GeckoSession, rate: Double, media: Int, ok: Int) {
        val p = speedPending ?: return
        if (p.first !== sess || Math.abs(p.second - rate) > 0.001) return
        speedReplies++; speedFound += media
        if (ok > 0 && !speedHit) { speedHit = true; Toast.makeText(this, L.f(R.string.sf_speed_set, SpeedTool.label(rate)), Toast.LENGTH_SHORT).show() }
    }
    private var nightPending: Triple<GeckoSession, Boolean, String>? = null
    private fun nightAck(sess: GeckoSession, on: Boolean, ok: Boolean) {
        val p = nightPending ?: return
        if (p.first !== sess || p.second != on) return
        nightPending = null
        if (!::cur.isInitialized || cur.session !== sess || cur.url != p.third || cur.priv) return
        Toast.makeText(this, L.t(if (!ok) R.string.s_night_refused else if (on) R.string.s_night_done_on else R.string.s_night_done_off), Toast.LENGTH_SHORT).show()
    }
    /** Night mode for the current normal tab's current page only. It ends when the page is left; nothing is saved. */
    private fun pickNight() {
        if (!::cur.isInitialized || cur.priv || !SpeedTool.isWebUrl(cur.url)) return
        val t = cur; val url0 = t.url
        NightUi.dialog(this) { on ->
            if (!::cur.isInitialized || cur !== t || t.url != url0 || t.priv) return@dialog
            nightPending = Triple(t.session, on, url0)
            if (Speed.send(t.session, SpeedTool.nightMessage(on)) == 0) { nightPending = null; Toast.makeText(this, L.t(R.string.s_speed_not_ready), Toast.LENGTH_LONG).show(); return@dialog }
            window.decorView.postDelayed({
                if (nightPending?.first === t.session && nightPending?.second == on) { nightPending = null; if (::cur.isInitialized && cur === t && t.url == url0) Toast.makeText(this, L.t(R.string.s_speed_no_reply), Toast.LENGTH_LONG).show() }
            }, 2000)
        }
    }

    private fun pickVideoSpeed() {
        if (!::cur.isInitialized || cur.priv) return
        val t = cur
        val labels = SpeedTool.STEPS.map { SpeedTool.label(it) }.toTypedArray()
        AlertDialog.Builder(this).setTitle(L.t(R.string.s_video_speed)).setItems(labels) { _, w ->
            val rate = SpeedTool.STEPS[w]
            speedPending = t.session to rate; speedHit = false; speedReplies = 0; speedFound = 0
            val sent = Speed.apply(t.session, rate)
            if (sent == 0) { Toast.makeText(this, L.t(R.string.s_speed_not_ready), Toast.LENGTH_LONG).show(); speedPending = null; return@setItems }
            window.decorView.postDelayed({
                if (speedPending?.first === t.session && !speedHit) {
                    val msg = if (speedReplies == 0) R.string.s_speed_no_reply else if (speedFound == 0) R.string.s_speed_no_media else R.string.s_speed_refused
                    speedPending = null; Toast.makeText(this, L.t(msg), Toast.LENGTH_LONG).show()
                }
            }, 2000)
        }.setNegativeButton(L.t(R.string.s_cancel), null).show()
    }

    private fun saveOffline(replace: Boolean) {
        if (!::cur.isInitialized || cur.priv) return
        val t0 = cur; val url0 = t0.url; val title0 = t0.title
        fun say(id: Int) { if (!isFinishing && !isDestroyed) Toast.makeText(this, L.t(id), Toast.LENGTH_LONG).show() }
        val store = OfflineStore(java.io.File(filesDir, "offline"))
        if (!replace && store.find(url0) != null) {
            AlertDialog.Builder(this).setMessage(L.t(R.string.s_off_replace_q)).setPositiveButton(L.t(R.string.s_off_replace)) { _, _ -> if (::cur.isInitialized && cur === t0 && t0.url == url0) saveOffline(true) else say(R.string.s_off_stale) }
                .setNegativeButton(L.t(R.string.s_cancel), null).show()
            return
        }
        Reader.metadata(t0.session) { meta ->
            runOnUiThread {
                val kind = if (meta == null) null else ReaderTool.fromMetadata(meta.readerable, meta.gated, meta.wordCount)
                if (kind == null) { TestEvidence.log("offline_save_failed"); say(R.string.s_reader_failed); return@runOnUiThread }
                if (kind == ReaderTool.Meta.NOT_READABLE) { TestEvidence.log("offline_save_none"); say(R.string.s_reader_none); return@runOnUiThread }
                Reader.extract(t0.session) { raw ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        commitOffline(t0, url0, title0, kind == ReaderTool.Meta.GATED_NOTE, raw, replace, store)
                    }
                }
            }
        }
    }
    /** The save step after the async extract. Refuses when the user moved to another tab or page meanwhile, or the tab is private. */
    internal fun commitOffline(t0: Tab, url0: String, title0: String?, gated: Boolean, raw: String?, replace: Boolean, store: OfflineStore): OfflineStore.Result? {
        fun say(id: Int) { if (!isFinishing && !isDestroyed) Toast.makeText(this, L.t(id), Toast.LENGTH_LONG).show() }
        if (!::cur.isInitialized || cur !== t0 || cur.priv || t0.url != url0) { TestEvidence.log("offline_save_stale"); say(R.string.s_off_stale); return null }
        val text = if (raw == null) "" else ReaderTool.clean(raw)
        if (text.isBlank()) { TestEvidence.log("offline_save_failed"); say(R.string.s_reader_failed); return null }
        val r = store.save(url0, ReaderTool.pickTitle(title0, url0), text, gated, replace, System.currentTimeMillis())
        when (r) {
            OfflineStore.Result.SAVED -> { TestEvidence.log("offline_save_stored"); Toast.makeText(this, L.t(R.string.s_off_saved), Toast.LENGTH_LONG).show() }
            OfflineStore.Result.EXISTS -> say(R.string.s_off_stale)
            OfflineStore.Result.TOO_BIG -> say(R.string.s_off_too_big)
            OfflineStore.Result.FULL_ITEMS, OfflineStore.Result.FULL_TOTAL -> say(R.string.s_off_full)
            OfflineStore.Result.UNREADABLE -> say(R.string.s_off_unreadable)
            else -> say(R.string.s_off_failed)
        }
        return r
    }
    private fun openReader() {
        if (!::cur.isInitialized || cur.priv) return
        val t0 = cur; val url0 = t0.url; val title0 = t0.title
        fun fail(id: Int) { if (!isFinishing && !isDestroyed) Toast.makeText(this, L.t(id), Toast.LENGTH_LONG).show() }
        Reader.metadata(t0.session) { meta ->
            runOnUiThread {
                val kind = if (meta == null) null else ReaderTool.fromMetadata(meta.readerable, meta.gated, meta.wordCount)
                if (kind == null) { fail(R.string.s_reader_failed); return@runOnUiThread }
                if (kind == ReaderTool.Meta.NOT_READABLE) { fail(R.string.s_reader_none); return@runOnUiThread }
                Reader.extract(t0.session) { raw ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        if (!::cur.isInitialized || cur !== t0 || t0.url != url0) return@runOnUiThread   // user moved on while it was extracting
                        val text = if (raw == null) "" else ReaderTool.clean(raw)
                        if (text.isBlank()) { fail(R.string.s_reader_failed); return@runOnUiThread }
                        showReader(ReaderTool.pickTitle(title0, url0), ReaderTool.paragraphs(text), kind == ReaderTool.Meta.GATED_NOTE)
                    }
                }
            }
        }
    }
    private fun showReader(title: String, paras: List<String>, gated: Boolean) {
        val sv = ReaderView.build(this, title, paras, gated, Theme.dark(this), Cfg.textScale(this) / 100f)
        val dlg = android.app.Dialog(this, android.R.style.Theme_Material_NoActionBar_Fullscreen)
        dlg.setContentView(sv); dlg.setCanceledOnTouchOutside(false); dlg.show()
    }

    // Auto refresh: reloads the chosen tab on a timer while it is on screen and on the chosen site. Memory only; ends when the tab leaves the site or closes.
    private val autoRefresh = AutoRefresh<Tab>()
    private val autoHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val autoTickRun = Runnable { autoTick() }
    private fun autoLabel(sec: Int) = if (sec >= 60) L.f(R.string.sf_every_min, sec / 60) else L.f(R.string.sf_every_sec, sec)
    private fun autoTick() {
        autoHandler.removeCallbacks(autoTickRun)
        if (!appVisible || !::cur.isInitialized) return
        if (autoRefresh.due(cur, tabs, cur.url, true, android.os.SystemClock.uptimeMillis())) { try { cur.session.reload() } catch (_: Exception) { } }
        if (autoRefresh.seconds(cur) != null) autoHandler.postDelayed(autoTickRun, 1000)
    }
    @Volatile private var translateOk = false
    /** Manual page translation, normal tabs only. Nothing is downloaded until the user taps Download after seeing the size. */
    private fun translateFlow() {
        val t = cur; if (t.priv || !SpeedTool.isWebUrl(t.url)) return
        val url0 = t.url
        val appLang = resources.configuration.locales[0].language.takeIf { it in TranslateUi.langs && it != "en" } ?: "hi"
        val form = TranslateUi.form(this, appLang) { if (trLive(t, url0)) Translate.restoreOriginal(t.session) { } }
        form.dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val f = form.fromCode; val g = form.toCode
            form.dialog.dismiss()
            if (!trLive(t, url0)) return@setOnClickListener
            val plan = TranslateTool.plan(f, g, TranslateUi.langs.toSet(), TranslateUi.pairs)
            if (!plan.ok) { Toast.makeText(this, L.t(R.string.s_translate_unavailable), Toast.LENGTH_LONG).show(); return@setOnClickListener }
            Translate.downloadedModels { have ->
                val got = have.filter { it.second }.map { it.first }.toSet()
                val missing = plan.pairs.filter { (a, b) -> (if (a == "en") b else a) !in got }
                runOnUiThread {
                    if (!trLive(t, url0)) return@runOnUiThread
                    if (missing.isEmpty()) runTranslate(t, url0, f, g) else {
                        val sizes = ArrayList<Long>(); var left = missing.size
                        missing.forEach { (a, b) -> Translate.pairDownloadSize(a, b) { sz -> synchronized(sizes) { if (sz != null) sizes.add(sz); left--; if (left == 0) runOnUiThread { if (trLive(t, url0)) confirmTrDownload(t, url0, f, g, missing.map { (x, y) -> if (x == "en") y else x }, TranslateTool.totalSize(sizes)) } } } }
                    } } }
        }
    }
    private fun confirmTrDownload(t: Tab, url0: String, f: String, g: String, langs: List<String>, bytes: Long) {
        TranslateUi.confirm(this, bytes) {
            if (!trLive(t, url0)) return@confirm
            Toast.makeText(this, L.t(R.string.s_translate_downloading), Toast.LENGTH_LONG).show()
            fun next(i: Int) { if (i >= langs.size) { runOnUiThread { runTranslate(t, url0, f, g) }; return }
                Translate.downloadLanguage(langs[i]) { ok -> if (ok) next(i + 1) else runOnUiThread { if (trLive(t, url0)) Toast.makeText(this, L.t(R.string.s_translate_failed), Toast.LENGTH_LONG).show() } } }
            next(0) }
    }
    /** The tab the user started from must still be open, normal, showing the same page AND be the selected tab; otherwise nothing is applied. */
    private fun trLive(t: Tab, url0: String) = !isFinishing && !t.priv && cur === t && tabs.contains(t) && t.url == url0 && SpeedTool.isWebUrl(url0)
    private fun runTranslate(t: Tab, url0: String, f: String, g: String) {
        if (!trLive(t, url0)) return
        Translate.translate(t.session, f, g) { ok, _ -> runOnUiThread { if (!ok && trLive(t, url0)) Toast.makeText(this, L.t(R.string.s_translate_failed), Toast.LENGTH_LONG).show() } }
    }
    private fun chooseAutoRefresh() {
        val t = cur; val url = t.url
        val now = autoRefresh.seconds(t)
        val labels = (listOf(L.t(R.string.s_auto_refresh_off)) + AutoRefresh.CHOICES.map { autoLabel(it) }).toTypedArray()
        val checked = if (now == null) 0 else AutoRefresh.CHOICES.indexOf(now) + 1
        // Message and choices live in one custom view: a framework dialog with both setMessage and a list can drop the list.
        val px = resources.displayMetrics.density
        fun d(v: Int) = (v * px).toInt()
        val box = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(d(24), d(8), d(24), 0) }
        box.addView(android.widget.TextView(this).apply { text = L.t(R.string.s_auto_refresh_sub); textSize = 13f; setPadding(0, 0, 0, d(4)) })
        val grp = android.widget.RadioGroup(this)
        var dlgRef: AlertDialog? = null
        labels.forEachIndexed { idx, lb ->
            grp.addView(android.widget.RadioButton(this).apply { id = 1000 + idx; text = lb; isChecked = idx == checked; setPadding(d(8), d(6), 0, d(6))
                setOnClickListener {
                    if (idx == 0) autoRefresh.stop() else autoRefresh.start(t, url, AutoRefresh.CHOICES[idx - 1], android.os.SystemClock.uptimeMillis())
                    dlgRef?.dismiss(); autoTick() } })
        }
        box.addView(grp)
        dlgRef = AlertDialog.Builder(this).setTitle(L.t(R.string.s_auto_refresh)).setView(android.widget.ScrollView(this).apply { addView(box) })
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
    }

    /** Address-bar shortcuts to the app's own screens. Nothing is loaded in the engine. */
    /** Adds the selected passage (and its address) as a new note. Same guards as the Notes screen: full, too long and blocked saves say so and change nothing. */
    internal var defineLookup: (String) -> Dictionary.Result = { Dictionary.lookup(it) }
    /** "Define": nothing is sent until the user confirms this exact word and the site. Normal tabs only (checked again at the confirm). */
    /** "Share link to text": shows the exact link first (selected text and the full page address), then opens Android's share list only on Share. Normal tabs only, checked again at the tap. */
    internal fun confirmTextLink(t: Tab, link: String) {
        if (t.priv || t !in tabs) return
        android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_textlink_confirm_title)).setMessage(L.f(R.string.sf_textlink_confirm_msg, link))
            .setPositiveButton(L.t(R.string.s_textlink_share)) { _, _ -> if (t in tabs && !t.priv && link.startsWith(TextLink.stripDirective(t.url))) shareLink(link) }.setNegativeButton(L.t(R.string.s_cancel), null).show()
    }
    /** "Convert units": the selected quantity in matching units, as plain text in a dialog. Local only: nothing is stored, copied or sent. */
    internal fun showQuantity(r: QuantityConvert.Result) {
        android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_convert_title)).setMessage(r.lines.joinToString("\n") + "\n\n" + L.t(R.string.s_convert_note))
            .setPositiveButton(L.t(R.string.s_close), null).show()
    }
    /** "Text from this screen": reads the text in the picture of what is on screen with the OCR models bundled in the app. Normal tabs only, only on the user's taps, nothing leaves the phone, nothing is saved unless the user taps Save to Notes. */
    /** One print request: owns exactly the handler it installed on its own tab. */
    internal class PrintReq(val t: Tab, val url: String) { var ours: org.mozilla.geckoview.GeckoSession.PrintDelegate? = null; var prev: org.mozilla.geckoview.GeckoSession.PrintDelegate? = null; var done = false }
    internal val printReqs = HashMap<Tab, PrintReq>()
    /** Ends a request once. The tab's handler goes back to the view's own only if it is still the one this request installed. Safe on a closed tab. */
    private fun finishPrint(r: PrintReq) {
        if (r.done) return
        r.done = true
        if (printReqs[r.t] === r) printReqs.remove(r.t)
        try { if (r.t.session.printDelegate === r.ours) r.t.session.printDelegate = r.prev } catch (e: Exception) { }
    }
    private fun printToast(t: Tab, id: Int) { if (::cur.isInitialized && cur === t && !isFinishing) Toast.makeText(this, L.t(id), Toast.LENGTH_LONG).show() }
    /** Asks first, naming where the page goes. The engine is asked for the page's print data only after Print is tapped. */
    internal fun confirmPrint(t: Tab) {
        if (t.priv || !::cur.isInitialized || cur !== t || !PrintPage.offered(t.priv, t.url)) return
        val url = t.url
        android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_print_title)).setMessage(L.t(R.string.s_print_msg))
            .setPositiveButton(L.t(R.string.s_print_do)) { _, _ -> startPrint(t, url) }.setNegativeButton(L.t(R.string.s_cancel), null).show()
    }
    /** Asks the engine for the page's PDF. A test replaces this to play the engine. */
    internal var printRequest: (Tab) -> Unit = { it.session.printPageContent() }
    /** Hands the PDF to Android's print screen. A test replaces this to record the handoff. */
    internal var printHandoff: (String, java.io.InputStream, org.mozilla.geckoview.GeckoResult<Boolean>) -> Unit = { name, stream, res ->
        val pm = getSystemService(android.content.Context.PRINT_SERVICE) as android.print.PrintManager
        pm.print(name, org.mozilla.geckoview.GeckoViewPrintDocumentAdapter(stream, this, res), null)
    }
    internal fun startPrint(t: Tab, url: String) {
        if (cur !== t || t.url != url || t.priv) { Toast.makeText(this, L.t(R.string.s_print_changed), Toast.LENGTH_LONG).show(); return }
        if (printReqs[t] != null) { Toast.makeText(this, L.t(R.string.s_print_busy), Toast.LENGTH_LONG).show(); return }
        val r = PrintReq(t, url); r.prev = t.session.printDelegate
        val mine = object : org.mozilla.geckoview.GeckoSession.PrintDelegate {
            override fun onPrintWithStatus(stream: java.io.InputStream): org.mozilla.geckoview.GeckoResult<Boolean> = handlePrintStream(r, stream)
        }
        r.ours = mine; printReqs[t] = r; t.session.printDelegate = mine
        try { printRequest(t) } catch (e: Exception) { finishPrint(r); printToast(t, R.string.s_print_failed); return }
        window.decorView.postDelayed({ if (!r.done) { finishPrint(r); printToast(t, R.string.s_print_failed) } }, PrintPage.WAIT_MS)
    }
    /** Runs when the engine hands over the page's PDF. Hands it to Android's print screen only for this request's confirmed page; the result is false when it was not handed over. */
    internal fun handlePrintStream(r: PrintReq, stream: java.io.InputStream): org.mozilla.geckoview.GeckoResult<Boolean> {
        val res = org.mozilla.geckoview.GeckoResult<Boolean>()
        runOnUiThread {
            val live = !r.done
            finishPrint(r)
            val t = r.t
            if (!live || isFinishing || !PrintPage.sameTarget(tabs.contains(t) && ::cur.isInitialized && cur === t, t.priv, r.url, t.url)) {
                try { stream.close() } catch (e: Exception) { }
                if (live) printToast(t, R.string.s_print_changed)
                res.complete(false); return@runOnUiThread }
            try { printHandoff(PrintPage.jobName(r.url), stream, res) }
            catch (e: Exception) { try { stream.close() } catch (x: Exception) { }; printToast(t, R.string.s_print_failed); res.complete(false) }
        }
        return res
    }
    internal fun confirmOcr(t: Tab) {
        if (t.priv || !::cur.isInitialized || cur !== t) return
        if (OcrRun.isBusy()) { Toast.makeText(this, L.t(R.string.s_ocr_still_busy), Toast.LENGTH_LONG).show(); return }
        android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_ocr_confirm_title)).setMessage(L.t(R.string.s_ocr_confirm_msg))
            .setPositiveButton(L.t(R.string.s_ocr_read)) { _, _ -> startOcr(t) }.setNegativeButton(L.t(R.string.s_cancel), null).show()
    }
    internal var ocrBitmap: ((TGeckoView, (android.graphics.Bitmap?) -> Unit) -> Unit) = { v, cb ->
        try { v.capturePixels().then({ b: android.graphics.Bitmap? -> cb(b); org.mozilla.geckoview.GeckoResult.fromValue<Void>(null) }, { _: Throwable -> cb(null); org.mozilla.geckoview.GeckoResult.fromValue<Void>(null) }) } catch (e: Throwable) { cb(null) }
    }
    internal var ocrEngine: (android.graphics.Bitmap) -> OcrRun.Out = { b -> OcrRun.run(applicationContext, b) }
    private fun startOcr(t: Tab) {
        if (t.priv || !::cur.isInitialized || cur !== t || OcrRun.isBusy()) return
        val url0 = t.url
        ocrBitmap(findViewById<TGeckoView>(R.id.gecko)) { bmp0 ->
            runOnUiThread {
                val same = ::cur.isInitialized && cur === t && t.url == url0 && !t.priv && !isFinishing && !isDestroyed
                if (bmp0 == null || !same) { bmp0?.recycle(); if (!isFinishing && !isDestroyed) Toast.makeText(this, L.t(R.string.s_ocr_capture_failed), Toast.LENGTH_LONG).show(); return@runOnUiThread }
                val sc = OcrText.scale(bmp0.width, bmp0.height) ?: 1.0
                val bmp = try { if (sc < 1.0) android.graphics.Bitmap.createScaledBitmap(bmp0, (bmp0.width * sc).toInt().coerceAtLeast(1), (bmp0.height * sc).toInt().coerceAtLeast(1), true).also { bmp0.recycle() } else bmp0 }
                    catch (e: Throwable) { try { bmp0.recycle() } catch (_: Throwable) { }; Toast.makeText(this, L.t(R.string.s_ocr_capture_failed), Toast.LENGTH_LONG).show(); return@runOnUiThread }
                var live = true
                fun same() = ::cur.isInitialized && cur === t && t.url == url0 && !t.priv
                val wait = android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_ocr_reading)).setMessage(L.t(R.string.s_ocr_reading_msg))
                    .setNegativeButton(L.t(R.string.s_cancel)) { _, _ -> live = false; OcrRun.cancel() }.setCancelable(false).show()
                Thread {
                    val out = try { ocrEngine(bmp) } catch (e: Throwable) { OcrRun.Out.Failed("engine") }
                    try { bmp.recycle() } catch (_: Throwable) { }
                    runOnUiThread {
                        try { wait.dismiss() } catch (_: Exception) { }
                        if (!live || isFinishing || isDestroyed) return@runOnUiThread
                        when (out) {
                            OcrRun.Out.Cancelled -> {}
                            is OcrRun.Out.Failed -> Toast.makeText(this, L.t(R.string.s_ocr_failed), Toast.LENGTH_LONG).show()
                            is OcrRun.Out.Done -> when (val r = OcrText.tidy(out.text, out.confidence)) {
                                OcrText.Shown.Nothing -> Toast.makeText(this, L.t(R.string.s_ocr_nothing), Toast.LENGTH_LONG).show()
                                OcrText.Shown.TooMuch -> Toast.makeText(this, L.t(R.string.s_ocr_too_much), Toast.LENGTH_LONG).show()
                                is OcrText.Shown.Text -> if (same()) showOcrText(r, ::same) else Toast.makeText(this, L.t(R.string.s_ocr_page_changed), Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }.start()
            }
        }
    }
    internal fun showOcrText(r: OcrText.Shown.Text, stillSame: () -> Boolean = { true }) {
        val tv = android.widget.TextView(this).apply { text = r.text; textSize = 15f; setTextIsSelectable(true); setPadding(48, 24, 48, 8); val ta = context.obtainStyledAttributes(intArrayOf(android.R.attr.textColorPrimary)); val c0 = ta.getColor(0, 0xFF000000.toInt()); ta.recycle(); setTextColor(c0) }
        val note = android.widget.TextView(this).apply { text = (if (r.confidence != null) L.f(R.string.sf_ocr_conf, r.confidence) + "\n" else "") + L.t(R.string.s_ocr_note); textSize = 12f; setPadding(48, 8, 48, 8) }
        val box = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; addView(android.widget.ScrollView(this@MainActivity).apply { addView(tv) }, android.widget.LinearLayout.LayoutParams(-1, 0, 1f)); addView(note) }
        android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_ocr_result_title)).setView(box)
            .setPositiveButton(L.t(R.string.s_close), null)
            .setNeutralButton(L.t(R.string.s_ocr_save_note), null)
            .setNegativeButton(L.t(R.string.s_ocr_copy)) { _, _ ->
                if (!stillSame()) { Toast.makeText(this, L.t(R.string.s_ocr_page_changed_act), Toast.LENGTH_LONG).show(); return@setNegativeButton }
                try { (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("", r.text)); Toast.makeText(this, L.t(R.string.s_ocr_copied), Toast.LENGTH_SHORT).show() } catch (e: Exception) { }
            }.create().also { d -> d.setOnShowListener { d.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).setOnClickListener { if (!stillSame()) { Toast.makeText(this, L.t(R.string.s_ocr_page_changed_act), Toast.LENGTH_LONG).show(); d.dismiss() } else if (saveSelectionNote(r.text)) d.dismiss() } } }.show()   // a failed save keeps the text on screen
    }
    internal fun confirmDefine(t: Tab, word: String) {
        if (t.priv || !Dictionary.live) return
        android.app.AlertDialog.Builder(this).setTitle(L.f(R.string.sf_define_confirm_title, word)).setMessage(L.f(R.string.sf_define_confirm_msg, word, Dictionary.HOST))
            .setPositiveButton(L.t(R.string.s_define_lookup)) { _, _ -> if (t in tabs && !t.priv) showDefinition(word) }.setNegativeButton(L.t(R.string.s_cancel), null).show()
    }
    private fun showDefinition(word: String) {
        val tv = android.widget.TextView(this).apply { text = L.t(R.string.s_define_looking); textSize = 15f; setPadding(48, 24, 48, 8); val tvv = android.util.TypedValue(); if (android.app.AlertDialog.Builder(this@MainActivity).context.theme.resolveAttribute(android.R.attr.textColorPrimary, tvv, true)) setTextColor(androidx.core.content.ContextCompat.getColor(this@MainActivity, tvv.resourceId)) }
        val sv = android.widget.ScrollView(this).apply { addView(tv) }
        var live = true
        val dlg = android.app.AlertDialog.Builder(this).setTitle(word).setView(sv).setNegativeButton(L.t(R.string.s_close), null)
            .setNeutralButton(L.t(R.string.s_define_open_entry)) { _, _ -> newTab(false, Dictionary.entryUrl(word)) }.setOnDismissListener { live = false }.show()
        Thread {
            val r = defineLookup(word)
            runOnUiThread { if (live && dlg.isShowing) tv.text = DefineText.render(r, word) { L.t(it) } }
        }.start()
    }

    internal fun saveSelectionNote(body: String): Boolean {
        val loaded = Notes.load(this)
        return when (val r = Notes.put(loaded.notes, null, body, System.currentTimeMillis())) {
            is Notes.Put.Ok -> { val ok = Notes.save(this, r.notes); Toast.makeText(this, L.t(if (ok) R.string.s_sel_note_saved else if (Notes.restorePending(this)) R.string.s_bk_pending else R.string.s_notes_save_blocked), Toast.LENGTH_LONG).show(); ok }
            Notes.Put.Full -> { Toast.makeText(this, L.t(R.string.s_notes_full), Toast.LENGTH_LONG).show(); false }
            Notes.Put.TooLong -> { Toast.makeText(this, L.t(R.string.s_note_too_long), Toast.LENGTH_LONG).show(); false }
            Notes.Put.Blank -> false
        }
    }

    /** Pages that are built inside the tab (InternalDocs) open there with the typed address kept in the address bar; the others still open their Android screen. */
    internal var lastDocLoad: String? = null
    /** The downloads page redraws every 2 s only while a download is running, the page is the current tab's page and the app is in the foreground. It stops by itself otherwise. */
    private val dlRefresh = Runnable { downloadsTick() }
    internal fun downloadsTick() {
        if (!::cur.isInitialized || !lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) return
        val onDoc = InternalDoc.pageOf(cur.url) == InternalDocs.nameOf(InternalPages.Page.DOWNLOADS)
        val onSecure = securePageOf(cur.url) == InternalPages.Page.DOWNLOADS   // the downloads page lives on the secure transport now
        if (!onDoc && !onSecure) return
        val st = InternalDocs.dlStates?.invoke(DownloadLog.decode(prefs.getString("dl_log", null))) ?: return
        if (st.none { it.status == android.app.DownloadManager.STATUS_RUNNING || it.status == android.app.DownloadManager.STATUS_PENDING }) return
        if (onSecure) InternalDocs.redraw?.invoke() else showDocPage(InternalPages.Page.DOWNLOADS, InternalDocs.addrOf(InternalPages.Page.DOWNLOADS), true)
    }
    private fun scheduleDownloadsRefresh() { urlBox.removeCallbacks(dlRefresh); urlBox.postDelayed(dlRefresh, 2000) }
    /** The callbacks the internal-page builders use (tabs list, copy, share, downloads, permissions...). Installed for the in-tab pages AND for the secure Port route, which builds the same pages: without them a secure page such as Tabs finds no host and shows "No tabs". */
    private fun installDocHosts() {
        InternalDocs.clearData = { fl -> runtime?.storageController?.clearData(fl); if (AccountInfo.clearsLogin(fl, org.mozilla.geckoview.StorageController.ClearFlags.COOKIES)) invalidateAccount(); Toast.makeText(this, L.t(R.string.s_browsing_data_deleted), Toast.LENGTH_SHORT).show() }
        InternalDocs.loadPerms = { val rt = runtime
            if (rt == null) { InternalDocs.permCache = null; InternalDocs.permState = null } else try {
                rt.storageController.getAllPermissions().accept({ l -> InternalDocs.permCache = l ?: emptyList(); InternalDocs.permState = null; InternalDocs.redraw?.invoke() },
                    { runOnUiThread { InternalDocs.permState = L.t(R.string.s_could_not_read_site_permissions); InternalDocs.redraw?.invoke() } })
            } catch (e: Exception) { InternalDocs.permState = L.t(R.string.s_could_not_read_site_permissions) } }
        InternalDocs.resetPerm = { cp -> try { runtime?.storageController?.setPermission(cp, org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission.VALUE_PROMPT); Toast.makeText(this, L.t(R.string.s_reset_to_ask), Toast.LENGTH_SHORT).show() } catch (e: Exception) { }
            InternalDocs.loadPerms?.invoke() }
        InternalDocs.sessionOpen = { urls -> urls.forEach { newTab(false, it) } }
        InternalDocs.openUrl = { u -> if (Bookmarks.valid(u)) load(u) }
        InternalDocs.copyLinks = { l -> copyLinks(l) }
        InternalDocs.openPriv = { u -> if (Bookmarks.valid(u)) newTab(true, u) }
        InternalDocs.shareLink = { u -> try { startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, u), null)) } catch (e: Exception) { } }
        InternalDocs.exportCsv = { try { histCsv.launch("tiwari-history.csv") } catch (e: Exception) { Toast.makeText(this, L.t(R.string.s_history_export_failed), Toast.LENGTH_SHORT).show() } }
        InternalDocs.copyLink = { u -> copyLink(u) }
        InternalDocs.dlStates = { es -> val dm = getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
            es.map { e -> var status = -1; var done = 0L; var total = -1L; var src: String? = null
                try { dm.query(android.app.DownloadManager.Query().setFilterById(e.id)).use { c -> if (c.moveToFirst()) {
                    status = c.getInt(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_STATUS)); done = c.getLong(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    total = c.getLong(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_TOTAL_SIZE_BYTES)); src = c.getString(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_URI)) } } } catch (x: Exception) { }
                InternalDocs.Dl(e, status, done, total, src) } }
        InternalDocs.dlFolder = { try { startActivity(android.content.Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (x: Exception) { Toast.makeText(this, L.t(R.string.s_could_not_open_this_file), Toast.LENGTH_SHORT).show() } }
        InternalDocs.dlAction = { what, id -> val dm = getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
            try { when (what) {
                "open" -> { val uri = dm.getUriForDownloadedFile(id); val mime = dm.getMimeTypeForDownloadedFile(id); if (uri == null) false else { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri, mime ?: "*/*").addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); true } }
                "share" -> { val uri = dm.getUriForDownloadedFile(id); val mime = dm.getMimeTypeForDownloadedFile(id); if (uri == null) false else { startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType(mime ?: "*/*").putExtra(android.content.Intent.EXTRA_STREAM, uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), null)); true } }
                "retry" -> { val e = DownloadLog.decode(prefs.getString("dl_log", null)).firstOrNull { it.id == id }
                    val src = try { dm.query(android.app.DownloadManager.Query().setFilterById(id)).use { c -> if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_URI)) else null } } catch (x: Exception) { null }
                    if (e != null && src != null && Bookmarks.valid(src)) { prefs.edit().putString("dl_log", DownloadLog.encode(DownloadLog.dropIds(DownloadLog.decode(prefs.getString("dl_log", null)), setOf(id)))).apply(); try { dm.remove(id) } catch (x: Exception) { }; startDownload(android.net.Uri.parse(src), e.name); true } else false }
                "delete" -> { val n = try { dm.remove(id) } catch (x: Exception) { 0 }; val next = DownloadLog.afterDelete(DownloadLog.decode(prefs.getString("dl_log", null)), id, n)
                    if (next != null) { prefs.edit().putString("dl_log", DownloadLog.encode(next)).apply(); true } else false }
                else -> false } } catch (x: Exception) { false } }
        InternalDocs.shareText = { s -> shareText(s) }
        InternalDocs.bmImportFile = { try { bmImport.launch(arrayOf("text/html", "text/plain", "*/*")) } catch (e: Exception) { Toast.makeText(this, L.t(R.string.s_bm_file_failed), Toast.LENGTH_SHORT).show() } }
        InternalDocs.bmExportFile = { try { bmExport.launch("tiwari-bookmarks.html") } catch (e: Exception) { Toast.makeText(this, L.t(R.string.s_bm_file_failed), Toast.LENGTH_SHORT).show() } }
        InternalDocs.bmPaste = { pasteBookmarkLinks() }
        InternalDocs.copySecret = { x -> val clip = android.content.ClipData.newPlainText("", x); if (android.os.Build.VERSION.SDK_INT >= 33) clip.description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }; (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(clip); SecureTestHooks.onCopy(Cfg.TEST_BUILD, x, android.os.Build.VERSION.SDK_INT >= 33)?.let { TestEvidence.log(it) }; Toast.makeText(this, L.t(R.string.s_pg_copied), Toast.LENGTH_SHORT).show() }
        InternalDocs.tabsHost = object : InternalDocs.TabsHost {
            private fun find(h: Int) = tabs.firstOrNull { System.identityHashCode(it) == h }
            override fun tabs() = this@MainActivity.tabs.map { t -> InternalDocs.TabsHost.T(System.identityHashCode(t), t.title, t.url, if (t.priv) "" else (android.net.Uri.parse(t.url).host ?: L.t(R.string.s_start_page)), t === cur, t.pinned, t.priv,
                groups.firstOrNull { it.id == t.group }?.color ?: 0, groups.firstOrNull { it.id == t.group }?.name ?: "", groups.firstOrNull { it.id == t.group }?.id ?: "") }
            override fun thumb(h: Int): String? { val b = find(h)?.let { thumbs[it] } ?: return null; val o = java.io.ByteArrayOutputStream(); b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 60, o); return "data:image/jpeg;base64," + android.util.Base64.encodeToString(o.toByteArray(), android.util.Base64.NO_WRAP) }
            override fun privAllowed() = !(lockOn() && !privUnlocked)
            override fun open(h: Int) { find(h)?.let { t -> runOnUiThread { switchTo(t) } } }
            override fun close(h: Int) { find(h)?.let { t -> runOnUiThread { thumbs.remove(t); closeTab(t); saveTabs() } } }
            override fun pin(h: Int) { find(h)?.let { t -> runOnUiThread { t.pinned = !t.pinned; saveTabs() } } }
            override fun newTab(priv: Boolean) { runOnUiThread { newTab(priv) } }
            override fun closeMany(hs: List<Int>) { runOnUiThread { hs.mapNotNull { find(it) }.forEach { thumbs.remove(it); closeTab(it) }; saveTabs() } }
            override fun setPinned(hs: List<Int>, pinned: Boolean) { runOnUiThread { hs.mapNotNull { find(it) }.forEach { it.pinned = pinned }; saveTabs() } }
            override fun groupNew(hs: List<Int>, name: String, priv: Boolean) { runOnUiThread { val gid = "g" + System.currentTimeMillis(); groups.add(Group(gid, name, groupColors[groups.size % groupColors.size], priv)); hs.mapNotNull { find(it) }.filter { it.priv == priv }.forEach { it.group = gid }; saveTabs() } }
            override fun groupAdd(hs: List<Int>, gid: String) { runOnUiThread { val g = groups.firstOrNull { it.id == gid } ?: return@runOnUiThread; hs.mapNotNull { find(it) }.filter { it.priv == g.priv }.forEach { it.group = gid }; pruneGroups(); saveTabs() } }
            override fun groups(priv: Boolean) = groups.filter { it.priv == priv }.map { it.id to it.name }
            override fun closeAll(priv: Boolean) { runOnUiThread { tabs.filter { it.priv == priv && !it.pinned }.forEach { thumbs.remove(it); closeTab(it) }; saveTabs() } }
            override fun dupCount(priv: Boolean): Int { val k = this@MainActivity.tabs.filter { it.priv == priv }; return TabTools.duplicateVictims(k.map { TabTools.Item(it.url, it.pinned) }).size }
            override fun closeDupes(priv: Boolean) { runOnUiThread { val k = tabs.filter { it.priv == priv }; TabTools.duplicateVictims(k.map { TabTools.Item(it.url, it.pinned) }).map { k[it] }.forEach { closeTab(it) }; saveTabs() } }
            private fun order(site: Boolean, priv: Boolean): List<Int> { val its = this@MainActivity.tabs.map { TabTools.Item(it.url, it.pinned, it.priv) }; return if (site) TabTools.sortBySite(its, priv) else TabTools.sortByTitle(its, this@MainActivity.tabs.map { it.title }, priv) }
            override fun canSort(site: Boolean, priv: Boolean): Boolean { val k = this@MainActivity.tabs.count { it.priv == priv }; return k > 1 && order(site, priv) != this@MainActivity.tabs.indices.toList() }
            override fun sort(site: Boolean, priv: Boolean) { runOnUiThread { val ord = order(site, priv); val snap = tabs.toList(); tabs.clear(); ord.forEach { tabs.add(snap[it]) }; saveTabs() } }
            override fun siteGroupCount(): Pair<Int, Int> { val t = this@MainActivity.tabs; val sg = TabTools.siteGroups(t.map { TabTools.Item(it.url, it.pinned, it.priv) }, t.map { it.group != null }, false); return sg.size to sg.sumOf { it.second.size } }
            override fun groupBySite() { runOnUiThread { val snap = tabs.toList(); TabTools.siteGroups(snap.map { TabTools.Item(it.url, it.pinned, it.priv) }, snap.map { it.group != null }, false).forEach { (host, idx) -> val id = "g" + System.currentTimeMillis() + "_" + groups.size; groups.add(Group(id, host, groupColors[groups.size % groupColors.size], false)); idx.forEach { snap[it].group = id } }; saveTabs() } }
            override fun closedCount() = closedTabs.size
            override fun reopenClosed() { runOnUiThread { val (e, rest) = ClosedTabs.pop(closedTabs); closedTabs = rest; if (e != null) newTab(false, e.url) } }
            override fun curInKind(priv: Boolean) = tabs.contains(cur) && cur.priv == priv
            override fun bookmarkTabs(hs: List<Int>) { runOnUiThread { var l = Bookmarks.decode(prefs.getString("bookmarks", null)); var n = 0; hs.mapNotNull { find(it) }.filter { Bookmarks.valid(it.url) }.forEach { l = Bookmarks.add(l, Bookmarks.Entry(it.title, it.url)); n++ }; if (BookmarkStore.put(prefs, "bookmarks", l)) Toast.makeText(this@MainActivity, L.f(R.string.sf_bookmarks_saved_n, n), Toast.LENGTH_SHORT).show() } }
            override fun shareTabs(hs: List<Int>): Boolean { val text = hs.mapNotNull { find(it) }.map { it.url }.filter { it.startsWith("https://") || it.startsWith("http://") }.joinToString("\n"); if (text.isEmpty()) return false; runOnUiThread { startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text), L.t(R.string.s_share_tabs))) }; return true }
            private fun notBm() = TabTools.notYetBookmarked(Bookmarks.decode(prefs.getString("bookmarks", null)), this@MainActivity.tabs.filter { !it.priv }.map { Bookmarks.Entry(it.title, it.url) })
            override fun bookmarkAllCount() = notBm().size
            override fun bookmarkAll() { runOnUiThread { val add = notBm(); var l = Bookmarks.decode(prefs.getString("bookmarks", null)); add.forEach { l = Bookmarks.add(l, it) }; if (BookmarkStore.put(prefs, "bookmarks", l)) Toast.makeText(this@MainActivity, L.t(R.string.s_bookmark_saved), Toast.LENGTH_SHORT).show() } }
            private fun links() = TabTools.openAllUrls(this@MainActivity.tabs.filter { !it.priv }.map { it.url }, Int.MAX_VALUE)
            override fun linkCount() = links().size
            override fun copyLinks() { runOnUiThread { val ls = links(); (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("links", ls.joinToString("\n"))); Toast.makeText(this@MainActivity, L.f(R.string.sf_links_copied, ls.size), Toast.LENGTH_SHORT).show() } }
            override fun shareLinks() { runOnUiThread { val ls = links(); if (ls.isNotEmpty()) shareText(ls.joinToString("\n")) } }
            override fun canSaveSession() = TabSessions.cleanUrls(this@MainActivity.tabs.filter { !it.priv }.map { it.url }).isNotEmpty()
            override fun saveSession(name: String): Boolean { if (BackupGuard.blocked(prefs)) { runOnUiThread { Toast.makeText(this@MainActivity, L.t(R.string.s_bk_pending), Toast.LENGTH_LONG).show() }; return false }
                val u = TabSessions.cleanUrls(this@MainActivity.tabs.filter { !it.priv }.map { it.url }); prefs.edit().putString("sessions", TabSessions.encode(TabSessions.add(TabSessions.decode(prefs.getString("sessions", null)), name, u, System.currentTimeMillis()))).apply()
                runOnUiThread { Toast.makeText(this@MainActivity, L.f(R.string.sf_session_saved, u.size), Toast.LENGTH_SHORT).show() }; return true }
            override fun sessionCount() = TabSessions.decode(prefs.getString("sessions", null)).size
            private fun stale(age: Int) = StaleTabs.pick(this@MainActivity.tabs.map { StaleTabs.Item(it.lastUsed, it.pinned, it.priv, it === cur) }, System.currentTimeMillis(), StaleTabs.AGES_MS[age]).map { this@MainActivity.tabs[it] }
            override fun staleCount(age: Int) = if (age in StaleTabs.AGES_MS.indices) stale(age).size else 0
            override fun closeStale(age: Int) { runOnUiThread { if (age in StaleTabs.AGES_MS.indices) { stale(age).forEach { thumbs.remove(it); closeTab(it) }; saveTabs() } } }
            override fun tabMenu(h: Int): List<Triple<String, String, Boolean>> { val t = find(h) ?: return emptyList(); val r = ArrayList<Triple<String, String, Boolean>>()
                val its = tabs.map { TabTools.Item(it.url, it.pinned, it.priv) }; val idx = tabs.indexOf(t)
                if (Bookmarks.valid(t.url)) r.add(Triple("dup", L.t(R.string.s_duplicate_tab), false))
                if (tabs.count { it.priv == t.priv } > 1) r.add(Triple("others", L.t(R.string.s_close_other_tabs), true))
                val sv = TabTools.sameSiteIndexes(its, idx); val host = TabTools.hostOf(t.url)
                if (host != null && sv.size >= 2) r.add(Triple("site", L.f(R.string.sf_close_site_tabs, host, sv.size), true))
                val aft = TabTools.closeAround(its, idx, true); val bef = TabTools.closeAround(its, idx, false)
                if (aft.isNotEmpty()) r.add(Triple("after", L.f(R.string.sf_close_after, aft.size), true))
                if (bef.isNotEmpty()) r.add(Triple("before", L.f(R.string.sf_close_before, bef.size), true))
                val same = its.indices.filter { its[it].priv == t.priv }
                if (same.size > 1 && same.first() != idx) r.add(Triple("start", L.t(R.string.s_move_tab_start), false))
                if (same.size > 1 && same.last() != idx) r.add(Triple("end", L.t(R.string.s_move_tab_end), false))
                if (!t.priv && Bookmarks.valid(t.url)) { r.add(Triple("copy", L.t(R.string.s_copy_link), false)); r.add(Triple("share", L.t(R.string.s_share_link), false)) }
                r.add(Triple("mute", L.t(if (MuteCtl.isMuted(t.session)) R.string.s_tab_unmute else R.string.s_tab_mute), false))
                if (t.group != null) r.add(Triple("ungroup", L.t(R.string.s_remove_from_group), false))
                return r }
            override fun tabDo(h: Int, id: String) { val t = find(h) ?: return; runOnUiThread { val its = tabs.map { TabTools.Item(it.url, it.pinned, it.priv) }; val idx = tabs.indexOf(t)
                fun mv(toEnd: Boolean) { val ord = TabTools.moveTab(its, idx, toEnd); val snap = tabs.toList(); tabs.clear(); ord.forEach { tabs.add(snap[it]) }; saveTabs() }
                when (id) {
                    "dup" -> if (Bookmarks.valid(t.url)) newTab(t.priv, t.url)
                    "others" -> { tabs.filter { it !== t && it.priv == t.priv && !it.pinned }.forEach { closeTab(it) }; switchTo(t); saveTabs() }
                    "site" -> { TabTools.sameSiteIndexes(its, idx).map { tabs[it] }.forEach { closeTab(it) }; saveTabs() }
                    "after" -> { TabTools.closeAround(its, idx, true).map { tabs[it] }.forEach { closeTab(it) }; saveTabs() }
                    "before" -> { TabTools.closeAround(its, idx, false).map { tabs[it] }.forEach { closeTab(it) }; saveTabs() }
                    "start" -> mv(false); "end" -> mv(true)
                    "copy" -> if (!t.priv && Bookmarks.valid(t.url)) copyLink(t.url)
                    "share" -> if (!t.priv && Bookmarks.valid(t.url)) shareLink(t.url)
                    "mute" -> Toast.makeText(this@MainActivity, L.t(when (MuteCtl.toggle(t.session)) { MuteCtl.Result.MUTED_NOW -> R.string.s_tab_muted; MuteCtl.Result.MUTE_PENDING -> R.string.s_tab_mute_pending; MuteCtl.Result.UNMUTED -> R.string.s_tab_unmuted }), Toast.LENGTH_LONG).show()
                    "ungroup" -> { t.group = null; pruneGroups(); saveTabs() }
                } } }
            override fun authPrivate(done: () -> Unit) { runOnUiThread { if (privAllowedNow()) done() else authenticate { done() } } }
            override fun columns() = TabTools.gridColumns(prefs.getInt("grid_cols", 2))
            override fun renameGroup(gid: String, name: String) { runOnUiThread { groups.firstOrNull { it.id == gid }?.name = name; saveTabs() } }
            override fun recolorGroup(gid: String) { runOnUiThread { groups.firstOrNull { it.id == gid }?.let { g -> g.color = groupColors[(groupColors.indexOf(g.color) + 1) % groupColors.size] }; saveTabs() } }
            override fun ungroup(gid: String) { runOnUiThread { tabs.filter { it.group == gid }.forEach { it.group = null }; groups.removeAll { it.id == gid }; saveTabs() } }
            override fun clearHistoryAsk() { runOnUiThread { confirmClearHistory() } }
            override fun openAddr(addr: String) { runOnUiThread { load(addr) } }
            override fun groupWithCurrent(name: String, priv: Boolean) { runOnUiThread { val id = "g" + System.currentTimeMillis(); groups.add(Group(id, name, groupColors[groups.size % groupColors.size], priv)); cur.group = id; saveTabs() } }
        }
        InternalDocs.copyNote = { x -> (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("note", x)); Toast.makeText(this, L.t(R.string.s_copied), Toast.LENGTH_SHORT).show() }
        InternalDocs.curPrivate = { cur.priv }
        InternalDocs.closedReopen = { i, url -> val l = closedTabs; if (i < l.size && l[i].url == url) { closedTabs = ClosedTabs.removeAt(l, i); newTab(false, url) } }
        InternalDocs.closedReopenAll = { val all = closedTabs; closedTabs = emptyList(); all.reversed().forEach { newTab(false, it.url) } }
        InternalDocs.nameTag = { runOnUiThread { updateNameTag() } }
        InternalDocs.authOff = { val km = getSystemService(android.app.KeyguardManager::class.java)
            val i = try { if (km?.isDeviceSecure == true) km.createConfirmDeviceCredentialIntent(L.t(R.string.s_turn_off_private_tab_lock), L.t(R.string.s_use_your_phone_screen_lock)) else null } catch (e: Exception) { null }
            if (i == null) Toast.makeText(this, L.t(R.string.s_set_a_phone_screen_lock_first), Toast.LENGTH_LONG).show() else try { offAuth.launch(i) } catch (e: Exception) { } }
        InternalDocs.requestLocation = { solarPerm.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION) }
    }
    private fun showDocPage(pg: InternalPages.Page, addr: String, replace: Boolean = false): Boolean {
        if (!::cur.isInitialized || !InternalDocs.has(pg)) return false
        installDocHosts()
        InternalDocs.redraw = { runOnUiThread { if (::cur.isInitialized && InternalDoc.pageOf(cur.url) == InternalDocs.nameOf(pg)) showDocPage(pg, addr, true) } }
        val d = InternalDocs.build(this, pg, addr) ?: return false
        val u = InternalDoc.url(d); lastDocLoad = u
        if (pg == InternalPages.Page.DOWNLOADS) scheduleDownloadsRefresh()
        if (replace) cur.session.load(org.mozilla.geckoview.GeckoSession.Loader().uri(u).flags(org.mozilla.geckoview.GeckoSession.LOAD_FLAGS_REPLACE_HISTORY)) else cur.session.loadUri(u)
        urlBox.setText(addr)
        return true
    }
    /** An internal page shown from history, restored or reloaded carries the values of the moment it was built. Rebuild it from the current state and swap it in place (same entry, no new history). Never loops: only when the rebuilt address differs. */
    internal fun refreshDoc(tab: Tab): Boolean {
        if (!::cur.isInitialized || tab !== cur || !InternalDoc.isDocUrl(tab.url)) return false
        val j = InternalDoc.parse(tab.url) ?: return false
        val pg = InternalPages.Page.values().firstOrNull { InternalDocs.nameOf(it) == j.optString("p") } ?: return false
        val fresh = InternalDocs.build(this, pg, j.optString("a").ifEmpty { InternalDocs.addrOf(pg) }) ?: return false
        if (InternalDoc.url(fresh) == tab.url) return false
        return showDocPage(pg, fresh.addr, true)
    }
    /** A tap inside an internal page: a control (tiwari://do), a licence text, or a link to another internal address. Nothing else is accepted. */
    internal fun internalDocRequest(tab: Tab, s: GeckoSession, uri: String) {
        if (!::cur.isInitialized || tab !== cur) return
        val act = InternalDoc.actOf(uri)
        if (act != null) {
            val pg = InternalPages.Page.values().firstOrNull { InternalDocs.nameOf(it) == InternalDoc.pageOf(tab.url) } ?: return
            if (InternalDocs.act(this, pg, act.key, act.value)) showDocPage(pg, InternalDoc.parse(tab.url)?.optString("a").orEmpty().ifEmpty { InternalDocs.addrOf(pg) }, true)
            return
        }
        if (uri.startsWith("tiwari://license?")) {
            val f = android.net.Uri.parse(uri).getQueryParameter("f")
            if (f != null && f in InternalDocs.LICENSE_FILES) { s.loadUri(InternalDoc.LICENSE_BASE + f); urlBox.setText("tiwari://license/$f") }
            return
        }
        if (InternalPages.resolve(uri) != null || ChromeAddresses.resolve(uri) != null) load(uri)
    }

    /** TEST BUILD ONLY. Three synthetic notes of the maximum 20,000 characters, to make an opened note's document large. Never reachable in a release. */
    private fun seedBigNotes() {
        if (!Cfg.TEST_BUILD) return
        val now = System.currentTimeMillis()
        val l = (1..3).map { n -> Notes.Note(now + n, ("SAMPLE-fixture-not-real big note %d ".format(n) + "lorem ipsum ".repeat(1700)).take(Notes.MAX_CHARS), now + n) }
        TestEvidence.log("seed_big saved=" + Notes.save(this, l) + " n=" + l.size + " bytes=" + l.sumOf { it.text.toByteArray().size })
    }

    /** TEST BUILD ONLY. 60 synthetic notes of ~2,000 characters each (about 120,000 bytes, more than one page of 62,000 bytes and more than 40 blocks). Replaces the notes of a fresh test install; never reachable in a release. */
    private fun seedSyntheticNotes() {
        if (!Cfg.TEST_BUILD) return
        val now = System.currentTimeMillis()
        val l = (1..60).map { n -> Notes.Note(now + n, ("SAMPLE-fixture-not-real note %02d ".format(n) + "lorem ipsum ".repeat(170)).take(2000), now + n) }
        TestEvidence.log("seed_notes saved=" + Notes.save(this, l) + " n=" + l.size + " bytes=" + l.sumOf { it.text.toByteArray().size })
    }

    /** TEST BUILD ONLY. Reads its own clipboard and compares it with the last passgen copy held by SecureTestHooks; logs only a match boolean and lengths, never the text. Inert in every release build (Cfg.TEST_BUILD false, host-asserted). */
    private fun clipCheck() {
        if (!Cfg.TEST_BUILD) return
        val txt = try { val c = (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).primaryClip; if (c != null && c.itemCount > 0) c.getItemAt(0).coerceToText(this)?.toString() else null } catch (e: Exception) { null }
        SecureTestHooks.readback(true, txt)?.let { TestEvidence.log(it) }
    }

    /** TEST BUILD ONLY. Loads our secure page in a detached session that is not the current tab, so the extension page really tries to connect from a non-current session. Expected: the gate logs port_refused and nothing is served (no msg_ok, no hello). */
    private fun probeStaleSecure() {
        if (!Cfg.TEST_BUILD) return
        val u = secureUrlFor(secureBridge.pageUrl, InternalPages.Page.NOTES) ?: run { TestEvidence.log("probe_stale_no_url"); return }
        try {
            val sess = GeckoSession(GeckoSessionSettings.Builder().build()); secureBridge.attach(sess); sess.open(runtime!!)
            TestEvidence.log("probe_stale_attempt"); sess.loadUri(u)
            urlBox.postDelayed({ try { sess.close() } catch (e: Exception) { }; TestEvidence.log("probe_stale_closed") }, 8000)
        } catch (e: Exception) { TestEvidence.log("probe_stale_failed") }
    }

    /** The secure extension installs asynchronously at startup. An internal page requested before it is ready waits briefly, then says so with an explicit retry - never a silent native screen, never a blank tab. */
    private fun openSecureWhenReady(pg: InternalPages.Page, tab: Tab, left: Int = 8) {
        if (tab !in tabs) return
        if (secureUrlFor(secureBridge.pageUrl, pg) != null) { if (tab === cur) openInternal(pg); return }
        if (left <= 0) { if (tab === cur) secureOpenFailed(pg); return }
        urlBox.postDelayed({ openSecureWhenReady(pg, tab, left - 1) }, 250)
    }
    private fun secureOpenFailed(pg: InternalPages.Page) {
        val label = InternalPages.listed.firstOrNull { it.second == pg }?.first ?: InternalDocs.nameOf(pg)
        AlertDialog.Builder(this).setTitle(label).setMessage(L.t(R.string.s_secure_page_unavailable))
            .setPositiveButton(L.t(R.string.s_try_again)) { _, _ -> openInternal(pg) }
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
    }

    private fun openInternal(pg: InternalPages.Page, addr: String = InternalDocs.addrOf(pg)) {
        InternalDocs.clearDraft()
        when (val a = secureOpenOf(secureBridge.pageUrl, pg, cur.priv, Cfg.SECURE_PAGES)) {
            is SecureOpen.Load -> { installDocHosts(); InternalDocs.redraw = { InternalDocs.pushRefresh?.invoke() }; cur.session.loadUri(a.url); return }
            SecureOpen.Wait -> { openSecureWhenReady(pg, cur); return }
            SecureOpen.PrivateRefused -> TestEvidence.log("secure_private_refused page=" + InternalDocs.nameOf(pg))
            SecureOpen.NotSecure -> { }
        }
        if (showDocPage(pg, addr)) return
        fun settingsPage(p: String, dlg: String? = null) = settingsLauncher.launch(android.content.Intent(this, SettingsActivity::class.java).putExtra("page", p).putExtra("dlg", dlg))
        when (pg) {
            InternalPages.Page.SETTINGS -> openSettings()
            InternalPages.Page.HISTORY -> if (cur.priv) Toast.makeText(this, L.t(R.string.s_not_saved_to_history), Toast.LENGTH_SHORT).show() else historyLauncher.launch(android.content.Intent(this, HistoryActivity::class.java))
            InternalPages.Page.DOWNLOADS -> showDownloads()
            InternalPages.Page.BOOKMARKS -> showBookmarks()
            InternalPages.Page.FLAGS, InternalPages.Page.ABOUT, InternalPages.Page.SITES, InternalPages.Page.PRIVACY, InternalPages.Page.ACCESS,
            InternalPages.Page.APPEARANCE, InternalPages.Page.LANG, InternalPages.Page.AUTOFILL, InternalPages.Page.NOTIF,
            InternalPages.Page.BLOCKED, InternalPages.Page.PERMS, InternalPages.Page.GUIDE, InternalPages.Page.BROWSING, InternalPages.Page.HOMEPAGE,
            InternalPages.Page.DLSET, InternalPages.Page.TABSET, InternalPages.Page.APPLANG, InternalPages.Page.ABOUTME -> settingsPage(pg.settingsPage!!, pg.dialog)
            InternalPages.Page.NOTES -> if (cur.priv) Toast.makeText(this, L.t(R.string.s_notes_normal_only), Toast.LENGTH_SHORT).show() else startActivity(android.content.Intent(this, NotesActivity::class.java))
            InternalPages.Page.READ_LATER -> if (cur.priv) Toast.makeText(this, L.t(R.string.s_not_saved_to_history), Toast.LENGTH_SHORT).show() else showReadLater()
            InternalPages.Page.CLOSED -> if (cur.priv) Toast.makeText(this, L.t(R.string.s_not_saved_to_history), Toast.LENGTH_SHORT).show() else showRecentlyClosed()
            InternalPages.Page.SESSIONS -> if (cur.priv) Toast.makeText(this, L.t(R.string.s_not_saved_to_history), Toast.LENGTH_SHORT).show() else showSessions()
            InternalPages.Page.PASSGEN -> startActivity(android.content.Intent(this, PasswordActivity::class.java))
            InternalPages.Page.OFFLINE -> if (cur.priv) Toast.makeText(this, L.t(R.string.s_off_normal_only), Toast.LENGTH_SHORT).show() else startActivity(android.content.Intent(this, OfflineActivity::class.java))
            InternalPages.Page.TABS -> showTabs()
            InternalPages.Page.DINO -> startActivity(android.content.Intent(this, RunnerActivity::class.java))
            InternalPages.Page.STORAGE -> startActivity(android.content.Intent(this, StorageActivity::class.java))
            InternalPages.Page.APPACCESS -> startActivity(android.content.Intent(this, AppAccessActivity::class.java))
            InternalPages.Page.REMINDERS -> showReminders()
            InternalPages.Page.TIDY, InternalPages.Page.DLRULES, InternalPages.Page.LINKCLEAN, InternalPages.Page.QRCODE, InternalPages.Page.CALC, InternalPages.Page.STARTSITES -> Unit   // in-tab page only (no native screen)
            InternalPages.Page.CRASHES -> settingsPage(pg.settingsPage!!, pg.dialog)
            InternalPages.Page.LIST -> AlertDialog.Builder(this).setTitle(L.t(R.string.s_internal_pages))
                .setItems(InternalPages.listed.map { it.first }.toTypedArray()) { _, i -> openInternal(InternalPages.listed[i].second) }
                .setNegativeButton(L.t(R.string.s_cancel), null).show()
        }
    }

    /** A PDF from the engine viewer's Save. A private tab must first get an explicit yes (Downloads is visible to other apps); no answer in 90 s, a cancel, or a closed tab closes the stream and writes nothing. */
    internal fun handleViewerPdf(t: Tab, response: org.mozilla.geckoview.WebResponse, name: String) {
        fun close() { try { response.body?.close() } catch (e: Exception) {} }
        fun go() { if (t in tabs) saveViewerPdf(response, name) else { close(); Toast.makeText(this, L.t(R.string.s_pdf_save_failed), Toast.LENGTH_LONG).show() } }
        if (!t.priv) { go(); return }
        var yes = false
        val dlg = android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_pdf_private_title)).setMessage(L.t(R.string.s_pdf_private_msg) + "\n" + name)
            .setPositiveButton(L.t(R.string.s_pdf_to_downloads)) { _, _ -> yes = true }.setNegativeButton(L.t(R.string.s_cancel), null)
            .setOnDismissListener { if (yes) go() else close() }.show()
        android.os.Handler(mainLooper).postDelayed({ if (dlg.isShowing) dlg.dismiss() }, 90000)
    }

    private fun saveViewerPdf(response: org.mozilla.geckoview.WebResponse, name: String) {
        val input = response.body
        if (input == null) { Toast.makeText(this, L.t(R.string.s_pdf_save_failed), Toast.LENGTH_LONG).show(); return }
        val expected = PdfSave.expectedLength(response.headers)
        val sink = object : PdfSave.Sink {
            var uri: android.net.Uri? = null; var file: java.io.File? = null
            override fun open(): java.io.OutputStream {
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    val v = android.content.ContentValues().apply { put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name); put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/pdf"); put(android.provider.MediaStore.Downloads.IS_PENDING, 1) }
                    uri = contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: throw java.io.IOException("no uri")
                    return contentResolver.openOutputStream(uri!!) ?: throw java.io.IOException("no stream")
                }
                val d = getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: throw java.io.IOException("no dir")
                file = java.io.File(d, name); return file!!.outputStream()
            }
            override fun commit(): Boolean {
                val u = uri ?: return file != null
                return contentResolver.update(u, android.content.ContentValues().apply { put(android.provider.MediaStore.Downloads.IS_PENDING, 0) }, null, null) > 0
            }
            override fun discard(): Boolean {
                val u = uri; val f = file
                if (u != null) return contentResolver.delete(u, null, null) > 0
                return f == null || f.delete() || !f.exists()
            }
        }
        Thread {
            val r = PdfSave.run(input, sink, expected)
            runOnUiThread { Toast.makeText(this, when (r) { PdfSave.Outcome.Saved -> L.f(R.string.sf_pdf_saved, name); is PdfSave.Outcome.Failed -> if (r.partialLeft) L.f(R.string.sf_pdf_partial_left, name) else L.t(R.string.s_pdf_save_failed) }, Toast.LENGTH_LONG).show() }
        }.start()
    }

    private fun savePdf() {
        val name = "Tiwari-" + java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date()) + ".pdf"
        try {
            session.saveAsPdf().then({ stream: java.io.InputStream? ->
                try {
                    if (stream == null) throw java.io.IOException("no pdf")
                    stream.use { input ->
                        if (android.os.Build.VERSION.SDK_INT >= 29) {
                            val v = android.content.ContentValues().apply { put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name); put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/pdf") }
                            val u = contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: throw java.io.IOException("no uri")
                            contentResolver.openOutputStream(u)!!.use { out -> input.copyTo(out) }
                        } else {
                            val d = getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: throw java.io.IOException("no dir")
                            java.io.File(d, name).outputStream().use { out -> input.copyTo(out) }
                        }
                    }
                    runOnUiThread { Toast.makeText(this, L.f(R.string.sf_pdf_saved, name), Toast.LENGTH_LONG).show() }
                } catch (e: Exception) { runOnUiThread { Toast.makeText(this, L.t(R.string.s_pdf_failed), Toast.LENGTH_LONG).show() } }
                org.mozilla.geckoview.GeckoResult.fromValue<Void>(null)
            }, { _: Throwable -> runOnUiThread { Toast.makeText(this, L.t(R.string.s_pdf_failed), Toast.LENGTH_LONG).show() }; org.mozilla.geckoview.GeckoResult.fromValue<Void>(null) })
        } catch (e: Exception) { Toast.makeText(this, L.t(R.string.s_pdf_failed), Toast.LENGTH_LONG).show() }
    }

    /** Info only: requests the engine's own tracking protection blocked on this page. It does not include uBlock Origin blocks, and it is not a Brave-Shields-style per-site switch (this engine version has no per-site exception call). */
    private fun shieldsRow(): android.view.View =
        sheetRow("@ic_info", L.t(R.string.s_engine_tracking_protection), L.f(R.string.sf_shields_sub, cur.blocks.count), {})

    private fun toggleDesktop() {
        val t = cur
        t.desktop = !t.desktop
        t.session.settings.setUserAgentMode(if (t.desktop) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
        t.session.settings.setViewportMode(if (t.desktop) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE)
        if (isStartPageUrl(t.url)) t.session.loadUri(homeUrl(t.desktop)) else t.session.reload()   // the start page learns the mode from its address; other pages just reload as before
        Toast.makeText(this, if (t.desktop) L.t(R.string.s_desktop_site) else L.t(R.string.s_mobile_site), Toast.LENGTH_SHORT).show()
    }

    private var imeUp = false
    /** The ~Name tag sits at the bottom right of the page area; with the keyboard open it lands on the home search field, so it hides while the keyboard is up. */
    private fun watchKeyboard() {
        val root = window.decorView
        root.viewTreeObserver.addOnGlobalLayoutListener {
            val up = androidx.core.view.ViewCompat.getRootWindowInsets(root)?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) ?: false
            if (up != imeUp) { imeUp = up; updateNameTag() }
        }
    }

    private fun updateNameTag() = runOnUiThread {
        val n = prefs.getString("name", "") ?: ""
        val tag = findViewById<android.widget.TextView>(R.id.nameTag)
        val home = ::cur.isInitialized && !cur.priv && isStartPageUrl(cur.url)
        tag.visibility = if (n.isNotBlank() && home && !imeUp) android.view.View.VISIBLE else android.view.View.GONE
        tag.text = "~" + n
    }

    /** One-time name screen (also used to rename from Settings). The name stays on this phone. */
    private fun askName(next: () -> Unit) {
        val dp = resources.displayMetrics.density
        val box = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding((24 * dp).toInt(), (8 * dp).toInt(), (24 * dp).toInt(), 0) }
        box.addView(android.widget.TextView(this).apply { text = L.t(R.string.s_what_should_we_call_you); textSize = 22f; setTextColor(if (Theme.dark(this@MainActivity)) 0xFFFFFFFF.toInt() else 0xFF1E1B4B.toInt()); setTypeface(typeface, android.graphics.Typeface.BOLD) })
        box.addView(android.widget.TextView(this).apply { text = L.t(R.string.s_your_name_shows_at_the_bottom)
            textSize = 14f; setTextColor(if (Theme.dark(this@MainActivity)) 0xFFB4B6C4.toInt() else 0xFF4B5563.toInt()); setPadding(0, (8 * dp).toInt(), 0, (12 * dp).toInt()) })
        val et = EditText(this).apply { setTextColor(if (Theme.dark(this@MainActivity)) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()); setHintTextColor(0xFF80838F.toInt()); hint = L.t(R.string.s_your_name); setText(prefs.getString("name", "") ?: ""); filters = arrayOf(android.text.InputFilter.LengthFilter(30)); setSingleLine(true) }
        box.addView(et)
        val dlg = AlertDialog.Builder(this).setView(box).setCancelable(false)
            .setNegativeButton(L.t(R.string.s_skip)) { _, _ -> if (prefs.getString("name", null) == null) prefs.edit().putString("name", "").apply(); updateNameTag(); next() }
            .setPositiveButton(L.t(R.string.s_continue)) { _, _ ->
                val n = et.text.toString().trim()
                prefs.edit().putString("name", n).apply(); updateNameTag()
                next() }
            .create()
        dlg.setOnShowListener {
            dlg.window?.setBackgroundDrawable(android.graphics.drawable.GradientDrawable().apply { setColor(if (Theme.dark(this@MainActivity)) 0xFF262626.toInt() else 0xFFFFFFFF.toInt()); cornerRadius = (if (Look.fresh(this@MainActivity)) 28 else 24) * dp })
            listOf(dlg.getButton(AlertDialog.BUTTON_NEGATIVE), dlg.getButton(AlertDialog.BUTTON_POSITIVE)).forEach { b -> b.setTextColor(Look.accentFill(this)); b.isAllCaps = false }
        }
        dlg.show()
    }

}

/** Which open tab to show after closing the current one (privs = private flags of the tabs that REMAIN, non-empty). Closing a private tab while other private tabs remain stays in private (latest remaining private one); closing the LAST private tab lands on the normal tab last shown (lastNormalIndex), or the latest normal tab when that is unknown; closing a normal tab keeps the old previously-created rule. Kept pure so tests can pin it. */
internal fun pickAfterClose(privs: List<Boolean>, closedIndex: Int, closedPriv: Boolean, lastNormalIndex: Int): Int {
    if (closedPriv) {
        val otherPriv = privs.lastIndexOf(true)
        if (otherPriv >= 0) return otherPriv
        if (lastNormalIndex in privs.indices) return lastNormalIndex
        return privs.size - 1   // everything left is normal: the latest one
    }
    return maxOf(0, closedIndex - 1)
}

/** The tab overview shows the Private category only while at least one private tab is open (user request; the new-private entry point stays on the start screen and in the main menu). Kept pure so tests can pin it. */
internal fun privateSegmentVisible(privCount: Int): Boolean = privCount > 0

/** Tab-overview enter motion: fade + gentle zoom-in, the smoothness reference from the user's video. Applied to the grid content view; fraction semantics pinned so renders can prove real intermediate states. */
internal object TabGridTransition {
    const val DURATION_MS = 180L
    const val SCALE_FROM = 0.92f
    const val ALPHA_FROM = 0.25f
    fun applyProgress(v: android.view.View, fraction: Float) {
        val f = fraction.coerceIn(0f, 1f)
        v.alpha = ALPHA_FROM + (1f - ALPHA_FROM) * f
        val s = SCALE_FROM + (1f - SCALE_FROM) * f
        v.scaleX = s; v.scaleY = s
    }
    fun animateIn(v: android.view.View) {
        applyProgress(v, 0f)
        val a = android.animation.ValueAnimator.ofFloat(0f, 1f)
        a.duration = DURATION_MS
        a.interpolator = android.view.animation.DecelerateInterpolator()
        a.addUpdateListener { applyProgress(v, it.animatedValue as Float) }
        v.post { a.start() }   // after first layout so scale pivots are real
    }
}

/** True when a dead Gecko session must be reopened immediately: only the tab on screen AND only while the app is in front. Everything else waits for return (pinned by RestartDeferTest). */
internal fun reopenNow(isCurrent: Boolean, inForeground: Boolean): Boolean = isCurrent && inForeground

/** True when the tab grid showing kind shownPriv has nothing left after a close: the grid must dismiss so the tab closeTab switched to is revealed (closing the last private tab lands on the last-used normal tab). Kept pure so tests can pin it. */
internal fun gridEmptyAfterClose(privsRemaining: List<Boolean>, shownPriv: Boolean): Boolean = privsRemaining.none { it == shownPriv }

/** Which open normal tab to return to from private mode (menu "Back to normal tab", lock cover): the normal tab last shown, else the latest-created normal one. -1 when no normal tab is open. Kept pure so tests can pin it. */
internal fun pickReturnNormal(privs: List<Boolean>, lastNormalIndex: Int): Int {
    if (lastNormalIndex in privs.indices && !privs[lastNormalIndex]) return lastNormalIndex
    return privs.lastIndexOf(false)
}

/** Fling filter for the top-bar swipe tab switch: horizontal enough, far enough, fast enough. Kept pure so tests can pin it. */
internal fun swipeSwitchOk(dx: Float, dy: Float, vx: Float, minDistPx: Int, minVelPx: Int): Boolean {
    val ax = kotlin.math.abs(dx)
    return ax >= minDistPx && ax >= kotlin.math.abs(dy) * 1.5f && kotlin.math.abs(vx) >= minVelPx
}
