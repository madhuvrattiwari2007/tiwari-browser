package com.tiwari.browser
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class PasswordGenTest {
    private val all = PasswordGen.pools(true, true, true, true, false)
    /** Fixture source only: a fixed counter, never real randomness. */
    private class Seq(val f: (Int) -> Int) : PasswordGen.Rand { var n = 0; override fun below(n: Int) = f(this.n++) % n }
    @Test fun lengthPoolsAndBounds() {
        assertNull(PasswordGen.make(7, all, Seq { it })); assertNull(PasswordGen.make(65, all, Seq { it })); assertNull(PasswordGen.make(16, emptyList(), Seq { it }))
        for (len in listOf(8, 16, 64)) { val p = PasswordGen.make(len, all, PasswordGen.secure)!!; assertEquals(len, p.length) }
    }
    @Test fun everyChosenKindAppears() { repeat(300) { val p = PasswordGen.make(8, all, PasswordGen.secure)!!; assertTrue(p.any { it in PasswordGen.LOWER } && p.any { it in PasswordGen.UPPER } && p.any { it in PasswordGen.DIGITS } && p.any { it in PasswordGen.SYMBOLS }) } }
    @Test fun onlyChosenPoolsAndNoAmbiguous() {
        val d = PasswordGen.pools(false, false, true, false, true); repeat(50) { val p = PasswordGen.make(20, d, PasswordGen.secure)!!; assertTrue(p.all { it in "23456789" }) }
        val a = PasswordGen.pools(true, true, true, true, true); repeat(100) { val p = PasswordGen.make(40, a, PasswordGen.secure)!!; assertTrue(p.none { it in PasswordGen.AMBIGUOUS }) }
    }
    @Test fun rejectionRedrawsWholeStringAndGivesUpBounded() {
        // fixture: first draw is all lowercase (misses kinds), the second contains every kind => the second is returned whole
        val pools = PasswordGen.pools(true, false, true, false, false); val s = pools.joinToString("")
        val seq = Seq { i -> if (i < 8) 0 else if (i == 8) 26 else 0 }
        val p = PasswordGen.make(8, pools, seq)!!; assertEquals("0aaaaaaa", p); assertEquals(16, seq.n)
        assertNull(PasswordGen.make(8, pools, Seq { 0 }))    // a source that never satisfies the rule returns null, not a patched string
    }
    @Test fun uniformOverPoolFixtureCounts() {
        // a sweeping fixture source visits each pool index equally often; the characters come out equally often
        val pools = PasswordGen.pools(true, false, false, false, false); var c = 0; val seq = Seq { c++ }
        val counts = IntArray(26); repeat(26) { PasswordGen.make(8, pools, seq)!!.forEach { ch -> counts[ch - 'a']++ } }
        assertTrue(counts.all { it == counts[0] })
    }
    @Test fun screenIsSecureNotSavedAndDropsOnStop() {
        val ctl = Robolectric.buildActivity(PasswordActivity::class.java).setup()
        val a = ctl.get()
        assertTrue(a.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE != 0)
        assertEquals(16, a.outView().text.length)
        val b = android.os.Bundle(); ctl.saveInstanceState(b); assertFalse(b.toString().contains(a.outView().text.toString()))
        ctl.pause().stop(); assertEquals("", a.outView().text.toString())
    }
    private fun clip(a: android.app.Activity) = (a.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).primaryClip
    @Test fun resumeAfterStopRegeneratesAndCopyIsNeverBlank() {
        val ctl = Robolectric.buildActivity(PasswordActivity::class.java).setup(); val a = ctl.get()
        ctl.pause().stop(); assertEquals("", a.outView().text.toString()); assertFalse(a.copyButton().isEnabled)
        a.copyButton().performClick(); assertNull(clip(a))                       // nothing copied while blank
        ctl.restart().start().resume(); assertEquals(16, a.outView().text.length); assertTrue(a.copyButton().isEnabled)
        a.copyButton().performClick(); assertEquals(a.outView().text.toString(), clip(a)!!.getItemAt(0).text.toString())
    }
    @Test fun allKindsOffShowsErrorAndNoCopy() {
        val a = Robolectric.buildActivity(PasswordActivity::class.java).setup().get()
        val root = a.findViewById<android.view.View>(android.R.id.content)
        fun sws(v: android.view.View, o: MutableList<androidx.appcompat.widget.SwitchCompat>): List<androidx.appcompat.widget.SwitchCompat> { if (v is androidx.appcompat.widget.SwitchCompat) o.add(v); if (v is android.view.ViewGroup) for (i in 0 until v.childCount) sws(v.getChildAt(i), o); return o }
        sws(root, ArrayList()).take(4).forEach { it.isChecked = false }
        assertEquals(L.t(R.string.s_pg_e_none), a.outView().text.toString()); assertFalse(a.copyButton().isEnabled)
        a.copyButton().performClick(); assertNull(clip(a))
    }
}
