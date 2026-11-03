package com.tiwari.browser

import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper

/** Runs only so Android tells us when the user swipes TIWARI away from recent apps. Then private tabs are closed and the process ends. */
class TaskWatch : Service() {
    override fun onBind(i: Intent?): IBinder? = null
    override fun onStartCommand(i: Intent?, f: Int, id: Int) = START_NOT_STICKY
    override fun onTaskRemoved(rootIntent: Intent?) {
        Handler(Looper.getMainLooper()).post {
            MainActivity.discardPrivate()
            android.os.Process.killProcess(android.os.Process.myPid())
        }
        super.onTaskRemoved(rootIntent)
    }
}
