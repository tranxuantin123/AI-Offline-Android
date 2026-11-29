package com.example.aioffline

import org.junit.Assert.*
import org.junit.Test

class HybridAssistantTest {
    private class Memory : AnswerMemory {
        val map = mutableMapOf<String, String>()
        override fun get(key: String) = map[key]
        override fun put(key: String, answer: String): Boolean { map[key] = answer; return true }
        override fun remove(key: String): Boolean { map.remove(key); return true }
    }
    private class Fake(var local: String? = null, var gpt: String? = null) : ModelGateway {
        val calls = mutableListOf<Pair<String, List<Turn>>>()
        override fun chat(source: String, turns: List<Turn>): ModelResult {
            calls.add(source to turns)
            return ModelResult(if (source == "local") local else gpt)
        }
    }
    @Test fun defaultNeverUsesGpt() {
        val f = Fake(gpt = "GPT"); val h = HybridAssistant(OfflineEngine(Memory()), f)
        assertEquals("Cục bộ", h.reply("Câu lạ", emptyList(), AssistantMode.OFFLINE).source)
        assertEquals(listOf("local"), f.calls.map { it.first })
    }
    @Test fun localModelReceivesBoundedContext() {
        val f = Fake(local = "Phản hồi tự nhiên"); val h = HybridAssistant(OfflineEngine(Memory()), f)
        val r = h.reply("Câu hỏi", List(20) { Turn("user", "Trước") }, AssistantMode.OFFLINE)
        assertEquals("Phản hồi tự nhiên", r.text); assertEquals("AI ngoại tuyến", r.source)
        assertEquals(7, f.calls.single().second.size)
    }
    @Test fun memoryDoesNotLeaveAppInAnyMode() {
        val f = Fake(local = "AI", gpt = "GPT"); val h = HybridAssistant(OfflineEngine(Memory()), f)
        h.reply("Tôi tên An", emptyList(), AssistantMode.GPT)
        assertEquals("Bạn tên là An.", h.reply("Tôi tên gì?", emptyList(), AssistantMode.AUTO_GPT).text)
        assertTrue(f.calls.isEmpty())
    }
    @Test fun autoModeOnlyUploadsCurrentMessage() {
        val f = Fake(gpt = "GPT"); val h = HybridAssistant(OfflineEngine(Memory()), f)
        assertEquals("GPT trực tuyến", h.reply("Hỏi mới", listOf(Turn("user", "Dữ liệu riêng")), AssistantMode.AUTO_GPT).source)
        assertEquals(listOf("local", "gpt"), f.calls.map { it.first }); assertEquals(listOf(Turn("user", "Hỏi mới")), f.calls.last().second)
    }
    @Test fun localSuccessDoesNotCallCloud() {
        val f = Fake(local = "Local", gpt = "GPT"); val h = HybridAssistant(OfflineEngine(Memory()), f)
        assertEquals("Local", h.reply("Câu hỏi", emptyList(), AssistantMode.AUTO_GPT).text)
        assertEquals(listOf("local"), f.calls.map { it.first })
    }
    @Test fun offlineFallbackRetainsBasicAnswers() {
        val h = HybridAssistant(OfflineEngine(Memory()), Fake())
        assertEquals("Bộ nhớ", h.reply("xin chào", emptyList(), AssistantMode.OFFLINE).source)
    }
}
