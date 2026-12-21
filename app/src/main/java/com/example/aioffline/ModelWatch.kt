package com.example.aioffline

import java.io.File

/**
 * A05.56 (Tín 07:48: "python" → "Android dừng app (tín hiệu 9)", the AI had written nothing, and the message could not say
 * which model was running). While the AI in the app runs, a small file says which model, what it is doing (nạp, đọc yêu
 * cầu, viết), the memory Android says is free and the app's own memory, updated every [EVERY_MS]. If Android closes the app
 * meanwhile, the next start reads it ([recover]): the message names the model, and a model that got the app closed is not
 * chosen again in the same conditions (EmbeddedModels.closedWhileRunning, DeviceBudget.choose).
 *
 * One line: "pid slot stamp bytes phase freeAtStart freeNow rss started model" (memory in MB, -1 unknown; the model's name
 * is the rest of the line). A record written by this same process is never "recovered".
 */
internal class ModelWatch(
    dir: File,
    private val pid: Int = android.os.Process.myPid(),
    private val freeMb: () -> Long = { -1L },
    private val rssMb: () -> Long = ::ownRssMb,
    private val every: Long = EVERY_MS
) {
    data class Record(val slot: ModelSlot, val stamp: Long, val bytes: Long, val phase: String, val freeAtStart: Long,
                      val freeNow: Long, val rss: Long, val started: Long, val model: String)

    private val file = File(dir, NAME)
    private var current: Record? = null
    private var generation = 0

    /** A model starts working: [phase] is [LOAD] when it is read from its file first, else [READ]. */
    @Synchronized fun start(slot: ModelSlot, stamp: Long, bytes: Long, model: String, phase: String,
                            now: Long = System.currentTimeMillis()) {
        val free = read(freeMb)
        current = Record(slot, stamp, bytes, phase, free, free, read(rssMb), now, model.replace('\n', ' ').take(40))
        write()
        val mine = ++generation
        if (every > 0) Thread({ tick(mine) }, "model-watch").apply { isDaemon = true; start() }
    }

    @Synchronized fun phase(phase: String) {
        val record = current ?: return
        if (record.phase == phase) return
        current = record.copy(phase = phase, freeNow = read(freeMb), rss = read(rssMb))
        write()
    }

    /** The model stopped working (answered, stopped or failed): nothing to recover. */
    @Synchronized fun end() {
        generation++
        current = null
        file.delete()
    }

    private fun tick(mine: Int) {
        while (true) {
            try { Thread.sleep(every) } catch (_: InterruptedException) { return }
            synchronized(this) {
                if (generation != mine) return
                current = current?.copy(freeNow = read(freeMb), rss = read(rssMb)) ?: return
                write()
            }
        }
    }

    /** What another process left: the model that was running when the app was closed, once; null if none. */
    @Synchronized fun recover(): Record? {
        if (!file.isFile) return null
        val line = runCatching { file.readText() }.getOrNull()?.lineSequence()?.firstOrNull()?.split(' ', limit = 10)
        if (line?.getOrNull(0)?.toIntOrNull() == pid) return null
        file.delete()
        if (line == null || line.size < 9) return null
        val slot = runCatching { ModelSlot.valueOf(line[1]) }.getOrNull() ?: return null
        val numbers = listOf(2, 3, 5, 6, 7, 8).map { line[it].toLongOrNull() ?: return null }
        return Record(slot, numbers[0], numbers[1], line[4], numbers[2], numbers[3], numbers[4], numbers[5], line.getOrElse(9) { "" })
    }

    private fun read(value: () -> Long): Long = runCatching { value() }.getOrDefault(-1L)

    private fun write() {
        val r = current ?: return
        runCatching {
            val tmp = File(file.parentFile, "$NAME.tmp")
            tmp.writeText("$pid ${r.slot} ${r.stamp} ${r.bytes} ${r.phase} ${r.freeAtStart} ${r.freeNow} ${r.rss} ${r.started} ${r.model}")
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        }
    }

    companion object {
        const val NAME = "model-watch.txt"
        const val EVERY_MS = 2_000L
        const val LOAD = "load"
        const val READ = "read"
        const val WRITE = "write"

        /** The app's resident memory (MB): its own memory and the parts of the model file it holds. */
        fun ownRssMb(): Long {
            val pages = File("/proc/self/statm").readText().trim().split(' ')[1].toLong()
            val page = runCatching { android.system.Os.sysconf(android.system.OsConstants._SC_PAGESIZE) }.getOrNull()?.takeIf { it > 0 } ?: 4096L
            return pages * page / (1024 * 1024)
        }

        private fun label(slot: ModelSlot) = if (slot == ModelSlot.CHAT) "Trò chuyện" else "Lập trình"

        /** What the app does after Android closed it while [slot]'s model ran (EmbeddedModels.closedWhileRunning). */
        fun avoided(slot: ModelSlot, status: EmbeddedStatus): String {
            val other = if (slot == ModelSlot.CHAT) ModelSlot.CODER else ModelSlot.CHAT
            val again = DeviceBudget.mb(status.closedAt(slot) + DeviceBudget.CLOSED_MARGIN)
            return if (status.bytes(other) > 0 && status.need(other) < status.need(slot))
                "Từ giờ, khi RAM trống dưới $again MB, app dùng mô hình ${label(other)} (cần ít RAM hơn) thay cho mô hình ${label(slot)}, " +
                    "để app không bị đóng nữa. Muốn dùng lại ngay: Cài đặt → Qwen trong ứng dụng → Dùng lại."
            else "Hãy đóng bớt ứng dụng khác trước khi dùng mô hình ${label(slot)} (nên có RAM trống từ $again MB), hoặc nhập mô hình nhỏ hơn."
        }

        /** For the message: "đang nạp mô hình Lập trình (Qwen3.5, tệp 6.9 GB)", what the app used and what was free. */
        fun describe(r: Record): String = buildString {
            append(when (r.phase) {
                LOAD -> "đang nạp"
                READ -> "đang đọc yêu cầu bằng"
                WRITE -> "đang viết bằng"
                else -> "đang chạy"
            })
            append(" mô hình ").append(label(r.slot))
            val size = if (r.bytes > 0) String.format(java.util.Locale.US, "tệp %.1f GB", r.bytes / 1e9) else null
            listOfNotNull(r.model.takeIf { it.isNotBlank() }, size).takeIf { it.isNotEmpty() }?.let { append(" (${it.joinToString(", ")})") }
            if (r.rss > 0) append(", app dùng ${r.rss} MB")
            if (r.freeNow > 0) append(", RAM trống ${r.freeNow} MB")
        }
    }
}
