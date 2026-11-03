package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession.PromptDelegate as PD
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.Shadows.shadowOf

class FormPromptsLogicTest {
    private fun c(id: String?, l: String, dis: Boolean = false, sep: Boolean = false, sel: Boolean = false, kids: List<FormPrompts.Choice>? = null) = FormPrompts.Choice(id, l, dis, sep, sel, kids)
    @Test fun groupsAreHeadersDisabledAndSeparatorsDropped() {
        assertEquals(listOf(false), FormPrompts.flatten(listOf(c("5", "Empty group", kids = emptyList())))!!.map { it.enabled })
        val r = FormPrompts.flatten(listOf(c("1", "A", sel = true), c(null, "G", kids = listOf(c("2", "B"), c("3", "C", dis = true))), c(null, "-", sep = true), c(null, "Off", dis = true, kids = listOf(c("4", "D")))))!!
        assertEquals(listOf("A", "G", "B", "C", "Off", "D"), r.map { it.label })
        assertEquals(listOf(true, false, true, false, false, false), r.map { it.enabled }); assertTrue(r[1].header); assertTrue(r[0].selected); assertEquals("2", r[2].id)
    }
    @Test fun tooManyRowsGivesNoHalfList() {
        assertNotNull(FormPrompts.flatten((1..FormPrompts.MAX_ROWS).map { c("$it", "x") })); assertNull(FormPrompts.flatten((1..FormPrompts.MAX_ROWS + 1).map { c("$it", "x") }))
    }
    @Test fun labelsAreCutAndControlCharsRemoved() { val r = FormPrompts.flatten(listOf(c("1", "a\u0000b" + "z".repeat(500))))!!; assertTrue(r[0].label.length <= FormPrompts.MAX_LABEL); assertFalse(r[0].label.contains('\u0000')) }
    @Test fun colours() { assertEquals("#1a2b3c", FormPrompts.hex(" #1A2B3C ")); assertEquals("#aabbcc", FormPrompts.hex("#abc")); assertNull(FormPrompts.hex("red")); assertNull(FormPrompts.hex("#12345")); assertNull(FormPrompts.hex(null)) }
    @Test fun serialisation() {
        assertEquals("2026-03-09", FormPrompts.date(2026, 3, 9)); assertEquals("2026-03", FormPrompts.month(2026, 3)); assertEquals("07:05", FormPrompts.time(7, 5))
        assertEquals("2026-W11", FormPrompts.week(2026, 3, 9)); assertEquals("2020-W53", FormPrompts.week(2021, 1, 1)); assertEquals("2026-W01", FormPrompts.week(2025, 12, 30))
    }
    @Test fun parsing() {
        assertEquals(Triple(2026, 3, 9), FormPrompts.parseDate("2026-03-09T10:30")); assertEquals(Triple(2026, 3, 1), FormPrompts.parseDate("2026-03")); assertEquals(Triple(2026, 3, 9), FormPrompts.parseDate("2026-W11"))
        assertNull(FormPrompts.parseDate("2026-13-40")); assertNull(FormPrompts.parseDate("junk")); assertNull(FormPrompts.parseDate(null))
        assertEquals(10 to 30, FormPrompts.parseTime("2026-03-09T10:30")); assertEquals(7 to 5, FormPrompts.parseTime("07:05")); assertNull(FormPrompts.parseTime("25:00"))
    }
    @Test fun rangeAndText() {
        assertTrue(FormPrompts.inRange("2026-03-09", "2026-03-01", "2026-03-31")); assertFalse(FormPrompts.inRange("2026-04-01", "2026-03-01", "2026-03-31")); assertFalse(FormPrompts.inRange("2026-02-01", "2026-03-01", null))
        assertTrue(FormPrompts.inRange("x", null, "")); assertEquals(2000, FormPrompts.textLimit(null)); assertEquals(5000, FormPrompts.textLimit("a".repeat(5000))); assertNull(FormPrompts.textLimit("a".repeat(20001)))
        assertTrue(FormPrompts.inRange("23:30", "22:00", "06:00")); assertTrue(FormPrompts.inRange("05:00", "22:00", "06:00")); assertFalse(FormPrompts.inRange("12:00", "22:00", "06:00")); assertTrue(FormPrompts.inRange("12:00", "09:00", "17:00"))
        assertEquals(Triple(2026, 3, 31), FormPrompts.pickerMax("2026-03")); assertEquals(Triple(2026, 3, 15), FormPrompts.pickerMax("2026-W11")); assertEquals(Triple(2026, 3, 9), FormPrompts.pickerMax("2026-03-09"))
    }
}

