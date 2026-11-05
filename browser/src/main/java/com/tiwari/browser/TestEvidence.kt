package com.tiwari.browser

import android.util.Log

/** Fixed-text evidence lines for runtime validation. Only written in a test build (Cfg.TEST_BUILD); never page text, addresses or tokens. */
object TestEvidence {
    fun log(event: String) { if (Cfg.TEST_BUILD) Log.i("TIWARI_EVIDENCE", event) }
    fun identity() = log("build debug=" + BuildConfig.DEBUG + " vc=" + BuildConfig.VERSION_CODE + " secure_pages=" + Cfg.SECURE_PAGES + " in_tab_input=" + Cfg.IN_TAB_USER_INPUT + " session_permissions=" + Cfg.SESSION_PERMISSIONS + " diag_flag_off=" + Cfg.DIAG_FLAG_OFF)
}
