package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** Saved-sessions + reminders row families: confirm gates, exact-target deletes, the BackupGuard
 *  refusal path, alarm coupling on snooze/delete, and private-mode suppression. Host-only. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class SessRemActionsTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private val pr get() = c.getSharedPreferences("tiwari", 0)
    private fun act(p: InternalPages.Page, k: String, v: String = "") = InternalDocs.actSecure(c, p, k, v)
    private fun seedSessions(vararg ss: Pair<String, List<String>>) {
        pr.edit().putString("sessions", TabSessions.encode(ss.mapIndexed { i, s -> TabSessions.Session(s.first, (i + 1).toLong(), s.second) })).commit()
    }
    private fun sessions() = TabSessions.decode(pr.getString("sessions", null))
    private fun seedRem(url: String, due: Long): Reminders.Item {
        val r = Reminders.put(Reminders.load(c), url, "T-$url", due) as Reminders.Put.Ok
        Reminders.save(c, r.list); return r.item
    }
    private val am get() = shadowOf(c.getSystemService(android.app.AlarmManager::class.java) as android.app.AlarmManager)

    @Before fun setUp() { L.ctx = c }
    @After fun tearDown() {
        InternalDocs.clearDraft(); InternalDocs.wipeSecure(); InternalDocs.curPrivate = { false }
        InternalDocs.openUrl = null; InternalDocs.sessionOpen = null
        pr.edit().remove("sessions").remove("restore_journal").apply(); Reminders.save(c, emptyList())
    }

    @Test fun sessionOpenAsksFirstAndCapsAtTwenty() {
        val many = (1..25).map { "https://p$it.example/" }
        seedSessions("Big" to many, "Small" to listOf("https://s.example/"))
        var opened: List<String>? = null; InternalDocs.sessionOpen = { opened = it }
        assertTrue(act(InternalPages.Page.SESSIONS, "sess.open.0.ask")); assertNull(opened)          // ask alone opens nothing
        assertTrue(act(InternalPages.Page.SESSIONS, "sess.open.0.ok"))
        assertEquals(20, opened!!.size); assertEquals(many.take(20), opened)                        // the page's own take(20) cap
        assertEquals(listOf("Big", "Small"), sessions().map { it.name })                          // opening never deletes
    }

    @Test fun sessionDeleteAsksFirstAndRemovesExactlyThatName() {
        seedSessions("Alpha" to listOf("https://a.example/"), "Beta" to listOf("https://b.example/"))
        assertTrue(act(InternalPages.Page.SESSIONS, "sess.del.1.ask"))
        assertEquals(listOf("Alpha", "Beta"), sessions().map { it.name })                         // ask alone keeps everything
        assertTrue(act(InternalPages.Page.SESSIONS, "sess.del.1.ok"))
        assertEquals(listOf("Alpha"), sessions().map { it.name })                                 // only Beta went
    }

    @Test fun sessionDeleteRefusedWhileRestorePending() {
        seedSessions("Alpha" to listOf("https://a.example/"))
        pr.edit().putString("restore_journal", "{}").apply()                                      // BackupGuard.blocked
        assertTrue(act(InternalPages.Page.SESSIONS, "sess.del.0.ask"))
        assertTrue(act(InternalPages.Page.SESSIONS, "sess.del.0.ok"))
        assertEquals(listOf("Alpha"), sessions().map { it.name })                                 // refused: the store is untouched
    }

    @Test fun sessionsRowsSuppressedInPrivateMode() {
        seedSessions("Alpha" to listOf("https://a.example/"))
        InternalDocs.curPrivate = { true }
        assertFalse(act(InternalPages.Page.SESSIONS, "sess.open.0.ask"))
        assertFalse(act(InternalPages.Page.SESSIONS, "sess.del.0.ask"))
    }

    @Test fun reminderOpenSnoozeAndDeleteCoupleAlarms() {
        val now = System.currentTimeMillis()
        val e = seedRem("https://r.example/x", now + 60_000)
        var opened: String? = null; InternalDocs.openUrl = { opened = it }
        assertTrue(act(InternalPages.Page.REMINDERS, "rem.open.${e.id}")); assertEquals("https://r.example/x", opened)
        assertTrue(act(InternalPages.Page.REMINDERS, "rem.s1.${e.id}"))
        val l1 = Reminders.load(c); assertEquals(1, l1.size)
        assertTrue(l1[0].due >= now + 3_500_000L)                                                 // snoozed ~1h out
        assertNotNull(am.nextScheduledAlarm)                                                      // re-armed for the new due
        assertTrue(act(InternalPages.Page.REMINDERS, "rem.del.${e.id}"))
        assertTrue(Reminders.load(c).isEmpty()); assertNull(am.nextScheduledAlarm)                // delete disarms too
    }

    @Test fun reminderDeleteAllAsksFirst() {
        seedRem("https://r1.example/", System.currentTimeMillis() + 60_000)
        seedRem("https://r2.example/", System.currentTimeMillis() + 120_000)
        assertTrue(act(InternalPages.Page.REMINDERS, "rem.all.ask"))
        assertEquals(2, Reminders.load(c).size)                                                   // ask alone keeps both
        assertTrue(act(InternalPages.Page.REMINDERS, "rem.all.ok"))
        assertTrue(Reminders.load(c).isEmpty()); assertNull(am.nextScheduledAlarm)
    }
}