/** REAL MainActivity delegate and real dialogs; prompts are built by reflection from synthetic values (no page, no engine). */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class FormPromptsWiringTest {
    private fun <T> make(cls: Class<T>, vararg args: Any?): T { val k = cls.declaredConstructors.first { it.parameterCount == args.size }.apply { isAccessible = true }; @Suppress("UNCHECKED_CAST") return k.newInstance(*args) as T }
    private fun choice(id: String?, label: String, dis: Boolean = false, sel: Boolean = false): PD.ChoicePrompt.Choice {
        val c = make(PD.ChoicePrompt.Choice::class.java)
        fun set(n: String, v: Any?) { PD.ChoicePrompt.Choice::class.java.getDeclaredField(n).apply { isAccessible = true }.set(c, v) }
        set("id", id); set("label", label); set("disabled", dis); set("selected", sel); set("separator", false); set("items", null); return c
    }
    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()
    private fun delegate(a: MainActivity): PD { val t = PI.fld("cur").get(a) as MainActivity.Tab; return t.session.promptDelegate!! }
    private fun result(p: PD.BasePrompt): String { val m = PD.BasePrompt::class.java.getDeclaredMethod("ensureResult").apply { isAccessible = true }; return m.invoke(p).toString() }
    private fun ids(p: PD.BasePrompt): List<String> { val m = PD.BasePrompt::class.java.getDeclaredMethod("ensureResult").apply { isAccessible = true }; return (m.invoke(p) as org.mozilla.gecko.util.GeckoBundle).getStringArray("choices").toList() }
    private fun value(p: PD.BasePrompt): String? { val m = PD.BasePrompt::class.java.getDeclaredMethod("ensureResult").apply { isAccessible = true }; return (m.invoke(p) as org.mozilla.gecko.util.GeckoBundle).getString("datetime") }
    @Test fun datePickerAnswersWithPageFormatAndCancelDismisses() {
        val a = rig(); val sess = (PI.fld("cur").get(a) as MainActivity.Tab).session
        val p = make(PD.DateTimePrompt::class.java, "id7", "T", PD.DateTimePrompt.Type.DATE, "2026-03-09", "2026-03-01", "2026-03-31", null, null)
        delegate(a).onDateTimePrompt(sess, p); val d = ShadowAlertDialog.getLatestAlertDialog() as android.app.DatePickerDialog
        d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle(); assertTrue(p.isComplete); assertEquals(result(p), "2026-03-09", value(p))
        val q = make(PD.DateTimePrompt::class.java, "id8", "T", PD.DateTimePrompt.Type.MONTH, "2026-03-09", null, null, null, null)
        delegate(a).onDateTimePrompt(sess, q); (ShadowAlertDialog.getLatestAlertDialog() as android.app.DatePickerDialog).getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle(); assertEquals("2026-03", value(q))
        val w = make(PD.DateTimePrompt::class.java, "id9", "T", PD.DateTimePrompt.Type.WEEK, "2026-03-09", null, null, null, null)
        delegate(a).onDateTimePrompt(sess, w); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick(); idle(); assertTrue(w.isComplete); assertNull(value(w))
    }
    @Test fun timeAndDateTimeLocalSerialise() {
        val a = rig(); val sess = (PI.fld("cur").get(a) as MainActivity.Tab).session
        val p = make(PD.DateTimePrompt::class.java, "id10", "T", PD.DateTimePrompt.Type.TIME, "07:05", null, null, null, null)
        delegate(a).onDateTimePrompt(sess, p); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle(); assertEquals("07:05", value(p))
        val q = make(PD.DateTimePrompt::class.java, "id11", "T", PD.DateTimePrompt.Type.DATETIME_LOCAL, "2026-03-09T10:30", null, null, null, null)
        delegate(a).onDateTimePrompt(sess, q); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
        assertFalse(q.isComplete)   // date done, time still to pick
        ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle(); assertEquals("2026-03-09T10:30", value(q))
    }
    @Test fun singleChoiceOnlyPreselectedRowIsChecked() {
        val a = rig(); val ch = arrayOf(choice("1", "A", sel = true), choice("2", "B"), choice("3", "C"), choice("4", "D"))
        val p = make(PD.ChoicePrompt::class.java, "idx", "T", "Pick", PD.ChoicePrompt.Type.SINGLE, ch, null)
        delegate(a).onChoicePrompt((PI.fld("cur").get(a) as MainActivity.Tab).session, p)
        val d = ShadowAlertDialog.getLatestAlertDialog(); val list = findList(d.window!!.decorView)!!
        list.measure(android.view.View.MeasureSpec.makeMeasureSpec(800, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(1200, android.view.View.MeasureSpec.AT_MOST)); list.layout(0, 0, 800, 1200)
        assertEquals(listOf(true, false, false, false), (0 until 4).map { list.isItemChecked(it) })
        assertEquals(listOf(true, false, false, false), (0 until list.childCount).map { (list.getChildAt(it) as android.widget.CheckedTextView).isChecked })
    }
    @Test fun oversizedDefaultTextRefusedVisiblyAndLongOnesKeptWhole() {
        val a = rig(); val sess = (PI.fld("cur").get(a) as MainActivity.Tab).session
        val big = make(PD.TextPrompt::class.java, "t1", "T", "m", "x".repeat(20001), null); delegate(a).onTextPrompt(sess, big)!!; assertTrue(big.isComplete); assertEquals(a.getString(R.string.s_form_text_too_long), org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
        val mid = make(PD.TextPrompt::class.java, "t2", "T", "m", "y".repeat(5000), null); delegate(a).onTextPrompt(sess, mid)
        ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
        assertEquals(5000, (PD.BasePrompt::class.java.getDeclaredMethod("ensureResult").apply { isAccessible = true }.invoke(mid) as org.mozilla.gecko.util.GeckoBundle).getString("text").length)
    }
    @Test fun outOfRangeTimeReopensPickerAndSendsNothing() {
        val a = rig(); val sess = (PI.fld("cur").get(a) as MainActivity.Tab).session
        val p = make(PD.DateTimePrompt::class.java, "id12", "T", PD.DateTimePrompt.Type.TIME, "07:05", "09:00", "17:00", null, null)
        delegate(a).onDateTimePrompt(sess, p); val d1 = ShadowAlertDialog.getLatestAlertDialog()
        d1.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
        assertFalse(p.isComplete); assertEquals(a.getString(R.string.s_form_out_of_range), org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
        val d2 = ShadowAlertDialog.getLatestAlertDialog(); assertNotSame(d1, d2); d2.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick(); idle(); assertTrue(p.isComplete)
    }
    @Test fun updateResetsToEngineCheckedState() {
        val a = rig(); val sess = (PI.fld("cur").get(a) as MainActivity.Tab).session
        val p = make(PD.ChoicePrompt::class.java, "idu", "T", "Pick", PD.ChoicePrompt.Type.MULTIPLE, arrayOf(choice("1", "A", sel = true), choice("2", "B")), null)
        delegate(a).onChoicePrompt(sess, p); val d = ShadowAlertDialog.getLatestAlertDialog(); val list = findList(d.window!!.decorView)!!
        list.setItemChecked(1, true)   // user adds B
        val f = PD.ChoicePrompt::class.java.getDeclaredField("choices").apply { isAccessible = true }
        val old = Class.forName("org.mozilla.geckoview.GeckoSession\$PromptDelegate\$ChoicePrompt").getDeclaredFields().firstOrNull { it.name == "choices" }
        f.set(p, arrayOf(choice("1", "New first"), choice("2", "A", sel = true), choice("3", "B")))   // ids renumbered by the engine after an insert
        p.delegate!!.onPromptUpdate(p); idle()
        assertEquals(listOf(false, true, false), (0 until 3).map { list.isItemChecked(it) })
    }
    private fun rig() = Robolectric.buildActivity(MainActivity::class.java).setup().get()

    @Test fun textPromptConfirmAndCancelAnswerOnce() {
        val a = rig(); val p = make(PD.TextPrompt::class.java, "id1", "T", "Name?", "dflt", null)
        val r = delegate(a).onTextPrompt(a.let { (PI.fld("cur").get(it) as MainActivity.Tab).session }, p)!!
        val d = ShadowAlertDialog.getLatestAlertDialog(); assertTrue(d.isShowing)
        d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
        assertTrue(p.isComplete); assertTrue(result(p), result(p).contains("dflt")); assertNotNull(r)
    }
    @Test fun singleChoiceTapConfirmsTheIdNotTheIndexAndDisabledDoesNothing() {
        val a = rig(); val ch = arrayOf(choice("7", "Seven"), choice("9", "Nine", dis = true), choice("11", "Eleven"))
        val p = make(PD.ChoicePrompt::class.java, "id2", "T", "Pick", PD.ChoicePrompt.Type.SINGLE, ch, null)
        delegate(a).onChoicePrompt((PI.fld("cur").get(a) as MainActivity.Tab).session, p)
        val d = ShadowAlertDialog.getLatestAlertDialog(); val lv = d.findViewById<android.widget.ListView>(android.R.id.list) ?: (d.window!!.decorView.findViewWithTag<android.widget.ListView>("x"))
        val list = findList(d.window!!.decorView)!!
        list.performItemClick(null, 1, 0); idle(); assertFalse(p.isComplete)   // disabled row
        list.performItemClick(null, 2, 0); idle(); assertTrue(p.isComplete); assertEquals(listOf("11"), ids(p))
    }
    @Test fun multipleChoiceCollectsOnlyEnabledCheckedIds() {
        val a = rig(); val ch = arrayOf(choice("1", "A", sel = true), choice("2", "B", dis = true, sel = true), choice("3", "C"))
        val p = make(PD.ChoicePrompt::class.java, "id3", "T", "Pick", PD.ChoicePrompt.Type.MULTIPLE, ch, null)
        delegate(a).onChoicePrompt((PI.fld("cur").get(a) as MainActivity.Tab).session, p)
        val d = ShadowAlertDialog.getLatestAlertDialog(); val list = findList(d.window!!.decorView)!!
        list.setItemChecked(2, true); d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle()
        assertEquals(listOf("1", "3"), ids(p)); assertTrue(p.isComplete)
    }
    @Test fun engineDismissClosesDialogWithoutAnswering() {
        val a = rig(); val p = make(PD.ChoicePrompt::class.java, "id4", "T", "Pick", PD.ChoicePrompt.Type.SINGLE, arrayOf(choice("1", "A")), null)
        delegate(a).onChoicePrompt((PI.fld("cur").get(a) as MainActivity.Tab).session, p)
        val d = ShadowAlertDialog.getLatestAlertDialog(); assertTrue(d.isShowing)
        p.delegate!!.onPromptDismiss(p); idle(); assertFalse(d.isShowing); assertFalse(p.isComplete)
    }
    @Test fun cancelDismissesPrompt() {
        val a = rig(); val p = make(PD.ChoicePrompt::class.java, "id5", "T", "Pick", PD.ChoicePrompt.Type.SINGLE, arrayOf(choice("1", "A")), null)
        delegate(a).onChoicePrompt((PI.fld("cur").get(a) as MainActivity.Tab).session, p)
        ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick(); idle(); assertTrue(p.isComplete)
    }
    @Test fun badColourStaysOpenGoodColourAnswers() {
        val a = rig(); val p = make(PD.ColorPrompt::class.java, "id6", "T", "#ff0000", arrayOf("#00ff00", "bad"), null)
        delegate(a).onColorPrompt((PI.fld("cur").get(a) as MainActivity.Tab).session, p)
        val d = ShadowAlertDialog.getLatestAlertDialog(); val et = findEdit(d.window!!.decorView)!!
        et.setText("zz"); d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle(); assertFalse(p.isComplete); assertTrue(d.isShowing)
        et.setText("#ABCDEF"); d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); idle(); assertTrue(p.isComplete); assertTrue(result(p), result(p).contains("#abcdef"))
    }
    private fun findList(v: android.view.View): android.widget.ListView? { if (v is android.widget.ListView && v.adapter != null && v.adapter.count > 0 && v.choiceMode != 0) return v; if (v is android.view.ViewGroup) for (i in 0 until v.childCount) findList(v.getChildAt(i))?.let { return it }; return null }
    private fun findEdit(v: android.view.View): android.widget.EditText? { if (v is android.widget.EditText) return v; if (v is android.view.ViewGroup) for (i in 0 until v.childCount) findEdit(v.getChildAt(i))?.let { return it }; return null }
}

/** REAL dialogs from the real delegate (synthetic prompt values). */
abstract class FormDlgRender(val tag: String) {
    private fun <T> make(cls: Class<T>, vararg args: Any?): T { val k = cls.declaredConstructors.first { it.parameterCount == args.size }.apply { isAccessible = true }; @Suppress("UNCHECKED_CAST") return k.newInstance(*args) as T }
    private fun ch(id: String?, label: String, dis: Boolean = false, sel: Boolean = false, kids: List<PD.ChoicePrompt.Choice>? = null): PD.ChoicePrompt.Choice {
        val c = make(PD.ChoicePrompt.Choice::class.java); fun set(n: String, v: Any?) { PD.ChoicePrompt.Choice::class.java.getDeclaredField(n).apply { isAccessible = true }.set(c, v) }
        set("id", id); set("label", label); set("disabled", dis); set("selected", sel); set("separator", false); set("items", kids?.toTypedArray()); return c
    }
    private fun snap(name: String) {
        val v = ShadowAlertDialog.getLatestAlertDialog().window!!.decorView
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(1000, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(1500, android.view.View.MeasureSpec.AT_MOST)); v.layout(0, 0, v.measuredWidth, v.measuredHeight); shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(3)); v.measure(android.view.View.MeasureSpec.makeMeasureSpec(1000, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(1500, android.view.View.MeasureSpec.AT_MOST)); v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        val b = android.graphics.Bitmap.createBitmap(v.measuredWidth, v.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888); v.draw(android.graphics.Canvas(b))
        java.io.File("/tmp/shots").mkdirs(); java.io.File("/tmp/shots/${name}_$tag.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    fun go() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val s = (PI.fld("cur").get(a) as MainActivity.Tab).session; val d = s.promptDelegate!!
        d.onChoicePrompt(s, make(PD.ChoicePrompt::class.java, "i", "T", "Pick a class", PD.ChoicePrompt.Type.SINGLE, arrayOf(ch("1", "Class 9", sel = true), ch(null, "Senior", kids = listOf(ch("2", "Class 11"), ch("3", "Class 12 (full)", dis = true))), ch("4", "Other")), null)); snap("choice")
        d.onColorPrompt(s, make(PD.ColorPrompt::class.java, "i", "T", "#3355ff", arrayOf("#ff0000", "#00aa00", "#3355ff"), null)); snap("color")
        val t = make(PD.DateTimePrompt::class.java, "i", "Slot", PD.DateTimePrompt.Type.TIME, "07:05", "09:00", "17:00", null, null)
        d.onDateTimePrompt(s, t); snap("time1")
        ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle(); snap("time2_reopened")
        d.onDateTimePrompt(s, make(PD.DateTimePrompt::class.java, "i", "Slot", PD.DateTimePrompt.Type.DATETIME_LOCAL, "2026-03-09T10:30", null, null, null, null))
        ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle(); snap("dtl_time")
    }
}
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-w360dp-h800dp-xxhdpi")
class RenderFormDlgEn : FormDlgRender("en") { @org.junit.Test fun r() = go() }
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-w360dp-h800dp-xxhdpi")
class RenderFormDlgTa : FormDlgRender("ta") { @org.junit.Test fun r() = go() }
