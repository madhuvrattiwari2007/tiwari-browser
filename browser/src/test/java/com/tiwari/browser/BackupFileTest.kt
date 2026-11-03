package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowToast
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class BackupFileTest {
    private fun lists() = BackupFile.Lists(listOf(Notes.Note(1, "buy milk", 5L), Notes.Note(2, "line\nsecond", 6L)), listOf(Bookmarks.Entry("T", "https://a.org/x")), listOf("bad.org"), listOf(CustomBangs.Entry("zz", "Z site", "https://z.example/s?q=%s")), listOf(TabSessions.Session("work", 3L, listOf("https://w.org/1", "https://w.org/2"))))
    private fun ok(t: String) = (BackupFile.parse(t) as BackupFile.Parsed.Ok).lists
    private fun e(x: String) = x.replace("/", "\\/")
    private fun why(t: String) = (BackupFile.parse(t) as BackupFile.Parsed.Refused).reason
    @Test fun roundTrip() {
        val l = ok(BackupFile.build(lists(), 1L))
        assertEquals(listOf("buy milk", "line\nsecond"), l.notes.map { it.text }); assertEquals("https://a.org/x", l.later[0].url); assertEquals(listOf("bad.org"), l.blocked); assertEquals("zz", l.bangs[0].key); assertEquals(2, l.sessions[0].urls.size)
        assertFalse(BackupFile.build(lists(), 1L).contains("password"))
    }
    @Test fun refusesWholeFileOnAnyBadPart() {
        assertEquals(BackupFile.Reason.NOT_A_BACKUP, why("hello")); assertEquals(BackupFile.Reason.NOT_A_BACKUP, why("{\"app\":\"other\",\"v\":1}"))
        assertEquals(BackupFile.Reason.NEWER_VERSION, why("{\"app\":\"tiwari-backup\",\"v\":2}")); assertEquals(BackupFile.Reason.TOO_BIG, why("x".repeat(BackupFile.MAX_BYTES + 1)))
        val good = BackupFile.build(lists(), 1L)
        assertEquals(BackupFile.Reason.DAMAGED, why(good.replace(e("https://a.org/x"), "javascript:alert(1)")))
        assertEquals(BackupFile.Reason.DAMAGED, why(good.replace(e("https://w.org/2"), e("file:///etc/passwd"))))
        assertEquals(BackupFile.Reason.DAMAGED, why(good.replace("\"bad.org\"", "\"https://bad.org/path\"")))
        assertEquals(BackupFile.Reason.DAMAGED, why(good.replace("\"zz\"", "\"g\"")))   // key clashes with a built-in or breaks rules
        assertEquals(BackupFile.Reason.DAMAGED, why("{\"app\":\"tiwari-backup\",\"v\":1,\"notes\":[{\"t\":\"  \"}]}"))
        assertEquals(BackupFile.Reason.DAMAGED, why("{\"app\":\"tiwari-backup\",\"v\":1,\"notes\":\"x\"}"))
        val many = "{\"app\":\"tiwari-backup\",\"v\":1,\"blocked\":[" + (1..201).joinToString(",") { "\"s$it.org\"" } + "]}"; assertEquals(BackupFile.Reason.TOO_MANY, why(many))
    }
    @Test fun planOnlyAddsAndSkipsWhatIsHere() {
        val file = ok(BackupFile.build(lists(), 1L))
        val now = BackupFile.Lists(listOf(Notes.Note(1, "buy milk", 9L)), listOf(Bookmarks.Entry("x", "https://a.org/x")), emptyList(), emptyList(), listOf(TabSessions.Session("WORK", 1L, listOf("https://q.org"))))
        val p = BackupFile.plan(file, now)
        assertEquals(listOf("line\nsecond"), p.notes.map { it.text }); assertEquals(0, p.later.size); assertEquals(listOf("bad.org"), p.blocked); assertEquals(1, p.bangs.size); assertEquals(0, p.sessions.size); assertEquals(3, p.skipped); assertNull(p.over)
    }
    @Test fun overLimitRefusesEverything() {
        val file = ok(BackupFile.build(lists(), 1L))
        val full = BackupFile.Lists((1..Notes.MAX_NOTES).map { Notes.Note(it.toLong(), "n$it", 1L) }, emptyList(), emptyList(), emptyList(), emptyList())
        assertEquals("notes", BackupFile.plan(file, full).over)
    }
    @Test fun restoreAddsKeepsExistingAndNeverTouchesOnConfirmCancel() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Notes.save(a, listOf(Notes.Note(1, "mine", 1L))); val text = BackupFile.build(lists(), 1L)
        a.onBackupText(text); val d = ShadowAlertDialog.getLatestAlertDialog(); assertTrue(shadowOf(d).let { true })
        assertEquals(listOf("mine"), Notes.load(a).notes.map { it.text })          // nothing before the tap
        d.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle(); assertEquals(1, Notes.load(a).notes.size)
        a.onBackupText(text); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(setOf("mine", "buy milk", "line\nsecond"), Notes.load(a).notes.map { it.text }.toSet())
        assertEquals(1, Bookmarks.decode(a.getSharedPreferences("tiwari", 0).getString("readlater", null)).size); assertEquals(listOf("bad.org"), BlockSites.decode(a.getSharedPreferences("tiwari", 0).getString("blocked_sites", null)))
        assertEquals(1, CustomBangs.load(a.getSharedPreferences("tiwari", 0)).size); assertEquals(1, TabSessions.decode(a.getSharedPreferences("tiwari", 0).getString("sessions", null)).size)
        a.onBackupText(text); assertTrue(ShadowToast.getTextOfLatestToast().contains("already here"))   // second restore: nothing new, no dialog action
    }
    @Test fun damagedFileChangesNothing() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); Notes.save(a, listOf(Notes.Note(1, "mine", 1L)))
        a.onBackupText(BackupFile.build(lists(), 1L).replace(e("https://a.org/x"), "javascript:x")); assertTrue(ShadowToast.getTextOfLatestToast().contains("Nothing was changed")); assertEquals(1, Notes.load(a).notes.size)
        assertTrue(a.getSharedPreferences("tiwari", 0).getString("blocked_sites", null).isNullOrEmpty())
    }
    @Test fun unreadableStoredNotesBlockRestore() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); a.getSharedPreferences("tiwari", 0).edit().putString("notes", "{broken").commit()
        a.onBackupText(BackupFile.build(lists(), 1L)); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(ShadowToast.getTextOfLatestToast().contains("could not be read")); assertEquals("{broken", a.getSharedPreferences("tiwari", 0).getString("notes", null)); assertTrue(a.getSharedPreferences("tiwari", 0).getString("blocked_sites", null).isNullOrEmpty())
    }
    @Test fun saveWarnsBeforeAnyFileAndExportHoldsNoSettings() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); a.confirmBackupSave(); assertTrue(ShadowToast.getTextOfLatestToast().contains("Nothing to back up"))
        Notes.save(a, listOf(Notes.Note(1, "secret plan", 1L))); a.confirmBackupSave()
        val m = ShadowAlertDialog.getLatestAlertDialog().findViewById<android.widget.TextView>(android.R.id.message).text.toString(); assertTrue(m, m.contains("not encrypted") && m.contains("1 notes"))
        val t = a.backupText(); assertTrue(t.contains("secret plan")); assertEquals(setOf("app", "v", "created", "notes", "later", "blocked", "bangs", "sessions"), org.json.JSONObject(t).keys().asSequence().toSet())
    }

    @Test fun undoTakesBackOnlyWhatRestoreAddedAndKeepsLaterAdditions() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val pf = a.getSharedPreferences("tiwari", 0); Notes.save(a, listOf(Notes.Note(1, "mine", 1L)))
        a.onBackupText(BackupFile.build(lists(), 1L)); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(3, Notes.load(a).notes.size); assertNotNull(pf.getString("restore_undo", null))
        Notes.save(a, Notes.load(a).notes + Notes.Note(99, "added later", 7L))
        a.confirmUndoRestore(); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(setOf("mine", "added later"), Notes.load(a).notes.map { it.text }.toSet()); assertTrue(BlockSites.decode(pf.getString("blocked_sites", null)).isEmpty()); assertTrue(CustomBangs.load(pf).isEmpty()); assertTrue(TabSessions.decode(pf.getString("sessions", null)).isEmpty()); assertTrue(Bookmarks.decode(pf.getString("readlater", null)).isEmpty())
        assertNull(pf.getString("restore_undo", null)); a.confirmUndoRestore(); assertTrue(ShadowToast.getTextOfLatestToast().contains("Nothing to undo"))
    }
    @Test fun aFailedWritePutsEveryListBackExactly() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val pf = a.getSharedPreferences("tiwari", 0); Notes.save(a, listOf(Notes.Note(1, "mine", 1L))); pf.edit().putString("blocked_sites", "keep.org").commit()
        val before = pf.getString("notes", null)
        a.bkAfterNotes = { false }
        a.onBackupText(BackupFile.build(lists(), 1L)); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(before, pf.getString("notes", null)); assertEquals("keep.org", pf.getString("blocked_sites", null)); assertNull(pf.getString("restore_undo", null)); assertTrue(ShadowToast.getTextOfLatestToast().contains("nothing was changed"))
    }
    @Test fun restoreDialogNamesBlockedSitesAndShortcutsAndWarningMentionsFullAddresses() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.onBackupText(BackupFile.build(lists(), 1L)); val m = ShadowAlertDialog.getLatestAlertDialog().findViewById<android.widget.TextView>(android.R.id.message).text.toString()
        assertTrue(m, m.contains("bad.org") && m.contains("!zz  Z site  https://z.example/s?q=%s") && m.contains("Existing entries are not overwritten or deleted") && m.contains("Undo most recent restore"))
        Notes.save(a, listOf(Notes.Note(1, "x", 1L))); a.confirmBackupSave(); val w = ShadowAlertDialog.getLatestAlertDialog().findViewById<android.widget.TextView>(android.R.id.message).text.toString(); assertTrue(w, w.contains("full address") && w.contains("sign-in tokens"))
        val tok = BackupFile.build(BackupFile.Lists(emptyList(), emptyList(), emptyList(), emptyList(), listOf(TabSessions.Session("s", 1L, listOf("https://a.org/p?token=abc123")))), 1L)
        assertEquals("https://a.org/p?token=abc123", (BackupFile.parse(tok) as BackupFile.Parsed.Ok).lists.sessions[0].urls[0])   // addresses are kept whole, not stripped
    }
    @Test fun oversizeIsReportedAsTooBigNotAsNotABackup() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); a.onBackupText("ignored", true); assertTrue(ShadowToast.getTextOfLatestToast().contains("too big"))
    }
    @Test fun aCutOffRestoreIsPutBackAtNextStartAndOnlyTheLatestRestoreIsUndoable() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val pf = a.getSharedPreferences("tiwari", 0); Notes.save(a, listOf(Notes.Note(1, "mine", 1L))); val before = pf.getString("notes", null)
        // simulate a kill after the journal and the notes write: journal holds the old text, notes already changed
        pf.edit().putString("restore_journal", org.json.JSONObject().put("notes", before).put("readlater", org.json.JSONObject.NULL).put("blocked_sites", org.json.JSONObject.NULL).put("bangs_custom", org.json.JSONObject.NULL).put("sessions", org.json.JSONObject.NULL).toString()).commit()
        Notes.save(a, listOf(Notes.Note(1, "mine", 1L), Notes.Note(2, "half-restored", 2L))); pf.edit().putString("blocked_sites", "half.org").commit()
        assertTrue(a.recoverRestoreJournal()); assertEquals(before, pf.getString("notes", null)); assertNull(pf.getString("blocked_sites", null)); assertNull(pf.getString("restore_journal", null)); assertFalse(a.recoverRestoreJournal())
        // two restores: undo only takes back the second
        a.onBackupText(BackupFile.build(lists(), 1L)); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
        val l2 = BackupFile.Lists(emptyList(), emptyList(), listOf("second.org"), emptyList(), emptyList())
        a.onBackupText(BackupFile.build(l2, 2L)); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
        a.confirmUndoRestore(); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(listOf("bad.org"), BlockSites.decode(pf.getString("blocked_sites", null))); assertEquals(3, Notes.load(a).notes.size)
    }
    @Test fun aWaitingJournalBlocksTheScreenUntilSettledAndNewRestoresDoNotTouchIt() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); val pf = a.getSharedPreferences("tiwari", 0); Notes.save(a, listOf(Notes.Note(1, "old", 1L))); val before = pf.getString("notes", null)
        val jr = org.json.JSONObject().put("notes", before).put("readlater", org.json.JSONObject.NULL).put("blocked_sites", org.json.JSONObject.NULL).put("bangs_custom", org.json.JSONObject.NULL).put("sessions", org.json.JSONObject.NULL).put("restore_undo", org.json.JSONObject.NULL).toString()
        Notes.save(a, listOf(Notes.Note(1, "old", 1L), Notes.Note(2, "half", 2L))); pf.edit().putString("restore_journal", jr).commit()
        a.showJournalDialog(); val d = ShadowAlertDialog.getLatestAlertDialog(); assertTrue(d.isShowing)
        assertTrue(BackupGuard.blocked(pf)); assertFalse(CustomBangs.clear(pf)); assertFalse(Notes.save(a, listOf(Notes.Note(9, "blocked edit", 9L)))); assertFalse(BookmarkStore.put(pf, "readlater", emptyList())); assertFalse(CustomBangs.put(pf, emptyList()))
        // keep: explicit, drops the journal and leaves the lists as they are
        d.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
        assertNull(pf.getString("restore_journal", null)); assertFalse(BackupGuard.blocked(pf)); assertEquals(2, Notes.load(a).notes.size)
        // retry: puts everything back
        pf.edit().putString("restore_journal", jr).commit(); a.showJournalDialog(); ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(before, pf.getString("notes", null)); assertNull(pf.getString("restore_journal", null))
    }
}
