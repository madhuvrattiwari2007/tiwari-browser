package com.tiwari.browser

import android.content.Context

/** Looks up UI text in the current app language. ctx is the visible activity (set in onResume). */
object L {
    @Volatile var ctx: Context? = null
    fun t(id: Int): String = ctx?.getString(id) ?: ""
    fun f(id: Int, vararg a: Any): String = ctx?.getString(id, *a) ?: ""
}
