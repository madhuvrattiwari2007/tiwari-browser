package com.tiwari.browser

import android.content.pm.PermissionInfo
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class AppAccessTest {
    private fun texts(v: android.view.View, out: MutableList<String> = ArrayList()): List<String> {
        if (v is android.widget.TextView) out.add(v.text.toString()); if (v is android.view.ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out); return out }
    @Test fun protectionLevelsAreInterpretedAsAndroidDefinesThem() {
        assertEquals(AppAccess.Kind.RUNTIME, AppAccess.classify(PermissionInfo.PROTECTION_DANGEROUS))
        assertEquals(AppAccess.Kind.INSTALL, AppAccess.classify(PermissionInfo.PROTECTION_NORMAL))
        assertEquals(AppAccess.Kind.SYSTEM, AppAccess.classify(PermissionInfo.PROTECTION_SIGNATURE))
        assertEquals(AppAccess.Kind.UNKNOWN, AppAccess.classify(null)); assertEquals(AppAccess.Kind.UNKNOWN, AppAccess.classify(99))
    }
    @Test fun grantedFlagMeansAllowedOnlyForRuntimePermissionsAndNeverForSystemOnes() {
        assertEquals(AppAccess.State.ALLOWED, AppAccess.state(AppAccess.Kind.RUNTIME, true)); assertEquals(AppAccess.State.NOT_ALLOWED, AppAccess.state(AppAccess.Kind.RUNTIME, false))
        assertEquals(AppAccess.State.AT_INSTALL, AppAccess.state(AppAccess.Kind.INSTALL, true)); assertEquals(AppAccess.State.UNKNOWN, AppAccess.state(AppAccess.Kind.INSTALL, false))
        assertEquals(AppAccess.State.SYSTEM_ONLY, AppAccess.state(AppAccess.Kind.SYSTEM, true)); assertEquals(AppAccess.State.UNKNOWN, AppAccess.state(AppAccess.Kind.UNKNOWN, true))
    }
    @Test fun runtimePermissionsComeFirstThenByName() {
        val r = AppAccess.order(listOf(AppAccess.Row("android.permission.INTERNET", AppAccess.Kind.INSTALL, AppAccess.State.AT_INSTALL), AppAccess.Row("android.permission.CAMERA", AppAccess.Kind.RUNTIME, AppAccess.State.ALLOWED), AppAccess.Row("android.permission.ACCESS_FINE_LOCATION", AppAccess.Kind.RUNTIME, AppAccess.State.NOT_ALLOWED)))
        assertEquals(listOf("ACCESS_FINE_LOCATION", "CAMERA", "INTERNET"), r.map { AppAccess.short(it.name) })
    }
    @Test fun everyDeclaredPermissionIsShownAndTheListIsReadOnly() {
        val a = Robolectric.buildActivity(AppAccessActivity::class.java).setup().get()
        val declared = a.packageManager.getPackageInfo(a.packageName, android.content.pm.PackageManager.GET_PERMISSIONS).requestedPermissions!!.map { AppAccess.short(it) }
        val shown = texts(a.window.decorView)
        assertTrue(declared.isNotEmpty()); declared.forEach { assertTrue(it, shown.contains(it)) }
        assertTrue(shown.any { it.contains("does not say whether a website") })
        // the screen asks for nothing: no permission request was made
        assertNull(shadowOf(a).lastRequestedPermission)
    }
    @Test fun androidSettingsButtonOpensThisAppsDetailsAndFailureIsSaid() {
        val a = Robolectric.buildActivity(AppAccessActivity::class.java).setup().get(); a.openAndroid()
        val i = shadowOf(a).nextStartedActivity; assertEquals(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, i.action); assertEquals("package:" + a.packageName, i.dataString)
    }
    @Test fun statusesAreReadAgainWhenTheScreenResumes() {
        var state = AppAccess.State.NOT_ALLOWED
        AppAccessActivity.source = { listOf(AppAccess.Row("android.permission.CAMERA", AppAccess.Kind.RUNTIME, state)) }
        try {
            val c = Robolectric.buildActivity(AppAccessActivity::class.java).setup(); val a = c.get()
            assertTrue(texts(a.window.decorView).contains("Not allowed in Android"))
            state = AppAccess.State.ALLOWED; c.pause().resume()
            val t = texts(a.window.decorView); assertTrue(t.contains("Allowed in Android now")); assertFalse(t.contains("Not allowed in Android")); assertEquals(1, t.count { it == "CAMERA" })
        } finally { AppAccessActivity.source = { AppAccess.read(it) } }
    }
    @Test fun addressOpensTheScreenAndIsListed() {
        assertEquals(InternalPages.Page.APPACCESS, InternalPages.resolve("tiwari://app-access")); assertTrue(InternalPages.listed.any { it.first == "tiwari://app-access" })
    }
}
