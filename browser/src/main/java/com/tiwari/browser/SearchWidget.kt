package com.tiwari.browser

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/**
 * Optional home-screen search bar. The user adds it from the launcher's widget list; the app never places it.
 * It shows a fixed hint only: no history, no suggestions, nothing read from the app. A tap opens TIWARI with the address bar focused.
 */
class SearchWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        for (id in ids) mgr.updateAppWidget(id, views(context))
    }
    companion object {
        const val ACTION = "com.tiwari.browser.WIDGET_SEARCH"
        /** Explicit-component intent into this app only. */
        /** A random per-install token travels in the intent, so another app that sends the same action cannot trigger the search focus. */
        fun token(c: Context): String { val p = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE); return p.getString("widget_token", null) ?: java.util.UUID.randomUUID().toString().also { p.edit().putString("widget_token", it).apply() } }
        fun launchIntent(c: Context): Intent = Intent(ACTION).setClass(c, MainActivity::class.java).putExtra("wt", token(c)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        fun views(c: Context): RemoteViews = RemoteViews(c.packageName, R.layout.widget_search).also {
            it.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(c, 0, launchIntent(c), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
    }
}
