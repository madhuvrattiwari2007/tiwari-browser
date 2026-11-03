package com.tiwari.browser

import android.app.AlertDialog
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowToast

/** Real MainActivity backup text -> restore dialog -> add -> undo, on SYNTHETIC notes only. Robolectric (no file picker, no real storage), not the phone. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class BackupFlowTest {
    private fun texts(a: MainActivity) = Notes.load(a).notes.map { it.text }.sorted()
    private fun tapPositive() { MenuRig.idle(); val d = ShadowAlertDialog.getLatestAlertDialog(); assertNotNull(d); d.getButton(AlertDialog.BUTTON_POSITIVE).performClick(); MenuRig.idle() }
    @Test fun restoreAddsMissingKeepsNewThenUndoRemovesOnlyAdded() {
        val a = MenuRig.make("https://a.org/", false)
        assertTrue(Notes.save(a, listOf(Notes.Note(1, "synthetic A", 10), Notes.Note(2, "synthetic B", 20), Notes.Note(3, "synthetic C", 30))))
        val text = a.backupText()
        assertTrue(Notes.save(a, listOf(Notes.Note(1, "synthetic A", 10), Notes.Note(2, "synthetic B", 20), Notes.Note(4, "synthetic D", 40))))
        a.onBackupText(text); tapPositive()
        assertEquals(listOf("synthetic A", "synthetic B", "synthetic C", "synthetic D"), texts(a))
        a.confirmUndoRestore(); tapPositive()
        assertEquals(listOf("synthetic A", "synthetic B", "synthetic D"), texts(a))
    }
    @Test fun sameBackupAgainAddsNothing() {
        val a = MenuRig.make("https://a.org/", false)
        assertTrue(Notes.save(a, listOf(Notes.Note(1, "synthetic A", 10)))); val text = a.backupText()
        ShadowToast.reset(); a.onBackupText(text); assertEquals(a.getString(R.string.s_bk_none_new), ShadowToast.getTextOfLatestToast()); assertEquals(listOf("synthetic A"), texts(a))
    }
    @Test fun garbageRefusedNothingChanged() {
        val a = MenuRig.make("https://a.org/", false)
        assertTrue(Notes.save(a, listOf(Notes.Note(1, "synthetic A", 10)))); ShadowToast.reset()
        a.onBackupText("this is not a backup"); assertEquals(a.getString(R.string.s_bk_notbackup), ShadowToast.getTextOfLatestToast()); assertEquals(listOf("synthetic A"), texts(a))
    }
    @Test fun cancelLeavesEverything() {
        val a = MenuRig.make("https://a.org/", false)
        assertTrue(Notes.save(a, listOf(Notes.Note(1, "synthetic A", 10), Notes.Note(2, "synthetic B", 20)))); val text = a.backupText()
        assertTrue(Notes.save(a, listOf(Notes.Note(1, "synthetic A", 10))))
        a.onBackupText(text); MenuRig.idle(); ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick(); MenuRig.idle()
        assertEquals(listOf("synthetic A"), texts(a))
    }
}
