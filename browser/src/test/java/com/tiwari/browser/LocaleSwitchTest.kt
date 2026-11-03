package com.tiwari.browser

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.ComponentName
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], qualifiers = "en-rIN")
class LocaleSwitchTest {
    private fun texts(v: View, out: MutableList<String>) {
        if (v is TextView) out.add(v.text.toString())
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
    }
    @Test fun mainHandlesLocaleChangeItself() {
        val app = RuntimeEnvironment.getApplication()
        val info = app.packageManager.getActivityInfo(ComponentName(app, MainActivity::class.java), PackageManager.GET_META_DATA)
        assertTrue(info.configChanges and ActivityInfo.CONFIG_LOCALE != 0)
        assertTrue(info.configChanges and ActivityInfo.CONFIG_LAYOUT_DIRECTION != 0)
        val s = app.packageManager.getActivityInfo(ComponentName(app, SettingsActivity::class.java), 0)
        assertEquals(0, s.configChanges and ActivityInfo.CONFIG_LOCALE)
    }
    @Test fun hindiThenSanskritViaPicker() {
        AppLang.set("sa-IN")
        val c = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "")).setup()
        val t = ArrayList<String>(); texts(c.get().window.decorView, t)
        assertTrue("sanskrit settings: " + t.take(12), t.any { it.contains("सम्बन्ध") || it.contains("गोपनीय") })
        assertEquals("sa-IN", AppLang.current())
        AppLang.set("")
    }
    @Test fun bengaliViaPickerSwitchesAndRenders() {
        AppLang.set("bn-IN")
        val c = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "")).setup()
        val t = ArrayList<String>(); texts(c.get().window.decorView, t)
        assertTrue("bengali settings: " + t.take(12), t.any { it.contains("ডেটা ও গোপনীয়তা") })
        assertEquals("bn-IN", AppLang.current())
        AppLang.set("")
        assertEquals("", AppLang.current())
    }
    @Test fun tamilViaPickerSwitchesAndRenders() {
        AppLang.set("ta-IN")
        val c = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "")).setup()
        val t = ArrayList<String>(); texts(c.get().window.decorView, t)
        assertTrue("tamil settings: " + t.take(12), t.any { it.contains("தரவும் தனியுரிமையும்") })
        assertEquals("ta-IN", AppLang.current())
        AppLang.set("")
        assertEquals("", AppLang.current())
    }
    @Test fun teluguViaPickerSwitchesAndRenders() {
        AppLang.set("te-IN")
        val c = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "")).setup()
        val t = ArrayList<String>(); texts(c.get().window.decorView, t)
        assertTrue("telugu settings: " + t.take(12), t.any { it.contains("డేటా మరియు గోప్యత") })
        assertEquals("te-IN", AppLang.current())
        AppLang.set("")
        assertEquals("", AppLang.current())
    }
    @Test fun marathiViaPickerSwitchesAndRenders() {
        AppLang.set("mr-IN")
        val c = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "")).setup()
        val t = ArrayList<String>(); texts(c.get().window.decorView, t)
        assertTrue("marathi settings: " + t.take(12), t.any { it.contains("डेटा आणि गोपनीयता") })
        assertEquals("mr-IN", AppLang.current())
        AppLang.set("")
        assertEquals("", AppLang.current())
    }
    @Test fun kannadaViaPickerSwitchesAndRenders() {
        AppLang.set("kn-IN")
        val c = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "")).setup()
        val t = ArrayList<String>(); texts(c.get().window.decorView, t)
        assertTrue("kannada settings: " + t.take(12), t.any { it.contains("ಡೇಟಾ ಮತ್ತು ಗೌಪ್ಯತೆ") })
        assertEquals("kn-IN", AppLang.current())
        AppLang.set("")
        assertEquals("", AppLang.current())
    }
    @Test fun gujaratiViaPickerSwitchesAndRenders() {
        AppLang.set("gu-IN")
        val c = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "")).setup()
        val t = ArrayList<String>(); texts(c.get().window.decorView, t)
        assertTrue("gujarati settings: " + t.take(12), t.any { it.contains("ડેટા અને ગોપનીયતા") })
        assertEquals("gu-IN", AppLang.current())
        AppLang.set("")
        assertEquals("", AppLang.current())
    }
    @Test fun malayalamAndPunjabiViaPickerSwitchAndRender() {
        for ((tag, word) in listOf("ml-IN" to "ഡാറ്റയും സ്വകാര്യതയും", "pa-IN" to "ਡਾਟਾ ਅਤੇ ਪਰਾਈਵੇਸੀ")) {
            AppLang.set(tag)
            val c = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "")).setup()
            val t = ArrayList<String>(); texts(c.get().window.decorView, t)
            assertTrue("$tag settings: " + t.take(12), t.any { it.contains(word) })
            assertEquals(tag, AppLang.current())
        }
        AppLang.set("")
        val p = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "applang")).setup()
        val t = ArrayList<String>(); texts(p.get().window.decorView, t)
        for (n in listOf("മലയാളം (ഇന്ത്യ)", "ਪੰਜਾਬੀ (ਭਾਰਤ)")) assertTrue("picker missing $n: " + t.take(24), t.any { it.contains(n) })
    }
    @Test fun pickerListsAllNineLanguages() {
        val c = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "applang")).setup()
        val t = ArrayList<String>(); texts(c.get().window.decorView, t)
        listOf("English (India)", "हिन्दी (भारत)", "संस्कृतम् (भारत)", "বাংলা (ভারত)", "தமிழ் (இந்தியா)", "తెలుగు (భారతదేశం)", "मराठी (भारत)", "ಕನ್ನಡ (ಭಾರತ)", "ગુજરાતી (ભારત)").forEach { n ->
            assertTrue("picker missing $n: " + t.take(20), t.any { it.contains(n) })
        }
    }
    @Test fun englishThenHindiViaPicker() {
        val c = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "")).setup()
        val t0 = ArrayList<String>(); texts(c.get().window.decorView, t0)
        assertTrue(t0.toString(), t0.any { it == "Data and privacy" })
        AppLang.set("hi-IN")
        val c2 = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "")).setup()
        val t1 = ArrayList<String>(); texts(c2.get().window.decorView, t1)
        assertTrue("after switching: " + t1.take(10), t1.any { it.contains("डेटा और प्राइवेसी") })
        assertEquals("hi-IN", AppLang.current())
        AppLang.set("")
        assertEquals("", AppLang.current())
    }
}
