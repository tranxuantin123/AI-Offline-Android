package com.example.aioffline

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.os.StatFs
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.locks.ReentrantLock

/** Byte arrays preserve standard UTF-8 (JNI modified UTF-8 would corrupt some Vietnamese/emoji). */
internal object QwenNative {
    val available: Boolean by lazy {
        try { System.loadLibrary("axt_qwen"); true }
        catch (_: LinkageError) { false }
        catch (_: SecurityException) { false }
    }
    external fun load(path: String): Long
    external fun architecture(handle: Long): String
    /** [temperature] 0: greedy (the same question, the same answer); above 0 (A05.44, drawings): some chance in each token. */
    external fun generate(handle: Long, prompt: ByteArray, threads: Int, tokens: Int, temperature: Float, listener: QwenListener?): ByteArray
    external fun unload(handle: Long)
    /** Stops the running generate() at the next token (or during prompt reading); it returns what was written. */
    external fun cancel()
}

/** Called by native code after each token with all UTF-8 bytes so far; return false to stop. */
internal fun interface QwenListener { fun onText(bytes: ByteArray): Boolean }

internal object Utf8 {
    /** Decodes [bytes] without a trailing, still incomplete character (a token can end mid-character). */
    fun complete(bytes: ByteArray): String {
        var i = bytes.size - 1
        var tail = 0
        while (i >= 0 && tail < 3 && (bytes[i].toInt() and 0xC0) == 0x80) { i--; tail++ }
        var end = bytes.size
        if (i >= 0) {
            val lead = bytes[i].toInt() and 0xFF
            val need = when { lead >= 0xF0 -> 4; lead >= 0xE0 -> 3; lead >= 0xC0 -> 2; else -> 1 }
            if (tail + 1 < need) end = i
        }
        return String(bytes, 0, end, Charsets.UTF_8)
    }
}

/** Application-scoped so an Activity recreation does not leak or double-load native models.
 * All file changes and native calls are serialized. Imported GGUF files stay private to the app. */
internal class EmbeddedModels private constructor(private val context: Context) : EmbeddedInference {
    companion object {
        private const val MAX_BYTES = 8L * 1024 * 1024 * 1024
        private const val MIN_BYTES = 1024L * 1024
        private const val HEADROOM = 1024L * 1024 * 1024 // free storage after importing a GGUF
        const val STOPPED = "Đã dừng."
        val TOO_LONG = "Yêu cầu quá dài cho AI trong máy (vượt ${QwenArch.CONTEXT} token ngữ cảnh). Hãy rút gọn hoặc chia nhỏ yêu cầu."
        @Volatile private var instance: EmbeddedModels? = null
        fun get(context: Context): EmbeddedModels = instance ?: synchronized(this) {
            instance ?: EmbeddedModels(context.applicationContext).also { instance = it }
        }
    }

    private val prefs = context.getSharedPreferences("embedded_models_a06", Context.MODE_PRIVATE)
    private val folder = File(context.filesDir, "a06-gguf")
    private val lock = ReentrantLock()
    private var handle = 0L
    private var architecture = ""
    @Volatile private var loaded: ModelSlot? = null
    @Volatile private var stopped = false
    @Volatile var lastBudget = ""
        private set

    /** "Dừng": the answer being written ends at the next token; a model being loaded is not used. */
    fun stop() {
        stopped = true
        if (QwenNative.available) runCatching { QwenNative.cancel() }
    }

    /** The loaded model's family for messages ("Gemma 4", "Qwen3.5"); "AI trong máy" before one is loaded. */
    private fun name(): String = QwenArch.family(architecture).ifEmpty { "AI trong máy" }

    private fun file(slot: ModelSlot) = File(folder, if (slot == ModelSlot.CHAT) "chat.gguf" else "coder.gguf")
    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(value) { prefs.edit().putBoolean("enabled", value).apply() }

    fun status() = EmbeddedStatus(QwenNative.available, enabled, file(ModelSlot.CHAT).length(), file(ModelSlot.CODER).length(), loaded,
        family(ModelSlot.CHAT), family(ModelSlot.CODER), weights(ModelSlot.CHAT), weights(ModelSlot.CODER),
        closedAt(ModelSlot.CHAT), closedAt(ModelSlot.CODER))

