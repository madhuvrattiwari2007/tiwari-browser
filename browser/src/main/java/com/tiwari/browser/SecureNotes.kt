package com.tiwari.browser

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Notes over the secure Port: list / put / delete through the same Notes store the phone screen uses. Replies hold note text and go only back over the Port. */
object SecureNotes {
    fun handle(c: Context, m: BridgeGate.Msg.Ok): JSONObject {
        if (m.kind != "notes") return JSONObject().put("c", "err")
        var err: String? = null
        when (m.op) {
            "put" -> {
                val id = if (m.body.has("id")) m.body.optLong("id", -1L).takeIf { it >= 0 } else null
                val r = Notes.put(Notes.load(c).notes, id, m.body.optString("text", ""), System.currentTimeMillis())
                if (r is Notes.Put.Ok) { if (!Notes.save(c, r.notes)) err = "save" } else err = when (r) { Notes.Put.Blank -> "blank"; Notes.Put.Full -> "full"; else -> "long" }
            }
            "del" -> { val id = m.body.optLong("id", -1L); val l = Notes.load(c).notes; if (id >= 0 && l.any { it.id == id }) { if (!Notes.save(c, Notes.remove(l, id))) err = "save" } else err = "none" }
            "ready", "list" -> {}
            else -> err = "op"
        }
        val a = JSONArray(); Notes.sorted(Notes.load(c).notes).forEach { a.put(JSONObject().put("id", it.id).put("text", it.text).put("ts", it.ts)) }
        return JSONObject().put("c", "notes").put("items", a).apply { if (err != null) put("err", err) }
    }
}
