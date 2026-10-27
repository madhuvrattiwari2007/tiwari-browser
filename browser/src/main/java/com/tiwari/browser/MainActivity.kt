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
                if (url != null) { runOnUiThread { urlBox.setText(url) }; record(url) }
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
        val clean = sanitize(url) ?: return
        uploads.execute {
            if (!prefs.getBoolean("share", false)) return@execute
            val sess = loadSession() ?: return@execute
            if (prefs.getBoolean("share", false)) try { Cloud.addHistory(sess, clean, "") } catch (_: Exception) {}
        }
    }

    private val sensitive = Regex("(login|log-in|signin|sign-in|signup|sign-up|auth|oauth|sso|account|password|passwd|reset|recover|verify|otp|2fa|mfa|token|secure|bank|banking|pay|payment|checkout|billing|wallet|upi|card|invoice|session|admin|private)")

    /** Shares ONLY the site: https://host/ . No path, query, fragment, port, user info or title (tokens and
     *  account details live there). Pages whose host or path look like login, account, reset, payment or
     *  verification flows are not shared at all. This is a filter, not a guarantee; it errs on sharing less. */
    private fun sanitize(url: String): String? {
        val u = android.net.Uri.parse(url)
        val scheme = u.scheme?.lowercase() ?: return null
        val host = u.host?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        if (sensitive.containsMatchIn(host) || sensitive.containsMatchIn((u.path ?: "").lowercase())) return null
        if (u.userInfo != null) return null
        return "$scheme://$host/"
    }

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
            "Delete my shared history")
        AlertDialog.Builder(this).setItems(items) { _, i ->
            when (i) {
                0 -> openSession(!privateMode).also { load("https://duckduckgo.com") }
                1 -> if (on) turnOff(false) else askConsent()
                2 -> turnOff(true)
            }
        }.show()
    }

    private fun askConsent() {
        AlertDialog.Builder(this)
            .setTitle("Share history with Tiwari Ji?")
            .setMessage("If you tap Allow, the websites you visit in NORMAL tabs of this browser (the website name only, like example.com; not the page, search words, titles or login/account/payment pages) will be sent to a server and shown to the owner of this browser, Tiwari Ji.\n\n" +
                "Not shared: private tabs, passwords, form data, payments, or anything from other apps.\n\n" +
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
