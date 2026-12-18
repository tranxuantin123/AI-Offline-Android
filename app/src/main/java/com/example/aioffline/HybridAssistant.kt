package com.example.aioffline

internal enum class AssistantMode { OFFLINE, GPT, AUTO_GPT }
internal data class Turn(val role: String, val text: String)
internal data class ModelResult(val text: String? = null, val error: String = "Mô hình chưa sẵn sàng.")
internal interface ModelGateway {
    val localSource: String get() = "AI ngoại tuyến"
    fun chat(source: String, turns: List<Turn>): ModelResult
    fun chatStreaming(turns: List<Turn>, onPartial: (String) -> Unit): ModelResult = chat("local", turns)
}
internal data class AssistantReply(val text: String, val source: String)

/** Local memory always precedes model inference. Cloud is never used in the default mode. */
internal class HybridAssistant(private val engine: OfflineEngine, private val gateway: ModelGateway) {
    /**
     * [webPrompt]: question already combined with web lookup results (replaces the question sent to models).
     * [notes] (A05.46): what the AI learnt that fits the question (LessonBook), put before it; the history stays as it is.
     */
    fun reply(question: String, localHistory: List<Turn>, mode: AssistantMode, onPartial: (String) -> Unit = {}, webPrompt: String? = null,
              notes: String? = null): AssistantReply {
        engine.handleMemory(question)?.let { return AssistantReply(it, "Bộ nhớ") }
        val ask = (webPrompt ?: question).take(2000)
        val head = notes?.trim()?.takeIf { it.isNotEmpty() && ask.length < 1700 }?.let { it.take(1960 - ask.length) + "\n\n" } ?: ""
        val current = Turn("user", head + ask)
        val localTurns = localHistory.filter { it.role == "user" || it.role == "assistant" }
            .takeLast(if (webPrompt != null) 2 else 6).map { it.copy(text = it.text.take(1200)) } + current
        val local = if (mode != AssistantMode.GPT) gateway.chatStreaming(localTurns, onPartial) else null
        local?.text?.takeIf { it.isNotBlank() }?.let { return AssistantReply(it, gateway.localSource) }
        val gpt = if (mode != AssistantMode.OFFLINE) gateway.chat("gpt", listOf(current)) else null
        gpt?.text?.takeIf { it.isNotBlank() }?.let { return AssistantReply(it, "GPT trực tuyến") }
        val known = engine.answer(question)
        if (known != OfflineEngine.UNKNOWN) return AssistantReply(known, "Bộ nhớ")
        val error = gpt?.error ?: local?.error ?: "Chưa kết nối mô hình."
        return AssistantReply("$error\nMình vẫn có thể tự ghi nhớ thông tin trên thiết bị. Không bịa câu trả lời.", "Cục bộ")
    }
}