    /** A05.56: a file's identity for what is remembered about it (its size and time); 0 when there is no file. */
    private fun stamp(slot: ModelSlot): Long = file(slot).let { if (it.isFile) it.length() * 31 + it.lastModified() else 0L }

    /**
     * A05.56: the weights the model in [slot] reads for every token (GgufInfo.Weights.touched), remembered per file.
     * [measure] reads the file's tensor table when it is not known yet (a few MB; never on the main thread). 0 when unknown:
     * the file size counts then.
     */
    private fun weights(slot: ModelSlot, measure: Boolean = false): Long {
        val stamp = stamp(slot)
        if (stamp == 0L) return 0
        prefs.getString("weights.$slot", null)?.split(':')?.takeIf { it.getOrNull(0)?.toLongOrNull() == stamp }
            ?.getOrNull(1)?.toLongOrNull()?.let { return it }
        if (!measure) return 0
        val touched = GgufInfo.weights(file(slot))?.touched?.takeIf { it > 0 } ?: 0L
        prefs.edit().putString("weights.$slot", "$stamp:$touched").apply()   // 0: unreadable, not read again
        return touched
    }

    /** A05.56: reads the tensor tables not read yet, so that choosing a model knows what each one needs. */
    fun measure() { ModelSlot.entries.forEach { weights(it, measure = true) } }

    /** A05.56: the free memory (bytes) when Android closed the app while this slot's model (this same file) was running. */
    private fun closedAt(slot: ModelSlot): Long = prefs.getString("closed.$slot", null)?.split(':')
        ?.takeIf { it.getOrNull(0)?.toLongOrNull() == stamp(slot) }?.getOrNull(1)?.toLongOrNull() ?: 0L

    /**
     * A05.56: Android closed the app while the model in [slot] (the file [stamp]) was running, with [freeMb] free when it
     * started. That model is chosen again only with more free memory (DeviceBudget.CLOSED_MARGIN), unless it is the only one.
     * False when the slot holds another file now.
     */
    fun closedWhileRunning(slot: ModelSlot, stamp: Long, freeMb: Long): Boolean {
        if (stamp == 0L || stamp != stamp(slot) || freeMb <= 0) return false
        val free = maxOf(freeMb * 1024 * 1024, closedAt(slot))
        prefs.edit().putString("closed.$slot", "$stamp:$free:${System.currentTimeMillis()}").apply()
        return true
    }

    /** A05.56: "Dùng lại" in Cài đặt: the model is chosen as before. */
    fun forgetClosed(slot: ModelSlot) { prefs.edit().remove("closed.$slot").apply() }

    /** A05.56: which model runs, and what it is doing, kept on disk while it runs (see ModelWatch). */
    val watch = ModelWatch(context.filesDir, freeMb = { DeviceBudget.freeMb(context) })

    /** A05.47: which model is in a slot ("Qwen3.5", "Gemma 4"), read from the head of its file once per copy. */
    private val families = java.util.concurrent.ConcurrentHashMap<ModelSlot, Pair<Long, String>>()
    private fun family(slot: ModelSlot): String {
        val f = file(slot)
        if (!f.isFile) return ""
        val stamp = f.length() * 31 + f.lastModified()
        families[slot]?.takeIf { it.first == stamp }?.let { return it.second }
        return GgufInfo.architecture(f)?.let(QwenArch::family).orEmpty().also { families[slot] = stamp to it }
    }

    private fun release() {
        if (handle != 0L) QwenNative.unload(handle)
        handle = 0L
        architecture = ""
        loaded = null
    }

    fun unload(): String? {
        if (!lock.tryLock()) return "AI đang xử lý. Hãy thử lại sau."
        return try { release(); null } finally { lock.unlock() }
    }

    /** A05.32: empty a slot (delete the app's copy, never the original file). With one model left the
     * app uses it for chat and coding; with none left, chat goes back to Termux. */
    fun removeModel(slot: ModelSlot): String? {
        if (!lock.tryLock()) return "AI đang xử lý. Hãy thử lại sau."
        return try {
            if (loaded == slot) release()
            val model = file(slot)
            if (model.exists() && !model.delete()) "Không xóa được mô hình."
            else {
                forgetClosed(slot)
                if (!status().configured) enabled = false
                null
            }
        } finally { lock.unlock() }
    }

