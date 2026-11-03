package com.tiwari.browser

import org.mozilla.geckoview.ContentBlocking
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat

// Settings screen. It only changes local preferences or asks MainActivity (via result) to run an action.
// Actions: consent (OFF->ON must show the consent dialog), off, delete, clear.
class SettingsActivity : AppCompatActivity() {
    private val dk get() = Theme.dark(this)
    private val prefs by lazy { getSharedPreferences("tiwari", Context.MODE_PRIVATE) }
    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun licenseViewer() {
        val files = arrayOf("NOTICE.txt", "MPL-2.0.txt", "Apache-2.0.txt", "Android-SDK-License.txt", "Google-Play-Services-third-party-notices.txt", "Leptonica-license.txt", "libpng-LICENSE.txt", "IJG-libjpeg-9f-README.txt")
        AlertDialog.Builder(this).setTitle(L.t(R.string.s_opensource_licenses)).setItems(files) { _, i ->
            val txt = try { assets.open("licenses/" + files[i]).bufferedReader().use { it.readText() } } catch (e: Exception) { "" }
            val tv = TextView(this).apply { text = txt; textSize = 12f; typeface = android.graphics.Typeface.MONOSPACE; setPadding(px(16), px(12), px(16), px(12)); setTextIsSelectable(true) }
            AlertDialog.Builder(this).setTitle(files[i]).setView(android.widget.ScrollView(this).apply { addView(tv) }).setPositiveButton(L.t(R.string.s_cancel), null).show()
        }.setNegativeButton(L.t(R.string.s_cancel), null).show()
    }
    private fun done(action: String) { setResult(RESULT_OK, Intent().putExtra("action", action)); finish() }

