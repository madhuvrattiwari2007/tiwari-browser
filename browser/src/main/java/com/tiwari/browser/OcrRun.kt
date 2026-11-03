package com.tiwari.browser

import android.content.Context
import android.graphics.Bitmap
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/** Runs Tesseract on this phone. The models ship inside the app; nothing is downloaded and nothing is sent. Blocking: call from a worker thread. */
object OcrRun {
    sealed class Out { data class Done(val text: String?, val confidence: Int?) : Out(); object Cancelled : Out(); data class Failed(val why: String) : Out() }
    private val busy = AtomicBoolean(false)
    @Volatile private var api: com.googlecode.tesseract.android.TessBaseAPI? = null

    fun isBusy() = busy.get()
    internal fun forgetVerified() { verified = false }

    private val models = mapOf("eng.traineddata" to "7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2", "hin.traineddata" to "4c73ffc59d497c186b19d1e90f5d721d678ea6b2e277b719bee4e2af12271825")
    @Volatile private var verified = false
    private fun sha(f: File): String { val md = java.security.MessageDigest.getInstance("SHA-256"); f.inputStream().use { i -> val b = ByteArray(65536); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }; return md.digest().joinToString("") { "%02x".format(it) } }

    /** Puts the bundled models in the app's private folder. A file is used only when its SHA-256 matches the pinned value: a missing, cut or damaged copy (for example after a crash) is replaced from the app's own assets, through a temp file that is checked before it is renamed. Returns the folder that holds "tessdata", or null. */
    fun prepare(ctx: Context): File? {
        return try {
            val root = File(ctx.filesDir, "ocr"); val dir = File(root, "tessdata"); dir.mkdirs()
            for ((name, want) in models) {
                val dst = File(dir, name)
                if (verified && dst.exists()) continue
                if (dst.exists() && sha(dst) == want) continue
                val tmp = File(dir, "$name.tmp"); tmp.delete()
                ctx.assets.open("tessdata/$name").use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                if (sha(tmp) != want) { tmp.delete(); return null }
                dst.delete(); if (!tmp.renameTo(dst)) { tmp.delete(); return null }
            }
            verified = true
            root
        } catch (e: Exception) { null }
    }

    fun run(ctx: Context, bmp: Bitmap): Out {
        if (!busy.compareAndSet(false, true)) return Out.Failed("busy")
        cancelled.set(false)
        try {
            val root = prepare(ctx) ?: return Out.Failed("models")
            val t = com.googlecode.tesseract.android.TessBaseAPI()
            api = t
            try {
                if (!t.init(root.absolutePath, OcrText.LANGS, com.googlecode.tesseract.android.TessBaseAPI.OEM_LSTM_ONLY)) return Out.Failed("init")
                t.setPageSegMode(com.googlecode.tesseract.android.TessBaseAPI.PageSegMode.PSM_AUTO)
                t.setImage(bmp)
                val text = t.getUTF8Text()
                val conf = t.meanConfidence()
                return if (cancelled.get()) Out.Cancelled else Out.Done(text, conf)
            } finally { api = null; try { t.recycle() } catch (_: Throwable) { } }
        } catch (e: Throwable) { return if (cancelled.get()) Out.Cancelled else Out.Failed("engine") }
        finally { cancelled.set(false); busy.set(false) }
    }
    private val cancelled = AtomicBoolean(false)
    /** Asks a running recognition to stop; the result is then dropped. */
    fun cancel() { if (!busy.get()) return; cancelled.set(true); try { api?.stop() } catch (_: Throwable) { } }
}
