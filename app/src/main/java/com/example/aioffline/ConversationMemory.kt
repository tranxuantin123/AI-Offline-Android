package com.example.aioffline

import java.text.Normalizer
import java.util.Locale

/** Narrow, deterministic recognition of explicit self-reported facts; never invents facts. */
internal class ConversationMemory(private val memory: AnswerMemory) {
    private data class Field(
        val key: String,
        val label: String,
        val declarations: List<String>,
        val questions: Set<String>,
        val forget: Set<String>,
        val answerPrefix: String
    )

    companion object {
        internal const val PREFIX = "__a02_profile_v1__:"
        private val combiningMarks = Regex("\\p{M}+")
        private val spaces = Regex("\\s+")
        private val nameValue = Regex("[\\p{L}\\p{M}]+(?:[ '\\-][\\p{L}\\p{M}]+)*")
        private val uncertain = Regex("(?:^| )(?:khong phai|khong biet|chua biet|hinh nhu|co phai|gia su|vi du|neu|hay la|ten gi|la gi|gi vay|gi nhi|gi the|o dau|bao nhieu|khong ro|co le)(?: |$)")
        private val sensitive = Regex("(?:^| )(?:mat khau|ma pin|ma otp|otp|token|cccd|so the|private key|khoa rieng|ma xac minh)(?: |$)")
        private fun folded(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(combiningMarks, "").lowercase(Locale.ROOT).replace('đ', 'd')
        private fun clean(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)
            .trim().replace(spaces, " ").trimEnd('.', '!', '?').trim()
        private val fields = listOf(
            Field("name", "tên", listOf("toi ten la", "ten toi la", "minh ten la", "ten minh la", "hay goi toi la", "toi ten", "minh ten"),
                setOf("toi ten gi", "toi ten la gi", "ten toi la gi", "ten toi gi", "minh ten gi", "minh ten la gi", "ten minh la gi", "ban co nho ten toi khong", "ban nho ten toi khong", "toi la ai", "ten toi la gi vay", "toi ten gi vay", "toi ten la gi vay", "ban co biet ten toi khong", "ban biet toi ten gi khong"),
                setOf("quen ten toi", "xoa ten toi", "quen ten minh"), "Bạn tên là "),
            Field("hometown", "quê quán", listOf("que cua toi la", "toi que o", "toi que la", "que toi la", "que toi o", "toi den tu", "minh que o", "toi que"),
                setOf("que toi o dau", "toi que o dau", "que toi la gi", "que cua toi o dau", "toi den tu dau", "ban co nho que toi khong"),
                setOf("quen que toi", "xoa que toi", "quen que quan cua toi"), "Bạn đến từ "),
            Field("residence", "nơi ở", listOf("toi dang song o", "noi toi song la", "noi o cua toi la", "toi song o", "minh song o"),
                setOf("toi song o dau", "toi dang song o dau", "noi toi song la gi", "noi o cua toi la gi", "ban nho toi song o dau khong"),
                setOf("quen noi o cua toi", "xoa noi o cua toi"), "Bạn sống ở "),
            Field("occupation", "nghề nghiệp", listOf("nghe nghiep cua toi la", "cong viec cua toi la", "nghe cua toi la", "toi lam nghe", "minh lam nghe"),
                setOf("toi lam nghe gi", "toi lam cong viec gi", "nghe cua toi la gi", "nghe nghiep cua toi la gi", "cong viec cua toi la gi"),
                setOf("quen nghe cua toi", "xoa nghe cua toi"), "Công việc của bạn là "),
            Field("preference", "sở thích gần nhất", listOf("so thich cua toi la", "so thich toi la", "toi thich", "minh thich"),
                setOf("toi thich gi", "minh thich gi", "so thich cua toi la gi", "ban co nho toi thich gi khong", "toi thich cai gi"),
                setOf("quen so thich cua toi", "xoa so thich cua toi"), "Gần nhất bạn nói bạn thích ")
        )
    }

    /** Return null for unknown input so the ordinary offline Q&A engine can respond. */
    fun respond(input: String): String? {
        val cleaned = clean(input)
        if (cleaned.isBlank() || input.length > 200) return null
        val key = folded(cleaned)
        if (key in setOf("ban nho gi ve toi", "ban biet gi ve toi", "xem bo nho", "ban da nho gi")) {
            val remembered = fields.mapNotNull { field ->
                memory.get(PREFIX + field.key)?.let { "${field.label}: $it" }
            }
            return if (remembered.isEmpty()) "Mình chưa ghi nhớ thông tin nào về bạn." else
                "Mình đang ghi nhớ trên thiết bị:\n" + remembered.joinToString("\n") { "• $it" }
        }
        if (key in setOf("quen tat ca thong tin ca nhan", "xoa thong tin ca nhan da nho", "quen thong tin da ghi nho")) {
            val results = fields.map { memory.remove(PREFIX + it.key) }
            return if (results.all { it }) "Mình đã quên thông tin cá nhân tự ghi nhớ." else "Chưa xóa được hết thông tin. Bạn có thể thử lại."
        }
        fields.firstOrNull { key in it.forget }?.let { field ->
            return if (memory.remove(PREFIX + field.key)) "Mình đã quên ${field.label} của bạn." else "Mình chưa xóa được ${field.label}."
        }
        fields.firstOrNull { key in it.questions }?.let { field ->
            return memory.get(PREFIX + field.key)?.let { "${field.answerPrefix}$it." }
                ?: memory.get(OfflineEngine.normalize(input))
                ?: memory.get(OfflineEngine.normalize(cleaned))
                ?: "Mình chưa biết ${field.label} của bạn. Bạn có thể nói cho mình biết ngay trong hội thoại."
        }
        // Do not learn from questions, quoting, multi-sentence/ambiguous messages, or secret-like input.
        if (input.any { it == '?' || it == '\n' || it == '\r' || it == '"' || it == '“' || it == '”' } ||
            cleaned.any { it in ".!?;:," } || uncertain.containsMatchIn(key) || sensitive.containsMatchIn(key)) return null
        val words = cleaned.split(' ')
        val foldedWords = words.map { folded(it) }
        for (field in fields) {
            for (prefix in field.declarations.sortedByDescending { it.length }) {
                val prefixWords = prefix.split(' ')
                if (foldedWords.size <= prefixWords.size || foldedWords.take(prefixWords.size) != prefixWords) continue
                val value = words.drop(prefixWords.size).joinToString(" ").trim()
                val foldedValue = folded(value)
                if (value.length !in 1..120 || foldedValue in setOf("gi", "ai", "dau", "nao", "la", "khong", "sao") ||
                    foldedValue.endsWith(" gi") || foldedValue.endsWith(" khong")) return null
                if (field.key == "name" && (value.length > 80 || !nameValue.matches(value))) return null
                return if (memory.put(PREFIX + field.key, value)) "Mình đã tự ghi nhớ ${field.label}: $value." else
                    "Mình chưa lưu được ${field.label} của bạn. Bạn có thể thử lại."
            }
        }
        return null
    }
}
