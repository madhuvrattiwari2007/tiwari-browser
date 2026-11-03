package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class RemindersTest {
    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()
    @Test fun rules() {
        assertTrue(Reminders.offered(false, "https://a.org/x")); assertFalse(Reminders.offered(true, "https://a.org/x")); assertFalse(Reminders.offered(false, "about:home")); assertFalse(Reminders.offered(false, null))
        assertEquals("a.org", Reminders.host("https://www.a.org/p?q=secret#f"))
        val tz = java.util.TimeZone.getTimeZone("Asia/Kolkata"); val now = 1_800_000_000_000L
        val cs = Reminders.choices(now, tz); assertEquals(now + 3_600_000L, cs[0].due); assertEquals(now + 10_800_000L, cs[1].due)
        val c = java.util.Calendar.getInstance(tz).apply { timeInMillis = cs[2].due }; assertEquals(9, c.get(java.util.Calendar.HOUR_OF_DAY)); assertEquals(0, c.get(java.util.Calendar.MINUTE)); assertTrue(cs[2].due > now)
        val p = Reminders.put(emptyList(), "https://a.org/x", " T ", 5L) as Reminders.Put.Ok; assertEquals("T", p.item.title)
        val q = Reminders.put(p.list, "https://a.org/x", "T2", 9L) as Reminders.Put.Ok; assertEquals(1, q.list.size); assertEquals(p.item.id, q.item.id); assertEquals(9L, q.list[0].due)
        assertTrue(Reminders.put(q.list, "file:///x", "t", 1L) is Reminders.Put.NotPage)
        var l = emptyList<Reminders.Item>(); for (i in 1..Reminders.MAX) l = (Reminders.put(l, "https://s$i.org/", "t", i.toLong()) as Reminders.Put.Ok).list
        assertTrue(Reminders.put(l, "https://new.org/", "t", 1L) is Reminders.Put.Full); assertEquals(Reminders.MAX, l.size)
        assertTrue(Reminders.put(l, "https://s3.org/", "t", 1L) is Reminders.Put.Ok)   // same page still replaces when full
        assertEquals(l, Reminders.decode(Reminders.encode(l))); assertTrue(Reminders.decode("not json").isEmpty()); assertEquals(1, Reminders.decode("[{\"i\":1,\"u\":\"https://a.org\",\"d\":3},{\"bad\":1}]").size)
    }
    @Test fun pickingATimeSavesAndArmsOneAlarmAndNothingBeforeThat() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = PI.fld("cur").get(a) as MainActivity.Tab; t.url = "https://news.site.org/s?id=7"; t.title = "News"
        val am = shadowOf(a.getSystemService(android.app.AlarmManager::class.java))
        a.remindPage(t); idle(); assertTrue(Reminders.load(a).isEmpty()); assertNull(am.nextScheduledAlarm)
        val d = ShadowAlertDialog.getLatestAlertDialog(); shadowOf(d.listView).performItemClick(1); idle()
        val l = Reminders.load(a); assertEquals(1, l.size); assertEquals("https://news.site.org/s?id=7", l[0].url); assertNotNull(am.nextScheduledAlarm)
        // cancelling from the list removes it and its alarm
        Reminders.disarm(a, l[0].id); Reminders.save(a, Reminders.remove(l, l[0].id)); assertNull(am.nextScheduledAlarm); assertTrue(Reminders.load(a).isEmpty())
    }
    @Test fun privateTabAndChangedPageSaveNothing() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val t = PI.fld("cur").get(a) as MainActivity.Tab; t.url = "https://news.site.org/s"
        val before = ShadowAlertDialog.getLatestAlertDialog(); a.remindPage(MainActivity.Tab(t.session, true)); assertSame(before, ShadowAlertDialog.getLatestAlertDialog())
        a.remindPage(t); val d = ShadowAlertDialog.getLatestAlertDialog(); t.url = "https://other.org/"; shadowOf(d.listView).performItemClick(0); idle()
        assertTrue(Reminders.load(a).isEmpty())
    }
    @Test fun alarmShowsNotificationWithSiteNameOnlyAndKeepsTheReminder() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val it = (Reminders.put(emptyList(), "https://www.news.site.org/secret/path?token=abc", "Private title", 1L) as Reminders.Put.Ok); Reminders.save(a, it.list)
        ReminderReceiver().onReceive(a, android.content.Intent(a, ReminderReceiver::class.java).putExtra("id", it.item.id)); idle()
        val ns = shadowOf(a.getSystemService(android.app.NotificationManager::class.java)).allNotifications; assertEquals(1, ns.size)
        val ex = ns[0].extras; val txt = ex.getCharSequence(android.app.Notification.EXTRA_TEXT).toString(); assertEquals("news.site.org", txt)
        assertFalse(ex.keySet().joinToString { ex.get(it).toString() }.contains("token")); assertEquals(1, Reminders.load(a).size)
        ReminderReceiver().onReceive(a, android.content.Intent(a, ReminderReceiver::class.java).putExtra("id", 999L)); assertEquals(1, shadowOf(a.getSystemService(android.app.NotificationManager::class.java)).allNotifications.size)
    }
    @Test fun rearmSetsOnlyFutureOnes() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val am = shadowOf(a.getSystemService(android.app.AlarmManager::class.java))
        Reminders.save(a, listOf(Reminders.Item(1, "https://a.org", "a", 100L))); Reminders.rearm(a, 1000L); assertNull(am.nextScheduledAlarm)
        Reminders.save(a, listOf(Reminders.Item(1, "https://a.org", "a", 5000L))); Reminders.rearm(a, 1000L); assertNotNull(am.nextScheduledAlarm)
    }
}
