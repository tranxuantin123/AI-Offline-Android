package com.example.aioffline

import java.util.Locale

interface AnswerMemory {
    fun get(key: String): String?
    fun put(key: String, answer: String): Boolean
}

class OfflineEngine(private val memory: AnswerMemory) {
    companion object {
        const val UNKNOWN = "Mình chưa biết câu trả lời. Bạn có thể dùng nút Dạy AI để lưu câu trả lời ngay trên điện thoại."
        private val spaces = Regex("\\s+")
        fun normalize(input: String): String =
            input.trim().lowercase(Locale.ROOT).replace(spaces, " ")
    }

    private val builtIn = mapOf(
        "xin chào" to "Xin chào! Mình là trợ lý ngoại tuyến của bạn.",
        "chào" to "Xin chào! Mình có thể học câu trả lời do bạn cung cấp.",
        "bạn là ai" to "Mình là AI Ngoại Tuyến, bản nền tảng hỏi đáp lưu trên thiết bị.",
        "bạn có dùng internet không" to "Không. Tính năng hỏi đáp này hoạt động hoàn toàn trên thiết bị.",
        "cách dạy ai" to "Chọn Dạy AI, nhập câu hỏi và câu trả lời rồi lưu. Lần sau mình sẽ nhớ.",
        "cảm ơn" to "Rất vui được giúp bạn!"
    )

    fun answer(question: String): String {
        val key = normalize(question)
        return memory.get(key) ?: builtIn[key] ?: UNKNOWN
    }

    fun teach(question: String, answer: String): Boolean {
        val key = normalize(question)
        val value = answer.trim()
        if (key.isBlank() || key.length > 200 || value.isBlank() || value.length > 1000) return false
        return memory.put(key, value)
    }
}
