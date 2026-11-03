package com.tiwari.browser

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** "Define": the English Wiktionary entry for a selected word. Only runs after an explicit confirm that names the exact word and the site. The answer is plain text; nothing from it is run, opened or stored. */
object Dictionary {
    const val HOST = "en.wiktionary.org"
    const val MAX_WORD = 60
    const val MAX_BYTES = 512 * 1024
    /** Identifies the app to the provider. It deliberately holds no personal contact; the provider's contact-in-agent request is an open item. */
    /** Off until the provider's contact requirement is settled: with this false the Define action is never offered and nothing is ever requested. */
    @Volatile var live = false
    const val UA = "TIWARI-Browser (Android; dictionary lookup on tap)"
    const val LICENSE = "Wiktionary, CC BY-SA 4.0"

    sealed class Plan { data class Word(val word: String) : Plan(); object Hidden : Plan(); object NotAWord : Plan() }
    /** Letters, marks, digits-free words with an inner apostrophe, hyphen or full stop, up to three words. Anything else (numbers, symbols, links, long passages) is not offered as a lookup. */
    fun plan(text: String?, flags: Int): Plan {
        if (flags and (org.mozilla.geckoview.GeckoSession.SelectionActionDelegate.FLAG_IS_PASSWORD or org.mozilla.geckoview.GeckoSession.SelectionActionDelegate.FLAG_IS_EDITABLE or org.mozilla.geckoview.GeckoSession.SelectionActionDelegate.FLAG_IS_COLLAPSED) != 0) return Plan.Hidden
        val t = text?.map { if (it.isWhitespace() || it.isISOControl()) ' ' else it }?.joinToString("")?.replace(Regex(" {2,}"), " ")?.trim() ?: return Plan.Hidden
        if (t.isEmpty()) return Plan.Hidden
        if (t.length > MAX_WORD || !Regex("[\\p{L}\\p{M}]+(?:['\\u2019.-][\\p{L}\\p{M}]+)*(?: [\\p{L}\\p{M}]+(?:['\\u2019.-][\\p{L}\\p{M}]+)*){0,2}").matches(t)) return Plan.NotAWord
        return Plan.Word(t.replace('\u2019', '\''))
    }

    data class Def(val text: String, val examples: List<String>)
    data class Entry(val pos: String, val defs: List<Def>)
    sealed class Result { data class Found(val entries: List<Entry>) : Result(); object NotFound : Result(); object Bad : Result(); object Offline : Result(); object Busy : Result() }

    private fun clean(s: String?, n: Int): String {
        var t = (s ?: "").replace(Regex("<[^>]*>"), "")
        t = t.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&#160;", " ").replace("&nbsp;", " ")
        t = t.map { if (it.isISOControl()) ' ' else it }.joinToString("").replace(Regex(" {2,}"), " ").trim()
        return if (t.length > n) t.take(n - 1) + "\u2026" else t
    }

    /** Reads the provider's JSON: only the English-language entries, bounded counts and lengths, HTML reduced to text. */
    fun parse(json: String): Result = try {
        val root = org.json.JSONObject(json); val arr = root.optJSONArray("en") ?: return Result.NotFound
        val out = ArrayList<Entry>()
        for (i in 0 until minOf(arr.length(), 8)) {
            val e = arr.optJSONObject(i) ?: continue
            val defs = ArrayList<Def>(); val da = e.optJSONArray("definitions")
            if (da != null) for (j in 0 until minOf(da.length(), 6)) {
                val d = da.optJSONObject(j) ?: continue; val txt = clean(d.optString("definition", ""), 400); if (txt.isEmpty()) continue
                defs.add(Def(txt, emptyList()))
            }
            if (defs.isNotEmpty()) out.add(Entry(clean(e.optString("partOfSpeech", ""), 40), defs))
        }
        if (out.isEmpty()) Result.NotFound else Result.Found(out)
    } catch (e: Exception) { Result.Bad }

    fun apiUrl(word: String) = "https://$HOST/api/rest_v1/page/definition/" + URLEncoder.encode(word, "UTF-8").replace("+", "%20")
    /** The entry page, shown as the source and opened only on a tap. */
    fun entryUrl(word: String) = "https://$HOST/wiki/" + URLEncoder.encode(word.replace(' ', '_'), "UTF-8").replace("+", "%20")

    /** One answer from the network: status and at most [MAX_BYTES] of body; null body when it is bigger. */
    class Reply(val code: Int, val body: String?)
    /** The real request: https only, this host only (a redirect to anything else is refused), no cookies, short time limits, size cap. */
    fun httpGet(url: String, hops: Int = 2): Reply {
        val u = URL(url); require(u.protocol == "https" && u.host == HOST)
        val c = u.openConnection() as HttpURLConnection
        try {
            c.instanceFollowRedirects = false; c.connectTimeout = 6000; c.readTimeout = 8000; c.useCaches = false
            c.setRequestProperty("User-Agent", UA); c.setRequestProperty("Accept", "application/json")
            val code = c.responseCode
            if (code in 301..308) {
                val loc = c.getHeaderField("Location")?.let { URL(u, it).toString() }
                if (hops <= 0 || loc == null || !loc.startsWith("https://$HOST/")) return Reply(code, null)
                return httpGet(loc, hops - 1)
            }
            if (code != 200) return Reply(code, null)   // 429 / 503: no retry, no automatic repeat
            return Reply(code, readBounded(c.inputStream))
        } finally { c.disconnect() }
    }
    fun readBounded(i: InputStream): String? {
        val out = ByteArrayOutputStream(); val b = ByteArray(8192); var n: Int
        i.use { while (it.read(b).also { n = it } >= 0) { out.write(b, 0, n); if (out.size() > MAX_BYTES) return null } }
        return out.toString("UTF-8")
    }

    /** Looks the word up. [get] is the network call (replaced in tests). A not-found word is tried once more in lower case when it had capitals. */
    fun lookup(word: String, get: (String) -> Reply = { httpGet(it) }): Result {
        fun one(w: String): Result = try {
            val r = get(apiUrl(w))
            when { r.code == 404 -> Result.NotFound; r.code == 429 || r.code == 503 -> Result.Busy; r.code != 200 || r.body == null -> Result.Bad; else -> parse(r.body) }
        } catch (e: java.io.IOException) { Result.Offline } catch (e: Exception) { Result.Bad }
        val first = one(word)
        return if (first is Result.NotFound && word != word.lowercase()) one(word.lowercase()) else first
    }
}
