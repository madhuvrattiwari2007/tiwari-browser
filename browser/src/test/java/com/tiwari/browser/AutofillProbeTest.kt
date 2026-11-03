package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutofillProbeTest {
    @Test fun chosenParsing() {
        assertTrue(AutofillProbe.chosen("com.google.android.gms/com.google.android.gms.autofill.service.AutofillService"))
        assertFalse(AutofillProbe.chosen(null)); assertFalse(AutofillProbe.chosen("")); assertFalse(AutofillProbe.chosen("null")); assertFalse(AutofillProbe.chosen("none"))
    }
    @Test fun secureSettingIsSecondSource() {
        val c = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(AutofillProbe.serviceOn(c))
        android.provider.Settings.Secure.putString(c.contentResolver, "autofill_service", "com.x.y/com.x.y.Svc")
        assertTrue(AutofillProbe.serviceOn(c))
        android.provider.Settings.Secure.putString(c.contentResolver, "autofill_service", null)
        assertFalse(AutofillProbe.serviceOn(c))
    }
    @Test fun failuresAreNotReportedNotCrash() {
        assertFalse(AutofillProbe.combine({ throw SecurityException("x") }, { throw SecurityException("y") }))
        assertTrue(AutofillProbe.combine({ throw SecurityException("x") }, { "a.b/a.b.S" }))
        assertTrue(AutofillProbe.combine({ true }, { throw IllegalStateException() }))
        assertFalse(AutofillProbe.combine({ false }, { null }))
    }
}
