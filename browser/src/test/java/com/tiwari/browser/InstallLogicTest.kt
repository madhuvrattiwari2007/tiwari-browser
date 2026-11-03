package com.tiwari.browser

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
