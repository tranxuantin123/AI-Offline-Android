package com.example.aioffline

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal data class WebResult(val title: String, val extract: String, val url: String)

/**
 * Free, key-less web lookup via Wikipedia (Vietnamese first, English fallback).
 * Only the user's question is sent, to wikipedia.org over HTTPS.
 */
internal class WebLookup(private val hosts: List<String> = listOf("https://vi.wikipedia.org", "https://en.wikipedia.org")) {
    companion object {
        private const val USER_AGENT = "AI-Offline-Android/1.3 (personal assistant app)"
        const val CONTEXT_LIMIT = 1900

        fun searchUrl(host: String, query: String): String =
            "$host/w/api.php?action=query&format=json&formatversion=2&utf8=1&redirects=1" +
                "&generator=search&gsrlimit=3&gsrsearch=" + URLEncoder.encode(query.take(200), "UTF-8") +
                "&prop=extracts|info&inprop=url&exintro=1&explaintext=1&exchars=700"

        fun parse(json: String): List<WebResult> {
            val pages = JSONObject(json).optJSONObject("query")?.optJSONArray("pages") ?: return emptyList()
            return (0 until pages.length()).mapNotNull { i ->
                val p = pages.optJSONObject(i) ?: return@mapNotNull null
                val extract = p.optString("extract").replace(Regex("\\s+"), " ").trim()
                if (extract.isEmpty()) null
                else p.optInt("index", i) to WebResult(p.optString("title"), extract, p.optString("fullurl"))
            }.sortedBy { it.first }.map { it.second }
        }

        /** Question plus sources, kept under the gateway's 2000-character message limit. */
        fun buildPrompt(question: String, results: List<WebResult>): String {
            val header = "Thông tin tra cứu từ Wikipedia (có thể chưa đầy đủ):\n"
            val footer = "\n\nDựa vào thông tin trên, trả lời ngắn gọn bằng tiếng Việt. Nếu không đủ thông tin thì nói rõ.\nCâu hỏi: " + question.take(400)
            val budget = CONTEXT_LIMIT - header.length - footer.length
            val body = StringBuilder()
            results.forEachIndexed { n, r ->
                val entry = "[${n + 1}] ${r.title}: ${r.extract}\n"
                val room = budget - body.length
                if (room > 80) body.append(if (entry.length <= room) entry else entry.take(room - 1) + "…")
            }
            return header + body.toString().trimEnd() + footer
        }

        fun sources(results: List<WebResult>): String =
            "\n\nNguồn: " + results.joinToString(" · ") { "[${it.title.replace("]", "")}](${it.url})" }

        /** Answer shown when no model is available: the top extract itself. */
        fun fallbackAnswer(results: List<WebResult>): String =
            "Theo Wikipedia, **${results.first().title}**: ${results.first().extract.take(600)}"
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000; c.readTimeout = 15_000
            c.setRequestProperty("User-Agent", USER_AGENT)
            c.setRequestProperty("Accept", "application/json")
            check(c.responseCode == 200) { "HTTP ${c.responseCode}" }
            return c.inputStream.use { String(it.readBytes().let { b -> if (b.size > 500_000) b.copyOf(500_000) else b }, Charsets.UTF_8) }
        } finally { c.disconnect() }
    }

    /** Results or an empty list; never throws. */
    fun search(query: String): List<WebResult> {
        for (host in hosts) {
            val found = runCatching { parse(get(searchUrl(host, query))) }.getOrDefault(emptyList())
            if (found.isNotEmpty()) return found
        }
        return emptyList()
    }
}
