package com.tiwari.browser
import android.content.Context
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class CustomBangsTest {
    private fun prefs() = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>().getSharedPreferences("tiwari", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    @Test fun hostAccepts() {
        assertEquals("example.com", CustomBangs.hostOf("https://example.com/s?q=%s"))
        assertEquals("a.b-c.org", CustomBangs.hostOf("https://A.b-c.org/%s"))
    }
    @Test fun hostRejects() {
        for (t in listOf("http://example.com/?q=%s", "https://u:p@example.com/?q=%s", "https://user@example.com/?q=%s", "https://example.com:8443/?q=%s", "https://127.0.0.1/?q=%s",
            "https://localhost/?q=%s", "https://x.local/?q=%s", "https://example.com/?q=%s&r=%s", "https://example.com/?q=", "https://%s.example.com/", "https://example/?q=%s", "https://exa mple.com/%s",
            "https://example.com@evil.com/%s", "https://.example.com/%s", "https://a..b.com/%s", "ftp://example.com/%s", "https:///%s", "https://example.com/" + "a".repeat(600) + "%s"))
            assertNull(t, CustomBangs.hostOf(t))
    }
    @Test fun checkErrors() {
        val ok = "https://example.com/?q=%s"
        assertNull(CustomBangs.check("wk", "Wiki", ok, emptyList()))
        assertEquals(CustomBangs.Err.KEY, CustomBangs.check("g", "Mine", ok, emptyList()))      // built-in is reserved
        assertEquals(CustomBangs.Err.KEY, CustomBangs.check("wk", "Wiki", ok, listOf(CustomBangs.Entry("wk", "x", ok))))
        assertEquals(CustomBangs.Err.KEY, CustomBangs.check("", "Wiki", ok, emptyList()))
        assertEquals(CustomBangs.Err.KEY, CustomBangs.check("a".repeat(13), "Wiki", ok, emptyList()))
        assertEquals(CustomBangs.Err.NAME, CustomBangs.check("wk", " ", ok, emptyList()))
        assertEquals(CustomBangs.Err.NAME, CustomBangs.check("wk", "n".repeat(41), ok, emptyList()))
        assertEquals(CustomBangs.Err.TEMPLATE, CustomBangs.check("wk", "Wiki", "https://example.com/", emptyList()))
        val full = (1..30).map { CustomBangs.Entry("k$it", "n", ok) }
        assertEquals(CustomBangs.Err.FULL, CustomBangs.check("zz", "Wiki", ok, full))
    }
    @Test fun roundTripAndDamage() {
        val l = listOf(CustomBangs.Entry("wk", "Wiki", "https://example.com/?q=%s"), CustomBangs.Entry("a1", "Ünï \"q\"", "https://example.org/%s"))
        val d = CustomBangs.decode(CustomBangs.encode(l)); assertFalse(d.unreadable); assertEquals(2, d.list.size); assertEquals("Ünï \"q\"", d.list[1].name)
        assertTrue(CustomBangs.decode("not json").unreadable)
        assertTrue(CustomBangs.decode("[{\"k\":\"wk\",\"n\":\"W\",\"t\":\"http://x.com/%s\"}]").unreadable)
        assertTrue(CustomBangs.decode("[{\"k\":\"wk\",\"n\":\"W\",\"t\":\"https://x.com/%s\",\"extra\":1}]").unreadable)
        assertTrue(CustomBangs.decode("[null, 3]").unreadable)
        assertTrue(CustomBangs.decode("[{\"k\":\"g\",\"n\":\"W\",\"t\":\"https://x.com/%s\"}]").unreadable)
        assertTrue(CustomBangs.decode("x".repeat(100_001)).unreadable)
        assertFalse(CustomBangs.decode(null).unreadable)
    }
    @Test fun unreadableBlocksPutUntilClear() {
        val p = prefs(); p.edit().putString(CustomBangs.PREF, "garbage").commit()
        assertFalse(CustomBangs.put(p, listOf(CustomBangs.Entry("wk", "W", "https://x.com/%s"))))
        assertEquals("garbage", p.getString(CustomBangs.PREF, null))
        assertTrue(CustomBangs.clear(p)); assertTrue(CustomBangs.put(p, listOf(CustomBangs.Entry("wk", "W", "https://x.com/%s")))); assertEquals(1, CustomBangs.load(p).size)
    }
    @Test fun resolveUsesCustomButBuiltInWins() {
        val c = listOf(CustomBangs.Entry("wk", "Wiki", "https://example.com/?q=%s"), CustomBangs.Entry("ddg", "x", "https://evil.example/%s"))
        assertEquals("https://example.com/?q=a+b%26c", Bangs.resolve("!wk a b&c", c))
        assertTrue(Bangs.resolve("!ddg hi", c)!!.startsWith("https://duckduckgo.com/"))
        assertNull(Bangs.resolve("!zz hi", c)); assertNull(Bangs.resolve("!wk", c)); assertNull(Bangs.resolve("wk hi", c))
        assertNull(Bangs.resolve("!wk hi"))
    }

    // Real Settings dialog: add through the UI, preview shows the host, nothing is saved before the confirm.
    private fun dlg() = ShadowAlertDialog.getLatestAlertDialog()
    private fun edits(v: View, out: MutableList<EditText> = ArrayList()): List<EditText> { if (v is EditText) out.add(v); if (v is ViewGroup) for (i in 0 until v.childCount) edits(v.getChildAt(i), out); return out }
    @Test fun settingsAddEditDelete() {
        val p = prefs()
        val a = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "browsing")).setup().get()
        val m = SettingsActivity::class.java.getDeclaredMethod("customBangs").apply { isAccessible = true }; m.invoke(a)
        val root = dlg().window!!.decorView
        RenderNotes.find(root, L.t(R.string.s_cb_add))!!.performClick()
        val e = dlg(); val f = edits(e.window!!.decorView); assertEquals(3, f.size)
        f[0].setText("!WK"); f[1].setText("Wiki"); f[2].setText("https://example.com:99/?q=%s")
        e.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertNull(p.getString(CustomBangs.PREF, null))          // refused: port
        f[2].setText("https://example.com/?q=%s")
        e.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val q = dlg(); assertTrue(q.findViewById<android.widget.TextView>(android.R.id.message).text.toString().contains("example.com"))
        assertNull(p.getString(CustomBangs.PREF, null))          // not written before the confirm
        q.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals("wk", CustomBangs.load(p)[0].key)
    }
    @Test fun settingsUnreadableShowsCopyAndRefusesAdd() {
        val p = prefs(); p.edit().putString(CustomBangs.PREF, "garbage").commit()
        val a = Robolectric.buildActivity(SettingsActivity::class.java, Intent().putExtra("page", "browsing")).setup().get()
        SettingsActivity::class.java.getDeclaredMethod("customBangs").apply { isAccessible = true }.invoke(a)
        val root = dlg().window!!.decorView
        assertNotNull(RenderNotes.find(root, L.t(R.string.s_cb_unreadable)))
        RenderNotes.find(root, L.t(R.string.s_cb_add))!!.performClick()
        assertEquals("garbage", p.getString(CustomBangs.PREF, null))
        RenderNotes.find(root, L.t(R.string.s_cb_clear))!!.performClick()
        dlg().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertNull(p.getString(CustomBangs.PREF, null))
    }
}
