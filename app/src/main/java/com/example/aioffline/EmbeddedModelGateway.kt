package com.example.aioffline

/** The optional coding model is used for project/terminal work; one model is loaded at a time. */
internal enum class ModelSlot { CHAT, CODER }

internal data class EmbeddedStatus(
    val available: Boolean = false,
    val enabled: Boolean = false,
    val chatBytes: Long = 0,
    val coderBytes: Long = 0,
    val loaded: ModelSlot? = null
) {
    val configured: Boolean get() = chatBytes > 0 || coderBytes > 0
    fun slot(coding: Boolean): ModelSlot? = when {
        coding && coderBytes > 0 -> ModelSlot.CODER
        chatBytes > 0 -> ModelSlot.CHAT
        coderBytes > 0 -> ModelSlot.CODER
        else -> null
    }
}

internal fun interface EmbeddedInference {
    fun infer(coding: Boolean, turns: List<Turn>, onPartial: (String) -> Unit): ModelResult
}

/** Never silently transfer an embedded-model request to Termux or GPT.
 * The existing HybridAssistant can still use GPT when the user explicitly selects AUTO_GPT. */
internal class EmbeddedModelGateway(
    private val remote: ModelGateway,
    private val embedded: EmbeddedInference,
    private val useEmbedded: Boolean,
    private val coding: Boolean
) : ModelGateway {
    override val localSource: String get() = if (useEmbedded) "AI trong ứng dụng" else remote.localSource
    override fun chat(source: String, turns: List<Turn>): ModelResult =
        if (source == "local" && useEmbedded) embedded.infer(coding, turns) {} else remote.chat(source, turns)
    override fun chatStreaming(turns: List<Turn>, onPartial: (String) -> Unit): ModelResult =
        if (useEmbedded) embedded.infer(coding, turns, onPartial) else remote.chatStreaming(turns, onPartial)
}

/** GGUF architectures the in-app runtime accepts. All use ChatML; Qwen3 and Qwen3.5 (A05.31)
 * get an empty thinking block so they answer directly instead of reasoning at length. */
internal object QwenArch {
    val SUPPORTED = setOf("qwen2", "qwen3", "qwen35")
    fun supported(arch: String) = arch in SUPPORTED
    fun skipsThinking(arch: String) = arch == "qwen3" || arch == "qwen35"
}

/** Qwen2.5-Coder, Qwen3 and Qwen3.5 use ChatML. Escape control-token spellings in untrusted chat text.
 * The empty thinking block selects the non-thinking format for shorter local responses. */
internal object QwenPrompt {
    private val codingWords = Regex("(?iu)\\b(lập trình|mã nguồn|viết (mã|code|hàm)|sửa (mã|code|bug)|fix bug|debug|refactor|tạo (app|dự án)|python|kotlin|javascript|typescript)\\b")
    fun isCoding(question: String): Boolean = codingWords.containsMatchIn(question)

    private fun escape(text: String): String = text.replace("<|", "< |")
        .replace("<think>", "< think>").replace("</think>", "</ think>")
    fun build(turns: List<Turn>, qwen3: Boolean): String = buildString {
        append("<|im_start|>system\nBạn là A XT AI, trợ lý ngoại tuyến hỗ trợ lập trình trên điện thoại; “mã” thường là mã nguồn. Hiểu câu sai chính tả hoặc không dấu theo ngữ cảnh lập trình (ví dụ “sữa mã” là “sửa mã”). Trả lời rõ ràng bằng tiếng Việt. Không bịa kết quả kiểm thử hoặc hành động. Chỉ xuất hành động công cụ khi yêu cầu nêu rõ định dạng.<|im_end|>\n")
        turns.filter { it.role == "user" || it.role == "assistant" }.takeLast(7).forEach {
            append("<|im_start|>").append(it.role).append('\n')
            append(escape(it.text)).append("<|im_end|>\n")
        }
        append("<|im_start|>assistant\n")
        if (qwen3) append("<think>\n\n</think>\n\n")
    }
}
