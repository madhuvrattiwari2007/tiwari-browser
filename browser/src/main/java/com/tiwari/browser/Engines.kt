package com.tiwari.browser

import java.net.URLEncoder

/** Search engines. A template holds %s where the (URL-encoded) search words go. The choice is stored on this phone only. */
object Engines {
    class Engine(val id: String, val name: String, val template: String)
    val list = listOf(
        Engine("google", "Google", "https://www.google.com/search?q=%s"),
        Engine("bing", "Bing", "https://www.bing.com/search?q=%s"),
        Engine("ddg", "DuckDuckGo", "https://duckduckgo.com/?q=%s"),
        Engine("brave", "Brave Search", "https://search.brave.com/search?q=%s"),
        Engine("yahoo", "Yahoo", "https://search.yahoo.com/search?p=%s"),
        Engine("ecosia", "Ecosia", "https://www.ecosia.org/search?q=%s"),
        Engine("startpage", "Startpage", "https://www.startpage.com/do/search?query=%s"),
        Engine("qwant", "Qwant", "https://www.qwant.com/?q=%s"),
        Engine("yandex", "Yandex", "https://yandex.com/search/?text=%s"),
        Engine("baidu", "Baidu", "https://www.baidu.com/s?wd=%s"))

    /** A custom template must be https, have a host, and contain %s exactly once. */
    fun validCustom(t: String): Boolean {
        val s = t.trim()
        if (s.length > 300 || !s.startsWith("https://")) return false
        if (s.split("%s").size != 2) return false
        val host = try { java.net.URI(s.replace("%s", "x")).host } catch (e: Exception) { null }
        return !host.isNullOrBlank() && host.contains(".")
    }

    fun template(engineId: String?, custom: String?): String =
        if (engineId == "custom" && custom != null && validCustom(custom)) custom.trim()
        else (list.firstOrNull { it.id == engineId } ?: list[0]).template

    fun url(engineId: String?, custom: String?, query: String): String =
        template(engineId, custom).replace("%s", URLEncoder.encode(query, "UTF-8"))

    fun label(engineId: String?, custom: String?): String =
        if (engineId == "custom" && custom != null && validCustom(custom)) L.f(R.string.sf_custom_engine, (try { java.net.URI(custom.trim().replace("%s", "x")).host } catch (e: Exception) { "?" }))
        else (list.firstOrNull { it.id == engineId } ?: list[0]).name
}
