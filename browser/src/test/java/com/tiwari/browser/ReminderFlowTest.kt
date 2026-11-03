package com.tiwari.browser

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

/** Real MainActivity reminder flow with a synthetic address: dialog, tap a time, saved, alarm set, receiver fires, notification names the site only, notification tap carries the page. Robolectric, not the phone. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class ReminderFlowTest {
    @Test fun setFireAndOpen() {
        val a = MenuRig.make("https://news.site.org/a/story.html?id=77", false)
        (MenuRig.fld("cur").get(a) as MainActivity.Tab).title = "Story"
        a.remindPage(MenuRig.fld("cur").get(a) as MainActivity.Tab); MenuRig.idle()
        val d = ShadowAlertDialog.getLatestAlertDialog(); assertNotNull(d)
        val lv = d.listView; assertEquals(3, lv.count)
        shadowOf(lv).performItemClick(0); MenuRig.idle()
        val l = Reminders.load(a); assertEquals(1, l.size); assertEquals("https://news.site.org/a/story.html?id=77", l[0].url)
        val am = shadowOf(a.getSystemService(android.content.Context.ALARM_SERVICE) as AlarmManager)
        val al = am.nextScheduledAlarm; assertNotNull("alarm set", al); assertEquals(l[0].due, al!!.triggerAtTime)
        ReminderReceiver().onReceive(a, Intent(a, ReminderReceiver::class.java).putExtra("id", l[0].id))
        val ns = shadowOf(a.getSystemService(NotificationManager::class.java)).allNotifications; assertEquals(1, ns.size)
        val txt = ns[0].extras.getCharSequence(android.app.Notification.EXTRA_TEXT).toString(); assertEquals("news.site.org", txt)
        val pi = shadowOf(ns[0].contentIntent).savedIntent; assertEquals("https://news.site.org/a/story.html?id=77", pi.dataString)
        // a deleted reminder fires nothing
        Reminders.save(a, emptyList()); a.getSystemService(NotificationManager::class.java).cancelAll()
        ReminderReceiver().onReceive(a, Intent(a, ReminderReceiver::class.java).putExtra("id", l[0].id))
        assertEquals(0, shadowOf(a.getSystemService(NotificationManager::class.java)).allNotifications.size)
    }
    @Test fun rearmAfterRestartOnlyFuture() {
        val a = MenuRig.make("https://x.org/", false); val now = System.currentTimeMillis()
        Reminders.save(a, listOf(Reminders.Item(1, "https://x.org/p", "p", now - 1000), Reminders.Item(2, "https://x.org/q", "q", now + 600000)))
        val am = shadowOf(a.getSystemService(android.content.Context.ALARM_SERVICE) as AlarmManager); am.scheduledAlarms.clear()
        Reminders.rearm(a); assertEquals(1, am.scheduledAlarms.size)
    }
    @Test fun privateTabOffersNothing() {
        val a = MenuRig.make("https://news.site.org/a", true); a.remindPage(MenuRig.fld("cur").get(a) as MainActivity.Tab); MenuRig.idle()
        assertNull(ShadowAlertDialog.getLatestAlertDialog()?.takeIf { it.isShowing && it.listView?.count == 3 })
    }
}
