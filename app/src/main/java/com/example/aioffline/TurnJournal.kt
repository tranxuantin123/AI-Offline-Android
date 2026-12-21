package com.example.aioffline

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A05.54 (Tín, 06:41: "Bung ra mất đoạn chat": the app closed while Gemma wrote a game, and what it had written was gone).
 * While the AI works, what it has written so far is kept on disk (at most every [EVERY_MS]). If the app is closed before the
 * turn ends, the next start puts it back in the chat, with why Android says the app ended ([exitReason]) and the app's own
 * report of a crash ([CrashLog]).
 *
 * File: line 1 "pid started chatId freeAtStart freeAtLastSave" (free memory in MB, -1 unknown), line 2 the request,
 * then the text. A draft written by this same process is never "recovered" (the turn may still be running, e.g. while
 * the screen is rebuilt). A05.55: the free memory says whether Android closed the app for memory.
 */
class TurnJournal(dir: File, private val pid: Int = android.os.Process.myPid(), private val freeMb: () -> Long = { -1L }) {
    private val file = File(dir, "turn-draft.txt")
    private var number = 0
    private var started = 0L
    private var chat = "-"
    private var request = ""
    private var freeAtStart = -1L
    private var savedAt = 0L

    data class Draft(val started: Long, val chatId: String?, val request: String, val text: String,
                     val freeAtStart: Long = -1, val freeAtLast: Long = -1)

    /** A05.56: why the app's last process ended, and whether Android closed it for memory (signal 9 or low memory). */
    data class Exit(val text: String, val memory: Boolean)

    /** A05.56: what the next start knows about the last process being closed. */
    data class Lost(val draft: Draft?, val why: String?, val crash: String?, val model: String?, val avoided: String?) {
        /** The message when no turn was running (the AI worked outside a chat turn, or the app crashed). */
        fun text(): String = buildString {
            append(if (model != null) "Lần trước app bị đóng khi AI trong máy $model." else "Lần trước app bị đóng vì gặp lỗi.")
            if (why != null) append(" Lý do: $why.")
            if (avoided != null) append("\n$avoided")
            if (crash != null) append("\nChi tiết lỗi: $crash")
        }
    }

    @Synchronized fun begin(number: Int, request: String, chatId: String?, now: Long = System.currentTimeMillis()) {
        this.number = number
        started = now
        chat = chatId?.takeIf { it.isNotBlank() && ' ' !in it } ?: "-"
        this.request = request.replace('\n', ' ').take(300)
        freeAtStart = free()
        savedAt = 0L
        write("", -1L)   // A05.56: nothing saved yet (it used to repeat the start as "lần lưu cuối")
    }

    /** The AI's text so far (called on the model's thread); written at most every [EVERY_MS]. */
    @Synchronized fun progress(text: String, now: Long = System.currentTimeMillis()) {
        if (number == 0 || now - savedAt < EVERY_MS) return
        savedAt = now
        write(text.takeLast(MAX_TEXT), free())
    }

    private fun free(): Long = runCatching { freeMb() }.getOrDefault(-1L)

    /** Turn [number] ended (done, stopped or failed): nothing to recover. */
    @Synchronized fun end(number: Int) {
        if (number != this.number) return
        this.number = 0
        file.delete()
    }

    /** The draft of a turn another process left unfinished (the app was closed during it), once; null if none. */
    @Synchronized fun recover(): Draft? {
        if (!file.isFile) return null
        val all = runCatching { file.readText() }.getOrNull()
        val parts = all?.split('\n', limit = 3)
        val first = parts?.getOrNull(0)?.split(' ')
        if (first?.getOrNull(0)?.toIntOrNull() == pid) return null
        file.delete()
        val started = first?.getOrNull(1)?.toLongOrNull() ?: return null
        return Draft(started, first.getOrNull(2)?.takeIf { it != "-" }, parts.getOrElse(1) { "" }, parts.getOrElse(2) { "" },
            first.getOrNull(3)?.toLongOrNull() ?: -1, first.getOrNull(4)?.toLongOrNull() ?: -1)
    }

    private fun write(text: String, freeNow: Long) {
        runCatching {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText("$pid $started $chat $freeAtStart $freeNow\n$request\n$text")
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        }
    }

