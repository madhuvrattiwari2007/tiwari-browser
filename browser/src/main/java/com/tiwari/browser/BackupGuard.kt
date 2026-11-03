package com.tiwari.browser

import android.content.SharedPreferences

/** Writes to the lists are refused while a cut-off restore waits (its journal is stored). Worked out from the stored journal at every write, so it holds in any screen and after a cold start. Only the restore code itself writes while [writing] is set. */
object BackupGuard {
    @JvmField @Volatile var writing = false
    fun blocked(p: SharedPreferences): Boolean = !writing && p.getString("restore_journal", null) != null
}
