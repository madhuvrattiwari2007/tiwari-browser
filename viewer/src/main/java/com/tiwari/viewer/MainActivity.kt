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
        val email = EditText(this).apply { hint = "Owner email"; inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS }
        val pass = EditText(this).apply { hint = "Password"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        val go = Button(this).apply { text = "Sign in and load" }
        val list = ListView(this)
        root.addView(email); root.addView(pass); root.addView(go)
        root.addView(list, ViewGroup.LayoutParams(-1, -1))
        setContentView(root)
        val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
        go.setOnClickListener {
            thread {
                try {
                    val s = Cloud.signInEmail(email.text.toString().trim(), pass.text.toString())
                    val rows = Cloud.listAll(s).map { "${fmt.format(Date(it.ts))}  [${it.uid.take(5)}]\n${it.url}" }
                    runOnUiThread {
                        list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, rows.ifEmpty { listOf("No one has shared history yet.") })
                    }
                } catch (e: Exception) {
                    runOnUiThread { Toast.makeText(this, "Failed: ${e.message?.take(100)}", Toast.LENGTH_LONG).show() }
                }
            }
        }
    }
}
