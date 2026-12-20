package com.example.aioffline

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Real GitHub API. Runs only with LIVE_GITHUB=1: it spends the shared anonymous rate limit. */
class CommunityLiveTest {
    @Test fun readsPublicGamesFromGitHub() = runBlocking {
        assumeTrue(System.getenv("LIVE_GITHUB") == "1")
        for (request in listOf("Tìm kho GitHub game rắn săn mồi", "Phân tích mã nguồn mở pygame")) {
            val topic = CodeTopic.detect(request)
            assertTrue(request, topic != null && CodeTopic.asks(request))
            val report = CommunityResearch().lookup(topic!!) { true }!!
            println(report.describe() + "\n---")
            assumeFalse("GitHub refused this address", report.warning.contains("giới hạn"))
            assertTrue(report.warning, report.samples.isNotEmpty())
            assertTrue(report.describe(), report.samples.any { it.evidence.isNotEmpty() } && report.hint.isNotBlank())
        }
    }

    /** The commit, tree and file reads against the real API, on this project's own public repository (the one a cloud session may read). */
    @Test fun readsRealCommitTreeAndFiles() = runBlocking {
        assumeTrue(System.getenv("LIVE_GITHUB") == "1")
        val repo = "tranxuantin123/AI-Offline-Android"
        val found = """{"incomplete_results":false,"items":[{"full_name":"$repo","private":false,"archived":false,"fork":false}]}"""
        // main holds no Kotlin: read the newest commit of the working branch instead.
        val branch = "claude/ui-chatgpt-20261216"
        val report = CommunityResearch(read = { path, _ ->
            when {
                path.startsWith("/search/") -> found
                path.endsWith("/commits?per_page=1") -> api("$path&sha=$branch")
                else -> api(path)
            }
        })
            .lookup(CodeTopic.COMPOSE) { true }!!
        println(report.describe())
        assertEquals(report.describe(), "", report.warning)
        val sample = report.samples.single()
        assertTrue(report.describe(), sample.files in 1..2 && sample.evidence.isNotEmpty() && report.hint.isNotBlank())
        assertTrue(sample.evidence.all { it.url.matches(Regex("https://github\\.com/$repo/blob/[a-f0-9]{40}/[^#]+\\.kt#L${it.line}")) })
    }

    private fun api(path: String): String {
        val connection = URL("https://api.github.com$path").openConnection() as HttpURLConnection
        try {
            connection.setRequestProperty("User-Agent", "A-XT-AI")
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            if (connection.responseCode != 200) throw IOException("HTTP " + connection.responseCode + " " + path)
            return connection.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } finally { connection.disconnect() }
    }
}
