package com.tiwari.viewer

import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.tiwari.core.Cloud
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread

/** Owner-only viewer. Shows history only from TIWARI browser users who switched sharing on. */
class MainActivity : AppCompatActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Cloud.apiKey = BuildConfig.API_KEY
        Cloud.useEmulator(BuildConfig.EMU_HOST)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 24, 24, 24) }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { v, i ->
            val b = i.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            v.setPadding(24 + b.left, 24 + b.top, 24 + b.right, 24 + b.bottom); androidx.core.view.WindowInsetsCompat.CONSUMED }
        val status = TextView(this).apply { setTextColor(0xFFC62828.toInt()); textSize = 14f; visibility = android.view.View.GONE }
        val email = EditText(this).apply { hint = "Owner email"; inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS }
        val pass = EditText(this).apply { hint = "Password"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        val go = Button(this).apply { text = "Sign in and load" }
        val list = ListView(this)
        root.addView(email); root.addView(pass); root.addView(go); root.addView(status)
        root.addView(list, ViewGroup.LayoutParams(-1, -1))
        setContentView(root)
        val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
        fun say(t: String?) = runOnUiThread { status.text = t ?: ""; status.visibility = if (t == null) android.view.View.GONE else android.view.View.VISIBLE }
        // plain-language reason only; the raw server text (which could echo input) is never shown or logged
        fun reason(e: Exception): String {
            val m = e.message ?: ""
            return when {
                "INVALID_LOGIN_CREDENTIALS" in m || "INVALID_PASSWORD" in m || "EMAIL_NOT_FOUND" in m -> "Wrong email or password."
                "OPERATION_NOT_ALLOWED" in m -> "Email and password sign-in is not enabled for this project."
                "TOO_MANY_ATTEMPTS" in m -> "Too many attempts. Wait a while and try again."
                "API key" in m || "API_KEY" in m -> "The app's project key was rejected."
                "HTTP 403" in m || "PERMISSION_DENIED" in m -> "Signed in, but this account is not allowed to read the history."
                e is java.io.IOException -> "No internet connection."
                m.startsWith("HTTP ") -> m.take(8) + " from the server. Code: " + (Regex("\"message\"\\s*:\\s*\"([A-Z_]+)").find(m)?.groupValues?.get(1) ?: "unknown")
                else -> "Something went wrong."
            }
        }
        go.setOnClickListener {
            say("Signing in...")
            thread {
                try {
                    val s = Cloud.signInEmail(email.text.toString().trim(), pass.text.toString())
                    val rows = Cloud.listAll(s).map { "${fmt.format(Date(it.ts))}  ${if (it.name.isBlank()) "Unnamed" else it.name} [${it.uid.take(5)}]\n${it.url}" }
                    say(null)
                    runOnUiThread {
                        list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, rows.ifEmpty { listOf("No one has shared history yet.") })
                    }
                } catch (e: Exception) {
                    say(reason(e))
                }
            }
        }
    }
}
