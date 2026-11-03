package com.tiwari.browser

import android.content.Context

/** Whether the phone has an autofill service chosen. The manager call can say false on some phones even when one is on, so the phone's own setting is read as a second source. Reads only the name of the chosen service, never any password or form data. */
object AutofillProbe {
    fun chosen(raw: String?): Boolean = !raw.isNullOrBlank() && raw != "null" && raw.contains('/')
    /** Both sources are passed in so the failure paths can be tested. A throw from either counts as "not reported", never as a crash. */
    fun combine(manager: () -> Boolean, raw: () -> String?): Boolean {
        if (try { manager() } catch (e: Throwable) { false }) return true
        return try { chosen(raw()) } catch (e: Throwable) { false }
    }
    fun serviceOn(c: Context): Boolean = combine(
        { c.getSystemService(android.view.autofill.AutofillManager::class.java)?.hasEnabledAutofillServices() == true },
        { android.provider.Settings.Secure.getString(c.contentResolver, "autofill_service") })
}
