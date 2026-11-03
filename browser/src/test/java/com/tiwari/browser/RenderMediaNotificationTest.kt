package com.tiwari.browser

import android.app.Notification
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.session.MediaSession
import android.view.View
import android.widget.FrameLayout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** FIXTURE: the framework's standard media-notification RemoteViews (compact and big), built offline in Robolectric. Not the phone's systemui, OEM skin or lock screen. */
object RenderMediaNotification {
    fun go(tag: String) {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        val tok = MediaSession(c, "t").sessionToken
        File("/tmp/shots").mkdirs()
        for ((n, playing) in listOf("playing" to true, "paused" to false)) {
            val b = Notification.Builder(c, MediaService.CH).setSmallIcon(android.R.drawable.ic_media_play)
            val note = MediaService.build(c, "Sample song title that is quite long to check wrapping", playing, tok, 7L)
            val bld = Notification.Builder.recoverBuilder(c, note)
            for ((kind, m) in listOf("compact" to "createContentView", "big" to "createBigContentView")) {
                val rv = try { Notification.Builder::class.java.getDeclaredMethod(m).apply { isAccessible = true }.invoke(bld) as android.widget.RemoteViews? } catch (e: Exception) { null } ?: continue
                val host = FrameLayout(c); val v = rv.apply(c, host)
                val w = c.resources.displayMetrics.widthPixels
                v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); v.layout(0, 0, w, v.measuredHeight)
                val bmp = Bitmap.createBitmap(w, v.measuredHeight.coerceAtLeast(1), Bitmap.Config.ARGB_8888); bmp.eraseColor(0xFFEFEFEF.toInt()); v.draw(Canvas(bmp))
                File("/tmp/shots/medianote_${tag}_${n}_$kind.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }
}
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "en-rIN-w360dp-h800dp-xxhdpi") class RenderMediaNoteEn { @Test fun go() = RenderMediaNotification.go("en") }
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [34], qualifiers = "ta-rIN-w360dp-h800dp-xxhdpi") class RenderMediaNoteTa { @Test fun go() = RenderMediaNotification.go("ta") }