    companion object {
        const val EVERY_MS = 5_000L
        const val MAX_TEXT = 30_000

        /**
         * The chat message for a turn the app was closed in. A05.56: [model] says what the AI in the app was doing then
         * (ModelWatch.describe), [avoided] what the app does about it from now on.
         */
        fun message(draft: Draft, why: String?, crash: String?, model: String? = null, avoided: String? = null): String = buildString {
            val at = SimpleDateFormat("HH:mm", Locale.ROOT).format(Date(draft.started))
            append("App bị đóng khi AI đang làm việc (lượt bắt đầu lúc $at")
            if (draft.request.isNotBlank()) append(": \"${draft.request.take(80)}\"")
            append("). Lý do: ${why ?: "Android không ghi lại"}.")
            if (draft.freeAtStart > 0) append(" RAM trống: lúc bắt đầu ${draft.freeAtStart} MB" +
                (if (draft.freeAtLast > 0) ", lần lưu cuối ${draft.freeAtLast} MB." else "."))
            if (model != null) append("\nLúc đó AI trong máy $model.")
            if (avoided != null) append("\n$avoided")
            if (crash != null) append("\nChi tiết lỗi: $crash")
            if (why != null && "thiếu bộ nhớ" in why) append("\nGợi ý: đóng bớt ứng dụng khác trước khi cho AI trong máy viết bài dài.")
            if (why != null && ("chạy nền" in why || "chế độ nền" in why || "đóng băng" in why))
                append("\nGợi ý: Cài đặt Android → Ứng dụng → A XT AI → Pin → Không hạn chế, để Android không đóng app khi tắt màn hình.")
            val text = draft.text.trim()
            if (text.isEmpty()) append("\nAI chưa viết được gì trước khi app bị đóng. Nhắn lại yêu cầu để làm lại.")
            else append("\nPhần AI đã viết được giữ lại bên dưới; nhắn lại yêu cầu để làm lại.\n\n$text")
        }

        /** Why Android says the app's last process ended, if it ended after [since] (Android 11+). */
        fun exitReason(context: Context, since: Long): String? = exit(context, since)?.text

        fun exit(context: Context, since: Long): Exit? {
            if (Build.VERSION.SDK_INT < 30) return null
            val info = runCatching {
                context.getSystemService(ActivityManager::class.java)?.getHistoricalProcessExitReasons(context.packageName, 0, 1)
            }.getOrNull()?.firstOrNull() ?: return null
            if (info.timestamp < since) return null
            val where = when (info.reason) {
                ApplicationExitInfo.REASON_CRASH_NATIVE -> if (Build.VERSION.SDK_INT >= 31) trace(info)?.let(::nativeDetail) else null
                ApplicationExitInfo.REASON_ANR -> trace(info)?.let { anrDetail(String(it)) }
                else -> null
            }
            val text = describe(info.reason, info.status, info.importance, info.pss, info.rss, info.description) +
                (where?.let { ". Chỗ lỗi: $it" } ?: "")
            return Exit(text, memoryKill(info.reason, info.status))
        }

        /** Android's low-memory killer: reported as such where the device says so, else as signal 9 (SIGKILL). */
        fun memoryKill(reason: Int, status: Int): Boolean =
            reason == ApplicationExitInfo.REASON_LOW_MEMORY || (reason == ApplicationExitInfo.REASON_SIGNALED && status == 9)

        /** Android's record of a native crash (a tombstone, Android 12+) or of an ANR (thread stacks), at most 1 MB. */
        private fun trace(info: ApplicationExitInfo): ByteArray? = runCatching {
            info.traceInputStream?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                while (out.size() < (1 shl 20)) { val n = input.read(buffer); if (n < 0) break; out.write(buffer, 0, n) }
                out.toByteArray()
            }
        }.getOrNull()

        /**
         * The readable parts of a tombstone (protobuf) that say where the AI engine stopped: an assert or abort message,
         * then the names of the functions of llama.cpp / ggml / the app's JNI in the crashing thread.
         */
        fun nativeDetail(tombstone: ByteArray): String? {
            val runs = mutableListOf<String>()
            val run = StringBuilder()
            for (b in tombstone) {
                val c = b.toInt() and 0xff
                if (c in 0x20..0x7e) run.append(c.toChar()) else { if (run.length >= 6) runs += run.toString(); run.setLength(0) }
            }
            if (run.length >= 6) runs += run.toString()
            val abort = runs.filter { r -> listOf("GGML_ASSERT", "assert", "Abort", "abort message", "failed").any { it in r } && r.length > 10 }
            val frames = runs.filter { r -> r.length < 160 && listOf("ggml", "llama", "Java_com_example", "axt_").any { it in r } && "/" !in r }
            return (abort.take(2) + frames.distinct().take(5)).distinct().takeIf { it.isNotEmpty() }?.joinToString(" | ")?.take(500)
        }

