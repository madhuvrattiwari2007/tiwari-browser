package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Writes the docs the REAL secure builders produce (synthetic data only) so a browser can render them. Output: $FIXDUMP_DIR or java.io.tmpdir/fixdump. Asserts nothing; the generated password is replaced before writing. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class FixtureDumpTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private fun out(name: String, d: JSONObject) { check(!hasSecret(d)) { "unscrubbed password block in $name" }
         val dir = java.io.File(System.getenv("FIXDUMP_DIR") ?: (System.getProperty("java.io.tmpdir") + "/fixdump")); dir.mkdirs(); java.io.File(dir, "$name.json").writeText(d.toString()) }
    private fun ready(p: String) = SecureDocs.handle(c, BridgeGate.Msg.Ok("doc", "ready", JSONObject().put("p", p)))
    private fun act(p: String, q: String, v: String = "") = SecureDocs.handle(c, BridgeGate.Msg.Ok("doc", "act", JSONObject().put("p", p).put("q", q).put("v", v)))
    private fun scrub(r0: JSONObject): JSONObject { val r = if (r0.has("doc")) r0 else throw AssertionError("no doc: " + r0)
  val b = r.getJSONObject("doc").getJSONArray("b"); for (i in 0 until b.length()) { val o = b.getJSONObject(i); if (o.optString("k") == "p") o.put("y", "SAMPLE-fixture-not-real") }; return r.getJSONObject("doc") }
    private fun hasSecret(d: JSONObject): Boolean { val b = d.optJSONArray("b") ?: return false; for (i in 0 until b.length()) { val o = b.getJSONObject(i); if (o.optString("k") == "p" && o.optString("x").isEmpty().not() && o.optString("y") != "SAMPLE-fixture-not-real" && d.optString("p") == "passgen") return true }; return false }
    private fun dark(d: JSONObject) = JSONObject(d.toString()).put("d", true)
    private fun run(tag: String) {
        L.ctx = c; InternalDocs.sensitiveInTab = false; InternalDocs.userInputInTab = true; InternalDocs.clearDraft()
        val st = OfflineStore(java.io.File(c.filesDir, "offline")); st.clear()
        st.save("https://example.org/a", "Synthetic article title for the reader", "First synthetic paragraph, long enough to wrap onto several lines.\n\nSecond synthetic paragraph.", false, false, 1000L)
        st.save("https://example.org/b", "Second saved page", "Body two.", true, false, 2000L)
        act("notes", "note.new", "Synthetic note body one"); out("notes_$tag", scrub(ready("notes"))); out("notes_dark_$tag", dark(scrub(ready("notes"))))
        out("offline_list_$tag", scrub(ready("offline")))
        val id = st.list().items.first().id
        out("offline_read_$tag", scrub(act("offline", "off.read.$id"))); out("offline_read_dark_$tag", dark(scrub(ready("offline"))))
        act("offline", "off.back"); act("offline", "off.recover"); act("offline", "off.reset.ask"); out("offline_reset_$tag", scrub(ready("offline"))); act("offline", "off.back")
        out("pass_$tag", scrub(ready("passgen"))); out("pass_dark_$tag", dark(scrub(ready("passgen"))))
        for (i in 0..3) act("passgen", "pg.opt.$i", "0"); out("pass_error_$tag", scrub(ready("passgen")))
        for (i in 0..3) act("passgen", "pg.opt.$i", "1")   // restore pools: pgOn is global and clearDraft does not reset it
        val all = listOf(
            InternalDocs.TabsHost.T(1, "Synthetic Alpha page", "https://a.example/x", "a.example", true, false, false, 0, "", ""),
            InternalDocs.TabsHost.T(2, "Beta with a very long synthetic title that must truncate", "https://b.example/", "b.example", false, true, false, 0xFF2266CC.toInt(), "Work", "g9"),
            InternalDocs.TabsHost.T(3, "Gamma", "https://c.example/", "c.example", false, false, false, 0, "", ""),
            InternalDocs.TabsHost.T(4, "Hidden private", "https://hidden.example/", "hidden.example", false, false, true, 0, "", ""))
        val thumb = "data:image/jpeg;base64," + java.util.Base64.getEncoder().encodeToString(ByteArray(0))
        InternalDocs.tabsHost = object : InternalDocs.TabsHost { override fun tabs() = all; override fun thumb(h: Int): String? = null; override fun privAllowed() = true
            override fun closeMany(hs: List<Int>) {}; override fun setPinned(hs: List<Int>, pinned: Boolean) {}; override fun groupNew(hs: List<Int>, name: String, priv: Boolean) {}; override fun groupAdd(hs: List<Int>, gid: String) {}; override fun groups(priv: Boolean) = listOf("g9" to "Work"); override fun closeAll(priv: Boolean) {}; override fun dupCount(priv: Boolean) = 1; override fun closeDupes(priv: Boolean) {}; override fun canSort(site: Boolean, priv: Boolean) = true; override fun sort(site: Boolean, priv: Boolean) {}; override fun siteGroupCount() = 1 to 2; override fun groupBySite() {}; override fun closedCount() = 1; override fun reopenClosed() {}; override fun curInKind(priv: Boolean) = true; override fun groupWithCurrent(name: String, priv: Boolean) {}; override fun bookmarkTabs(hs: List<Int>) {}; override fun shareTabs(hs: List<Int>) = true; override fun bookmarkAllCount() = 3; override fun bookmarkAll() {}; override fun linkCount() = 3; override fun copyLinks() {}; override fun shareLinks() {}; override fun canSaveSession() = true; override fun saveSession(name: String) = true; override fun sessionCount() = 1; override fun columns() = 2; override fun renameGroup(gid: String, name: String) {}; override fun recolorGroup(gid: String) {}; override fun ungroup(gid: String) {}; override fun staleCount(age: Int) = 2; override fun closeStale(age: Int) {}; override fun clearHistoryAsk() {}; override fun openAddr(addr: String) {}
            override fun tabMenu(h: Int) = listOf(Triple("dup", L.t(R.string.s_duplicate_tab), false), Triple("others", L.t(R.string.s_close_other_tabs), true)); override fun tabDo(h: Int, id: String) {}; override fun authPrivate(done: () -> Unit) {}
            override fun open(h: Int) {}; override fun close(h: Int) {}; override fun pin(h: Int) {}; override fun newTab(priv: Boolean) {} }
        out("tabs_$tag", scrub(ready("tabs"))); out("tabs_dark_$tag", dark(scrub(ready("tabs"))))
        act("tabs", "tabs.gmenu.g9"); out("tabs_group_$tag", scrub(ready("tabs")))
        act("tabs", "tabs.gmenu.g9"); act("tabs", "tab.menu.1"); out("tabs_menu_$tag", scrub(ready("tabs").also { act("tabs", "tabs.tm.1.others.ask") }.let { ready("tabs") }))
        act("tabs", "tab.menu.1"); act("tabs", "tabs.select"); act("tabs", "tabs.sel.all"); out("tabs_sel_$tag", scrub(ready("tabs")))
        InternalDocs.tabsHost = null; InternalDocs.wipeSecure(); InternalDocs.clearDraft(); st.clear()
    }
    private fun populate() { val pr = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE)
        val es = (1..6).map { Bookmarks.Entry("Synthetic saved page number $it with a fairly long title", "https://site$it.example/path/$it") }
        BookmarkStore.put(pr, "bookmarks", es); BookmarkStore.put(pr, "readlater", es.take(3))
        pr.edit().putString("sessions", TabSessions.encode(TabSessions.add(emptyList(), "Work tabs", listOf("https://a.example/", "https://b.example/"), System.currentTimeMillis()))).putString("dl_log", DownloadLog.encode(listOf(DownloadLog.Entry(101L, "synthetic-report-final-version-2.pdf", System.currentTimeMillis()), DownloadLog.Entry(102L, "photo.jpg", System.currentTimeMillis() - 86_400_000L)))).apply()
        run { val n = System.currentTimeMillis(); var l = emptyList<Reminders.Item>(); for (i in 1..3) l = (Reminders.put(l, "https://remind$i.example/read-this-long-article-title", "Synthetic reminder $i with a fairly long title", n + (i - 1) * 5_400_000L - 1_000L) as Reminders.Put.Ok).list; Reminders.save(c, l); HistoryTidy.setDays(c, 30) }
        LocalHistory.pinSite(c, "https://www.pinned-shop.example/home"); LocalHistory.hideSite(c, "hidden1.example"); LocalHistory.hideSite(c, "hidden-two.example")
        for (i in 1..4) LocalHistory.add(c, "https://history$i.example/page", "Synthetic history entry $i"); Thread.sleep(1500) }
    private fun allPages(tag: String) { L.ctx = c; InternalDocs.sensitiveInTab = false; InternalDocs.userInputInTab = true; InternalDocs.clearDraft(); populate()
        for ((addr, pg) in InternalPages.listed) { if (!InternalDocs.has(pg)) continue
            val d = InternalDocs.build(c, pg, addr) ?: continue
            val j = InternalDoc.json(d); val nm = "page_" + addr.removePrefix("tiwari://").replace(Regex("[^a-z0-9]"), "_")
            out(nm + "_" + tag, j); out(nm + "_dark_" + tag, dark(j)) }
        for ((nm, v) in listOf("lc_long" to "https://www.example-shop.example/category/very-long-product-name-with-many-words-in-the-path/item-1234567890?color=blue&utm_source=newsletter&utm_medium=email&utm_campaign=autumn_sale_2026&fbclid=IwAR0abcdefghijklmnopqrstuvwxyz&gclid=EAIaIQobChMI&size=m#reviews", "lc_bad" to "javascript:alert(1)", "lc_none" to "https://plain.example/page?id=7")) {
            InternalDocs.clearDraft(); InternalDocs.build(c, InternalPages.Page.LINKCLEAN, "tiwari://link-cleaner"); InternalDocs.act(c, InternalPages.Page.LINKCLEAN, "lc.in", v)
            val j = InternalDoc.json(InternalDocs.build(c, InternalPages.Page.LINKCLEAN, "tiwari://link-cleaner")!!); out(nm + "_" + tag, j); out(nm + "_dark_" + tag, dark(j)) }
        for ((nm, v) in listOf("calc_sum" to "12*(3+4)", "calc_conv" to "98 f to c", "calc_bad" to "hello world")) {
            InternalDocs.clearDraft(); InternalDocs.build(c, InternalPages.Page.CALC, "tiwari://calculator"); InternalDocs.act(c, InternalPages.Page.CALC, "calc.in", v)
            val j = InternalDoc.json(InternalDocs.build(c, InternalPages.Page.CALC, "tiwari://calculator")!!); out(nm + "_" + tag, j); out(nm + "_dark_" + tag, dark(j)) }
        for ((nm, v) in listOf("qr_ok" to "https://www.example.org/some/page?id=42&ref=share", "qr_long" to "https://e.example/" + "a".repeat(700))) {
            InternalDocs.clearDraft(); InternalDocs.build(c, InternalPages.Page.QRCODE, "tiwari://qr-code"); InternalDocs.act(c, InternalPages.Page.QRCODE, "qr.in", v)
            val j = InternalDoc.json(InternalDocs.build(c, InternalPages.Page.QRCODE, "tiwari://qr-code")!!); out(nm + "_" + tag, j); out(nm + "_dark_" + tag, dark(j)) }
        InternalDocs.userInputInTab = false   // the shipped default: the gated explanation
        for ((nm, pg, addr) in listOf(Triple("gate_calc", InternalPages.Page.CALC, "tiwari://calculator"), Triple("gate_ss", InternalPages.Page.STARTSITES, "tiwari://start-sites"))) {
            val j = InternalDoc.json(InternalDocs.build(c, pg, addr)!!); out(nm + "_" + tag, j); out(nm + "_dark_" + tag, dark(j)) }
        InternalDocs.userInputInTab = Cfg.IN_TAB_USER_INPUT; InternalDocs.clearDraft() }
    @Test fun dumpAllEnabledEnglish() = allPages("en")
    @Test @org.robolectric.annotation.Config(sdk = [34], qualifiers = "hi") fun dumpAllEnabledHindi() = allPages("hi")
    @Test fun dumpEnglish() = run("en")
    @Test @org.robolectric.annotation.Config(sdk = [34], qualifiers = "hi") fun dumpHindi() = run("hi")
    private fun paged(tag: String) { L.ctx = c
        val rows = (1..900).map { InternalDoc.B.Row("SAMPLE-fixture-not-real " + L.t(R.string.s_notes) + " $it", "https://sample.example/path/$it", null) }
        val d = InternalDoc.Doc("history", "tiwari://history", "SAMPLE-fixture-not-real", false, rows)
        for (pg in listOf(0, 1)) { val r = PortPaging.apply(d, pg); val j = InternalDoc.json(r.doc); out("paged${pg}_$tag", j); out("paged${pg}_dark_$tag", dark(j)) } }
    @Test fun dumpPagedEnglish() = paged("en")
    @Test @org.robolectric.annotation.Config(sdk = [34], qualifiers = "hi") fun dumpPagedHindi() = paged("hi")
    private fun realPaged(tag: String) { L.ctx = c; InternalDocs.sensitiveInTab = false
        val pr = c.getSharedPreferences("tiwari", Context.MODE_PRIVATE)
        BookmarkStore.put(pr, "bookmarks", (1..150).map { Bookmarks.Entry("SAMPLE-fixture-not-real bookmark $it", "https://sample.example/path/$it") })
        SecureDocs.handle(c, BridgeGate.Msg.Ok("doc", "leave", JSONObject().put("p", "bookmarks")))
        var r = SecureDocs.handle(c, BridgeGate.Msg.Ok("doc", "ready", JSONObject().put("p", "bookmarks"))); out("realpaged0_$tag", r.getJSONObject("doc")); out("realpaged0_dark_$tag", dark(r.getJSONObject("doc")))
        r = SecureDocs.handle(c, BridgeGate.Msg.Ok("doc", "act", JSONObject().put("p", "bookmarks").put("q", PortPaging.NEXT).put("v", ""))); out("realpaged1_$tag", r.getJSONObject("doc")); out("realpaged1_dark_$tag", dark(r.getJSONObject("doc"))) }
    @Test fun dumpRealPagedEnglish() = realPaged("en")
    @Test @org.robolectric.annotation.Config(sdk = [34], qualifiers = "hi") fun dumpRealPagedHindi() = realPaged("hi")
}
