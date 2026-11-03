package com.tiwari.browser

import android.view.View
import android.view.ViewGroup
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Taps every row of the real "More" menu on a web page, each on a fresh activity, and lists any row whose tap throws. Robolectric, not the phone. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class MoreRowSweepTest {
    private val url = "https://news.site.org/a/story.html?id=77"
    private fun rowTexts(a: MainActivity, menu: String): List<String> {
        val out = ArrayList<String>(); fun w(v: View) { if (v.hasOnClickListeners() && v !is android.widget.ImageView) MenuRig.texts(v).firstOrNull()?.let { out.add(it) }; if (v is ViewGroup && !v.hasOnClickListeners()) for (i in 0 until v.childCount) w(v.getChildAt(i)) }
        w(MenuRig.open(a, menu)); return out
    }
    @Test fun everyRowTapDoesNotThrow() {
        val labels = rowTexts(MenuRig.make(url, false), "showMoreMenu"); assertTrue("labels=$labels", labels.size > 20)
        val bad = ArrayList<String>(); val skip = setOf("Menu")
        for (l in labels) { if (l in skip) continue
            try { val a = MenuRig.make(url, false); val r = MenuRig.open(a, "showMoreMenu"); val t = MenuRig.find(r) { it == l } ?: continue
                MenuRig.rowOf(t).performClick(); MenuRig.idle() } catch (e: Throwable) { bad.add(l + " -> " + (e.cause ?: e).toString().take(160)) } }
        assertTrue("THROWING ROWS (" + labels.size + " rows): " + bad, bad.isEmpty())
    }

    @Test fun everyFirstMenuRowTapDoesNotThrow() {
        for (priv in listOf(false, true)) {
            val labels = rowTexts(MenuRig.make(url, priv), "showMenu"); assertTrue("labels=$labels", labels.size >= 8)
            val bad = ArrayList<String>()
            for (l in labels) { if (l == "Add bookmark" && false) continue
                try { val a = MenuRig.make(url, priv); val r = MenuRig.open(a, "showMenu"); val t = MenuRig.find(r) { it == l } ?: continue
                    MenuRig.rowOf(t).performClick(); MenuRig.idle() } catch (e: Throwable) { bad.add(l + " -> " + (e.cause ?: e).toString().take(160)) } }
            assertTrue("THROWING FIRST-MENU ROWS priv=$priv (" + labels.size + "): " + bad, bad.isEmpty())
        }
    }
}
