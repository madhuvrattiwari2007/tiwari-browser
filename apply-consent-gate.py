#!/usr/bin/env python3
"""Replay: TIWARI Beta 1.9.1 -> consent-gated model sharing (prepared 1.9.2 change set).
Apply from the repo root of the UNZIPPED TIWARI-Beta-1.9.1-full-source-backup.zip:
    python3 apply-consent-gate.py
Idempotent-safe: every replacement asserts its anchor exists exactly once.
What this changes (privacy-safe default: nothing is sent before an explicit user choice):
 1. browser/src/main/java/com/tiwari/browser/InstallInfo.kt  - decided-gate in InstallLogic, real-key check, decide()
 2. browser/src/main/java/com/tiwari/browser/MainActivity.kt - first-run Allow / Don't allow dialog
 3. browser/src/main/java/com/tiwari/browser/SettingsActivity.kt - switch subtitle key
 4. browser/src/main/res/values/strings_ui.xml + values-hi   - new subtitle string (en/hi)
 5. browser/src/test/.../RenderCloseAllTest.kt               - selection bar rendered on REAL dialog backgrounds
 6. browser/src/test/.../InstallLogicTest.kt                 - rewritten: 12 consent-gate tests
"""
import re, sys, os

def rep(path, old, new, count=1):
    s = open(path).read()
    assert s.count(old) == count, f"anchor not unique/found in {path}: {old[:60]!r}"
    open(path, 'w').write(s.replace(old, new))
    print("patched", path)

ROOT = os.getcwd()
P = lambda *a: os.path.join(ROOT, *a)

# ---- 1. InstallInfo.kt ----
f = P('browser/src/main/java/com/tiwari/browser/InstallInfo.kt')
rep(f,
""" * Disclosed in Settings > Data and privacy, on by default, with an off switch. The app sends the owner exactly one thing:
 * this phone's model (Build.MODEL), stored under a random install id. Not the typed name, not browsing, history,
 * notifications, location, Google name or email. Turning it off asks to delete that record and the random id.""",
""" * Consent-gated: nothing is sent before the user explicitly chooses Allow (first-run prompt or the Settings switch).
 * The app sends the owner exactly one thing: this phone's model (Build.MODEL), stored under a random install id.
 * Not the typed name, not browsing, history, notifications, location, Google name or email.
 * Don't allow / turning it off asks to delete that record and the random id. Default before any choice: no send.""")

rep(f,
"""    fun enabled() = st.bool("shareInstall", true)""",
"""    fun decided() = st.bool("shareInstallDecided", false)
    /** Off until the user has explicitly chosen; an explicit choice is stored by setEnabledNow. */
    fun enabled() = decided() && st.bool("shareInstall", false)""")

rep(f,
"""    fun setEnabledNow(on: Boolean) { st.put("shareInstall", on); if (on) st.put("iiPendingDelete", false) }""",
"""    fun setEnabledNow(on: Boolean) { st.put("shareInstallDecided", true); st.put("shareInstall", on); if (on) st.put("iiPendingDelete", false) }""")

rep(f,
"""    fun available() = BuildConfig.API_KEY.isNotBlank()
    fun enabled(c: Context) = prefs(c).getBoolean("shareInstall", true)""",
"""    /** Only a real Google web API key enables any of this; placeholder keys make every path inert. */
    fun available() = BuildConfig.API_KEY.startsWith("AIza")
    fun decided(c: Context) = prefs(c).getBoolean("shareInstallDecided", false)
    fun enabled(c: Context) = decided(c) && prefs(c).getBoolean("shareInstall", false)""")

rep(f,
'''    const val EXPLAIN = "This app sends this phone's model (for example V2347) to the app owner, saved under a random install ID created for this app. It sends no other data of yours to the owner: not your name, browsing, history, location or notifications. Like any internet request, the connection itself reaches Google's servers and carries what every request does, such as your network address. Turn the switch off to stop and delete what was sent."''',
'''    const val EXPLAIN = "If you allow, this app sends this phone's model (for example V2347) to the app owner, saved under a random install ID created for this app. It sends no other data of yours to the owner: not your name, browsing, history, location or notifications. Like any internet request, the connection itself reaches Google's servers and carries what every request does, such as your network address. Nothing is sent before you choose. Turn the switch off later to stop and delete what was sent."''')

