package com.tiwari.browser

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Shows the reminder notification when the alarm fires. The text names the site only. The reminder stays in the list until the user removes it. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = i.getLongExtra("id", -1L); val it = Reminders.load(c).firstOrNull { x -> x.id == id } ?: return
        try {
            val nm = c.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(Reminders.CHANNEL) == null) nm.createNotificationChannel(NotificationChannel(Reminders.CHANNEL, c.getString(R.string.s_remind_channel), NotificationManager.IMPORTANCE_DEFAULT))
            val open = PendingIntent.getActivity(c, id.toInt(), Intent(Intent.ACTION_VIEW, android.net.Uri.parse(it.url)).setClass(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val n = android.app.Notification.Builder(c, Reminders.CHANNEL).setSmallIcon(android.R.drawable.ic_popup_reminder).setContentTitle(c.getString(R.string.s_remind_notif_title)).setContentText(Reminders.host(it.url)).setContentIntent(open).setAutoCancel(true).setVisibility(android.app.Notification.VISIBILITY_PRIVATE).build()
            nm.notify(("rem" + id).hashCode(), n)
        } catch (e: Exception) { }
    }
}
