package com.example.aioffline

import java.util.Locale

interface AnswerMemory {
    fun get(key: String): String?
    fun put(key: String, answer: String): Boolean
    fun remove(key: String): Boolean
}

class OfflineEngine(private val memory: AnswerMemory) {
    companion object {
        const val UNKNOWN = "Mình chưa hiểu câu này hoặc chưa có kiến thức để trả lời. Bạn có thể cho mình biết thông tin về bạn ngay trong cuộc trò chuyện."
        private val spaces = Regex("\\s+")
        fun normalize(input: String): String =
            input.trim().lowercase(Locale.ROOT).replace(spaces, " ")
    }

    private val conversationMemory = ConversationMemory(memory)

    private val builtIn = mapOf(
        "xin chào" to "Xin chào! Mình là trợ lý ngoại tuyến của bạn.",
        "chào" to "Xin chào! Mình có thể học câu trả lời do bạn cung cấp.",
        "bạn là ai" to "Mình là A XT AI, trợ lý chạy trên điện thoại (ngoại tuyến với Qwen, trực tuyến với GPT khi bạn bật).",
        "bạn có dùng internet không" to "Không. Tính năng hỏi đáp này hoạt động hoàn toàn trên thiết bị.",
        "cách dạy ai" to "Hãy nói thông tin của bạn, ví dụ: Tôi tên An. Mình tự lưu trên thiết bị. Bạn cũng có thể hỏi: Bạn nhớ gì về tôi?",
        "cảm ơn" to "Rất vui được giúp bạn!"
    )

    fun answer(question: String): String {
        val key = normalize(question)
        if (key.startsWith(ConversationMemory.PREFIX)) return UNKNOWN
        return memory.get(key) ?: builtIn[key] ?: UNKNOWN
    }

    fun handleMemory(message: String): String? = conversationMemory.respond(message)

    fun respond(message: String): String = handleMemory(message) ?: answer(message)

    fun teach(question: String, answer: String): Boolean {
        val key = normalize(question)
        val value = answer.trim()
        if (key.isBlank() || key.startsWith(ConversationMemory.PREFIX) || key.length > 200 || value.isBlank() || value.length > 1000) return false
        return memory.put(key, value)
    }
}
