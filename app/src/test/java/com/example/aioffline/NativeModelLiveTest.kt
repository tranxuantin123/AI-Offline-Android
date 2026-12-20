package com.example.aioffline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * A05.50: the app's own engine (qwen_jni.cpp built for this computer) with a real model file: the Kotlin prompt, the native
 * generation (greedy, as the chat) and what the chat shows, as on the phone. Opt-in: AXT_HOST_LIB = the host libaxt_qwen.so,
 * AXT_GGUF = a Gemma 4 GGUF (E4B Q4_K_M, the same file as Tín's: 4,977,171,584 bytes).
 *
 *   cmake -S .deps/llama.cpp -B /tmp/llama-pic -DCMAKE_BUILD_TYPE=Release -DBUILD_SHARED_LIBS=OFF -DCMAKE_POSITION_INDEPENDENT_CODE=ON -DLLAMA_CURL=OFF \
 *         -DLLAMA_BUILD_TESTS=OFF -DLLAMA_BUILD_EXAMPLES=OFF -DLLAMA_BUILD_TOOLS=OFF -DLLAMA_BUILD_SERVER=OFF && cmake --build /tmp/llama-pic -j4
 *   g++ -std=c++17 -O2 -fPIC -shared -Iapp/src/main/cpp -I.deps/llama.cpp/include -I.deps/llama.cpp/ggml/include \
 *       -I$JAVA_HOME/include -I$JAVA_HOME/include/linux app/src/main/cpp/qwen_jni.cpp -Wl,--whole-archive \
 *       /tmp/llama-pic/src/libllama.a /tmp/llama-pic/ggml/src/libggml.a /tmp/llama-pic/ggml/src/libggml-cpu.a \
 *       /tmp/llama-pic/ggml/src/libggml-base.a -Wl,--no-whole-archive -fopenmp -lpthread -ldl -o /tmp/libaxt_qwen.so
 *   AXT_HOST_LIB=/tmp/libaxt_qwen.so AXT_GGUF=/path/gemma-4-E4B-it-Q4_K_M.gguf gradle :app:testDebugUnitTest --tests '*NativeModelLiveTest*'
 *
 * Found with it (A05.50): with A05.47's prompt E4B wrote English reasoning and "<channel|>" before every answer, and
 * answered "Xin chào, bạn là ai?" with a JSON action, twice; with its own template's prompt it answers at once.
 */
class NativeModelLiveTest {
    private val lib = System.getenv("AXT_HOST_LIB")
    private val gguf = System.getenv("AXT_GGUF")

    /** Runs one chat turn as the app does; (what native wrote, what the chat showed while it wrote, what it shows at the end). */
    private fun turn(question: String, tokens: Int? = null, stopAfter: Int = Int.MAX_VALUE): Triple<String, List<String>, String> {
        System.load(lib)
        val handle = QwenNative.load(gguf)
        assertNotEquals("the model did not load", 0L, handle)
        try {
            val arch = QwenNative.architecture(handle)
            val shown = mutableListOf<String>()
            val started = System.nanoTime()
            val bytes = QwenNative.generate(handle, QwenArch.prompt(listOf(Turn("user", question)), arch).toByteArray(Charsets.UTF_8),
                Runtime.getRuntime().availableProcessors().coerceIn(1, 6), tokens ?: QwenArch.tokens(arch, QwenPrompt.isCoding(question), null), 0f) {
                shown += QwenArch.visible(Utf8.complete(it), arch); shown.size < stopAfter
            }
            val raw = Utf8.complete(bytes)
            println("[$arch] ${(System.nanoTime() - started) / 1_000_000_000} s, ${bytes.size} bytes\n--- raw ---\n$raw\n--- end ---")
            return Triple(raw, shown, QwenArch.visible(raw, arch))
        } finally { QwenNative.unload(handle) }
    }

    private val vietnamese = Regex("[ăâđêôơưạảấầẩẫậắằẳẵặẹẻẽếềểễệỉịọỏốồổỗộớờởỡợụủứừửữựỳỵỷỹ]")

    /** No thinking at all: no channel marks, the answer is the whole output, in Vietnamese from its first line. */
    private fun answersAtOnce(question: String, tokens: Int? = null): String {
        val (raw, shown, answer) = turn(question, tokens)
        for (mark in listOf("<|channel>", "<channel|>", "<|turn>", "<turn|>", "<|tool_call>")) {
            assertFalse("$mark in the output: $raw", mark in raw)
            assertTrue("$mark shown while writing", shown.none { mark in it })
        }
        assertEquals(raw.trim(), answer)
        assertEquals(answer, shown.last())
        assertTrue(answer, vietnamese.containsMatchIn(answer.lowercase().lineSequence().first()))
        assertFalse(answer, answer.startsWith("{") || answer.startsWith("```json"))
        return answer
    }

    /** Phone 23:30 and 23:37: English thinking, "<channel|>", then a cut answer. Now: the answer, in Vietnamese. */
    @Test fun gemmaAnswersACodingQuestionWithoutThinking() {
        assumeTrue("set AXT_HOST_LIB and AXT_GGUF", lib != null && gguf != null)
        val answer = answersAtOnce("Code game rắn săn mồi bằng Python", 400)
        assertTrue(answer, answer.length > 300 && "```python" in answer)
    }

    @Test fun gemmaAnswersAGreetingInWords() {
        assumeTrue("set AXT_HOST_LIB and AXT_GGUF", lib != null && gguf != null)
        val answer = answersAtOnce("Xin chào, bạn là ai?")
        assertTrue(answer, "A XT AI" in answer)
    }

    /**
     * A05.51 (host run: "cho rắn chạy chậm hơn" on a 200-line game failed at once): a numbered game file to change, ~3,300
     * Gemma tokens, asked with more new tokens than the context has left (the 4096 limit). Native answers within the room
     * instead of refusing the prompt.
     */
    @Test fun aLongPromptGetsTheRoomThatIsLeft() {
        assumeTrue("set AXT_HOST_LIB and AXT_GGUF", lib != null && gguf != null)
        // 100 such lines: ~5,100 Gemma tokens numbered, ~5,600 with the edit rules (counted with the GGUF's own vocab);
        // more than the old 4096 context on its own, less than 8192 (150 lines, ~8,400, is refused as too long).
        val game = (1..100).joinToString("\n") { "        if (snake[$it].x === food.x && snake[$it].y === food.y) { score += $it; speed = Math.max(60, speed - 2); }" }
        val prompt = GameStudio.editPrompt("cho rắn chạy chậm hơn", "<!DOCTYPE html><html><body><canvas></canvas><script>\n$game\n</script></body></html>")
        assertTrue(prompt.length > 12_000)
        // Once it writes, the point is made: stop after 40 tokens (a whole answer takes minutes here).
        val (raw, shown, _) = turn(prompt, QwenArch.MAX_NEW, stopAfter = 40)
        assertTrue(raw, raw.isNotBlank() && shown.size in 1..40)
    }
}
