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
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import java.net.URLEncoder
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    private lateinit var session: GeckoSession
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
        if (runtime == null) {
            val cb = ContentBlocking.Settings.Builder()
                .antiTracking(ContentBlocking.AntiTracking.AD or ContentBlocking.AntiTracking.ANALYTIC or
                    ContentBlocking.AntiTracking.SOCIAL or ContentBlocking.AntiTracking.CONTENT or ContentBlocking.AntiTracking.STP)
                .build()
            runtime = GeckoRuntime.create(this, GeckoRuntimeSettings.Builder().contentBlocking(cb).build())
            installUblock()
        }
        openSession(false)
        findViewById<android.widget.Button>(R.id.menu).setOnClickListener { showMenu() }
        urlBox.setOnEditorActionListener { _, a, _ ->
            if (a == EditorInfo.IME_ACTION_GO) { load(urlBox.text.toString()); true } else false
        }
        load("https://duckduckgo.com")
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

    private fun openSession(priv: Boolean) {
        if (::session.isInitialized) session.close()
        privateMode = priv
        session = GeckoSession(GeckoSessionSettings.Builder().usePrivateMode(priv).build())
        session.contentDelegate = object : GeckoSession.ContentDelegate {}
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(s: GeckoSession, url: String?, perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>, hasUserGesture: Boolean) {
                if (url != null) { lastUrl = url; runOnUiThread { urlBox.setText(url) }; record(url) }
            }
        }
        session.open(runtime!!)
        findViewById<GeckoView>(R.id.gecko).setSession(session)
    }

    private fun load(input: String) {
        val t = input.trim()
        val u = if (t.contains("://")) t
            else if (t.contains(".") && !t.contains(" ")) "https://$t"
            else "https://duckduckgo.com/?q=" + URLEncoder.encode(t, "UTF-8")
        session.loadUri(u)
    }

    /** Sends a history entry ONLY if: not private mode, sharing was switched on by the user, and URL is http(s). */
    private fun record(url: String) {
        if (privateMode || !prefs.getBoolean("share", false) || !url.startsWith("http")) return
        val clean = autoLink(url) ?: return
        uploads.execute {
            if (!prefs.getBoolean("share", false)) return@execute
            val sess = loadSession() ?: return@execute
            if (prefs.getBoolean("share", false)) try { Cloud.addHistory(sess, clean, "") } catch (_: Exception) {}
        }
    }

    private val sensitive = Regex("(login|log-in|signin|sign-in|signup|sign-up|auth|oauth|sso|account|password|passwd|reset|recover|verify|otp|2fa|mfa|token|secure|bank|banking|pay|payment|checkout|billing|wallet|upi|card|invoice|session|admin|private|code|key|secret)")

    /** AUTOMATIC sharing: only recognized public article pages. Today that is one verified route:
     *  Wikipedia articles (https://<lang>.wikipedia.org/wiki/<Title>, no ?query, no #fragment, no special namespaces).
     *  Everything else is NOT shared automatically (not even the site name). */
    private val wiki = Regex("^/wiki/[A-Za-z0-9_%\\-.,()']{1,80}$")
    private fun autoLink(url: String): String? {
        val u = android.net.Uri.parse(url)
        if (u.scheme != "https" || u.userInfo != null || u.port != -1) return null
        val host = u.host?.lowercase() ?: return null
        if (!Regex("^[a-z]{2,3}\\.wikipedia\\.org$").matches(host)) return null
        val path = u.encodedPath ?: return null
        if (!wiki.matches(path) || path.contains(":") || path.contains("%3A", true)) return null
        return "https://$host$path"
    }

    /** MANUAL sharing preview: scheme://host[:port]/path without ?query, #fragment or user info. Refused for
     *  login/account/reset/payment-looking pages, private tabs and non-web pages. */
    private fun manualLink(url: String): String? {
        val u = android.net.Uri.parse(url)
        val scheme = u.scheme?.lowercase() ?: return null
        val host = u.host?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        if (u.userInfo != null) return null
        if (sensitive.containsMatchIn(host) || sensitive.containsMatchIn((u.path ?: "").lowercase())) return null
        val port = if (u.port != -1) ":" + u.port else ""
        return "$scheme://$host$port" + (u.encodedPath?.take(200) ?: "/").ifEmpty { "/" }
    }

    private fun shareThisPage() {
        if (privateMode) { Toast.makeText(this, "Private tabs are never shared", Toast.LENGTH_LONG).show(); return }
        if (!prefs.getBoolean("share", false)) { Toast.makeText(this, "Turn history sharing on first (menu)", Toast.LENGTH_LONG).show(); return }
        val link = manualLink(lastUrl)
        if (link == null) { Toast.makeText(this, "This page looks like a login, account or payment page, or is not a web page. Not shared.", Toast.LENGTH_LONG).show(); return }
        AlertDialog.Builder(this)
            .setTitle("Share this page link with Tiwari Ji?")
            .setMessage("This exact link will be sent and shown to the owner of this browser, Tiwari Ji:\n\n$link\n\nAnything after ? or # is removed.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Share link") { _, _ -> upload(link) }
            .show()
    }

    private fun upload(link: String) = uploads.execute {
        if (!prefs.getBoolean("share", false)) return@execute
        val sess = loadSession() ?: return@execute
        try { Cloud.addHistory(sess, link, ""); runOnUiThread { Toast.makeText(this, "Link shared", Toast.LENGTH_SHORT).show() } } catch (_: Exception) {}
    }

    @Volatile private var lastUrl: String = ""
    private val uploads = java.util.concurrent.Executors.newSingleThreadExecutor()

    private fun loadSession(): Cloud.Session? {
        val r = prefs.getString("refresh", null) ?: return null
        return try { Cloud.refresh(r) } catch (_: Exception) { null }
    }

    private fun showMenu() {
        val on = prefs.getBoolean("share", false)
        val items = arrayOf(
            if (privateMode) "Back to normal tab" else "New private tab (never shared)",
            if (on) "History sharing: ON (tap to turn off)" else "History sharing: OFF (tap to learn more)",
            "Share this page link with Tiwari Ji...",
            "Delete my shared history")
        AlertDialog.Builder(this).setItems(items) { _, i ->
            when (i) {
                0 -> openSession(!privateMode).also { load("https://duckduckgo.com") }
                1 -> if (on) turnOff(false) else askConsent()
                2 -> shareThisPage()
                3 -> turnOff(true)
            }
        }.show()
    }

    private fun askConsent() {
        AlertDialog.Builder(this)
            .setTitle("Share history with Tiwari Ji?")
            .setMessage("If you tap Allow, links to public Wikipedia article pages that you open in NORMAL tabs will be sent to a server and shown to the owner of this browser, Tiwari Ji. Other pages are not sent automatically; you can choose to share one page link yourself from the menu, after seeing the exact link.\n\n" +
                "Never shared: private tabs, passwords, form data, payments, search words, or anything from other apps. Login, account and payment pages are never shared.\n\n" +
                "If you tap Don't allow, nothing is shared and the browser works the same. You can change this any time from the menu, and delete everything already shared.")
            .setCancelable(false)
            .setNegativeButton("Don't allow") { _, _ -> prefs.edit().putBoolean("asked", true).putBoolean("share", false).apply() }
            .setPositiveButton("Allow") { _, _ -> prefs.edit().putBoolean("asked", true).apply(); turnOn() }
            .show()
    }

    private fun turnOn() = thread {
        try {
            val s = loadSession() ?: Cloud.signUpAnonymous()
            Cloud.setSharing(s, true)
            prefs.edit().putBoolean("share", true).putString("refresh", s.refreshToken).apply()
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
