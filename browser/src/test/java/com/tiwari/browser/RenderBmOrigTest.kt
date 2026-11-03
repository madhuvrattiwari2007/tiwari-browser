package com.tiwari.browser
import android.content.Intent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog

object RenderBmOrig {
    fun go(tag: String) {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        org.robolectric.RuntimeEnvironment.setFontScale(1.5f)
        val raw = """[{"t":"Example","u":"https://example.com","f":"work"},{"t":"Bad","u":"javascript:1"}]"""
        val p = c.getSharedPreferences("tiwari", android.content.Context.MODE_PRIVATE)
        p.edit().clear().putString("bookmarks", raw).commit()
        BookmarkStore.ensureCopy(p, "bookmarks")
        val a = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "privacy")).setup().get()
        val root = a.findViewById<android.view.View>(android.R.id.content)
        RenderNotes.draw(root, 1080, "bmorig_settings_$tag")
        var v: android.view.View? = RenderNotes.find(root, L.t(R.string.s_bm_orig_title))
        while (v != null && !v.hasOnClickListeners()) v = v.parent as? android.view.View
        v!!.performClick()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        RenderNotes.draw(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView, 900, "bmorig_dialog_$tag")
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderBmOrigEn { @Test fun go() = RenderBmOrig.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderBmOrigTa { @Test fun go() = RenderBmOrig.go("ta") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ml-rIN-w360dp-h800dp-xxhdpi") class RenderBmOrigMl { @Test fun go() = RenderBmOrig.go("ml") }
