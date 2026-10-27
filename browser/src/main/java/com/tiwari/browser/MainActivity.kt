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
    private val tabs = ArrayList<Tab>()
    private lateinit var cur: Tab
    private val session get() = cur.session
    private lateinit var progressBar: android.widget.ProgressBar
    private lateinit var urlBox: EditText
    private var privateMode = false
    private val prefs by lazy { getSharedPreferences("tiwari", Context.MODE_PRIVATE) }

    companion object { var runtime: GeckoRuntime? = null }

    override fun onCreate(b: Bundle?) {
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
        if (!prefs.getBoolean("asked", false)) askConsent()   // first opening: ask once, before any collection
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

    private fun newTab(priv: Boolean, startUrl: String? = null) {
        val sess = GeckoSession(GeckoSessionSettings.Builder().usePrivateMode(priv).build())
        val tab = Tab(sess, priv)
        sess.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(s: GeckoSession, title: String?) {
                if (!title.isNullOrBlank()) tab.title = title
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
        sess.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLoadError(s: GeckoSession, uri: String?, error: org.mozilla.geckoview.WebRequestError): org.mozilla.geckoview.GeckoResult<String>? {
                android.util.Log.w("TIWARI", "loaderror code=" + error.code + " cat=" + error.category + " priv=" + tab.priv)   // no URL logged
                return null
            }
            override fun onCanGoBack(s: GeckoSession, can: Boolean) { tab.canBack = can; refreshNav() }
            override fun onCanGoForward(s: GeckoSession, can: Boolean) { tab.canFwd = can; refreshNav() }
            override fun onLocationChange(s: GeckoSession, url: String?, perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>, hasUserGesture: Boolean) {
                if (url != null) {
                    tab.url = url
                    if (tab === cur) { lastUrl = url; runOnUiThread { urlBox.setText(if (url.startsWith("resource://")) "" else url) } }
                    record(url, tab.priv)        // privacy is decided per tab, so a private tab can never be recorded
                }
            }
        }
        sess.open(runtime!!)
        tabs.add(tab)
        switchTo(tab)
        sess.loadUri(startUrl ?: (if (priv) "resource://android/assets/home_private.html" else "resource://android/assets/home.html"))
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
        findViewById<GeckoView>(R.id.gecko).setSession(t.session)
        urlBox.setText(t.url)
        progressBar.visibility = android.view.View.INVISIBLE
        val dark = t.priv
        findViewById<android.view.View>(R.id.topbar).setBackgroundColor(if (dark) 0xFF1F1F2E.toInt() else 0xFFFFFFFF.toInt())
        findViewById<android.view.View>(R.id.bottombar).setBackgroundColor(if (dark) 0xFF1F1F2E.toInt() else 0xFFFFFFFF.toInt())
        urlBox.setBackgroundResource(if (dark) R.drawable.pill_private else R.drawable.pill)
        urlBox.setTextColor(if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt())
        urlBox.hint = if (dark) "Private tab - not saved or shared" else "Search or enter address"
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

    private fun closeTab(t: Tab) {
        val i = tabs.indexOf(t); tabs.remove(t); t.session.close()
        if (tabs.isEmpty()) newTab(false) else if (t === cur) switchTo(tabs[maxOf(0, i - 1)]) else refreshNav()
    }

    private fun goBackOrClose(fromSystem: Boolean) {
        if (cur.canBack) session.goBack()
        else if (tabs.size > 1) closeTab(cur)
        else if (fromSystem) moveTaskToBack(true)
    }

    private fun showTabs() {
        val names = tabs.map { (if (it.priv) "[Private] " else "") + (if (it === cur) "• " else "") + it.title.take(40) }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Tabs (" + tabs.size + ")")
            .setItems(names) { _, i -> switchTo(tabs[i]) }
            .setPositiveButton("New tab") { _, _ -> newTab(false) }
            .setNeutralButton("Close this tab") { _, _ -> closeTab(cur) }
            .setNegativeButton("Cancel", null).show()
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
        val items = arrayOf(
            if (privateMode) "Back to normal tab" else "New private tab (never shared)",
            if (on) "History sharing: ON (tap to turn off)" else "History sharing: OFF (tap to learn more)",
            "Delete my shared history",
            if (cur.desktop) "Desktop mode: ON (tap for mobile site)" else "Desktop mode: OFF (tap for desktop site)")
        AlertDialog.Builder(this).setItems(items) { _, i ->
            when (i) {
                0 -> if (privateMode) { val n = tabs.firstOrNull { !it.priv }; if (n != null) switchTo(n) else newTab(false) } else newTab(true)
                1 -> if (on) turnOff(false) else askConsent()
                2 -> turnOff(true)
                3 -> toggleDesktop()
            }
        }.show()
    }

    private fun toggleDesktop() {
        val t = cur
        t.desktop = !t.desktop
        t.session.settings.setUserAgentMode(if (t.desktop) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
        t.session.settings.setViewportMode(if (t.desktop) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE)
        t.session.reload()
        Toast.makeText(this, if (t.desktop) "Desktop site" else "Mobile site", Toast.LENGTH_SHORT).show()
    }

    private fun askConsent() {
        val dp = resources.displayMetrics.density
        val details = "Exactly what is sent: for the listed sites, the page link (cut at ? or #) and the time. The words in the link path are part of the link, for example a Wikipedia article name or a GitHub repository name. For Google searches, only the search words (up to 120 characters) and the time; not the results you open from Google unless they are on the list above.\n\nA listed page is sent only if the browser first confirms it opens without any login or cookies and allows search engines. This check can be wrong for unusual pages. Searches containing long digit runs, email addresses, long unbroken strings or words like password or OTP are not sent, but this filter is not complete.\n\nNot shared: private tabs; any other website; login, account, reset and payment pages; the contents of password, payment and other forms, with the exception of the Google search box described above; or anything from other apps.\n\nFrom the menu you can turn sharing off and delete everything already shared."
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
        row("3", "Not shared", "Private tabs; any other website; the contents of login, password, payment and other forms (the Google search box is the one exception, covered above); other apps.", 0xFF10B981.toInt())
        box.addView(tv("If you decline, nothing is shared and the browser works in full. You may turn sharing off, or delete what was shared, at any time from the menu.", 13f, 0xFF4B5563.toInt()).apply { setPadding(0, (6 * dp).toInt(), 0, 0) })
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
            Cloud.setSharing(s, true)
            prefs.edit().putBoolean("share", true).putInt("consentV", 2).putString("refresh", s.refreshToken).apply()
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
