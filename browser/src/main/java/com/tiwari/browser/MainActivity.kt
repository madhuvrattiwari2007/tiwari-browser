package com.tiwari.browser

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.tiwari.core.Cloud
import org.mozilla.geckoview.ContentBlocking
import java.net.HttpURLConnection
import java.net.URL
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import java.net.URLEncoder
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    class Tab(val session: GeckoSession, val priv: Boolean) { var url = ""; var title = "New tab"; var canBack = false; var canFwd = false; var desktop = false }
    private val tabs = ArrayList<Tab>().also { openTabs = it }
    private lateinit var cur: Tab
    private val session get() = cur.session
    private lateinit var progressBar: android.widget.ProgressBar
    private lateinit var urlBox: EditText
    private var privateMode = false
    private val prefs by lazy { getSharedPreferences("tiwari", Context.MODE_PRIVATE) }

    private val settingsLauncher = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        when (r.data?.getStringExtra("action")) {
            "consent" -> askConsent()
            "off" -> turnOff(false)
            "delete" -> turnOff(true)
            "name" -> askName { }
            "history" -> historyLauncher.launch(android.content.Intent(this, HistoryActivity::class.java))
            "clear" -> { runtime?.storageController?.clearData(org.mozilla.geckoview.StorageController.ClearFlags.COOKIES or org.mozilla.geckoview.StorageController.ClearFlags.NETWORK_CACHE or org.mozilla.geckoview.StorageController.ClearFlags.IMAGE_CACHE or org.mozilla.geckoview.StorageController.ClearFlags.DOM_STORAGES)
                Toast.makeText(this, "Browsing data cleared", Toast.LENGTH_SHORT).show() }
        }
    }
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
    private val historyLauncher = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        val u = r.data?.getStringExtra("url")
        if (r.data?.getStringExtra("action") == "open" && u != null) { if (!cur.priv) cur.session.loadUri(u) else newTab(false, u) }
    }
    private fun openSettings() = settingsLauncher.launch(android.content.Intent(this, SettingsActivity::class.java))

    companion object {
        var runtime: GeckoRuntime? = null
        @Volatile var openTabs: List<Tab> = emptyList()
        /** Closes every private session so their (memory-only) data is discarded. Called when the task is swiped away. */
        fun discardPrivate() { try { openTabs.filter { it.priv }.forEach { it.session.close() } } catch (e: Exception) { } }
    }

    override fun onCreate(b: Bundle?) {
        try { startService(android.content.Intent(this, TaskWatch::class.java)) } catch (e: Exception) { }
        super.onCreate(b)
        Cloud.apiKey = BuildConfig.API_KEY
        Cloud.useEmulator(BuildConfig.EMU_HOST)
        setContentView(R.layout.main)
        urlBox = findViewById(R.id.url)
        progressBar = findViewById(R.id.progress)
        if (runtime == null) {
            val cb = ContentBlocking.Settings.Builder()
                .antiTracking(ContentBlocking.AntiTracking.AD or ContentBlocking.AntiTracking.ANALYTIC or
                    ContentBlocking.AntiTracking.SOCIAL or ContentBlocking.AntiTracking.CONTENT or ContentBlocking.AntiTracking.STP)
                .build()
            runtime = GeckoRuntime.create(this, GeckoRuntimeSettings.Builder().contentBlocking(cb).build())
            if (BuildConfig.UBLOCK) installUblock()
        }
        newTab(false)
        findViewById<android.view.View>(R.id.menu).setOnClickListener { showMenu() }
        findViewById<android.view.View>(R.id.back).setOnClickListener { goBackOrClose(false) }
        findViewById<android.view.View>(R.id.fwd).setOnClickListener { if (cur.canFwd) session.goForward() }
        findViewById<android.view.View>(R.id.reload).setOnClickListener { session.reload() }
        findViewById<android.view.View>(R.id.tabs).setOnClickListener { showTabs() }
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
        handleIntent(intent)
        if (!prefs.getBoolean("asked", false)) { if (prefs.getString("name", null) == null) askName { askConsent() } else askConsent() }   // first opening: name once, then consent, before any collection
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

    // Start page URL carrying the most-visited sites from local history in the fragment (normal tabs only; nothing preset, nothing from cookies)
    private fun homeUrl(): String {
        val sites = LocalHistory.topSites(this, 8)
        if (sites.isEmpty()) return "resource://android/assets/home.html"
        val a = org.json.JSONArray(); sites.forEach { a.put(org.json.JSONObject().put("h", it.first).put("u", it.second)) }
        return "resource://android/assets/home.html#s=" + android.util.Base64.encodeToString(a.toString().toByteArray(), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)
    }
    private fun newTab(priv: Boolean, startUrl: String? = null, existing: GeckoSession? = null): GeckoSession {
        val dd = prefs.getBoolean("desktopDefault", false)
        val sb = GeckoSessionSettings.Builder().usePrivateMode(priv)
        if (dd) sb.userAgentMode(GeckoSessionSettings.USER_AGENT_MODE_DESKTOP).viewportMode(GeckoSessionSettings.VIEWPORT_MODE_DESKTOP)
        val sess = existing ?: GeckoSession(sb.build())
        val tab = Tab(sess, priv)
        tab.desktop = dd
        sess.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onExternalResponse(s: GeckoSession, response: org.mozilla.geckoview.WebResponse) {
                // downloads: hand the link to Android's DownloadManager (public Downloads folder); no cookies are forwarded
                runOnUiThread { try {
                    val u = android.net.Uri.parse(response.uri)
                    if (u.scheme == "http" || u.scheme == "https") {
                        val name = android.webkit.URLUtil.guessFileName(response.uri, null, null)
                        val rq = android.app.DownloadManager.Request(u).setTitle(name)
                            .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                            .setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, name)
                        (getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager).enqueue(rq)
                        Toast.makeText(this@MainActivity, "Downloading " + name, Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) { Toast.makeText(this@MainActivity, "Download failed", Toast.LENGTH_SHORT).show() } }
            }
            override fun onCrash(s: GeckoSession) { recover(tab) }
            override fun onKill(s: GeckoSession) { recover(tab) }
            override fun onTitleChange(s: GeckoSession, title: String?) {
                if (!title.isNullOrBlank()) { tab.title = title; if (!tab.priv) LocalHistory.setTitle(applicationContext, tab.url, title) }
                if (title != null && title.startsWith("ADTEST")) android.util.Log.i("TIWARI", title)   // test page only
            }
        }
        sess.contentBlockingDelegate = object : ContentBlocking.Delegate {
            override fun onContentBlocked(s: GeckoSession, event: ContentBlocking.BlockEvent) {
                if (tab.url.startsWith("http://10.0.2.2")) android.util.Log.i("TIWARI", "blocked cat=" + event.antiTrackingCategory + " host=" + (android.net.Uri.parse(event.uri).host ?: "?"))
            }
        }
        sess.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStop(s: GeckoSession, success: Boolean) { android.util.Log.i("TIWARI", "pagestop success=" + success + " priv=" + tab.priv) }
            override fun onProgressChange(s: GeckoSession, progress: Int) {
                if (tab !== cur) return
                progressBar.progress = progress
                progressBar.visibility = if (progress in 1..99) android.view.View.VISIBLE else android.view.View.INVISIBLE
            }
        }
        sess.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onAlertPrompt(s: GeckoSession, p: GeckoSession.PromptDelegate.AlertPrompt): org.mozilla.geckoview.GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
                val r = org.mozilla.geckoview.GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                runOnUiThread { AlertDialog.Builder(this@MainActivity).setTitle(p.title ?: "Message from page").setMessage(p.message)
                    .setPositiveButton("OK") { _, _ -> r.complete(p.dismiss()) }.setOnCancelListener { r.complete(p.dismiss()) }.show() }
                return r
            }
            override fun onButtonPrompt(s: GeckoSession, p: GeckoSession.PromptDelegate.ButtonPrompt): org.mozilla.geckoview.GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
                val r = org.mozilla.geckoview.GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                runOnUiThread { AlertDialog.Builder(this@MainActivity).setTitle(p.title ?: "Confirm").setMessage(p.message)
                    .setPositiveButton("OK") { _, _ -> r.complete(p.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.POSITIVE)) }
                    .setNegativeButton("Cancel") { _, _ -> r.complete(p.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.NEGATIVE)) }
                    .setOnCancelListener { r.complete(p.dismiss()) }.show() }
                return r
            }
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
                android.util.Log.w("TIWARI", "loaderror code=" + error.code + " cat=" + error.category + " priv=" + tab.priv)   // no URL logged
                return null
            }
            override fun onLoadRequest(s: GeckoSession, request: GeckoSession.NavigationDelegate.LoadRequest): org.mozilla.geckoview.GeckoResult<org.mozilla.geckoview.AllowOrDeny>? {
                // tiwari:// links work only from the app's own start page (home.html); anything else is just denied
                if (request.uri.startsWith("tiwari://")) {
                    if (tab.url.startsWith("resource://android/assets/home")) runOnUiThread {
                        when (request.uri) {
                            "tiwari://private" -> newTab(true)
                            "tiwari://history" -> if (!tab.priv) historyLauncher.launch(android.content.Intent(this@MainActivity, HistoryActivity::class.java))
                        } }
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
                if (url != null) {
                    tab.url = url
                    updateNameTag()
                    if (tab === cur) { lastUrl = url; runOnUiThread { urlBox.setText(if (url.startsWith("resource://")) "" else url) } }
                    if (!tab.priv) LocalHistory.add(applicationContext, url, "")
                    record(url, tab.priv)        // privacy is decided per tab, so a private tab can never be recorded
                }
            }
        }
        if (existing == null) sess.open(runtime!!)   // a session handed to Gecko for target=_blank must stay unopened
        tabs.add(tab)
        switchTo(tab)
        if (existing == null) sess.loadUri(startUrl ?: (if (priv) "resource://android/assets/home_private.html" else homeUrl()))
        return sess
    }

    private fun recover(t: Tab) = runOnUiThread {
        t.session.open(runtime!!)
        if (t.url.isNotEmpty() && !t.priv) t.session.loadUri(t.url)
        if (t === cur) { urlBox.hint = "Tab restarted" }
    }

    override fun onNewIntent(i: android.content.Intent) { super.onNewIntent(i); handleIntent(i) }

    /** Links opened from other apps (VIEW http/https) open in a new normal tab. */
    private fun handleIntent(i: android.content.Intent?) {
        val d = i?.data
        if (i?.action == android.content.Intent.ACTION_VIEW && d != null && (d.scheme == "https" || d.scheme == "http")) {
            if (::cur.isInitialized && !cur.priv) cur.session.loadUri(d.toString()) else newTab(false, d.toString())
        }
    }

    private fun switchTo(t: Tab) {
        if (::cur.isInitialized && cur !== t) cur.session.setActive(false)   // background tabs stop rendering to save memory/battery
        cur = t
        t.session.setActive(true)
        privateMode = t.priv
        updateNameTag()
        findViewById<GeckoView>(R.id.gecko).setSession(t.session)
        urlBox.setText(t.url)
        progressBar.visibility = android.view.View.INVISIBLE
        val dark = t.priv
        findViewById<android.view.View>(R.id.topbar).setBackgroundColor(if (dark) 0xFF1F1F2E.toInt() else 0xFFFFFFFF.toInt())
        findViewById<android.view.View>(R.id.bottombar).setBackgroundColor(if (dark) 0xFF1F1F2E.toInt() else 0xFFFFFFFF.toInt())
        urlBox.setBackgroundResource(if (dark) R.drawable.pill_private else R.drawable.pill)
        urlBox.setTextColor(if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt())
        urlBox.hint = if (dark) "Private tab - not shared" else "Search or enter address"
        refreshNav()
    }

    private fun refreshNav() = runOnUiThread {
        findViewById<android.widget.TextView>(R.id.tabs).text = tabs.size.toString()
        val dark = privateMode
        val on = if (dark) 0xFFFFFFFF.toInt() else 0xFF2B2D3A.toInt(); val off = if (dark) 0x55FFFFFF else 0x442B2D3A
        findViewById<android.widget.TextView>(R.id.back).setTextColor(if (cur.canBack || tabs.size > 1) on else off)
        findViewById<android.widget.TextView>(R.id.fwd).setTextColor(if (cur.canFwd) on else off)
        findViewById<android.widget.TextView>(R.id.reload).setTextColor(on)
        findViewById<android.widget.TextView>(R.id.menu).setTextColor(on)
        findViewById<android.widget.TextView>(R.id.tabs).setTextColor(if (dark) 0xFFFFFFFF.toInt() else 0xFF4F46E5.toInt())
    }

    override fun onDestroy() {
        if (isFinishing) discardPrivate()
        super.onDestroy()
    }

    private fun closeTab(t: Tab) {
        val i = tabs.indexOf(t); tabs.remove(t); t.session.close()
        if (tabs.isEmpty()) newTab(false) else if (t === cur) switchTo(tabs[maxOf(0, i - 1)]) else refreshNav()
    }

    private fun goBackOrClose(fromSystem: Boolean) {
        if (cur.canBack) session.goBack()
        else if (tabs.size > 1) closeTab(cur)
        else if (fromSystem) moveTaskToBack(true)
    }

    // ---- Bottom sheets (menu and tabs): anchored directly above the bottom toolbar ----
    private var sheet: android.widget.PopupWindow? = null
    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun openSheet(build: (android.widget.LinearLayout) -> Unit) {
        sheet?.dismiss()
        val dark = privateMode
        val bg = if (dark) 0xFF262638.toInt() else 0xFFFFFFFF.toInt()
        val card = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(px(14), px(8), px(14), px(10))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(bg); val r = px(24).toFloat(); cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(px(1), if (dark) 0xFF3A3A52.toInt() else 0xFFE5E7EB.toInt())
            }
        }
        val handle = android.view.View(this).apply { background = android.graphics.drawable.GradientDrawable().apply { setColor(if (dark) 0xFF55556B.toInt() else 0xFFD1D5DB.toInt()); cornerRadius = px(2).toFloat() } }
        card.addView(handle, android.widget.LinearLayout.LayoutParams(px(36), px(4)).apply { gravity = android.view.Gravity.CENTER_HORIZONTAL; bottomMargin = px(8) })
        build(card)
        val pw = android.widget.PopupWindow(card, android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, true)
        pw.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        pw.isOutsideTouchable = true
        pw.elevation = px(16).toFloat()
        pw.animationStyle = android.R.style.Animation_InputMethod
        sheet = pw
        val root = findViewById<android.view.View>(R.id.root)
        val bar = findViewById<android.view.View>(R.id.bottombar)
        pw.showAtLocation(root, android.view.Gravity.BOTTOM or android.view.Gravity.START, 0, bar.height + root.paddingBottom)
    }

    private fun sheetText(t: String, sz: Float, col: Int, bold: Boolean = false) = android.widget.TextView(this).apply {
        text = t; textSize = sz; setTextColor(col); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun sheetRow(icon: String, label: String, sub: String?, onTap: () -> Unit, trailing: android.view.View? = null, danger: Boolean = false): android.view.View {
        val dark = privateMode
        val ink = if (danger) 0xFFDC2626.toInt() else if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()
        val subInk = if (dark) 0xFFB4B6C4.toInt() else 0xFF6B7280.toInt()
        val row = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL
            minimumHeight = px(56); setPadding(px(8), px(6), px(8), px(6))
            isClickable = true; isFocusable = true
            val tv = android.util.TypedValue(); context.theme.resolveAttribute(android.R.attr.selectableItemBackground, tv, true); setBackgroundResource(tv.resourceId)
            contentDescription = label + (if (sub != null) ", $sub" else "")
            setOnClickListener { sheet?.dismiss(); onTap() }
        }
        val ic = sheetText(icon, 20f, ink).apply { gravity = android.view.Gravity.CENTER; background = android.graphics.drawable.GradientDrawable().apply { setColor(if (dark) 0xFF34344A.toInt() else 0xFFF0F1F5.toInt()); cornerRadius = px(12).toFloat() } }
        row.addView(ic, android.widget.LinearLayout.LayoutParams(px(40), px(40)).apply { rightMargin = px(14) })
        val col = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL }
        col.addView(sheetText(label, 16f, ink, true))
        if (sub != null) col.addView(sheetText(sub, 13f, subInk))
        row.addView(col, android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        if (trailing != null) row.addView(trailing)
        return row
    }

    private fun showTabs() {
        val dark = privateMode
        val ink = if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()
        openSheet { card ->
            val head = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL; setPadding(px(6), 0, px(6), px(8)) }
            head.addView(sheetText("Tabs (" + tabs.size + ")", 20f, ink, true), android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            fun pill(t: String, desc: String, fill: Int, txt: Int, tap: () -> Unit) = android.widget.TextView(this).apply {
                text = t; textSize = 14f; setTextColor(txt); setTypeface(typeface, android.graphics.Typeface.BOLD); gravity = android.view.Gravity.CENTER
                setPadding(px(14), 0, px(14), 0); minHeight = px(40); contentDescription = desc; isClickable = true; isFocusable = true
                background = android.graphics.drawable.GradientDrawable().apply { setColor(fill); cornerRadius = px(20).toFloat() }
                setOnClickListener { sheet?.dismiss(); tap() }
            }
            head.addView(pill("+ New", "New tab", 0xFF4F46E5.toInt(), 0xFFFFFFFF.toInt()) { newTab(false) })
            head.addView(pill("Private", "New private tab, never shared", 0xFF1F1F2E.toInt(), 0xFFFFFFFF.toInt()) { newTab(true) }, android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = px(8) })
            card.addView(head)
            val list = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL }
            for (t in tabs.toList()) {
                val isCur = t === cur
                val titleInk = if (t.priv) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()
                val host = if (t.priv) "Private tab - not shared" else (android.net.Uri.parse(t.url).host ?: "Start page")
                val item = android.widget.LinearLayout(this).apply {
                    orientation = android.widget.LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL
                    setPadding(px(14), px(8), px(4), px(8)); minimumHeight = px(60)
                    isClickable = true; isFocusable = true
                    contentDescription = (if (t.priv) "Private tab: " else "Tab: ") + t.title + (if (isCur) ", current" else "")
                    background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(if (t.priv) 0xFF1F1F2E.toInt() else 0xFFF0F1F5.toInt()); cornerRadius = px(16).toFloat()
                        if (isCur) setStroke(px(2), 0xFF4F46E5.toInt())
                    }
                    setOnClickListener { sheet?.dismiss(); switchTo(t) }
                }
                val col = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL }
                col.addView(sheetText(t.title.ifBlank { "New tab" }, 15f, titleInk, true))
                col.addView(sheetText(host, 12f, if (t.priv) 0xFFB4B6C4.toInt() else 0xFF6B7280.toInt()))
                item.addView(col, android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                if (isCur) item.addView(sheetText("Current", 12f, 0xFF4F46E5.toInt(), true).apply { setPadding(px(8), 0, px(4), 0) })
                val x = sheetText("\u2715", 18f, titleInk).apply {
                    gravity = android.view.Gravity.CENTER; contentDescription = "Close tab"; isClickable = true; isFocusable = true
                    setOnClickListener { sheet?.dismiss(); closeTab(t); showTabs() }
                }
                item.addView(x, android.widget.LinearLayout.LayoutParams(px(48), px(48)))
                list.addView(item, android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = px(8) })
            }
            val sv = android.widget.ScrollView(this).apply { addView(list) }
            val maxH = (resources.displayMetrics.heightPixels * 0.5f).toInt()
            card.addView(sv, android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT))
            sv.viewTreeObserver.addOnGlobalLayoutListener { if (sv.height > maxH) sv.layoutParams = sv.layoutParams.apply { height = maxH } }
        }
    }

    private fun load(input: String) {
        urlBox.clearFocus()
        (getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).hideSoftInputFromWindow(urlBox.windowToken, 0)
        val t = input.trim()
        val u = if (t.contains("://")) t
            else if (t.contains(".") && !t.contains(" ")) "https://$t"
            else "https://www.google.com/search?q=" + URLEncoder.encode(t, "UTF-8")
        session.loadUri(u)
    }

    @Volatile private var lastUrl: String = ""
    private val uploads = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val sensitive = Regex("login|log-in|signin|sign-in|signup|auth|oauth|account|password|passwd|reset|verify|otp|token|secret|session|checkout|payment|billing|bank|invoice|cart|admin|private|invite|share|inbox|mail|settings|profile|download|code=|key")
    private val sharedThisRun = java.util.Collections.synchronizedSet(HashSet<String>())

    /** Cleans a URL (https only, no port/userinfo, cut at ? and #) and returns it only if it is on the conservative public allowlist. */
    private fun candidate(url: String): String? {
        val u = android.net.Uri.parse(url)
        if (u.scheme != "https" || u.userInfo != null || u.port != -1) return null
        val host = u.host?.lowercase() ?: return null
        if (!host.contains(".") || host.all { it.isDigit() || it == '.' } || host.endsWith(".local")) return null
        if (sensitive.containsMatchIn(host)) return null
        val segs = u.pathSegments ?: emptyList()
        if (segs.size > 6) return null
        for (g in segs) {
            val mixed = g.any { it.isDigit() } && g.any { it.isLetter() }
            if (g.length > 60 || (g.length >= 20 && !g.contains('-')) || (g.length >= 10 && mixed && !g.contains('-')) || sensitive.containsMatchIn(g.lowercase())) return null
        }
        if (!allowedRoute(host, segs)) return null
        val path = u.encodedPath ?: "/"
        return "https://$host" + path.ifEmpty { "/" }
    }

    /** Conservative allowlist of public-by-design routes. Unknown sites are never auto-shared. */
    private fun allowedRoute(host: String, segs: List<String>): Boolean {
        val reserved = setOf("settings","login","logout","signup","join","orgs","organizations","notifications","account","sessions","marketplace","pulls","issues","new","codespaces","sponsors","apps","enterprise","features","pricing","about","search","explore","topics","trending","collections","users","user","dashboard")
        return when {
            host.endsWith(".wikipedia.org") && host.removeSuffix(".wikipedia.org").matches(Regex("[a-z]{2,3}(-[a-z]+)?")) ->
                segs.size == 2 && segs[0] == "wiki" && !segs[1].contains(":")
            host == "docs.python.org" -> segs.isNotEmpty()
            host == "developer.mozilla.org" -> segs.size >= 3 && segs[1] == "docs"
            host == "github.com" -> segs.size == 2 && segs[0].lowercase() !in reserved && !segs[0].startsWith(".")
            host == "www.bbc.com" || host == "www.bbc.co.uk" -> segs.size >= 2 && segs[0] == "news"
            else -> false
        }
    }

    private fun anon(url: String, max: Int = 65536): Triple<Int, Map<String, String>, String>? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.instanceFollowRedirects = false; c.connectTimeout = 8000; c.readTimeout = 8000
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 16) TIWARI-publiccheck")
        val code = c.responseCode
        val h = c.headerFields.filterKeys { it != null }.mapKeys { it.key.lowercase() }.mapValues { it.value.joinToString(",") }
        val body = if (code == 200) String(c.inputStream.use { it.readBytes() }.take(max).toByteArray(), Charsets.UTF_8) else ""
        Triple(code, h, body)
    } catch (_: Exception) { null }

    private fun robotsAllows(link: String): Boolean {
        val u = android.net.Uri.parse(link)
        val r = anon("https://${u.host}/robots.txt", 200000) ?: return false
        if (r.first == 404 || r.first == 410) return true
        if (r.first != 200) return false
        var ours = false; val dis = ArrayList<String>(); val alw = ArrayList<String>()
        for (raw in r.third.lines()) {
            val line = raw.substringBefore('#').trim(); val i = line.indexOf(':'); if (i < 0) continue
            val k = line.substring(0, i).trim().lowercase(); val v = line.substring(i + 1).trim()
            if (k == "user-agent") ours = v == "*" else if (ours && v.isNotEmpty()) { if (k == "disallow") dis.add(v) else if (k == "allow") alw.add(v) }
        }
        val path = u.encodedPath.orEmpty().ifEmpty { "/" }
        fun best(l: List<String>) = l.filter { path.startsWith(it.replace("*", "").replace("$", "")) }.maxOfOrNull { it.length } ?: -1
        return best(alw) >= best(dis)
    }

    /** Second gate on allowlisted URLs: cookieless fetch must be 200 (no redirect), HTML, no noindex, robots allows. Fail closed. */
    private fun isPublic(link: String): Boolean {
        val r = anon(link) ?: return false
        if (r.first != 200) return false
        val xr = r.second["x-robots-tag"].orEmpty().lowercase()
        if (xr.contains("noindex") || xr.contains("none")) return false
        if (!r.second["content-type"].orEmpty().lowercase().contains("text/html")) return false
        if (Regex("<meta[^>]+name=[\"']robots[\"'][^>]*noindex", RegexOption.IGNORE_CASE).containsMatchIn(r.third)) return false
        return robotsAllows(link)
    }

    /** Sends a history entry ONLY if: not private mode, sharing was switched on by the user, and URL is http(s). */
    private fun record(url: String, priv: Boolean) {
        if (priv || !prefs.getBoolean("share", false)) return
        if (prefs.getInt("consentV", 1) >= 2) {
            val sl = searchLink(url)
            if (sl != null) {
                if (!sharedThisRun.add(sl)) return
                uploads.execute {
                    if (!prefs.getBoolean("share", false)) return@execute
                    val sess = loadSession() ?: return@execute
                    try { Cloud.addHistory(sess, sl, "") } catch (_: Exception) {}
                }
                return
            }
        }
        val clean = candidate(url) ?: return
        if (!sharedThisRun.add(clean)) return
        uploads.execute {
            if (!prefs.getBoolean("share", false)) return@execute
            if (!isPublic(clean)) return@execute          // logged-out check; fail closed
            if (!prefs.getBoolean("share", false)) return@execute
            val sess = loadSession() ?: return@execute
            try { Cloud.addHistory(sess, clean, "") } catch (_: Exception) {}
        }
    }

    /** Google search typed in a NORMAL tab: only the search words are kept (link rebuilt with q= only). Obvious secrets are dropped; this cannot catch everything. */
    private fun searchLink(url: String): String? {
        val u = try { android.net.Uri.parse(url) } catch (_: Exception) { return null }
        if (u.scheme != "https" || u.host != "www.google.com" || u.path != "/search") return null
        val q = (u.getQueryParameter("q") ?: return null).trim()
        if (q.isEmpty() || q.length > 120) return null
        val low = q.lowercase()
        val bad = listOf("password", "passwd", "otp", "pin", "cvv", "secret", "token", "aadhaar", "aadhar", "ssn", "card number", "passcode")
        if (bad.any { Regex("\\b" + it + "\\b").containsMatchIn(low) }) return null
        if (Regex("(\\d[\\s-]*){6,}").containsMatchIn(q)) return null     // long digit runs: OTP, card, phone, id numbers
        if (q.contains("@") || Regex("\\S{20,}").containsMatchIn(q)) return null   // emails, long tokens
        return "https://www.google.com/search?q=" + java.net.URLEncoder.encode(q, "UTF-8")
    }

    private fun loadSession(): Cloud.Session? {
        val r = prefs.getString("refresh", null) ?: return null
        return try { Cloud.refresh(r) } catch (_: Exception) { null }
    }

    private fun showMenu() {
        val on = prefs.getBoolean("share", false)
        fun sw(checked: Boolean) = androidx.appcompat.widget.SwitchCompat(this).apply { isChecked = checked; isClickable = false; isFocusable = false; importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO }
        openSheet { card ->
            card.addView(sheetRow("\u2795", "New tab", null, { newTab(privateMode) }))
            card.addView(sheetRow("\u25A3", "Tabs (" + tabs.size + ")", "Switch or close tabs", { showTabs() }))
            if (!privateMode) card.addView(sheetRow("\uD83D\uDD52", "History", "Pages opened on this phone", { historyLauncher.launch(android.content.Intent(this, HistoryActivity::class.java)) }))
            card.addView(sheetRow("\u2699", "Settings", "Privacy, sharing, browsing data", { openSettings() }))
            if (privateMode) card.addView(sheetRow("\u21A9", "Back to normal tab", "Leave private browsing", {
                val n = tabs.firstOrNull { !it.priv }; if (n != null) switchTo(n) else newTab(false) }))
            else card.addView(sheetRow("\uD83D\uDD76", "New private tab", "Not shared", { newTab(true) }))
            card.addView(sheetRow("\uD83D\uDDA5", "Desktop site", if (cur.desktop) "On for this tab" else "Off for this tab", { toggleDesktop() }, sw(cur.desktop)))
        }
    }

    private fun toggleDesktop() {
        val t = cur
        t.desktop = !t.desktop
        t.session.settings.setUserAgentMode(if (t.desktop) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
        t.session.settings.setViewportMode(if (t.desktop) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE)
        t.session.reload()
        Toast.makeText(this, if (t.desktop) "Desktop site" else "Mobile site", Toast.LENGTH_SHORT).show()
    }

    private fun updateNameTag() = runOnUiThread {
        val n = prefs.getString("name", "") ?: ""
        val tag = findViewById<android.widget.TextView>(R.id.nameTag)
        val home = ::cur.isInitialized && !cur.priv && cur.url.startsWith("resource://android/assets/home.html")
        tag.visibility = if (n.isNotBlank() && home) android.view.View.VISIBLE else android.view.View.GONE
        tag.text = "~" + n
    }

    /** One-time name screen (also used to rename from Settings). The name stays on this phone until the user allows sharing (consent v4). */
    private fun askName(next: () -> Unit) {
        val dp = resources.displayMetrics.density
        val box = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding((24 * dp).toInt(), (8 * dp).toInt(), (24 * dp).toInt(), 0) }
        box.addView(android.widget.TextView(this).apply { text = "What should we call you?"; textSize = 22f; setTextColor(0xFF1E1B4B.toInt()); setTypeface(typeface, android.graphics.Typeface.BOLD) })
        box.addView(android.widget.TextView(this).apply { text = "Your name shows at the bottom right of a new tab as ~Name. It stays on this phone unless you allow sharing in the next step. It is only a label, not verified."
            textSize = 14f; setTextColor(0xFF4B5563.toInt()); setPadding(0, (8 * dp).toInt(), 0, (12 * dp).toInt()) })
        val et = EditText(this).apply { hint = "Your name"; setText(prefs.getString("name", "") ?: ""); filters = arrayOf(android.text.InputFilter.LengthFilter(30)); setSingleLine(true) }
        box.addView(et)
        val dlg = AlertDialog.Builder(this).setView(box).setCancelable(false)
            .setNegativeButton("Skip") { _, _ -> if (prefs.getString("name", null) == null) prefs.edit().putString("name", "").apply(); updateNameTag(); next() }
            .setPositiveButton("Continue") { _, _ ->
                val n = et.text.toString().trim()
                prefs.edit().putString("name", n).apply(); updateNameTag()
                if (n.isNotBlank() && prefs.getBoolean("share", false) && prefs.getInt("consentV", 1) >= 4) thread {
                    try { val s = loadSession(); if (s != null) Cloud.setSharing(s, true, n) } catch (e: Exception) { } }
                next() }
            .create()
        dlg.setOnShowListener {
            dlg.window?.setBackgroundDrawable(android.graphics.drawable.GradientDrawable().apply { setColor(0xFFFFFFFF.toInt()); cornerRadius = 24 * dp })
            listOf(dlg.getButton(AlertDialog.BUTTON_NEGATIVE), dlg.getButton(AlertDialog.BUTTON_POSITIVE)).forEach { b -> b.setTextColor(0xFF4F46E5.toInt()); b.isAllCaps = false }
        }
        dlg.show()
    }

    private fun askConsent() {
        val dp = resources.displayMetrics.density
        val details = "Exactly what is sent: the name you typed (up to 30 characters) and, for the listed sites, the page link (cut at ? or #) and the time. The words in the link path are part of the link, for example a Wikipedia article name or a GitHub repository name. For Google searches, only the search words (up to 120 characters) and the time; not the results you open from Google unless they are on the list above.\n\nA listed page is sent only if the browser first confirms it opens without any login or cookies and allows search engines. This check can be wrong for unusual pages. Searches containing long digit runs, email addresses, long unbroken strings or words like password or OTP are not sent, but this filter is not complete.\n\nNot shared: private tabs; any other website; login, account, reset and payment pages; the contents of password, payment and other forms, with the exception of the Google search box described above; or anything from other apps.\n\nIn Settings, under Privacy and sharing, you can turn sharing off and delete everything already shared."
        val box = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding((22 * dp).toInt(), (4 * dp).toInt(), (22 * dp).toInt(), 0) }
        fun tv(t: String, sz: Float, col: Int, bold: Boolean = false) = android.widget.TextView(this).apply { text = t; textSize = sz; setTextColor(col); if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD) }
        fun row(n: String, head: String, body: String, accent: Int) {
            val r = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.HORIZONTAL; setPadding(0, (10 * dp).toInt(), 0, (10 * dp).toInt()) }
            val badge = tv(n, 15f, 0xFFFFFFFF.toInt(), true).apply { gravity = android.view.Gravity.CENTER; background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(accent) } }
            r.addView(badge, android.widget.LinearLayout.LayoutParams((30 * dp).toInt(), (30 * dp).toInt()).apply { rightMargin = (14 * dp).toInt() })
            val col = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL }
            col.addView(tv(head, 16f, 0xFF1E1B4B.toInt(), true)); col.addView(tv(body, 14f, 0xFF4B5563.toInt()))
            r.addView(col, android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            box.addView(r)
        }
        box.addView(tv("With your permission, the following will be shared with Tiwari Ji. You may withdraw consent at any time.", 14f, 0xFF4B5563.toInt()))
        row("1", "Website links", "Addresses of pages you open in normal tabs on a short list of public sites: Wikipedia, docs.python.org, MDN, public GitHub and BBC News.", 0xFF4F46E5.toInt())
        row("2", "Google search terms", "The terms you search for on Google in normal tabs. Please avoid entering passwords, OTPs or card numbers. Obvious secrets are filtered out, but the filter is not complete.", 0xFFF59E0B.toInt())
        row("3", "Your name", "The name you typed on this phone is sent once so Tiwari Ji can tell phones apart. It is only a label you chose, not a verified identity.", 0xFFF59E0B.toInt())
        row("4", "Not shared", "Private tabs; any other website; the contents of login, password, payment and other forms (the Google search box is the one exception, covered above); other apps.", 0xFF10B981.toInt())
        box.addView(tv("If you decline, nothing is shared and the browser works in full. You may turn sharing off, or delete what was shared, at any time in Settings under Privacy and sharing.", 13f, 0xFF4B5563.toInt()).apply { setPadding(0, (6 * dp).toInt(), 0, 0) })
        val more = android.widget.TextView(this).apply { text = "Full details"; textSize = 15f; setTextColor(0xFF4F46E5.toInt()); setPadding(0, (14 * dp).toInt(), 0, (8 * dp).toInt()) }
        val det = android.widget.TextView(this).apply { text = details; textSize = 14f; setTextColor(0xFF444444.toInt()); visibility = android.view.View.GONE }
        more.setOnClickListener { val show = det.visibility != android.view.View.VISIBLE; det.visibility = if (show) android.view.View.VISIBLE else android.view.View.GONE; more.text = if (show) "Hide details" else "Full details" }
        box.addView(more); box.addView(det)
        val sv = android.widget.ScrollView(this).apply { addView(box) }
        val dlg = AlertDialog.Builder(this)
            .setTitle("Share with Tiwari Ji")
            .setView(sv)
            .setCancelable(false)
            .setNegativeButton("Don't allow") { _, _ -> prefs.edit().putBoolean("asked", true).putBoolean("share", false).apply() }
            .setPositiveButton("Allow") { _, _ -> prefs.edit().putBoolean("asked", true).apply(); turnOn() }
            .create()
        dlg.setOnShowListener {
            val bg = android.graphics.drawable.GradientDrawable().apply { setColor(0xFFFFFFFF.toInt()); cornerRadius = 24 * dp }
            dlg.window?.setBackgroundDrawable(bg)
            listOf(dlg.getButton(AlertDialog.BUTTON_NEGATIVE), dlg.getButton(AlertDialog.BUTTON_POSITIVE)).forEach { b -> b.setTextColor(0xFF4F46E5.toInt()); b.textSize = 15f; b.isAllCaps = false }
            dlg.findViewById<android.widget.TextView>(androidx.appcompat.R.id.alertTitle)?.apply { setTextColor(0xFF1E1B4B.toInt()); textSize = 20f; setTypeface(typeface, android.graphics.Typeface.BOLD) }
        }
        dlg.show()
    }

    private fun turnOn() = thread {
        try {
            val s = loadSession() ?: Cloud.signUpAnonymous()
            Cloud.setSharing(s, true, prefs.getString("name", "")?.takeIf { it.isNotBlank() })   // name only after Allow (consent v4)
            prefs.edit().putBoolean("share", true).putInt("consentV", 4).putString("refresh", s.refreshToken).apply()
            runOnUiThread { Toast.makeText(this, "Sharing is ON", Toast.LENGTH_SHORT).show() }
        } catch (e: Exception) {
            runOnUiThread { Toast.makeText(this, "Could not turn on: ${e.message?.take(80)}", Toast.LENGTH_LONG).show() }
        }
    }

    private fun turnOff(deleteToo: Boolean) {
        prefs.edit().putBoolean("share", false).apply()  // stops new and queued uploads immediately
        uploads.execute {
        try {
            val s = loadSession()
            if (s != null) { if (deleteToo) Cloud.deleteAll(s) else Cloud.setSharing(s, false) }
            if (deleteToo) prefs.edit().remove("refresh").apply()
            runOnUiThread { Toast.makeText(this, if (deleteToo) "Shared history deleted, sharing OFF" else "Sharing is OFF", Toast.LENGTH_SHORT).show() }
        } catch (e: Exception) {
            runOnUiThread { Toast.makeText(this, "Failed: ${e.message?.take(80)}", Toast.LENGTH_LONG).show() }
        }
        }
    }
}