rep(f,
"""    fun setEnabled(c: Context, on: Boolean) { if (!available()) return; val l = logic(c); l.setEnabledNow(on)
        io.execute { if (on) l.syncNow() else l.stopNow() } }""",
"""    fun setEnabled(c: Context, on: Boolean) { if (!available()) return; val l = logic(c); l.setEnabledNow(on)
        io.execute { if (on) l.syncNow() else l.stopNow() } }
    /** The first-run choice. Allow starts the one-model send; Don't allow never sends and cleans any earlier record. */
    fun decide(c: Context, allow: Boolean) = setEnabled(c, allow)""")

# ---- 2. MainActivity.kt ----
rep(P('browser/src/main/java/com/tiwari/browser/MainActivity.kt'),
"""        setContentView(R.layout.main)
        LocalHistory.prewarm(applicationContext)   // warm the start-page top-sites cache off the UI thread""",
"""        setContentView(R.layout.main)
        // One-time consent gate for the phone-model note: nothing is sent before an explicit choice (InstallInfo).
        if (InstallInfo.available() && !InstallInfo.decided(this)) {
            android.app.AlertDialog.Builder(this).setTitle(L.t(R.string.s_share_phone_model)).setMessage(InstallInfo.EXPLAIN).setCancelable(false)
                .setPositiveButton(L.t(R.string.s_allow)) { _, _ -> InstallInfo.decide(this, true) }
                .setNegativeButton(L.t(R.string.s_dont_allow)) { _, _ -> InstallInfo.decide(this, false) }.show()
        }
        LocalHistory.prewarm(applicationContext)   // warm the start-page top-sites cache off the UI thread""")

# ---- 3. SettingsActivity.kt ----
rep(P('browser/src/main/java/com/tiwari/browser/SettingsActivity.kt'),
    "R.string.s_on_by_default_see_the_note", "R.string.s_model_switch_note_sub")

# ---- 4. strings en + hi ----
for rel, txt in [('browser/src/main/res/values/strings_ui.xml',
     '<string name="s_model_switch_note_sub">Off until you allow it. See the note at the bottom.</string>'),
    ('browser/src/main/res/values-hi/strings_ui.xml',
     '<string name="s_model_switch_note_sub">जब तक आप अनुमति न दें, बंद रहता है। नीचे दिया नोट देखें।</string>')]:
    path = P(rel)
    s = open(path).read()
    s2 = re.sub(r'\s*<string name="s_on_by_default_see_the_note">[^\n]*</string>', '\n    ' + txt, s)
    assert 's_model_switch_note_sub' in s2 and 's_on_by_default_see_the_note' not in s2, rel
    open(path, 'w').write(s2)
    print("patched", path)

# ---- 5. RenderCloseAllTest.kt: selection bar on real dialog backgrounds ----
rep(P('browser/src/test/java/com/tiwari/browser/RenderCloseAllTest.kt'),
"""        val sb = SheetViews.selectionBar(a, false, false) {}
        sb.count.text = L.f(R.string.sf_selected_n, 2)   // fixture count; real component + real strings
        draw(sb.view, 1080, "sheet_selection_bar_$tag")""",
"""        // fixture: composite the real selection bar on the REAL dialog backgrounds from buildTabGrid
        // (light 0xFFF8F8FC / dark 0xFF171724) so the PNG shows the contrast the app actually has;
        // the bare view has no background of its own because the dialog supplies it.
        val sbL = SheetViews.selectionBar(a, false, false) {}
        sbL.count.text = L.f(R.string.sf_selected_n, 2)   // fixture count; real component + real strings
        val frL = LinearLayout(a).apply { setBackgroundColor(0xFFF8F8FC.toInt()); addView(sbL.view) }
        draw(frL, 1080, "sheet_selection_bar_light_$tag")
        val sbD = SheetViews.selectionBar(a, true, false) {}
        sbD.count.text = L.f(R.string.sf_selected_n, 2)
        val frD = LinearLayout(a).apply { setBackgroundColor(0xFF171724.toInt()); addView(sbD.view) }
        draw(frD, 1080, "sheet_selection_bar_dark_$tag")""")

