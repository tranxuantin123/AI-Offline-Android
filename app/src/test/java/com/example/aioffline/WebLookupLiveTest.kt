package com.example.aioffline

import org.junit.Assume.assumeTrue
import org.junit.Assert.assertTrue
import org.junit.Test

/** Real request to Wikipedia; runs only with LIVE_WEB=1. */
class WebLookupLiveTest {
    @Test fun findsVietnameseArticle() {
        assumeTrue(System.getenv("LIVE_WEB") == "1")
        val r = WebLookup().search("thủ đô của Việt Nam")
        println("LIVE_RESULTS=" + r.joinToString(" | ") { it.title + " <" + it.url + "> " + it.extract.take(60) })
        assertTrue(r.isNotEmpty())
        println("LIVE_PROMPT_LEN=" + WebLookup.buildPrompt("Thủ đô của Việt Nam là gì?", r).length)
    }
}
