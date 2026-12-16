package com.example.aioffline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebLookupTest {
    private val sample = """{"query":{"pages":[
        {"title":"Paris","index":2,"fullurl":"https://vi.wikipedia.org/wiki/Paris","extract":"Paris là thủ đô\n của Pháp."},
        {"title":"Pháp","index":1,"fullurl":"https://vi.wikipedia.org/wiki/Ph%C3%A1p","extract":"Pháp là một quốc gia."},
        {"title":"Trống","index":3,"fullurl":"u","extract":""}]}}"""

    @Test fun parsesInSearchOrderAndSkipsEmpty() {
        val r = WebLookup.parse(sample)
        assertEquals(listOf("Pháp", "Paris"), r.map { it.title })
        assertEquals("Paris là thủ đô của Pháp.", r[1].extract)
        assertEquals(emptyList<WebResult>(), WebLookup.parse("{}"))
    }

    @Test fun promptFitsGatewayLimitAndKeepsQuestion() {
        val big = List(3) { WebResult("T$it", "x".repeat(1500), "u$it") }
        val p = WebLookup.buildPrompt("Thủ đô của Pháp?", big)
        assertTrue(p.length <= WebLookup.CONTEXT_LIMIT)
        assertTrue(p.endsWith("Câu hỏi: Thủ đô của Pháp?"))
        assertTrue(p.contains("[1] T0"))
    }

    @Test fun sourcesAreMarkdownLinks() {
        assertEquals("\n\nNguồn: [Paris](https://vi.wikipedia.org/wiki/Paris)",
            WebLookup.sources(listOf(WebResult("Paris", "e", "https://vi.wikipedia.org/wiki/Paris"))))
        assertTrue(WebLookup.searchUrl("https://vi.wikipedia.org", "thủ đô Pháp").contains("gsrsearch=th%E1%BB%A7+%C4%91%C3%B4+Ph%C3%A1p"))
    }

    @Test fun webPromptReplacesQuestionButMemoryStillUsesRawQuestion() {
        val memory = object : AnswerMemory {
            val m = HashMap<String, String>()
            override fun get(key: String) = m[key]
            override fun put(key: String, answer: String): Boolean { m[key] = answer; return true }
            override fun remove(key: String): Boolean { m.remove(key); return true }
        }
        var sent: List<Turn> = emptyList()
        val gw = object : ModelGateway {
            override fun chat(source: String, turns: List<Turn>) = ModelResult("ok")
            override fun chatStreaming(turns: List<Turn>, onPartial: (String) -> Unit): ModelResult { sent = turns; return ModelResult("ok") }
        }
        val h = HybridAssistant(OfflineEngine(memory), gw)
        val history = (1..8).map { Turn(if (it % 2 == 1) "user" else "assistant", "h$it") }
        h.reply("Hỏi", history, AssistantMode.OFFLINE, webPrompt = "WEB+Hỏi")
        assertEquals("WEB+Hỏi", sent.last().text)
        assertEquals(3, sent.size)
        assertEquals("Bộ nhớ", h.reply("Tôi tên An", emptyList(), AssistantMode.OFFLINE, webPrompt = "WEB").source)
    }
}