# ---- 6. InstallLogicTest.kt: full rewrite ----
TEST = '''package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

/** Consent gate: nothing is sent before an explicit choice (setEnabledNow, from the prompt or the Settings switch). */
class InstallLogicTest {
    class FakeStore : Store { val m = HashMap<String, Any>()
        override fun str(k: String) = m[k] as String?
        override fun bool(k: String, d: Boolean) = (m[k] as Boolean?) ?: d
        override fun put(k: String, v: String) { m[k] = v }
        override fun put(k: String, v: Boolean) { m[k] = v }
        override fun remove(k: String) { m.remove(k) } }
    class FakeRemote : Remote { val log = ArrayList<String>(); var offline = false; var n = 0; var refreshError: String? = null; var onPut: (() -> Unit)? = null
        private fun chk() { if (offline) throw RuntimeException("offline") }
        override fun signUp(): InstallApi.Session { chk(); log += "signUp"; n++; return InstallApi.Session("u$n", "t$n", "r$n") }
        override fun refresh(rt: String): InstallApi.Session { chk(); refreshError?.let { throw RuntimeException(it) }; log += "refresh"; return InstallApi.Session("u1", "t", rt) }
        override fun put(s: InstallApi.Session, model: String) { chk(); log += "put:$model"; onPut?.invoke() }
        override fun deleteRecord(s: InstallApi.Session) { chk(); log += "delRecord" }
        override fun deleteAccount(s: InstallApi.Session) { chk(); log += "delAccount" } }

    @Test fun freshInstallSendsNothingBeforeAnyChoice() {
        val st = FakeStore(); val r = FakeRemote(); val l = InstallLogic(st, r, "V2347")
        l.resumeNow(); l.syncNow(); l.resumeNow()
        assertTrue(r.log.isEmpty())
        assertFalse(l.enabled()); assertFalse(l.decided())
    }
    @Test fun allowSendsModelOnce() {
        val st = FakeStore(); val r = FakeRemote(); val l = InstallLogic(st, r, "V2347")
        l.setEnabledNow(true); l.syncNow(); l.syncNow(); l.resumeNow()
        assertEquals(listOf("signUp", "put:V2347"), r.log)
        assertTrue(l.enabled()); assertTrue(l.decided())
    }
    @Test fun dontAllowOnFreshInstallNeverTouchesNetwork() {
        val st = FakeStore(); val r = FakeRemote(); val l = InstallLogic(st, r, "M")
        l.setEnabledNow(false); l.stopNow(); l.resumeNow(); l.syncNow()
        assertTrue(r.log.isEmpty())
        assertTrue(l.decided()); assertFalse(l.enabled())
    }
    @Test fun legacyInstallThatAlreadySentStopsUntilNewChoice() {
        // state left by the old default-on build: model sent, no decided flag
        val st = FakeStore(); st.put("iiRefresh", "r1"); st.put("iiSentModel", "M")
        val r = FakeRemote(); val l = InstallLogic(st, r, "M")
        l.resumeNow(); l.syncNow()
        assertTrue(r.log.isEmpty())   // gate holds: no refresh, no re-send before a new explicit choice
        l.setEnabledNow(true); l.syncNow()
        assertTrue(r.log.isEmpty())   // allowed again: model unchanged, still nothing re-sent
    }
    @Test fun dontAllowAfterLegacySendDeletesOldRecord() {
        val st = FakeStore(); st.put("iiRefresh", "r1"); st.put("iiSentModel", "M")
        val r = FakeRemote(); val l = InstallLogic(st, r, "M")
        l.setEnabledNow(false); l.stopNow(); l.resumeNow(); l.syncNow()
        assertEquals(listOf("refresh", "delRecord", "delAccount"), r.log)
        assertNull(st.str("iiRefresh")); assertFalse(st.bool("iiPendingDelete", true))
    }
    @Test fun offlineFirstSendIsRetriedLater() {
        val st = FakeStore(); val r = FakeRemote(); val l = InstallLogic(st, r, "M")
        l.setEnabledNow(true)
        r.offline = true; l.syncNow(); assertTrue(r.log.isEmpty())
        r.offline = false; l.resumeNow(); assertEquals(listOf("signUp", "put:M"), r.log)
    }
    @Test fun optOutDeletesAndNeverSendsAgain() {
        val st = FakeStore(); val r = FakeRemote(); val l = InstallLogic(st, r, "M")
        l.setEnabledNow(true); l.syncNow(); r.log.clear()
        l.setEnabledNow(false); l.stopNow(); l.resumeNow(); l.syncNow()
        assertEquals(listOf("refresh", "delRecord", "delAccount"), r.log)
        assertNull(st.str("iiRefresh")); assertFalse(st.bool("iiPendingDelete", true))
    }
    @Test fun optOutOfflineRetriesDeleteAtNextStartAndNeverCreates() {
        val st = FakeStore(); val r = FakeRemote(); val l = InstallLogic(st, r, "M")
        l.setEnabledNow(true); l.syncNow(); r.log.clear()
        r.offline = true; l.setEnabledNow(false); l.stopNow()
        assertTrue(st.bool("iiPendingDelete", false)); assertTrue(r.log.isEmpty())
        l.resumeNow(); assertTrue(r.log.isEmpty())        // still offline: nothing created, nothing sent
        r.offline = false; l.resumeNow()
        assertEquals(listOf("refresh", "delRecord", "delAccount"), r.log); assertFalse(st.bool("iiPendingDelete", true))
        r.log.clear(); l.resumeNow(); assertTrue(r.log.isEmpty())
    }
    @Test fun denyBeforeSendingNeverSendsWhileOff() {
        val st = FakeStore(); val r = FakeRemote(); val l = InstallLogic(st, r, "M")
        l.setEnabledNow(false); l.syncNow(); assertTrue(r.log.isEmpty())
    }
    @Test fun switchedOffWhileSigningInStillGetsCleanedUp() {
        val st = FakeStore(); val r = FakeRemote(); val l = InstallLogic(st, r, "M")
        l.setEnabledNow(true)
        // opt-out arrives between sign-in and the write: the write is skipped, then the delete removes the new id
        val r2 = object : Remote by r { override fun signUp(): InstallApi.Session { val s = r.signUp(); st.put("shareInstall", false); return s } }
        val l2 = InstallLogic(st, r2, "M"); l2.syncNow()
        assertFalse(r.log.contains("put:M"))
        l2.stopNow(); assertEquals(listOf("signUp", "refresh", "delRecord", "delAccount"), r.log)
    }
    @Test fun alreadyDeletedIdDoesNotLoopForever() {
        val st = FakeStore(); val r = FakeRemote(); val l = InstallLogic(st, r, "M")
        l.setEnabledNow(true); l.syncNow(); r.log.clear(); r.refreshError = "HTTP 400"
        l.setEnabledNow(false); l.stopNow()
        assertNull(st.str("iiRefresh")); assertFalse(st.bool("iiPendingDelete", true)); assertTrue(r.log.isEmpty())
    }
    @Test fun reEnableAfterPendingDeleteClearsFlag() {
        val st = FakeStore(); val r = FakeRemote(); val l = InstallLogic(st, r, "M")
        l.setEnabledNow(true); l.syncNow(); r.offline = true; l.setEnabledNow(false); l.stopNow(); r.offline = false
        l.setEnabledNow(true); assertFalse(st.bool("iiPendingDelete", true)); l.syncNow()
        assertEquals("put:M", r.log.last())
    }
}
'''
tp = P('browser/src/test/java/com/tiwari/browser/InstallLogicTest.kt')
open(tp, 'w').write(TEST)
print("rewritten", tp)
print("ALL CONSENT-GATE PATCHES APPLIED")
