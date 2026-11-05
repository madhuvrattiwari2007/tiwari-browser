package com.tiwari.browser

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Run-48 repro: the device served a 1126-byte history doc_reply while the store file on disk
 *  (read back via run-as, __FREAD_OK__) contained the control entry. The device reply includes
 *  ,"tok":"<48 hex>" = 57 bytes, so the bare reply is 1126-57 = 1069 bytes. This test builds the
 *  REAL reply through SecureDocs.handle + the exact raw store payload and reports which branch
 *  (normal-with-entry / normal-empty / private) matches 1069. Not a pass/fail verdict on the app:
 *  a branch-identification probe. */
@RunWith(RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class HistReplyReproTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private val PAYLOAD = "[{\"u\":\"http:\\/\\/10.0.2.2:8000\\/privmark.html?f=norm-420673327411839\",\"t\":\"PRIVMARK-SAMPLE-fixture-not-real\",\"ts\":1793897669418}]"
    private val DEVICE_BYTES = 1126; private val TOK_BYTES = 57   // ,"tok":"<48 hex>"
    private var dir: java.io.File? = null

    @Before fun setUp() { L.ctx = c; InternalDocs.userInputInTab = false; InternalDocs.sensitiveInTab = false
        dir = java.io.File.createTempFile("histrepro", "").let { it.delete(); it.mkdir(); it }
        LocalHistory.dirOverride = dir }
    @After fun tearDown() { LocalHistory.dirOverride = null; InternalDocs.curPrivate = { false }
        InternalDocs.userInputInTab = Cfg.IN_TAB_USER_INPUT; dir?.deleteRecursively() }

    private fun replyBytes(): Int {
        val r = SecureDocs.handle(c, BridgeGate.Msg.Ok("doc", "ready", JSONObject().put("p", "history")))
        assertEquals("doc", r.getString("c"))
        return r.toString().toByteArray(Charsets.UTF_8).size
    }

    @Test fun whichBranchMatchesTheDevice1069() {
        // 1. exact raw run48 store payload parses to exactly one entry
        java.io.File(dir, "local_history.json").writeText(PAYLOAD)
        val all = LocalHistory.all(c)
        assertEquals("the exact run48 payload must parse to one entry", 1, all.size)
        assertTrue(all[0].url.endsWith("f=norm-420673327411839"))

        // 2. same payload, normal-tab build (curPrivate=false, as pagestop priv=false showed at every serve)
        InternalDocs.curPrivate = { false }
        val withEntry = replyBytes()

        // 3. empty store, normal-tab build
        java.io.File(dir, "local_history.json").delete()
        val emptyNormal = replyBytes()

        // 4. payload restored, private-tab build
        java.io.File(dir, "local_history.json").writeText(PAYLOAD)
        InternalDocs.curPrivate = { true }
        val priv = replyBytes()

        val bare = DEVICE_BYTES - TOK_BYTES
        System.err.println("HISTREPRO bare_target=$bare withEntry=$withEntry emptyNormal=$emptyNormal private=$priv")
        System.err.println("HISTREPRO match: withEntry=${withEntry==bare} emptyNormal=${emptyNormal==bare} private=${priv==bare}")
        assertTrue("with-entry build must be larger than empty-normal (entries add bytes)", withEntry > emptyNormal)
    }
}
