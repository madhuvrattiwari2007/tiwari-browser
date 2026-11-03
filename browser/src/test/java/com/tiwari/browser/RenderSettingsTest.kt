package com.tiwari.browser

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws the real SettingsActivity "About TIWARI browser" page (with the Tab restarts row) for a visual check. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class RenderSettingsEn { @Test fun aboutApp() = RenderSettings.shot("en") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class RenderSettingsHi { @Test fun aboutApp() = RenderSettings.shot("hi") }

object RenderSettings {
    fun shot(tag: String) {
        val a = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "aboutapp")).setup().get()
        val root = a.findViewById<View>(android.R.id.content)
        val w = 1080
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val h = root.measuredHeight
        root.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/settings_aboutapp_$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    fun shotPage(page: String, label: String) {
        val a = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", page)).setup().get()
        val root = a.findViewById<View>(android.R.id.content)
        val w = 1080
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val h = root.measuredHeight
        root.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/settings_" + label + ".png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    fun shotMain(tag: String, acct: Int, label: String) {
        val a = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("acct", acct)).setup().get()
        val root = a.findViewById<View>(android.R.id.content)
        val w = 1080
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val h = root.measuredHeight
        root.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/settings_main_${label}_$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class RenderSettingsMain { @Test fun mainPage() = RenderSettings.shotMain("en", 1, "signedin"); @Test fun mainPageUnknown() = RenderSettings.shotMain("en", 0, "unknown") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "sa-rIN-w360dp-h800dp-xxhdpi")
class RenderSettingsSa { @Test fun aboutApp() = RenderSettings.shot("sa"); @Test fun mainPageSignedIn() = RenderSettings.shotMain("sa", 1, "signedin") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "sa-rIN-w360dp-h800dp-xxhdpi")
class RenderSettingsSaPicker { @Test fun langPicker() = RenderSettings.shotPage("applang", "sa_picker") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class RenderSettingsHomePage { @Test fun homePage() = RenderSettings.shotPage("home", "home_page_en") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "bn-rIN-w360dp-h800dp-xxhdpi")
class RenderSettingsBn { @Test fun aboutApp() = RenderSettings.shot("bn") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi")
class RenderSettingsTa { @Test fun aboutApp() = RenderSettings.shot("ta") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "te-rIN-w360dp-h800dp-xxhdpi")
class RenderSettingsTe { @Test fun aboutApp() = RenderSettings.shot("te") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "mr-rIN-w360dp-h800dp-xxhdpi")
class RenderSettingsMr { @Test fun aboutApp() = RenderSettings.shot("mr") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "kn-rIN-w360dp-h800dp-xxhdpi")
class RenderSettingsKn { @Test fun aboutApp() = RenderSettings.shot("kn") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "gu-rIN-w360dp-h800dp-xxhdpi")
class RenderSettingsGu { @Test fun aboutApp() = RenderSettings.shot("gu") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi")
class RenderSettingsMl { @Test fun aboutApp() = RenderSettings.shot("ml"); @Test fun privacy() = RenderSettings.shotPage("privacy", "privacy_ml") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "pa-rIN-w360dp-h800dp-xxhdpi")
class RenderSettingsPa { @Test fun aboutApp() = RenderSettings.shot("pa"); @Test fun privacy() = RenderSettings.shotPage("privacy", "privacy_pa") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "or-rIN-w360dp-h800dp-xxhdpi")
class RenderSettingsOr { @Test fun aboutApp() = RenderSettings.shot("or"); @Test fun privacy() = RenderSettings.shotPage("privacy", "privacy_or") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderSettingsBrowsingEn { @Test fun browsing() = RenderSettings.shotPage("browsing", "browsing_en") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class RenderSettingsBrowsingHi { @Test fun browsing() = RenderSettings.shotPage("browsing", "browsing_hi") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi")
class RenderSettingsPrivacyEn { @Test fun privacy() = RenderSettings.shotPage("privacy", "privacy_en") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class RenderSettingsAccessEn { @Test fun access() = RenderSettings.shotPage("access", "access_en") }

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "hi-rIN-w360dp-h800dp-xxhdpi")
class RenderSettingsAccessHi { @Test fun access() = RenderSettings.shotPage("access", "access_hi"); @Test fun privacy() = RenderSettings.shotPage("privacy", "privacy_hi") }
