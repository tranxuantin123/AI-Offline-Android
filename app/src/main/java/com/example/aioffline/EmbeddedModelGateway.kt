package com.example.aioffline

/** The optional coding model is used for project/terminal work; one model is loaded at a time. */
internal enum class ModelSlot { CHAT, CODER }

internal data class EmbeddedStatus(
    val available: Boolean = false,
    val enabled: Boolean = false,
    val chatBytes: Long = 0,
    val coderBytes: Long = 0,
    val loaded: ModelSlot? = null,
    /** A05.47: the model in each slot ("Qwen3.5", "Gemma 4"); empty when unknown. */
    val chatModel: String = "",
    val coderModel: String = ""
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

/** GGUF architectures the in-app runtime accepts. Qwen uses ChatML; Qwen3 and Qwen3.5 (A05.31) get an empty thinking
 * block so they answer directly instead of reasoning at length. A05.47: Gemma 4, with its own turns (GemmaPrompt). */
internal object QwenArch {
    val SUPPORTED = setOf("qwen2", "qwen3", "qwen35", "gemma4")
    /** For the messages. */
    const val NAMES = "Qwen2.5, Qwen3, Qwen3.5 hoặc Gemma 4"
    fun supported(arch: String) = arch in SUPPORTED
    fun skipsThinking(arch: String) = arch == "qwen3" || arch == "qwen35"
    fun gemma(arch: String) = arch == "gemma4"
    /** The family's name for the user ("Qwen3.5", "Gemma 4"); another architecture as it is written in the file. */
    fun family(arch: String): String = when (arch) {
        "qwen2" -> "Qwen2.5"
        "qwen3" -> "Qwen3"
        "qwen35" -> "Qwen3.5"
        "gemma4" -> "Gemma 4"
        else -> arch
    }
    /** The prompt in the model's own format. */
    fun prompt(turns: List<Turn>, arch: String): String =
        if (gemma(arch)) GemmaPrompt.build(turns) else QwenPrompt.build(turns, skipsThinking(arch))
}

/** Qwen2.5-Coder, Qwen3 and Qwen3.5 use ChatML. Escape control-token spellings in untrusted chat text.
 * The empty thinking block selects the non-thinking format for shorter local responses. */
internal object QwenPrompt {
    private val codingWords = Regex("(?iu)\\b(lập trình|mã nguồn|viết (mã|code|hàm)|sửa (mã|code|bug)|fix bug|debug|refactor|tạo (app|dự án)|python|kotlin|javascript|typescript)\\b")
    fun isCoding(question: String): Boolean = codingWords.containsMatchIn(question)
    const val SYSTEM = "Bạn là A XT AI, trợ lý ngoại tuyến hỗ trợ lập trình trên điện thoại; “mã” thường là mã nguồn. Hiểu câu sai chính tả hoặc không dấu theo ngữ cảnh lập trình (ví dụ “sữa mã” là “sửa mã”). Trả lời rõ ràng bằng tiếng Việt. Không bịa kết quả kiểm thử hoặc hành động. Chỉ xuất hành động công cụ khi yêu cầu nêu rõ định dạng."

    private fun escape(text: String): String = text.replace("<|", "< |")
        .replace("<think>", "< think>").replace("</think>", "</ think>")
    fun build(turns: List<Turn>, qwen3: Boolean): String = buildString {
        append("<|im_start|>system\n").append(SYSTEM).append("<|im_end|>\n")
        turns.filter { it.role == "user" || it.role == "assistant" }.takeLast(7).forEach {
            append("<|im_start|>").append(it.role).append('\n')
            append(escape(it.text)).append("<|im_end|>\n")
        }
        append("<|im_start|>assistant\n")
        if (qwen3) append("<think>\n\n</think>\n\n")
    }
}

/**
 * A05.47: Gemma 4's turns, as in llama.cpp's google-gemma-4 template (pinned b9590): a system turn, "user" and "model"
 * turns that end with <turn|>, then the model's turn with an empty thought channel (no thinking: shorter answers on a
 * phone, like the empty thinking block of Qwen3). The BOS token is added by the native side. Special-token spellings in
 * the chat text (<|turn>, <turn|>, <bos>…) are broken up so a message cannot open or close a turn.
 */
internal object GemmaPrompt {
    private val opening = Regex("<\\|")
    private val closing = Regex("<([A-Za-z_]+)\\|>")
    private val named = Regex("<(?=(bos|eos|pad|unk|mask|start_of_[a-z_]+|end_of_[a-z_]+|[a-z_]*soft_token)>)")
    fun escape(text: String): String = text.replace(opening, "< |").replace(closing, "<\$1 |>").replace(named, "< ")
    fun build(turns: List<Turn>): String = buildString {
        append("<|turn>system\n").append(QwenPrompt.SYSTEM).append("<turn|>\n")
        turns.filter { it.role == "user" || it.role == "assistant" }.takeLast(7).forEach {
            append("<|turn>").append(if (it.role == "assistant") "model" else "user").append('\n')
            append(escape(it.text).trim()).append("<turn|>\n")
        }
        append("<|turn>model\n<|channel>thought\n<channel|>")
    }
}
