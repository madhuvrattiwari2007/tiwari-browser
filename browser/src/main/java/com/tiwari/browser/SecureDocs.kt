package com.tiwari.browser

import android.content.Context
import org.json.JSONObject

/** Private internal pages over the secure Port: the page asks for its document and sends control taps; the same builders and the same action map as the in-tab pages answer. Text goes back only over the Port. */
object SecureDocs {
    private val pageIdx = HashMap<String, Int>()
    private val PAGES: Map<String, InternalPages.Page> by lazy { InternalPages.Page.values().filter { InternalDocs.secureServes(it) }.associateBy { InternalDocs.nameOf(it) } }
    fun handle(c: Context, m: BridgeGate.Msg.Ok): JSONObject {
        val pg = PAGES[m.body.optString("p")] ?: return JSONObject().put("c", "err")
        when (m.op) {
            "ready" -> {}
            "leave" -> { InternalDocs.wipeSecure(); pageIdx.clear(); return JSONObject().put("c", "left") }
            "act" -> {
                val k = m.body.optString("q"); val v = m.body.optString("v")
                if (k == PortPaging.PREV || k == PortPaging.NEXT) { val n = m.body.optString("p"); pageIdx[n] = ((pageIdx[n] ?: 0) + (if (k == PortPaging.NEXT) 1 else -1)).coerceAtLeast(0) }
                else {
                    if (k.length > 100 || v.length > (if (k.startsWith("note.")) 20_100 else 800)) return JSONObject().put("c", "err")
                    if (!InternalDocs.actSecure(c, pg, k, v)) return JSONObject().put("c", "err")
                }
            }
            else -> return JSONObject().put("c", "err")
        }
        val d = InternalDocs.buildSecure(c, pg, InternalDocs.addrOf(pg)) ?: return JSONObject().put("c", "err")
        val name = m.body.optString("p"); val paged = PortPaging.apply(d, pageIdx[name] ?: 0); pageIdx[name] = paged.page
        return JSONObject().put("c", "doc").put("doc", InternalDoc.json(paged.doc))
    }
}