        /** The top of the main thread's stack in an ANR record: what kept the app from answering. */
        fun anrDetail(traces: String): String? {
            val lines = traces.lines()
            val main = lines.indexOfFirst { it.startsWith("\"main\"") }.takeIf { it >= 0 } ?: return null
            return lines.drop(main + 1).takeWhile { it.isNotBlank() }.map { it.trim() }.filter { it.startsWith("at ") }
                .take(4).joinToString(" ← ") { it.removePrefix("at ") }.takeIf { it.isNotEmpty() }?.take(500)
        }

        fun describe(reason: Int, status: Int, importance: Int, pssKb: Long, rssKb: Long, description: String?): String = buildString {
            append(when (reason) {
                ApplicationExitInfo.REASON_LOW_MEMORY -> "Android đóng app vì máy thiếu bộ nhớ"
                ApplicationExitInfo.REASON_CRASH -> "app gặp lỗi"
                ApplicationExitInfo.REASON_CRASH_NATIVE -> "bộ máy AI trong app gặp lỗi (mã C++)"
                ApplicationExitInfo.REASON_ANR -> "app không phản hồi (Android báo ANR)"
                ApplicationExitInfo.REASON_SIGNALED -> "Android dừng app (tín hiệu $status)"
                ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "Android đóng app vì dùng quá nhiều tài nguyên"
                ApplicationExitInfo.REASON_USER_REQUESTED -> "app bị buộc dừng (vuốt khỏi danh sách ứng dụng gần đây hoặc Cài đặt)"
                ApplicationExitInfo.REASON_USER_STOPPED -> "người dùng dừng app"
                ApplicationExitInfo.REASON_EXIT_SELF -> "app tự thoát"
                ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "một thành phần app cần đã dừng"
                ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "app khởi động lỗi"
                ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "quyền của app bị đổi"
                14 -> "Android đóng băng app khi chạy nền"
                15, 16 -> "app được cập nhật hoặc cài lại"
                ApplicationExitInfo.REASON_OTHER -> "Android đóng app (lý do khác)"
                else -> "không rõ (mã $reason)"
            })
            append(when {
                importance <= 0 -> ""
                importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> ", lúc đó app đang mở trên màn hình"
                importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE -> ", lúc đó app chạy nền có thông báo"
                else -> ", lúc đó app ở chế độ nền"
            })
            if (rssKb > 0) append(", app dùng ${rssKb / 1024} MB bộ nhớ")
            description?.trim()?.takeIf { it.isNotEmpty() }?.let { append(" ($it)".take(160)) }
        }
    }
}

/** A05.54: the app's own report of a crash (Java), kept for the next start; Android's record says only "app gặp lỗi". */
object CrashLog {
    private const val NAME = "crash.txt"
    @Volatile private var installed = false

    fun install(dir: File) {
        if (installed) return
        installed = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { File(dir, NAME).writeText(summary(thread.name, error)) }
            previous?.uncaughtException(thread, error)
        }
    }

    /** The exception and where it was thrown (the first frames of this app, else the first frames). */
    fun summary(thread: String, error: Throwable): String {
        val frames = error.stackTrace.filter { it.className.startsWith("com.example.aioffline") }.ifEmpty { error.stackTrace.toList() }
            .take(3).joinToString(" ← ") { "${it.fileName}:${it.lineNumber}" }
        val text = "${error.javaClass.simpleName}: ${error.message.orEmpty().take(200)} · luồng $thread · $frames"
        val cause = generateSequence(error.cause) { it.cause }.lastOrNull()?.let { " · gốc: ${it.javaClass.simpleName}: ${it.message.orEmpty().take(120)}" }
        return (text + cause.orEmpty()).take(600)
    }

    /** The report of the last crash, once (it is deleted); null if none. */
    fun take(dir: File): String? {
        val file = File(dir, NAME)
        if (!file.isFile) return null
        return runCatching { file.readText() }.getOrNull().also { file.delete() }?.takeIf { it.isNotBlank() }
    }

}
