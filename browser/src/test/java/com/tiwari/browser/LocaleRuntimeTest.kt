package com.tiwari.browser

import android.app.Activity
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "hi-rIN")
class LocaleRuntimeTest {
    private fun texts(v: View, out: MutableList<String>) {
        if (v is TextView) out.add(v.text.toString())
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
    }
    @Test fun settingsRendersHindi() {
        val a = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "")).setup().get()
        val t = ArrayList<String>(); texts(a.window.decorView, t)
        assertTrue("Hindi title missing: " + t.take(8), t.any { it.contains("सेटिंग्स") })
        assertTrue(t.none { it == "Data and privacy" })
    }
    @Test fun appLangPageListsBothLanguages() {
        val a = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "applang")).setup().get()
        val t = ArrayList<String>(); texts(a.window.decorView, t)
        assertTrue(t.toString(), t.any { it.contains("हिन्दी (भारत)") } && t.any { it.contains("English (India)") })
    }
    @Test fun everyStringHasHindiAndSamePlaceholders() {
        val res = RuntimeEnvironment.getApplication().resources
        val fields = R.string::class.java.fields.filter { it.name.startsWith("s_") || it.name.startsWith("sf_") || it.name.startsWith("h_") }
        assertTrue(fields.size > 300)
        val ph = Regex("%\\d\\$[sd]")
        fields.forEach { f ->
            val id = f.getInt(null)
            val hi = res.getString(id)
            assertTrue(f.name, hi.isNotBlank())
            val en = RuntimeEnvironment.getApplication().createConfigurationContext(android.content.res.Configuration().apply { setLocale(java.util.Locale("en", "IN")) }).resources.getString(id)
            assertEquals(f.name, ph.findAll(en).map { it.value }.sorted().toList(), ph.findAll(hi).map { it.value }.sorted().toList())
        }
    }
}
