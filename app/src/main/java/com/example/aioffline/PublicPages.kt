package com.example.aioffline

import java.net.URI
import java.net.URLEncoder
import org.json.JSONObject
import org.jsoup.Jsoup

/** Explicit "Đọc web URL [URL]". Accept public reference pages, never query parameters,
 * credentials, encoded paths, ports, redirects or links suggested by the model. */
internal object PublicPages {
    val sources = linkedMapOf(
        "docs.python.org" to "/3/", "developer.android.com" to "/", "kotlinlang.org" to "/docs/",
        "nodejs.org" to "/api/", "developer.mozilla.org" to "/", "docs.github.com" to "/",
        "www.sqlite.org" to "/", "go.dev" to "/doc/", "doc.rust-lang.org" to "/book/"
    )
    fun valid(address: String): Boolean {
        if (address.length !in 12..240) return false
        val uri = runCatching { URI(address) }.getOrNull() ?: return false
        val prefix = sources[uri.host] ?: return false
        if (uri.scheme != "https" || uri.rawAuthority != uri.host || uri.rawQuery != null || uri.rawFragment != null) return false
        val path = uri.rawPath
        return path.startsWith(prefix) && path.matches(Regex("/[a-zA-Z0-9/._-]+")) &&
            path.split('/').none { it.startsWith('.') || it.length > 80 } && "//" !in path &&
            !Regex("(?i)token|password|secret|api_key|[a-f0-9]{24}").containsMatchIn(path)
    }
    fun request(text: String): Lookup.Pages? {
        val links = text.trim().split(Regex(" +")).drop(2)
        return if (links.size in 1..2 && links.all(::valid)) Lookup.Pages(links.distinct()) else null
    }
    fun parse(url: String, html: String): WebResult? {
        if (!valid(url)) return null
        val page = Jsoup.parse(html)
        val main = page.selectFirst("article, main, [role=main], .body, .content") ?: return null
        main.select("script,style,aside,nav,form,iframe,footer,template,[hidden]").remove()
        val text = main.select("p").map { it.text() }.filter { it.length >= 30 }.take(6).joinToString(" ").take(1100)
        if (text.isEmpty()) return null
        return WebResult(URI(url).host + " · " + url.trimEnd('/').substringAfterLast('/').take(36), text, url)
    }

    fun query(topic: String) = "https://www.wikidata.org/w/api.php?action=wbsearchentities&format=json&language=vi&uselang=vi&limit=3&search=" +
        URLEncoder.encode(topic, "UTF-8")

    fun data(json: String): WebResult? {
        val rows = JSONObject(json).optJSONArray("search") ?: return null
        for (i in 0 until minOf(3, rows.length())) {
            val row = rows.optJSONObject(i) ?: continue
            val id = row.optString("id")
            val desc = row.optString("description")
            val title = row.optString("label")
            if (id.matches(Regex("Q[0-9]{1,12}")) && desc.isNotBlank() && title.length in 1..60 &&
                title.none { it in "[]\r\n" }) return WebResult("Wikidata · $title", desc.take(500), "https://www.wikidata.org/wiki/$id")
        }
        return null
    }
}
