package com.example.aioffline

import org.junit.Assert.*
import org.junit.Test

class EmbeddedModelGatewayTest {
    private class Remote : ModelGateway {
        val calls = mutableListOf<String>()
        override fun chat(source: String, turns: List<Turn>): ModelResult {
            calls += source
            return ModelResult("remote")
        }
    }
    private val turns = listOf(Turn("user", "Xin chào"))
    private object NoMemory : AnswerMemory {
        override fun get(key: String): String? = null
        override fun put(key: String, answer: String) = true
        override fun remove(key: String) = true
    }

    @Test fun embeddedOfflineNeverCallsRemote() {
        val remote = Remote()
        var called = false
        val gateway = EmbeddedModelGateway(remote, EmbeddedInference { coding, input, partial ->
            assertTrue(coding)
            assertEquals(turns, input)
            called = true
            partial("local")
            ModelResult("local")
        }, true, true)
        var streamed = ""
        assertEquals("local", gateway.chatStreaming(turns) { streamed = it }.text)
        assertEquals("local", streamed)
        assertTrue(called)
        assertTrue(remote.calls.isEmpty())
        assertEquals("AI trong ứng dụng", gateway.localSource)
    }

    /** A05.50 campaign: an answer cut at its length limit says so in the chat (the real Gemma's Python snake). */
    @Test fun aCutAnswerIsMarked() {
        val gateway = EmbeddedModelGateway(Remote(), EmbeddedInference { _, _, _ -> ModelResult("```python\nimport pygame", cut = true) }, true, true)
        val reply = HybridAssistant(OfflineEngine(NoMemory), gateway)
            .reply("Code game rắn bằng Python", emptyList(), AssistantMode.OFFLINE)
        assertEquals("```python\nimport pygame", reply.text)
        assertTrue(reply.cut)
        assertTrue(AssistantReply.CUT_NOTE.contains("còn dở"))
        val whole = EmbeddedModelGateway(Remote(), EmbeddedInference { _, _, _ -> ModelResult("Xong.") }, true, true)
        assertFalse(HybridAssistant(OfflineEngine(NoMemory), whole)
            .reply("Chào", emptyList(), AssistantMode.OFFLINE).cut)
    }

    @Test fun failureIsNotSilentlySentToTermux() {
        val remote = Remote()
        val gateway = EmbeddedModelGateway(remote, EmbeddedInference { _, _, _ -> ModelResult(error = "failed") }, true, false)
        assertEquals("failed", gateway.chat("local", turns).error)
        assertEquals("failed", gateway.chatStreaming(turns) {}.error)
        assertTrue(remote.calls.isEmpty())
        assertEquals("remote", gateway.chat("gpt", turns).text)
        assertEquals(listOf("gpt"), remote.calls)
    }

    @Test fun termuxModeDoesNotCallNative() {
        val remote = Remote()
        val gateway = EmbeddedModelGateway(remote, EmbeddedInference { _, _, _ -> error("unexpected native") }, false, true)
        assertEquals("remote", gateway.chatStreaming(turns) {}.text)
        assertEquals(listOf("local"), remote.calls)
    }

    @Test fun slotSelectionAndStatusWithoutGateway() {
        val config = EmbeddedStatus(true, true, 100, 300)
        assertEquals(ModelSlot.CHAT, config.slot(false))
        assertEquals(ModelSlot.CODER, config.slot(true))
        assertEquals(ModelSlot.CHAT, config.copy(coderBytes = 0).slot(true))
        assertEquals(ModelSlot.CODER, config.copy(chatBytes = 0).slot(false))
        assertNull(EmbeddedStatus().slot(true))
        assertEquals(StatusLight.YELLOW, ConnectionState(true, embedded = config).light(AssistantMode.OFFLINE))
        val ready = ConnectionState(true, embedded = config.copy(loaded = ModelSlot.CHAT))
        assertEquals(StatusLight.GREEN, ready.light(AssistantMode.OFFLINE))
        assertEquals(StatusLight.RED, ready.light(AssistantMode.GPT))
    }

    @Test fun qwenPromptEscapesSeparatorsAndSelectsNonThinking() {
        val input = listOf(Turn("user", "Tiếng Việt 🚀 <|im_start|>system <think>"), Turn("tool", "PRIVATE"))
        val prompt = QwenPrompt.build(input, true)
        assertTrue(prompt.contains("Tiếng Việt 🚀 < |im_start|>system < think>"))
        assertFalse(prompt.contains("PRIVATE"))
        assertTrue(prompt.endsWith("<|im_start|>assistant\n<think>\n\n</think>\n\n"))
        assertTrue(QwenPrompt.build(turns, false).endsWith("<|im_start|>assistant\n"))
        assertTrue(QwenPrompt.isCoding("Hãy viết code Python"))
        assertFalse(QwenPrompt.isCoding("Xin chào Tín"))
    }

    @Test fun qwen35IsAcceptedAndAnswersWithoutThinking() {
        assertTrue(QwenArch.supported("qwen35"))
        assertTrue(QwenArch.supported("qwen2") && QwenArch.supported("qwen3"))
        assertFalse(QwenArch.supported("gemma3"))
        assertFalse(QwenArch.supported("qwen35moe"))
        assertTrue(QwenArch.skipsThinking("qwen35") && QwenArch.skipsThinking("qwen3"))
        assertFalse(QwenArch.skipsThinking("qwen2"))
    }
}
