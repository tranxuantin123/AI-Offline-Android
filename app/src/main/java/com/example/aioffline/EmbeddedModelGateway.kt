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
    val coderModel: String = "",
    /** A05.56: the weights each model reads for every token (GgufInfo.Weights.touched); 0 = not known yet. */
    val chatWeights: Long = 0,
    val coderWeights: Long = 0,
    /** A05.56: the free memory (bytes) when this model was running and Android closed the app; 0 = never. */
    val chatClosedAt: Long = 0,
    val coderClosedAt: Long = 0
) {
    val configured: Boolean get() = chatBytes > 0 || coderBytes > 0
    fun bytes(slot: ModelSlot): Long = if (slot == ModelSlot.CHAT) chatBytes else coderBytes
    fun model(slot: ModelSlot): String = if (slot == ModelSlot.CHAT) chatModel else coderModel
    fun closedAt(slot: ModelSlot): Long = if (slot == ModelSlot.CHAT) chatClosedAt else coderClosedAt
    /** A05.56: memory the model needs while it runs: the weights it reads for every token (the file when not known yet)
     * and its context (DeviceBudget.CONTEXT). */
    fun need(slot: ModelSlot): Long {
        val weights = if (slot == ModelSlot.CHAT) chatWeights else coderWeights
        return (if (weights > 0) weights else bytes(slot)) + DeviceBudget.CONTEXT
    }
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
    /** What the user sees of the model's output so far (A05.50: Gemma's thinking is left out). */
    fun visible(raw: String, arch: String): String = if (gemma(arch)) GemmaPrompt.answer(raw) else raw.trim()
    /**
     * New tokens for one answer: [maxTokens] when asked (Xưởng game, up to the native 6144), else 768 for coding, 512 for
     * chat. A05.50: Gemma gets 768 for chat (phone 23:30: its answer was cut at 512 tokens). A05.51: 2048 for coding (the
     * real E4B's Python snake was cut at 1024, mid-code; the context is 8192 now).
     */
    fun tokens(arch: String, coding: Boolean, maxTokens: Int?): Int =
        maxTokens?.coerceIn(64, MAX_NEW) ?: if (gemma(arch)) (if (coding) 2048 else 768) else if (coding) 768 else 512
    /** The native limits (qwen_jni.cpp): context and new tokens. */
    const val CONTEXT = 8192
    const val MAX_NEW = 6144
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
            // Earlier answers without their thinking, as the template's strip_thinking does (A05.50: older replies kept it).
            append(escape(if (it.role == "assistant") answer(it.text) else it.text).trim()).append("<turn|>\n")
        }
        // A05.50: as the E2B/E4B model files' own template (thinking off) ends. A05.47 followed llama.cpp's
        // ggml-vocab-gemma-4.gguf, an earlier template that also wrote an empty thought ("<|channel>thought\n<channel|>"):
        // run with the real E4B (host build of this engine, greedy), that made it reason in English and close with
        // "<channel|>" before answering (the phone, 23:30 and 23:37), or answer "Xin chào" with a JSON action twice.
        append("<|turn>model\n")
    }

    private const val OPEN = "<|channel>"
    private const val CLOSE = "<channel|>"
    private val toolOpen = Regex("<\\|tool(?:_call|_response)?>")

    /**
     * A05.50, phone 23:30 and 23:37: Gemma 4 E4B thought in English, wrote "<channel|>", then answered; its channel tokens
     * are printable, so the chat showed all of it. The prompt no longer leads it there (see [build]); if a model still
     * thinks, this keeps only the answer, as llama.cpp's Gemma 4 parser does: what follows the last "<channel|>", up to
     * where another channel or a tool call opens. While a thought is still open (no answer yet) it is "".
     */
    fun answer(raw: String): String {
        var text = raw
        val close = text.lastIndexOf(CLOSE)
        if (close >= 0) text = text.substring(close + CLOSE.length)
        val open = text.indexOf(OPEN)
        if (open >= 0) text = text.substring(0, open)
        toolOpen.find(text)?.let { text = text.substring(0, it.range.first) }
        return text.trim()
    }
}
