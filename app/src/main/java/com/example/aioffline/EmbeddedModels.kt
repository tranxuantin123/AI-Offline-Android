package com.example.aioffline

import android.app.ActivityManager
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
    external fun generate(handle: Long, prompt: ByteArray, threads: Int, tokens: Int): ByteArray
    external fun unload(handle: Long)
}

/** Application-scoped so an Activity recreation does not leak or double-load native models.
 * All file changes and native calls are serialized. Imported GGUF files stay private to the app. */
internal class EmbeddedModels private constructor(private val context: Context) : EmbeddedInference {
    companion object {
        private const val MAX_BYTES = 8L * 1024 * 1024 * 1024
        private const val MIN_BYTES = 1024L * 1024
        private const val HEADROOM = 1024L * 1024 * 1024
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

    private fun file(slot: ModelSlot) = File(folder, if (slot == ModelSlot.CHAT) "chat.gguf" else "coder.gguf")
    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(value) { prefs.edit().putBoolean("enabled", value).apply() }

    fun status() = EmbeddedStatus(QwenNative.available, enabled, file(ModelSlot.CHAT).length(), file(ModelSlot.CODER).length(), loaded)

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
                val header = ByteArray(4)
                java.io.DataInputStream(stream).readFully(header)
                require(header.contentEquals(byteArrayOf(71, 71, 85, 70))) { "Tệp không có định dạng GGUF." }
                tmp.outputStream().use { out ->
                    out.write(header)
                    copied = 4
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
            null
        } catch (e: Exception) {
            if (e is IllegalArgumentException || e is IllegalStateException) e.message ?: "Tệp không hợp lệ."
            else "Không nhập được GGUF. Kiểm tra dung lượng và quyền đọc tệp."
        } finally {
            tmp.delete()
            lock.unlock()
        }
    }

    override fun infer(coding: Boolean, turns: List<Turn>, onPartial: (String) -> Unit): ModelResult {
        if (!QwenNative.available) return ModelResult(error = "APK chưa có bộ máy Qwen trực tiếp; chọn lại Termux trong Cài đặt.")
        if (!lock.tryLock()) return ModelResult(error = "AI trong ứng dụng đang bận.")
        try {
            val slot = status().slot(coding) ?: return ModelResult(error = "Chưa nhập tệp GGUF trong Cài đặt.")
            if (loaded != slot || handle == 0L) {
                release()
                val modelFile = file(slot)
                val memory = ActivityManager.MemoryInfo()
                (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(memory)
                if (memory.lowMemory || modelFile.length() > memory.availMem - HEADROOM)
                    return ModelResult(error = "RAM hiện không đủ cho mô hình này. Đóng ứng dụng khác hoặc chọn GGUF nhỏ hơn.")
                handle = QwenNative.load(modelFile.absolutePath)
                if (handle == 0L) return ModelResult(error = "Không nạp được Qwen. Kiểm tra GGUF đơn và dung lượng RAM.")
                architecture = QwenNative.architecture(handle)
                if (architecture !in setOf("qwen2", "qwen3")) {
                    release()
                    return ModelResult(error = "A05.15 thử nghiệm chỉ hỗ trợ Qwen2.5 và Qwen3 dạng GGUF.")
                }
                loaded = slot
            }
            // Keep newest user turn; first try context with history, then retry with just the latest turn
            // only if native reports context overflow (before decoding).
            val threads = Runtime.getRuntime().availableProcessors().coerceIn(1, 6)
            val tokens = if (coding) 768 else 512
            val qwen3 = architecture == "qwen3"
            val bytes = try {
                QwenNative.generate(handle, QwenPrompt.build(turns, qwen3).toByteArray(Charsets.UTF_8), threads, tokens)
            } catch (_: IllegalArgumentException) {
                QwenNative.generate(handle, QwenPrompt.build(turns.takeLast(1), qwen3).toByteArray(Charsets.UTF_8), threads, tokens)
            }
            val reply = bytes.toString(Charsets.UTF_8).trim().take(8000)
            if (reply.isBlank()) return ModelResult(error = "Qwen không tạo câu trả lời. Hãy thử lại.")
            onPartial(reply)
            return ModelResult(reply)
        } catch (_: Exception) {
            release()
            return ModelResult(error = "Qwen chưa trả lời được (lỗi mô hình hoặc hết thời gian). Thử tệp nhỏ hơn hoặc dùng Termux.")
        } catch (_: LinkageError) {
            return ModelResult(error = "Không tương thích thư viện Qwen của APK.")
        } finally { lock.unlock() }
    }
}