    /** Stream-copy from Storage Access Framework; don't trust the name, size or path from a provider.
     * Keep the previous app copy until the new copy has been written and synced. */
    fun importModel(slot: ModelSlot, uri: Uri): String? {
        if (!QwenNative.available) return "Bản APK này chưa có bộ máy Qwen trực tiếp."
        if (!lock.tryLock()) return "AI đang xử lý. Hãy thử lại sau."
        val tmp = File(folder, "import.part")
        return try {
            check(folder.isDirectory || folder.mkdirs()) { "Không tạo được thư mục mô hình." }
            val provider = context.contentResolver
            val size = provider.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use {
                if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else null
            }
            require(size == null || size in MIN_BYTES..MAX_BYTES) { "Chỉ nhập GGUF đơn từ 1 MB đến 8 GiB." }
            val free = StatFs(folder.absolutePath).availableBytes
            require(free > HEADROOM && (size == null || size <= free - HEADROOM)) { "Không đủ bộ nhớ trống để nhập mô hình." }
            val max = minOf(MAX_BYTES, free - HEADROOM)
            var copied = 0L
            val input = provider.openInputStream(uri) ?: error("Không mở được tệp.")
            input.buffered().use { stream ->
                // A05.47: the head says what model it is: a file the app cannot run (a vision part "mmproj", Llama…) is
                // refused before gigabytes are copied.
                val head = ByteArray(GgufInfo.HEAD)
                var got = 0
                while (got < head.size) {
                    val n = stream.read(head, got, head.size - got)
                    if (n < 0) break
                    got += n
                }
                require(got >= 4 && head.copyOf(4).contentEquals(byteArrayOf(71, 71, 85, 70))) { "Tệp không có định dạng GGUF." }
                GgufInfo.architecture(head, got)?.let { arch ->
                    require(QwenArch.supported(arch)) {
                        "Tệp này là mô hình «${arch.take(40)}». App chạy được ${QwenArch.NAMES} (GGUF đơn, không phải tệp mmproj)."
                    }
                }
                tmp.outputStream().use { out ->
                    out.write(head, 0, got)
                    copied = got.toLong()
                    val buffer = ByteArray(1024 * 1024)
                    while (true) {
                        val n = stream.read(buffer)
                        if (n < 0) break
                        copied += n
                        require(copied <= max) { "Tệp quá lớn hoặc thiết bị không đủ dung lượng." }
                        out.write(buffer, 0, n)
                    }
                    out.fd.sync()
                }
            }
            require(copied >= MIN_BYTES && (size == null || copied == size)) { "Tệp chưa được sao chép đầy đủ." }
            if (loaded == slot) release()
            Files.move(tmp.toPath(), file(slot).toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            forgetClosed(slot)
            weights(slot, measure = true)   // A05.56
            null
        } catch (e: Exception) {
            if (e is IllegalArgumentException || e is IllegalStateException) e.message ?: "Tệp không hợp lệ."
            else "Không nhập được GGUF. Kiểm tra dung lượng và quyền đọc tệp."
        } finally {
            tmp.delete()
            lock.unlock()
        }
    }

    override fun infer(coding: Boolean, turns: List<Turn>, onPartial: (String) -> Unit): ModelResult =
        inferWhile(coding, turns, onPartial, active = { true })

    /**
     * [maxTokens]: a longer answer than chat (A05.30 Xưởng game writes a whole file; the native limit is 6144 since A05.51).
     * [done] (A05.51): the answer so far is complete (a whole game file closed), so the writing stops there, not as "Dừng".
     */
    fun inferWhile(coding: Boolean, turns: List<Turn>, onPartial: (String) -> Unit, active: () -> Boolean, maxTokens: Int? = null,
                   temperature: Float = 0f, done: ((String) -> Boolean)? = null): ModelResult {
        if (!QwenNative.available) return ModelResult(error = "APK chưa có bộ máy Qwen trực tiếp; chọn lại Termux trong Cài đặt.")
        if (!lock.tryLock()) return ModelResult(error = "AI trong ứng dụng đang bận.")
        stopped = false
        try {
            measure()
            var budget = DeviceBudget.read(context).choose(status(), coding)
            if (loaded != null && budget.slot != loaded) {
                release()
                budget = DeviceBudget.read(context).choose(status(), coding)
            }
            lastBudget = budget.reason
            val slot = budget.slot ?: return ModelResult(error = lastBudget)
            val needsLoad = loaded != slot || handle == 0L
            watch.start(slot, stamp(slot), file(slot).length(), family(slot), if (needsLoad) ModelWatch.LOAD else ModelWatch.READ)
            if (needsLoad) {
                release()
                val modelFile = file(slot)
                handle = QwenNative.load(modelFile.absolutePath)
                if (handle == 0L) return ModelResult(error = "Không nạp được mô hình. Cần GGUF đơn ${QwenArch.NAMES} và đủ RAM trống.")
                architecture = QwenNative.architecture(handle)
                if (!QwenArch.supported(architecture)) {
                    release()
                    return ModelResult(error = "Bản này chỉ chạy ${QwenArch.NAMES} dạng GGUF.")
                }
                loaded = slot
            }
            watch.phase(ModelWatch.READ)
            // Keep newest user turn; first try context with history, then retry with just the latest turn
            // only if native reports context overflow (before decoding).
            val threads = Runtime.getRuntime().availableProcessors().coerceIn(1, budget.threads)
            val tokens = QwenArch.tokens(architecture, coding, maxTokens)
            if (stopped || !active()) return ModelResult(error = STOPPED)
            // Show the answer as it is written; stop when "Dừng" was pressed.
            var nextCheck = 0L
            var interrupted: String? = null
            var written = 0   // tokens: native calls back once per token
            val longest = if (maxTokens != null) 24_000 else 8000   // A05.51: 6144 tokens of a game, ~3.6 bytes each
            val listener = QwenListener { bytes ->
                if (written++ == 0) watch.phase(ModelWatch.WRITE)
                val now = android.os.SystemClock.elapsedRealtime()
                if (now >= nextCheck) {
                    nextCheck = now + 4000L
                    interrupted = DeviceBudget.read(context).stopReason
                }
                var complete = false
                QwenArch.visible(Utf8.complete(bytes), architecture).takeIf { it.isNotEmpty() }?.let {
                    onPartial(it.take(longest))
                    complete = done?.invoke(it) == true
                }
                !complete && !stopped && interrupted == null && active()
            }
            val bytes = try {
                QwenNative.generate(handle, QwenArch.prompt(turns, architecture).toByteArray(Charsets.UTF_8), threads, tokens, temperature, listener)
            } catch (_: IllegalArgumentException) {
                // Too long with the history: the newest message alone. A05.51: too long alone says so (it used to show as a
                // model error, "lỗi mô hình hoặc hết thời gian").
                if (turns.size <= 1) return ModelResult(error = TOO_LONG)
                try {
                    QwenNative.generate(handle, QwenArch.prompt(turns.takeLast(1), architecture).toByteArray(Charsets.UTF_8), threads, tokens, temperature, listener)
                } catch (_: IllegalArgumentException) { return ModelResult(error = TOO_LONG) }
            }
            if (!active()) return ModelResult(error = STOPPED)
            interrupted?.let {
                release()
                lastBudget = it
                // Never pass a truncated CREATE/EDIT action to an agent.
                return ModelResult(error = it)
            }
            val raw = Utf8.complete(bytes)
            val visible = QwenArch.visible(raw, architecture)
            val reply = visible.take(longest)
            if (reply.isBlank()) return ModelResult(error = when {
                stopped -> STOPPED
                raw.isNotBlank() -> "${QwenArch.family(architecture)} hết lượt chữ khi còn đang suy nghĩ, chưa kịp trả lời. Hãy hỏi lại ngắn hơn."
                else -> "${name()} không tạo câu trả lời. Hãy thử lại."
            })
            onPartial(reply)
            return ModelResult(reply, cut = written >= tokens || visible.length > longest)
        } catch (_: Exception) {
            release()
            return ModelResult(error = "${name()} chưa trả lời được (lỗi mô hình hoặc hết thời gian). Thử tệp nhỏ hơn hoặc dùng Termux.")
        } catch (_: LinkageError) {
            return ModelResult(error = "Không tương thích thư viện Qwen của APK.")
        } finally {
            watch.end()
            lock.unlock()
        }
    }
}