    private var shareSw: SwitchCompat? = null
    private val page by lazy { intent.getStringExtra("page") ?: "" }
    // turning the private-tab lock OFF needs the phone screen lock (the same credential that opens private tabs)
    private val offAuth = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == RESULT_OK) { Cfg.setLockPrivate(this, false); recreate() }
        else android.widget.Toast.makeText(this, L.t(R.string.s_lock_stays_on), android.widget.Toast.LENGTH_SHORT).show()
    }
    /** Manual password leak check. Runs only when the user taps Check; the typed text is hashed here and never stored, logged or sent (only 5 hash characters are). */
    private fun pwCheckDialog() {
        val input = android.widget.EditText(this).apply { inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD; hint = L.t(R.string.s_pw_check_hint); setSingleLine(); importantForAutofill = android.view.View.IMPORTANT_FOR_AUTOFILL_NO }
        val wrap = LinearLayout(this).apply { setPadding(px(20), px(8), px(20), 0); addView(input, LinearLayout.LayoutParams(-1, -2)) }
        val d = android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_pw_check)).setMessage(L.t(R.string.s_pw_check_note)).setView(wrap)
            .setPositiveButton(L.t(R.string.s_pw_check_go), null).setNegativeButton(L.t(R.string.s_close), null).create()
        d.setOnShowListener {
            d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val pw = input.text.toString(); if (pw.isEmpty()) return@setOnClickListener
                d.setMessage(L.t(R.string.s_pw_checking))
                Thread {
                    val n = PwnedCheck.check(pw)
                    runOnUiThread { if (d.isShowing) { d.setMessage(when { n < 0 -> L.t(R.string.s_pw_check_failed); n == 0L -> L.t(R.string.s_pw_check_clear); else -> L.f(R.string.sf_pw_check_found, n.toInt().coerceAtLeast(1)) }); input.setText("") } }
                }.start()
            }
        }
        d.show()
    }

    private fun askTurnOffLock() {
        val km = getSystemService(android.app.KeyguardManager::class.java)
        val i = try { if (km?.isDeviceSecure == true) km.createConfirmDeviceCredentialIntent(L.t(R.string.s_turn_off_private_tab_lock), L.t(R.string.s_use_your_phone_screen_lock)) else null } catch (e: Exception) { null }
        if (i == null) android.widget.Toast.makeText(this, L.t(R.string.s_set_a_phone_screen_lock_first), android.widget.Toast.LENGTH_LONG).show()
        else try { offAuth.launch(i) } catch (e: Exception) { }
    }
    private val sub = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.takeIf { it.getStringExtra("action") != null }?.let { setResult(RESULT_OK, it); finish() } }
    private fun open(p: String) = sub.launch(Intent(this, SettingsActivity::class.java).putExtra("page", p))

    override fun onResume() { super.onResume(); L.ctx = this }

    override fun onCreate(b: Bundle?) {
        Motion.pageIn(this)
        Theme.apply(this); Look.applyAccentTheme(this)
        super.onCreate(b)
        L.ctx = this
        Theme.bars(window, dk)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Look.screenBg(this@SettingsActivity, dk)) }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { v, i ->
            val s = i.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            v.setPadding(s.left, s.top, s.right, s.bottom); androidx.core.view.WindowInsetsCompat.CONSUMED }
        // top bar: back, title
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(4), 0, px(4), 0); setBackgroundColor(Look.barBg(this@SettingsActivity, dk)) }
        fun icon(t: String, desc: String, tap: () -> Unit) = TextView(this).apply {
            text = t; textSize = 22f; gravity = Gravity.CENTER; contentDescription = desc; setTextColor((if (dk) 0xFFEDEEF3.toInt() else Color.parseColor("#1B1D2A")))
            layoutParams = LinearLayout.LayoutParams(px(48), px(56)); setOnClickListener { tap() } }
        bar.addView(icon("\u2190", L.t(R.string.s_back)) { finish() })
        bar.addView(TextView(this).apply { text = when (page) { "privacy" -> L.t(R.string.s_data_and_privacy); "guide" -> L.t(R.string.s_privacy_guide); "autofill" -> L.t(R.string.s_autofill_and_passwords); "browsing" -> L.t(R.string.s_browsing); "tabs" -> L.t(R.string.s_tabs_and_tab_groups); "home" -> L.t(R.string.s_homepage); "notif" -> L.t(R.string.s_notifications); "appearance" -> L.t(R.string.s_appearance); "access" -> L.t(R.string.s_accessibility); "sites" -> L.t(R.string.s_site_settings); "lang" -> L.t(R.string.s_languages); "downloads" -> L.t(R.string.s_downloads); "about" -> L.t(R.string.s_about_tiwari); "applang" -> L.t(R.string.s_app_language); "aboutapp" -> L.t(R.string.s_about_tiwari_browser); "flags" -> L.t(R.string.s_experiments); else -> L.t(R.string.s_settings) }; textSize = 20f; setTextColor((if (dk) 0xFFEDEEF3.toInt() else Color.parseColor("#1B1D2A")))
            setTypeface(typeface, android.graphics.Typeface.BOLD); layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        root.addView(bar)
        val sv = android.widget.ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(12), px(8), px(12), px(24)) }
        sv.addView(col); root.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))

        fun section(t: String) = col.addView(TextView(this).apply { text = t; textSize = Look.sectionSizeSp(this@SettingsActivity); setTextColor(Look.accent(this@SettingsActivity, dk))
            setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(px(8), px(18), px(8), px(6)) })
        fun card(vararg rows: View) {
            val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL
                background = Look.card(this@SettingsActivity, dk) }
            rows.forEach { c.addView(it) }; col.addView(c)
        }
        fun row(title: String, sub: String?, trailing: View?, tap: () -> Unit, danger: Boolean = false): View {
            val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(px(16), px(12), px(16), px(12)); minimumHeight = px(Look.rowMinDp(this@SettingsActivity))
                isClickable = true; isFocusable = true; setOnClickListener { tap() }
                val tv0 = android.util.TypedValue(); if (context.theme.resolveAttribute(android.R.attr.selectableItemBackground, tv0, true)) foreground = androidx.core.content.ContextCompat.getDrawable(context, tv0.resourceId)
                Motion.press(this) }
            val tx = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
            tx.addView(TextView(this).apply { text = title; textSize = 16f; setTextColor(if (danger) Color.parseColor("#C62828") else (if (dk) 0xFFEDEEF3.toInt() else Color.parseColor("#1B1D2A"))) })
            if (sub != null) tx.addView(TextView(this).apply { text = sub; textSize = 13f; setTextColor((if (dk) 0xFFA0A3B1.toInt() else Color.parseColor("#6B6F80"))) })
            r.addView(tx); if (trailing != null) r.addView(trailing); return r
        }
        fun sw(on: Boolean) = SwitchCompat(this).apply { isChecked = on; isClickable = false; isFocusable = false; Look.tintSwitch(this@SettingsActivity, this, dk) }

        fun cat(t: String, sub: String, p: String) = row(t, sub, TextView(this).apply { text = "\u203A"; textSize = 24f; setTextColor((if (dk) 0xFFA0A3B1.toInt() else Color.parseColor("#6B6F80"))) }, { open(p) })
        fun toggle(title: String, subText: String, on: Boolean, refresh: Boolean = false, set: (Boolean) -> Unit): View {
            val s = sw(on); return row(title, subText, s, { val n = !s.isChecked; s.isChecked = n; set(n); applyNow(); if (refresh) recreate() }) }
        fun choose(title: String, names: Array<String>, cur: Int, note: String? = null, pick: (Int) -> Unit) {
            val b = AlertDialog.Builder(this)
            if (note == null) b.setTitle(title) else b.setCustomTitle(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(px(24), px(20), px(24), px(8))
                addView(TextView(this@SettingsActivity).apply { text = title; textSize = 20f; setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setTextColor(if (dk) 0xFFFFFFFF.toInt() else 0xFF1B1D2A.toInt()) })
                addView(TextView(this@SettingsActivity).apply { text = note; textSize = 13.5f; setPadding(0, px(8), 0, 0)
                    setTextColor(if (dk) 0xFFC8CAD6.toInt() else 0xFF4A4D5E.toInt()) }) })
            b.setSingleChoiceItems(names, cur) { d, w -> pick(w); d.dismiss(); applyNow(); recreate() }.setNegativeButton(L.t(R.string.s_cancel), null).show() }
        fun note(t: String) = col.addView(TextView(this).apply { text = t; textSize = 13f; setPadding(px(8), px(14), px(8), px(4))
            setTextColor(if (dk) 0xFFA0A3B1.toInt() else Color.parseColor("#6B6F80")) })
        fun openSys(i: Intent, fail: String) { try { startActivity(i) } catch (e: Exception) { android.widget.Toast.makeText(this, fail, android.widget.Toast.LENGTH_SHORT).show() } }
        when (page) {
            "privacy" -> {
        card(
            row(L.t(R.string.s_private_tabs), L.t(R.string.s_not_saved_to_history_on_this), null, {}),
            row(L.t(R.string.s_your_name), L.f(R.string.sf_label_on_phone, (prefs.getString("name", "")?.takeIf { it.isNotBlank() } ?: L.t(R.string.s_not_set))), null, { done("name") }),
            *(if (InstallInfo.available()) arrayOf(row(L.t(R.string.s_share_phone_model), L.t(R.string.s_model_switch_note_sub), sw(InstallInfo.enabled(this)).also { swi -> shareSw = swi }, {
                val n = !InstallInfo.enabled(this); InstallInfo.setEnabled(this, n); shareSw?.isChecked = n; recreate() })) else emptyArray()),
            row(L.t(R.string.s_history_on_this_phone), L.t(R.string.s_view_or_clear), null, { done("history") }),
            row(L.t(R.string.s_delete_browsing_data), L.t(R.string.s_choose_what_to_delete_history_cookies), null, { deleteDialog() }),
            row(L.t(R.string.s_privacy_guide), L.t(R.string.s_a_short_check_of_the_privacy), null, { open("guide") }),
            *(if (BookmarkStore.originals(prefs).isNotEmpty()) arrayOf(row(L.t(R.string.s_bm_orig_title), L.t(R.string.s_bm_orig_sub), null, { showBookmarkOriginals() })) else arrayOf()))
        section(L.t(R.string.s_privacy))
        val ck = Cfg.cookieChosen(this) ?: try { MainActivity.runtime?.settings?.contentBlocking?.cookieBehavior } catch (e: Exception) { null }
        card(
            row(L.t(R.string.s_thirdparty_cookies), Cfg.cookieLabel(ck ?: -1) , null, {
                choose(L.t(R.string.s_thirdparty_cookies), Cfg.cookieNames, Cfg.cookieValues.indexOf(ck ?: -1)) { Cfg.setCookie(this, Cfg.cookieValues[it]) } }),
            toggle(L.t(R.string.s_send_global_privacy_control), L.t(R.string.s_sends_the_global_privacy_control_signal), Cfg.dnt(this), true) { Cfg.setDnt(this, it) },
            toggle(L.t(R.string.s_strip_tracking_params), L.t(R.string.s_strip_tracking_params_sub), Cfg.stripParams(this)) { Cfg.setStripParams(this, it) },
            toggle(L.t(R.string.s_block_social_trackers), L.t(R.string.s_block_social_trackers_sub), Cfg.socialBlock(this)) { Cfg.setSocialBlock(this, it) },
            toggle(L.t(R.string.s_load_web_fonts), L.t(R.string.s_load_web_fonts_sub), Cfg.webFonts(this)) { Cfg.setWebFonts(this, it) },
            toggle(L.t(R.string.s_bounce_title), L.t(R.string.s_bounce_sub), Cfg.bounce(this)) { Cfg.setBounce(this, it) },
            toggle(L.t(R.string.s_block_fingerprinting), L.t(R.string.s_block_fingerprinting_sub), Cfg.fingerprint(this)) { Cfg.setFingerprint(this, it) },
            toggle(L.t(R.string.s_bl_crypto), L.t(R.string.s_bl_sub) + Cfg.statusNote("blocklists", Cfg.extraOn(this, ContentBlocking.AntiTracking.CRYPTOMINING)), Cfg.extraOn(this, ContentBlocking.AntiTracking.CRYPTOMINING), true) { Cfg.setExtra(this, ContentBlocking.AntiTracking.CRYPTOMINING, it) },
            toggle(L.t(R.string.s_bl_fp), L.t(R.string.s_bl_sub) + Cfg.statusNote("blocklists", Cfg.extraOn(this, ContentBlocking.AntiTracking.FINGERPRINTING)), Cfg.extraOn(this, ContentBlocking.AntiTracking.FINGERPRINTING), true) { Cfg.setExtra(this, ContentBlocking.AntiTracking.FINGERPRINTING, it) },
            toggle(L.t(R.string.s_bl_email), L.t(R.string.s_bl_sub) + Cfg.statusNote("blocklists", Cfg.extraOn(this, ContentBlocking.AntiTracking.EMAIL)), Cfg.extraOn(this, ContentBlocking.AntiTracking.EMAIL), true) { Cfg.setExtra(this, ContentBlocking.AntiTracking.EMAIL, it) },
            toggle(L.t(R.string.s_img_title), L.t(R.string.s_img_sub) + Cfg.statusNote("images", Cfg.imagesOff(this)), Cfg.imagesOff(this), true) { Cfg.setImagesOff(this, it) },
            toggle(L.t(R.string.s_stop_preloading_pages), L.t(R.string.s_preload_sub) + Cfg.statusNote("preload", Cfg.preloadOff(this)), Cfg.preloadOff(this)) { Cfg.setPreloadOff(this, it) },
            toggle(L.t(R.string.s_lock_private_tabs_when_you_leave), if (secureLock()) L.t(R.string.s_asks_for_your_phone_screen_lock) else if (Cfg.lockPrivate(this)) L.t(R.string.s_this_phone_has_no_screen_lock) else L.t(R.string.s_needs_a_screen_lock_pin_pattern), Cfg.lockPrivate(this), true) {
                if (it) { if (!secureLock()) android.widget.Toast.makeText(this, L.t(R.string.s_set_a_screen_lock_on_the), android.widget.Toast.LENGTH_LONG).show() else Cfg.setLockPrivate(this, true) } else askTurnOffLock() })
        section(L.t(R.string.s_security))
        val hm = Cfg.https(this)
        card(
            row(L.t(R.string.s_secure_connections_https), when (hm) { 2 -> L.t(R.string.s_on_for_all_tabs_sites_without); 1 -> L.t(R.string.s_on_for_private_tabs_only); else -> L.t(R.string.s_off_sites_open_as_typed) }, null, {
                choose(L.t(R.string.s_secure_connections), arrayOf(L.t(R.string.s_off), L.t(R.string.s_private_tabs_only), L.t(R.string.s_all_tabs)), hm) { Cfg.setHttps(this, it) } }),
            row(L.t(R.string.s_secure_dns), (if (Cfg.dns(this) == 0) L.t(R.string.s_dns_phone) else Cfg.dnsProviders[Cfg.dns(this) - 1].first + ". " + L.t(R.string.s_dns_pick_note)) + Cfg.statusNote("dns", Cfg.dns(this) != 0), null, {
                choose(L.t(R.string.s_secure_dns), arrayOf(L.t(R.string.s_off)) + Cfg.dnsProviders.map { it.first }.toTypedArray(), Cfg.dns(this), L.t(R.string.s_dns_pick_note)) { Cfg.setDns(this, it) } }),
            toggle(L.t(R.string.s_javascript_optimization), L.t(R.string.s_jit_sub) + Cfg.statusNote("jit", Cfg.jitOff(this)), !Cfg.jitOff(this)) { Cfg.setJitOff(this, !it) },
            row(L.t(R.string.s_safe_browsing), SbStatus.read(), null, {}),
            row(L.t(R.string.s_pw_check), L.t(R.string.s_pw_check_sub), null, { pwCheckDialog() }))
        section(L.t(R.string.s_not_available_in_this_build))
        card(
            row(L.t(R.string.s_access_payment_methods), L.t(R.string.s_not_available_this_browser_engine_has), null, {}))
            col.addView(TextView(this).apply { text = L.f(R.string.sf_install_note, if (InstallInfo.available()) L.t(R.string.s_install_optional) + " " + L.t(if (InstallInfo.enabled(this@SettingsActivity)) R.string.s_install_state_on else R.string.s_install_state_off) else L.t(R.string.s_install_unavailable)); textSize = 12.5f; setPadding(px(8), px(14), px(8), px(8))
                setTextColor(if (dk) 0xFFA0A3B1.toInt() else Color.parseColor("#6B6F80")) })
            }
            "guide" -> {
        val ck = Cfg.cookieChosen(this)
        card(
            row(L.t(R.string.s_thirdparty_cookies), if (ck == null) Cfg.cookieLabel(try { MainActivity.runtime?.settings?.contentBlocking?.cookieBehavior ?: -1 } catch (e: Exception) { -1 }).let { l -> if (l == L.t(R.string.s_ck_engine_default)) l else L.f(R.string.sf_engine_default, l) } else Cfg.cookieLabel(ck), null, { open("privacy") }),
            row(L.t(R.string.s_secure_connections_https), when (Cfg.https(this)) { 2 -> L.t(R.string.s_on_for_all_tabs); 1 -> L.t(R.string.s_on_for_private_tabs); else -> L.t(R.string.s_off) }, null, { open("privacy") }),
            row(L.t(R.string.s_global_privacy_control), if (Cfg.dnt(this)) L.t(R.string.s_on) else L.t(R.string.s_off), null, { open("privacy") }),
            row(L.t(R.string.s_lock_private_tabs), if (Cfg.lockPrivate(this) && secureLock()) L.t(R.string.s_on) else if (Cfg.lockPrivate(this)) L.t(R.string.s_on_but_no_phone_screen_lock) else L.t(R.string.s_off), null, { open("privacy") }),
            row(L.t(R.string.s_delete_browsing_data), L.t(R.string.s_choose_what_to_delete_now), null, { deleteDialog() }),
            row(L.t(R.string.s_autofill_and_passwords), if (Cfg.autofill(this)) L.t(R.string.s_your_phones_password_manager_can_fill) else L.t(R.string.s_autofill_off), null, { open("autofill") }))
        note(L.t(R.string.s_this_guide_only_shows_what_this))
            }
            "autofill" -> {
        val svc = AutofillProbe.serviceOn(this)
        card(
            toggle(L.t(R.string.s_autofill_in_tiwari_browser), L.t(R.string.s_lets_your_phones_autofill_service_offer), Cfg.autofill(this), true) { Cfg.setAutofill(this, it) },
            row(L.t(R.string.s_phone_autofill_service), if (svc) L.t(R.string.s_a_service_is_on_tap_to) else L.t(R.string.s_no_service_is_on_tap_to), null, {
                openSys(Intent(android.provider.Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE).setData(android.net.Uri.parse("package:" + packageName)), L.t(R.string.s_could_not_open_autofill_settings)) }))
        note(L.t(R.string.s_passwords_stay_in_your_phones_password))
            }
            "tabs" -> {
        card(toggle(L.t(R.string.s_reopen_tabs_when_the_app_starts), L.t(R.string.s_normal_tabs_come_back_after_the), Cfg.restoreTabs(this)) { Cfg.setRestoreTabs(this, it) })
        note(L.t(R.string.s_tab_groups_open_the_tabs_screen))
            }
            "home" -> {
        val hp = Cfg.homepage(this)
        card(row(L.t(R.string.s_home_button), if (hp.isEmpty()) L.t(R.string.s_tiwari_start_page) else hp, null, { homeDialog() }))
        card(row(L.t(R.string.s_start_page_style), if (Cfg.homeStyle(this) == "old") L.t(R.string.s_classic_start_page) else L.t(R.string.s_new_start_page), null, { homeStyleDialog() }))
        card(row(L.t(R.string.s_start_bg), bgNames()[Cfg.startBg(this)], null, { choose(L.t(R.string.s_start_bg), bgNames(), Cfg.startBg(this), L.t(R.string.s_start_bg_note)) { Cfg.setStartBg(this, it) } }))
        note(L.t(R.string.s_the_home_button_opens_this_page))
            }
            "notif" -> {
        card(row(L.t(R.string.s_download_notifications), L.t(R.string.s_tiwari_browser_only_posts_a_notice), null, {
            openSys(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName), L.t(R.string.s_could_not_open_notification_settings)) }))
        note(L.t(R.string.s_websites_cannot_send_notifications_in_th))
            }
            "appearance" -> {
        card(row(L.t(R.string.s_theme), L.f(R.string.sf_theme_note, Theme.label(this)), null, { pickTheme() }),
            row(L.t(R.string.s_website_appearance), webSchemeLabel() + ". " + L.t(R.string.s_website_appearance_sub), null, { pickWebScheme() }),
            row(L.t(R.string.s_look), Look.label(this) + ". " + L.t(R.string.s_look_sub), null, { pickLook() }),
            row(L.t(R.string.s_accent_colour), accentName(Look.accentChoice(this)), null, { pickAccent() }),
            row(L.t(R.string.s_tab_grid_columns), L.f(R.string.sf_n_columns, TabTools.gridColumns(prefs.getInt("grid_cols", 2))), null, { pickColumns() }))
            }
            "flags" -> {
        val items = listOf(Flags.READER to R.string.s_reader_view, Flags.ALOUD to R.string.s_read_aloud, Flags.SHOT to R.string.s_fullpage_shot, Flags.REFRESH to R.string.s_auto_refresh, Flags.BLOCK to R.string.s_block_this_site, Flags.SPEED to R.string.s_video_speed)
        card(*items.map { (id, res) -> toggle(L.t(res), L.t(R.string.s_xf_sub), Flags.on(this, id)) { Flags.setPref(this, id, it) } }.toTypedArray(),
            row(L.t(R.string.s_xf_reset), null, null, { Flags.resetPref(this); recreate() }))
        note(L.t(R.string.s_experiments_note))
            }
            "access" -> {
        val sc = Cfg.textScale(this)
        card(
            row(L.t(R.string.s_page_text_size), L.f(R.string.sf_text_scale_note, sc), null, { choose(L.t(R.string.s_page_text_size), Cfg.textScales.map { "$it%" }.toTypedArray(), Cfg.textScales.indexOf(sc)) { Cfg.setTextScale(this, Cfg.textScales[it]) } }),
            toggle(L.t(R.string.s_follow_phone_font_size), L.t(R.string.s_uses_the_font_size_chosen_in), Cfg.autoFont(this)) { Cfg.setAutoFont(this, it) },
            toggle(L.t(R.string.s_allow_zoom_on_every_page), L.t(R.string.s_pinch_to_zoom_even_where_a), Cfg.forceZoom(this)) { Cfg.setForceZoom(this, it) },
            toggle(L.t(R.string.s_double_tap_zoom), L.t(R.string.s_double_tap_zoom_sub), Cfg.doubleTapZoom(this)) { Cfg.setDoubleTapZoom(this, it) },
            toggle(L.t(R.string.s_stop_input_zoom), L.t(R.string.s_stop_input_zoom_sub), !Cfg.inputAutoZoom(this)) { Cfg.setInputAutoZoom(this, !it) })
        note(L.t(R.string.s_text_changes_apply_to_pages_you))
            }
            "sites" -> {
        card(
            toggle(L.t(R.string.s_javascript), L.t(R.string.s_off_breaks_most_sites_applies_to), Cfg.jsOn(this)) { Cfg.setJsOn(this, it) },
            row(L.t(R.string.s_autoplay), autoplayLabel(), null, { autoplayDialog() }),
            row(L.t(R.string.s_saved_site_permissions), L.t(R.string.s_sites_you_allowed_or_blocked_location), null, { permDialog() }),
            row(L.t(R.string.s_blocked_sites), L.f(R.string.sf_blocked_n, BlockSites.decode(prefs.getString("blocked_sites", null)).size), null, { blockedDialog() }))
        note(L.t(R.string.s_autoplay) + ": " + L.t(R.string.s_autoplay_note))
        if (Cfg.SESSION_PERMISSIONS) note(L.t(R.string.s_location_camera_and_microphone_are_alway))
            }
            "applang" -> {
        val ed = android.widget.EditText(this).apply { hint = L.t(R.string.s_search_language); setSingleLine(true); textSize = 16f
            setTextColor(if (dk) 0xFFEDEEF3.toInt() else Color.parseColor("#1B1D2A")); setHintTextColor(if (dk) 0xFF8A8D9C.toInt() else Color.parseColor("#80838F"))
            setPadding(px(16), px(12), px(16), px(12)); background = GradientDrawable().apply { setColor(if (dk) 0xFF262626.toInt() else Color.WHITE); cornerRadius = px(24).toFloat() } }
        col.addView(ed, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, px(4), 0, px(8)) })
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(list)
        val curTag = AppLang.current()
        fun tick(on: Boolean) = TextView(this).apply { text = if (on) "\u2713" else ""; textSize = 20f; setTextColor(Look.accent(this@SettingsActivity, dk)) }
        fun render(q: String) {
            list.removeAllViews()
            val rows = ArrayList<View>()
            val all = listOf(AppLang.Item("", L.t(R.string.s_system_default_lang), L.t(R.string.s_system_default_lang))) + AppLang.items
            all.filter { q.isBlank() || it.native.contains(q.trim(), true) || it.english.contains(q.trim(), true) }.forEach { it2 ->
                rows.add(row(it2.native, if (it2.tag.isEmpty()) null else it2.english, tick(it2.tag == curTag || (it2.tag.isEmpty() && curTag.isEmpty())), { AppLang.set(it2.tag) })) }
            if (rows.isEmpty()) rows.add(row(L.t(R.string.s_no_matching_language), null, null, {}))
            val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply { setColor(if (dk) 0xFF262626.toInt() else Color.WHITE); cornerRadius = px(16).toFloat() } }
            rows.forEach { c.addView(it) }; list.addView(c)
        }
        render("")
        ed.addTextChangedListener(object : android.text.TextWatcher { override fun afterTextChanged(e: android.text.Editable?) { render(e?.toString() ?: "") }
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}; override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {} })
        note(L.t(R.string.s_app_language_sub))
            }
            "lang" -> {
        val cur = Cfg.langIds.indexOf(Cfg.lang(this)).coerceAtLeast(0)
        card(row(L.t(R.string.s_app_language), AppLang.items.firstOrNull { it.tag == AppLang.current() }?.native ?: L.t(R.string.s_system_default_lang), null, { open("applang") }))
        card(row(L.t(R.string.s_preferred_languages), Cfg.langLabel(this), null, { choose(L.t(R.string.s_preferred_languages), Cfg.langNames, cur) { Cfg.setLang(this, Cfg.langIds[it]) } }))
        note(L.t(R.string.s_websites_that_offer_these_languages_will))
            }
            "downloads" -> {
        card(
            toggle(L.t(R.string.s_ask_before_downloading), L.t(R.string.s_shows_the_file_name_and_asks), Cfg.askDownload(this)) { Cfg.setAskDownload(this, it) },
            row(L.t(R.string.s_tiwari_downloads_list), L.t(R.string.s_files_downloaded_in_normal_tabs_from), null, { done("downloads") }),
            row(L.t(R.string.s_phone_downloads_folder), L.t(R.string.s_opens_this_phones_downloads_list), null, {
                openSys(Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), L.t(R.string.s_no_downloads_app_found)) }))
            }
            "browsing" -> {
        val dd = sw(prefs.getBoolean("desktopDefault", false))
        card(row(L.t(R.string.s_search_engine), L.f(R.string.sf_engine_note, Engines.label(prefs.getString("engine", null), prefs.getString("engineCustom", null))), null, { pickEngine() }),
            row(L.t(R.string.s_desktop_site_for_new_tabs), L.t(R.string.s_applies_to_tabs_you_open_from), dd, {
                val n = !prefs.getBoolean("desktopDefault", false); prefs.edit().putBoolean("desktopDefault", n).apply(); dd.isChecked = n }),
            toggle(L.t(R.string.s_keep_screen_on), L.t(R.string.s_keep_screen_on_sub), Cfg.keepScreenOn(this)) { Cfg.setKeepScreenOn(this, it) },
            toggle(L.t(R.string.s_bgmedia_title), L.t(R.string.s_bgmedia_sub), Cfg.bgMedia(this)) { Cfg.setBgMedia(this, it); if (!it) MediaCtl.endAll(this) },
            row(L.t(R.string.s_translate_models), L.t(R.string.s_translate_models_sub), null, { translateModels() }),
            row(L.t(R.string.s_cb_title), L.t(R.string.s_cb_sub), null, { customBangs() }))
            }
            "about" -> {
        // Owner's photo and intro are shown only because the owner supplied them (drawable "about_photo", text asset "about_me.txt").
        val ph = resources.getIdentifier("about_photo", "drawable", packageName)
        val me = try { assets.open("about_me.txt").bufferedReader().readText().trim() } catch (e: Exception) { "" }
        if (ph != 0 || me.isNotEmpty()) {
            val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(px(16), px(16), px(16), px(16))
                background = GradientDrawable().apply { setColor(if (dk) 0xFF262626.toInt() else Color.WHITE); cornerRadius = px(16).toFloat() } }
            box.addView(TextView(this).apply { text = L.t(R.string.s_about_owner); textSize = 14f; letterSpacing = 0.12f; setTypeface(typeface, android.graphics.Typeface.BOLD); gravity = Gravity.CENTER; setPadding(0, 0, 0, px(12))
                setTextColor(Look.accent(this@SettingsActivity, dk)) })
            if (ph != 0) box.addView(android.widget.ImageView(this).apply { setImageResource(ph); scaleType = android.widget.ImageView.ScaleType.CENTER_CROP; clipToOutline = true
                contentDescription = L.t(R.string.s_owner_photo)
                outlineProvider = object : android.view.ViewOutlineProvider() { override fun getOutline(v: View, o: android.graphics.Outline) { o.setOval(0, 0, v.width, v.height) } } }, LinearLayout.LayoutParams(px(140), px(140)))
            if (me.isNotEmpty()) box.addView(TextView(this).apply { text = me; textSize = 15f; gravity = Gravity.CENTER; setPadding(0, px(12), 0, 0)
                setTextColor(if (dk) 0xFFEDEEF3.toInt() else Color.parseColor("#1B1D2A")) })
            col.addView(box)
        }
        section(L.t(R.string.s_about_tiwari_browser))
        card(cat(L.t(R.string.s_about_tiwari_browser), L.t(R.string.s_version_and_what_this_browser_does), "aboutapp"))
            }
            "aboutapp" -> {
        val pi = try { packageManager.getPackageInfo(packageName, 0) } catch (e: Exception) { null }
        val code = if (android.os.Build.VERSION.SDK_INT >= 28) pi?.longVersionCode else @Suppress("DEPRECATION") pi?.versionCode?.toLong()
        card(row("Tiwari Browser", L.f(R.string.sf_version, (pi?.versionName ?: "?"), code.toString()), null, {}),
            row(L.t(R.string.s_engine), L.t(R.string.s_geckoview_web_engine_not_chrome_pages), null, {}),
            row(L.t(R.string.s_what_it_does), L.t(R.string.s_normal_and_private_tabs_with_tab), null, {}),
            row(L.t(R.string.s_opensource_licenses), L.t(R.string.s_web_engine_geckoview_mozilla_public_lice), null, { licenseViewer() }),
            row(L.t(R.string.s_privacy), L.t(R.string.s_browsing_history_stays_on_this_phone), null, {}),
            row(L.t(R.string.s_tab_restarts), L.t(R.string.s_tab_restarts_sub), null, { restartLog() }))
        note(L.t(R.string.s_not_tested_yet_on_every_phone))
            }
            else -> {
                val acctOk = intent.getIntExtra("acct", 0) == 1
                card(row(L.t(R.string.s_google_account), if (acctOk) L.t(R.string.s_manage_your_google_account) else L.t(R.string.s_sign_in_on_google_account_page), null, { done(if (acctOk) "googleacct" else "googlesignin") }))
                card(
                    cat(L.t(R.string.s_data_and_privacy), L.t(R.string.s_history_cookies_security_clear_data), "privacy"),
                    cat(L.t(R.string.s_autofill_and_passwords), if (Cfg.autofill(this)) L.t(R.string.s_phone_password_manager_on) else L.t(R.string.s_off), "autofill"),
                    cat(L.t(R.string.s_browsing), L.t(R.string.s_search_engine_desktop_site), "browsing"))
                section(L.t(R.string.s_advanced))
                card(
                    cat(L.t(R.string.s_tabs_and_tab_groups), L.t(R.string.s_reopen_tabs_groups), "tabs"),
                    cat(L.t(R.string.s_homepage), if (Cfg.homepage(this).isEmpty()) L.t(R.string.s_tiwari_start_page) else L.t(R.string.s_custom_address), "home"),
                    cat(L.t(R.string.s_notifications), L.t(R.string.s_download_notices_only), "notif"),
                    cat(L.t(R.string.s_appearance), Theme.label(this), "appearance"),
                    cat(L.t(R.string.s_accessibility), L.f(R.string.sf_text_size, Cfg.textScale(this)), "access"),
                    cat(L.t(R.string.s_site_settings), L.t(R.string.s_javascript_site_permissions), "sites"),
                    cat(L.t(R.string.s_languages), Cfg.langLabel(this), "lang"),
                    cat(L.t(R.string.s_downloads), if (Cfg.askDownload(this)) L.t(R.string.s_ask_first_on) else L.t(R.string.s_ask_first_off), "downloads"),
                    cat(L.t(R.string.s_about_tiwari), L.t(R.string.s_about_me_and_tiwari_browser), "about"))
            }
        }
        setContentView(root)
        if (b == null) when (intent.getStringExtra("dlg")) { "blocked" -> root.post { blockedDialog() }; "perms" -> root.post { permDialog() }; "pw" -> root.post { pwCheckDialog() }; "restarts" -> root.post { restartLog() } }   // address-bar shortcuts to the two lists
    }

    /** Local restart log: which tabs Android/Gecko restarted and why (memory pressure, crash). Never leaves the phone; holds no addresses. */
    private fun restartLog() {
        Diag.noteExits(applicationContext)
        AlertDialog.Builder(this).setTitle(L.t(R.string.s_tab_restarts)).setMessage(Diag.text(this))
            .setPositiveButton(L.t(R.string.s_done), null)
            .setNeutralButton(L.t(R.string.s_clear_log)) { _, _ -> Diag.clear(this); android.widget.Toast.makeText(this, L.t(R.string.s_log_cleared), android.widget.Toast.LENGTH_SHORT).show() }
            .show()
    }

    private fun accentName(k: String) = L.t(when (k) { "teal" -> R.string.s_accent_teal; "rose" -> R.string.s_accent_rose; "orange" -> R.string.s_accent_orange; "green" -> R.string.s_accent_green; else -> R.string.s_accent_indigo })
    private fun pickAccent() {
        val keys = Look.ACCENTS.map { it.first }
        AlertDialog.Builder(this).setTitle(L.t(R.string.s_accent_colour)).setSingleChoiceItems(keys.map { accentName(it) }.toTypedArray(), keys.indexOf(Look.accentChoice(this))) { d, w ->
            Look.setAccent(this, keys[w]); d.dismiss(); recreate() }.show()
    }
    private fun pickColumns() {
        val cur = TabTools.gridColumns(prefs.getInt("grid_cols", 2))
        AlertDialog.Builder(this).setTitle(L.t(R.string.s_tab_grid_columns)).setSingleChoiceItems(arrayOf(1, 2, 3).map { L.f(R.string.sf_n_columns, it) }.toTypedArray(), cur - 1) { d, w ->
            prefs.edit().putInt("grid_cols", w + 1).apply(); d.dismiss(); recreate() }.show()
    }
    private fun pickLook() {
        val names = arrayOf(L.t(R.string.s_look_fresh), L.t(R.string.s_look_classic))
        AlertDialog.Builder(this).setTitle(L.t(R.string.s_look)).setSingleChoiceItems(names, if (Look.fresh(this)) 0 else 1) { d, w ->
            Look.set(this, if (w == 0) "fresh" else "classic"); d.dismiss(); recreate() }.show()
    }
    private fun applyNow() { MainActivity.runtime?.let { Cfg.apply(this, it) } }
    private fun secureLock(): Boolean = try { (getSystemService(android.app.KeyguardManager::class.java))?.isDeviceSecure == true } catch (e: Exception) { false }

    private fun deleteDialog() {
        val names = arrayOf(L.t(R.string.s_browsing_history_on_this_phone), L.t(R.string.s_cookies_and_site_data_signs_you), L.t(R.string.s_cached_images_and_files))
        val on = booleanArrayOf(false, false, false)
        AlertDialog.Builder(this).setTitle(L.t(R.string.s_delete_browsing_data)).setMultiChoiceItems(names, on) { _, i, c -> on[i] = c }
            .setPositiveButton(L.t(R.string.s_delete)) { _, _ ->
              val go = {
                if (on[0]) LocalHistory.clear(this)
                if (on[1] || on[2]) ClosedTabs.clear()
                var f = 0L
                if (on[1]) f = f or org.mozilla.geckoview.StorageController.ClearFlags.COOKIES or org.mozilla.geckoview.StorageController.ClearFlags.DOM_STORAGES or org.mozilla.geckoview.StorageController.ClearFlags.AUTH_SESSIONS
                if (on[2]) f = f or org.mozilla.geckoview.StorageController.ClearFlags.ALL_CACHES
                if (f != 0L) { setResult(RESULT_OK, Intent().putExtra("action", "clear").putExtra("flags", f)); finish() }
                else android.widget.Toast.makeText(this, if (on[0]) L.t(R.string.s_history_deleted) else L.t(R.string.s_nothing_selected), android.widget.Toast.LENGTH_SHORT).show()
              }
              if (on[1]) AlertDialog.Builder(this).setTitle(L.t(R.string.s_sign_out_of_websites)).setMessage(L.t(R.string.s_deleting_cookies_and_site_data_signs))
                  .setPositiveButton(L.t(R.string.s_delete)) { _, _ -> go() }.setNegativeButton(L.t(R.string.s_cancel), null).show() else go()
            }.setNegativeButton(L.t(R.string.s_cancel), null).show()
    }

    private fun homeDialog() {
        val et = android.widget.EditText(this).apply { hint = "https://example.com"; setText(Cfg.homepage(this@SettingsActivity)); setSingleLine() }
        AlertDialog.Builder(this).setTitle(L.t(R.string.s_home_button_opens)).setView(et)
            .setPositiveButton(L.t(R.string.s_save)) { _, _ ->
                val t = et.text.toString().trim()
                if (t.isEmpty() || Cfg.validHomepage(t)) { Cfg.setHomepage(this, t); recreate() }
                else android.widget.Toast.makeText(this, L.t(R.string.s_enter_a_full_http_or_https), android.widget.Toast.LENGTH_LONG).show() }
            .setNeutralButton(L.t(R.string.s_tiwari_start_page)) { _, _ -> Cfg.setHomepage(this, ""); recreate() }
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
    }

    private fun bgNames() = arrayOf(L.t(R.string.s_bg_default), L.t(R.string.s_bg_sunset), L.t(R.string.s_bg_ocean), L.t(R.string.s_bg_forest), L.t(R.string.s_bg_graphite))
    private fun homeStyleDialog() {
        val opts = arrayOf(L.t(R.string.s_new_start_page), L.t(R.string.s_classic_start_page))
        AlertDialog.Builder(this).setTitle(L.t(R.string.s_start_page_style))
            .setItems(opts) { _, i -> Cfg.setHomeStyle(this, if (i == 1) "old" else ""); recreate() }
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
    }

    /** Sites the user chose to block: tap one to remove it, or add a host by typing. Local only. */
    private fun blockedDialog() {
        val list = BlockSites.decode(prefs.getString("blocked_sites", null))
        fun save(l: List<String>) { if (BackupGuard.blocked(prefs)) { android.widget.Toast.makeText(this, L.t(R.string.s_bk_pending), android.widget.Toast.LENGTH_LONG).show(); return }; prefs.edit().putString("blocked_sites", BlockSites.encode(l)).apply() }
        val b = AlertDialog.Builder(this).setTitle(L.f(R.string.sf_blocked_n, list.size))
        if (list.isNotEmpty()) b.setItems(list.toTypedArray()) { _, i ->
            AlertDialog.Builder(this).setTitle(list[i]).setPositiveButton(L.t(R.string.s_remove_from_list)) { _, _ -> BlockSites.remove(list, list[i])?.let { save(it) }; blockedDialog() }
                .setNegativeButton(L.t(R.string.s_cancel), null).show() }
        fun addDialog(init: String) {
            val et = android.widget.EditText(this).apply { setText(init); hint = "example.com"; inputType = android.text.InputType.TYPE_TEXT_VARIATION_URI; setSingleLine() }
            AlertDialog.Builder(this).setTitle(L.t(R.string.s_block_this_site)).setView(android.widget.FrameLayout(this).apply { val pad = (24 * resources.displayMetrics.density).toInt(); setPadding(pad, 0, pad, 0); addView(et) })
                .setPositiveButton(L.t(R.string.s_block_this_site)) { _, _ ->
                    val nl = BlockSites.add(list, et.text.toString())
                    if (nl != null && BackupGuard.blocked(prefs)) { android.widget.Toast.makeText(this, L.t(R.string.s_bk_pending), android.widget.Toast.LENGTH_LONG).show(); addDialog(et.text.toString()); return@setPositiveButton }
                    if (nl != null) save(nl) else android.widget.Toast.makeText(this, L.t(R.string.s_site_already_blocked), android.widget.Toast.LENGTH_SHORT).show()
                    blockedDialog() }
                .setNegativeButton(L.t(R.string.s_cancel), null).show() }
        b.setPositiveButton(L.t(R.string.s_add_a_site)) { _, _ -> addDialog("") }
        b.setNegativeButton(L.t(R.string.s_close), null).show()
    }

    private fun autoplayLabel() = when (Autoplay.valid(prefs.getString("autoplay", null))) { Autoplay.MUTED -> L.t(R.string.s_autoplay_o_muted); Autoplay.ALL -> L.t(R.string.s_autoplay_o_all); else -> L.t(R.string.s_autoplay_o_default) }
    private fun autoplayDialog() {
        val names = arrayOf(L.t(R.string.s_autoplay_o_default), L.t(R.string.s_autoplay_o_muted), L.t(R.string.s_autoplay_o_all))
        AlertDialog.Builder(this).setTitle(L.t(R.string.s_autoplay))
            .setSingleChoiceItems(names, Autoplay.IDS.indexOf(Autoplay.valid(prefs.getString("autoplay", null)))) { d, w -> d.dismiss(); prefs.edit().putString("autoplay", Autoplay.IDS[w]).apply(); recreate() }
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
    }
    private fun permDialog() {
        val rt = MainActivity.runtime
        if (rt == null) { android.widget.Toast.makeText(this, L.t(R.string.s_open_a_tab_first), android.widget.Toast.LENGTH_SHORT).show(); return }
        try {
            rt.storageController.getAllPermissions().accept({ list ->
                runOnUiThread {
                    val items = (list ?: emptyList()).filter { !it.privateMode && it.permission != org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE && it.permission != org.mozilla.geckoview.GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE }   // autoplay rows are not used by the engine path, so they are not listed as if they were grants
                    if (items.isEmpty()) { android.widget.Toast.makeText(this, L.t(R.string.s_no_saved_site_permissions), android.widget.Toast.LENGTH_SHORT).show(); return@runOnUiThread }
                    fun nm(p: Int) = when (p) { 0 -> L.t(R.string.s_location); 1 -> L.t(R.string.s_notifications); 2 -> L.t(R.string.s_persistent_storage); 4, 5 -> L.t(R.string.s_autoplay); 7 -> L.t(R.string.s_tracking_exceptions); 8 -> L.t(R.string.s_crosssite_storage); else -> L.t(R.string.s_other) }
                    fun vl(v: Int) = when (v) { 1 -> L.t(R.string.s_allowed); 2 -> L.t(R.string.s_blocked); else -> L.t(R.string.s_ask) }
                    val labels = items.map { (android.net.Uri.parse(it.uri).host ?: it.uri) + ": " + nm(it.permission) + " - " + vl(it.value) }.toTypedArray()
                    AlertDialog.Builder(this).setTitle(L.t(R.string.s_site_permissions_tap_to_reset_to)).setItems(labels) { _, w ->
                        try { rt.storageController.setPermission(items[w], org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission.VALUE_PROMPT) } catch (e: Exception) { }
                        android.widget.Toast.makeText(this, L.t(R.string.s_reset_to_ask), android.widget.Toast.LENGTH_SHORT).show() }
                        .setNegativeButton(L.t(R.string.s_close), null).show()
                }
            }, { runOnUiThread { android.widget.Toast.makeText(this, L.t(R.string.s_could_not_read_site_permissions), android.widget.Toast.LENGTH_SHORT).show() } })
        } catch (e: Exception) { android.widget.Toast.makeText(this, L.t(R.string.s_could_not_read_site_permissions), android.widget.Toast.LENGTH_SHORT).show() }
    }

    /** Lists translation language data stored on the phone and lets the user delete it. Nothing is downloaded here. */
    // ---- Custom ! shortcuts: a list dialog, an editor, and a preview of the destination site before anything is saved. ----
    private fun customBangs() {
        val px = { v: Int -> (v * resources.displayMetrics.density).toInt() }
        val h = (resources.displayMetrics.heightPixels * 0.62f).toInt().coerceAtMost(px(480))
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = android.view.ViewGroup.LayoutParams(-1, h) }
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(this).apply { addView(body) }, LinearLayout.LayoutParams(-1, 0, 1f))
        lateinit var dlg: AlertDialog
        fun btn(label: String, tap: () -> Unit) = TextView(this).apply { text = label; textSize = 15f; gravity = Gravity.CENTER_VERTICAL or Gravity.END; setTextColor(0xFF00796B.toInt()); setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(px(20), px(12), px(20), px(12)); isClickable = true; setOnClickListener { tap() } }
        fun toast(id: Int) = android.widget.Toast.makeText(this, L.t(id), android.widget.Toast.LENGTH_LONG).show()
        fun errToast(e: CustomBangs.Err) = toast(when (e) { CustomBangs.Err.KEY -> R.string.s_cb_e_key; CustomBangs.Err.NAME -> R.string.s_cb_e_name; CustomBangs.Err.TEMPLATE -> R.string.s_cb_e_tpl; CustomBangs.Err.FULL -> R.string.s_cb_e_full })
        fun render() {
            body.removeAllViews()
            val dec = CustomBangs.decode(prefs.getString(CustomBangs.PREF, null))
            body.addView(TextView(this).apply { text = L.f(R.string.sf_cb_builtin, Bangs.list.joinToString(", ") { it.key }); textSize = 12.5f; setPadding(px(20), px(4), px(20), px(8)) })
            if (dec.unreadable) body.addView(TextView(this).apply { text = L.t(R.string.s_cb_unreadable); textSize = 13f; setTextColor(0xFFC62828.toInt()); setPadding(px(20), px(4), px(20), px(8)) })
            if (dec.list.isEmpty() && !dec.unreadable) body.addView(TextView(this).apply { text = L.t(R.string.s_cb_none); textSize = 14f; setPadding(px(20), px(8), px(20), px(8)) })
            dec.list.forEach { e -> body.addView(LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(20), px(10), px(20), px(10)); isClickable = true
                addView(TextView(this@SettingsActivity).apply { text = "!" + e.key + "  " + e.name; textSize = 16f })
                addView(TextView(this@SettingsActivity).apply { text = CustomBangs.hostOf(e.template) ?: ""; textSize = 13f; alpha = 0.7f })
                setOnClickListener { edit(e) { render() } } }) }
        }
        fun add() = edit(null) { render() }
        render()
        root.addView(btn(L.t(R.string.s_cb_add)) { if (CustomBangs.decode(prefs.getString(CustomBangs.PREF, null)).unreadable) toast((if (BackupGuard.blocked(prefs)) R.string.s_bk_pending else R.string.s_cb_e_refused)) else add() }, LinearLayout.LayoutParams(-1, -2))
        if (!prefs.getString(CustomBangs.PREF, null).isNullOrEmpty()) root.addView(btn(L.t(R.string.s_cb_copy)) {
            val raw = prefs.getString(CustomBangs.PREF, null) ?: ""
            if (raw.isNotEmpty()) { (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("shortcuts", raw)); toast(R.string.s_copied) } }, LinearLayout.LayoutParams(-1, -2))
        if (!prefs.getString(CustomBangs.PREF, null).isNullOrEmpty()) root.addView(btn(L.t(R.string.s_cb_clear)) { AlertDialog.Builder(this).setMessage(L.t(R.string.s_cb_clear_q))
            .setPositiveButton(L.t(R.string.s_delete)) { _, _ -> if (CustomBangs.clear(prefs)) { toast(R.string.s_cb_deleted); render() } else toast(if (BackupGuard.blocked(prefs)) R.string.s_bk_pending else R.string.s_cb_e_refused) }
            .setNegativeButton(L.t(R.string.s_cancel), null).show() }, LinearLayout.LayoutParams(-1, -2))
        root.addView(btn(L.t(R.string.s_close)) { dlg.dismiss() }, LinearLayout.LayoutParams(-1, -2))
        dlg = AlertDialog.Builder(this).setTitle(L.t(R.string.s_cb_title)).setView(root).create(); dlg.show()
    }
    private fun edit(old: CustomBangs.Entry?, after: () -> Unit) {
        val px = { v: Int -> (v * resources.displayMetrics.density).toInt() }
        fun field(hint: String, text: String, max: Int) = EditText(this).apply { this.hint = hint; setText(text); if (max < 100) setSingleLine() else maxLines = 4; filters = arrayOf(android.text.InputFilter.LengthFilter(max)); inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI or (if (max < 100) 0 else android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) }
        val k = field(L.t(R.string.s_cb_key_hint), old?.key ?: "", CustomBangs.KEY_MAX + 1); val n = field(L.t(R.string.s_cb_name_hint), old?.name ?: "", CustomBangs.NAME_MAX); val t = field(L.t(R.string.s_cb_tpl_hint), old?.template ?: "", CustomBangs.TPL_MAX)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(20), px(8), px(20), px(8)); addView(k); addView(n); addView(t) }
        val b = AlertDialog.Builder(this).setTitle(L.t(R.string.s_cb_edit)).setView(ScrollView(this).apply { addView(col) })
            .setPositiveButton(L.t(R.string.s_save), null).setNegativeButton(L.t(R.string.s_cancel), null)
        if (old != null) b.setNeutralButton(L.t(R.string.s_delete), null)
        val d = b.create(); d.show()
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val dec = CustomBangs.decode(prefs.getString(CustomBangs.PREF, null))
            if (dec.unreadable) { android.widget.Toast.makeText(this, L.t((if (BackupGuard.blocked(prefs)) R.string.s_bk_pending else R.string.s_cb_e_refused)), android.widget.Toast.LENGTH_LONG).show(); return@setOnClickListener }
            val key = CustomBangs.cleanKey(k.text.toString()); val name = n.text.toString().trim(); val tpl = t.text.toString().trim()
            val others = dec.list.filter { it.key != old?.key }
            val err = CustomBangs.check(key, name, tpl, others)
            if (err != null) { android.widget.Toast.makeText(this, L.t(when (err) { CustomBangs.Err.KEY -> R.string.s_cb_e_key; CustomBangs.Err.NAME -> R.string.s_cb_e_name; CustomBangs.Err.TEMPLATE -> R.string.s_cb_e_tpl; CustomBangs.Err.FULL -> R.string.s_cb_e_full }), android.widget.Toast.LENGTH_LONG).show(); return@setOnClickListener }
            // The user sees which site will receive the typed words before anything is saved.
            AlertDialog.Builder(this).setMessage(L.f(R.string.sf_cb_save_q, key, CustomBangs.hostOf(tpl) ?: ""))
                .setPositiveButton(L.t(R.string.s_save)) { _, _ ->
                    val list = dec.list.map { if (it.key == old?.key) CustomBangs.Entry(key, name, tpl) else it }.let { if (old == null) listOf(CustomBangs.Entry(key, name, tpl)) + it else it }
                    if (CustomBangs.put(prefs, list)) { android.widget.Toast.makeText(this, L.t(R.string.s_cb_saved), android.widget.Toast.LENGTH_SHORT).show(); d.dismiss(); after() }
                    else android.widget.Toast.makeText(this, L.t((if (BackupGuard.blocked(prefs)) R.string.s_bk_pending else R.string.s_cb_e_refused)), android.widget.Toast.LENGTH_LONG).show() }
                .setNegativeButton(L.t(R.string.s_cancel), null).show() }
        d.getButton(AlertDialog.BUTTON_NEUTRAL)?.setOnClickListener {
            AlertDialog.Builder(this).setMessage(L.f(R.string.sf_cb_delete_q, old!!.key))
                .setPositiveButton(L.t(R.string.s_delete)) { _, _ ->
                    val dec = CustomBangs.decode(prefs.getString(CustomBangs.PREF, null))
                    if (CustomBangs.put(prefs, dec.list.filter { it.key != old.key })) { android.widget.Toast.makeText(this, L.t(R.string.s_cb_deleted), android.widget.Toast.LENGTH_SHORT).show(); d.dismiss(); after() }
                    else android.widget.Toast.makeText(this, L.t((if (BackupGuard.blocked(prefs)) R.string.s_bk_pending else R.string.s_cb_e_refused)), android.widget.Toast.LENGTH_LONG).show() }
                .setNegativeButton(L.t(R.string.s_cancel), null).show() }
    }
    private fun translateModels() {
        Translate.downloadedModels { all ->
            val have = all.filter { it.second && it.first.isNotEmpty() && it.first != "en" }
            runOnUiThread { if (!isFinishing) TranslateUi.models(this, have) { code -> Translate.deleteLanguage(code) { ok -> runOnUiThread { if (ok) android.widget.Toast.makeText(this, L.t(R.string.s_translate_deleted), android.widget.Toast.LENGTH_SHORT).show() } } } }
        }
    }
    private fun pickEngine() {
        val cur = prefs.getString("engine", null) ?: "google"
        val names = Engines.list.map { it.name } + L.t(R.string.s_custom_search_address_dots)
        val ids = Engines.list.map { it.id } + "custom"
        AlertDialog.Builder(this).setTitle(L.t(R.string.s_search_engine))
            .setSingleChoiceItems(object : android.widget.ArrayAdapter<String>(this, android.R.layout.select_dialog_singlechoice, names) {
                override fun getView(position: Int, convertView: android.view.View?, parent: android.view.ViewGroup): android.view.View {
                    val v = super.getView(position, convertView, parent) as android.widget.CheckedTextView
                    val res = resources.getIdentifier("eng_" + ids[position], "drawable", packageName)
                    val dr = androidx.core.content.res.ResourcesCompat.getDrawable(resources, res, theme)
                    val sz = (24 * resources.displayMetrics.density).toInt()
                    dr?.setBounds(0, 0, sz, sz)
                    v.setCompoundDrawablesRelative(dr, null, null, null)
                    v.compoundDrawablePadding = (14 * resources.displayMetrics.density).toInt()
                    v.contentDescription = names[position]
                    return v
                }
            }, ids.indexOf(cur).coerceAtLeast(0)) { d, w ->
                d.dismiss()
                if (ids[w] != "custom") { prefs.edit().putString("engine", ids[w]).apply(); recreate() }
                else {
                    val et = android.widget.EditText(this).apply { hint = "https://example.com/search?q=%s"; setText(prefs.getString("engineCustom", "") ?: ""); isSingleLine = true }
                    AlertDialog.Builder(this).setTitle(L.t(R.string.s_custom_search_address))
                        .setMessage("Use https and put %s where the search words go. Your searches are sent to that address.").setView(et)
                        .setPositiveButton(L.t(R.string.s_save)) { _, _ ->
                            val t = et.text.toString().trim()
                            if (Engines.validCustom(t)) { prefs.edit().putString("engine", "custom").putString("engineCustom", t).apply(); recreate() }
                            else android.widget.Toast.makeText(this, "Needs https and exactly one %s", android.widget.Toast.LENGTH_LONG).show() }
                        .setNegativeButton(L.t(R.string.s_cancel), null).show()
                }
            }.setNegativeButton(L.t(R.string.s_cancel), null).show()
    }

    private fun webSchemeLabel() = when (WebScheme.valid(prefs.getString("web_scheme", null))) { "light" -> L.t(R.string.s_light); "dark" -> L.t(R.string.s_dark); else -> L.t(R.string.s_system_default) }
    private fun pickWebScheme() {
        val names = arrayOf(L.t(R.string.s_system_default), L.t(R.string.s_light), L.t(R.string.s_dark))
        AlertDialog.Builder(this).setTitle(L.t(R.string.s_website_appearance))
            .setSingleChoiceItems(names, WebScheme.IDS.indexOf(WebScheme.valid(prefs.getString("web_scheme", null)))) { d, w ->
                d.dismiss(); prefs.edit().putString("web_scheme", WebScheme.IDS[w]).apply()
                try { MainActivity.runtime?.let { Cfg.apply(this, it) } } catch (e: Exception) { }
                recreate() }
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
    }

    private fun pickTheme() {
        val ids = listOf("system", "light", "dark", "auto", "solar"); val names = arrayOf(L.t(R.string.s_system_default), L.t(R.string.s_light), L.t(R.string.s_dark), L.t(R.string.s_dark_at_night), L.t(R.string.s_theme_solar))
        AlertDialog.Builder(this).setTitle(L.t(R.string.s_theme))
            .setSingleChoiceItems(names, ids.indexOf(Theme.choice(this)).coerceAtLeast(0)) { d, w -> d.dismiss(); Theme.set(this, ids[w]) }
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
    }
    override fun finish() { super.finish(); Motion.pageOut(this) }

    private fun showBookmarkOriginals() {
        val text = BookmarkStore.originals(prefs).joinToString("\n\n----\n\n")
        val bad = BookmarkStore.unreadable(prefs)
        OriginalsDialog.show(this, L.t(R.string.s_bm_orig_title), L.t(R.string.s_bm_orig_note), text, L.t(R.string.s_note_copy), {
            (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("bookmarks", text))
            android.widget.Toast.makeText(this, L.t(R.string.s_copied), android.widget.Toast.LENGTH_SHORT).show() },
            if (bad > 0) L.t(R.string.s_bm_repair) else null,
            { android.app.AlertDialog.Builder(this).setMessage(L.f(R.string.sf_bm_repair_confirm, bad)).setPositiveButton(L.t(R.string.s_bm_repair)) { _, _ ->
                android.widget.Toast.makeText(this, L.t(if (BookmarkStore.repair(prefs)) R.string.s_bm_repaired else R.string.s_bm_save_blocked), android.widget.Toast.LENGTH_LONG).show() }
                .setNegativeButton(L.t(R.string.s_cancel), null).show() })
    }
}
