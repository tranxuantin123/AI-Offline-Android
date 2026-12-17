package com.example.aioffline

import org.json.JSONObject

/** Result of one command run by the Termux gateway (/run). [error] is set when nothing ran. */
internal data class RunResult(
    val output: String = "",
    val exit: Int? = null,
    val timedOut: Boolean = false,
    val ms: Long = 0,
    val cwd: String? = null,
    val home: String? = null,
    val error: String? = null,
    val stopped: Boolean = false
)

/** Something attached to the next chat message (a GitHub file, a terminal result); used once. */
/** [needs] null: content the user picked themselves (e.g. a photo), no AI permission needed. */
internal class ChatAttachment(val label: String, val needs: AiPermission?, val prompt: (String) -> String)

internal object Terminal {
    const val DEFAULT_TIMEOUT = 300
    /** Choices for how long one command may run, in seconds (the gateway allows up to 1800). */
    val TIMEOUTS = listOf(60, 300, 900, 1800)
    fun timeoutLabel(seconds: Int) = if (seconds < 60) "$seconds giây" else "${seconds / 60} phút"
    const val NOT_ENABLED = "Cổng Termux chưa bật chạy lệnh. Trong Termux chạy: ai-on --allow-run"

    fun parse(code: Int, body: String?): RunResult = when (code) {
        200 -> runCatching {
            val o = JSONObject(body.orEmpty())
            RunResult(
                o.optString("output"), if (o.has("exit") && !o.isNull("exit")) o.optInt("exit") else null,
                o.optBoolean("timed_out"), o.optLong("ms"),
                o.optString("cwd").ifEmpty { null }, o.optString("home").ifEmpty { null },
                stopped = o.optBoolean("stopped")
            )
        }.getOrElse { RunResult(error = "Cổng Termux trả kết quả lỗi.") }
        401 -> RunResult(error = "Chưa ghép nối với cổng Termux. Mở Cài đặt → Kết nối.")
        403 -> RunResult(error = NOT_ENABLED)
        409 -> RunResult(error = "Đang chạy lệnh khác, chờ lệnh đó xong.")
        400 -> RunResult(error = "Lệnh không hợp lệ (tối đa 2000 ký tự).")
        else -> RunResult(error = "Cổng Termux báo lỗi $code.")
    }

    /** Shows the working directory the way Termux does: home as "~". */
    fun label(cwd: String?, home: String?): String = when {
        cwd == null -> "~"
        home != null && cwd == home -> "~"
        home != null && cwd.startsWith("$home/") -> "~" + cwd.removePrefix(home)
        else -> cwd
    }

    /** Lines of a ```bash block from the AI, without "$ " prompts. */
    fun commandFrom(code: String): String = code.lines().joinToString("\n") { it.removePrefix("$ ") }.trim()

    fun isShell(language: String) = language.lowercase() in setOf("bash", "sh", "shell", "console", "termux", "zsh")

    /** Command and the tail of its output (errors are usually at the end), within the gateway's 2000-character limit. */
    fun prompt(command: String, result: RunResult, question: String): String {
        val out = result.error ?: result.output
        val tail = if (out.length > 1300) "…\n" + out.takeLast(1300) else out
        val status = when {
            result.stopped -> "đã dừng"
            result.timedOut -> "quá thời gian, đã dừng"
            result.exit != null -> "mã thoát ${result.exit}"
            else -> "không chạy được"
        }
        return "Lệnh Termux: ${command.take(200)}\nKết quả ($status):\n```\n$tail\n```\n\nCâu hỏi: ${question.take(300)}"
    }
}

/** Lets the AI work in Terminal: it answers with one ```bash block to run, sees the result, and continues. */
internal object TerminalAgent {
    const val MAX_COMMANDS = 5
    private val BLOCK = Regex("```(bash|sh|shell|termux|console|zsh)?[ \\t]*\\n([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
    private val DESTRUCTIVE = Regex("(^|[;&|]\\s*|\\s)(rm|rmdir|dd|mkfs\\S*|shred|truncate|mv)\\s|git\\s+(reset\\s+--hard|clean)|chmod\\s+-R|(^|[^>2&])>(?!>|&)\\s*[^\\s/&]")
    private val INSTALLS = Regex("\\b(pkg|apt|apt-get)\\s+(install|upgrade|reinstall|remove|uninstall)|\\bpip3?\\s+install|\\bnpm\\s+(i|install)\\b|\\bgem\\s+install|\\bcargo\\s+install")

    fun commandIn(reply: String): String? =
        BLOCK.find(reply)?.groupValues?.get(2)?.let { Terminal.commandFrom(it) }?.takeIf { it.isNotBlank() }

    fun isDestructive(command: String) = DESTRUCTIVE.containsMatchIn(command)
    fun installs(command: String) = INSTALLS.containsMatchIn(command)

    private const val RULES = "Quy tắc: nếu cần chạy lệnh, trả lời ngắn và đặt ĐÚNG MỘT lệnh trong khối ```bash. " +
        "Lệnh không tương tác (thêm -y khi cài gói, không dùng sudo, nano, vim, top). " +
        "Khi đã đủ thông tin, trả lời kết quả bằng tiếng Việt và KHÔNG kèm khối lệnh."

    fun firstPrompt(task: String, cwd: String) =
        "Bạn điều khiển Terminal Termux trên Android (bash, thư mục hiện tại: $cwd).\nNhiệm vụ: ${task.take(500)}\n$RULES"

    /** Next turn: the task, the commands run so far and the latest output (its end), within 2000 characters. */
    fun nextPrompt(task: String, done: List<Pair<String, RunResult>>): String {
        val (last, result) = done.last()
        val out = (result.error ?: result.output).trimEnd()
        val tail = if (out.length > 900) "…\n" + out.takeLast(900) else out.ifEmpty { "(không có kết quả in ra)" }
        val history = done.dropLast(1).takeLast(3).joinToString("\n") { (c, r) -> "- ${c.take(80)} (mã thoát ${r.exit})" }
        val limit = if (done.size >= MAX_COMMANDS) "Đã hết lượt chạy lệnh: chỉ trả lời kết quả, không kèm khối lệnh." else RULES
        return "Nhiệm vụ: ${task.take(400)}\n" + (if (history.isNotEmpty()) "Đã chạy trước đó:\n$history\n" else "") +
            "Lệnh vừa chạy: ${last.take(200)} (${status(result)})\nKết quả:\n```\n$tail\n```\n$limit"
    }

    fun status(r: RunResult) = when {
        r.error != null -> "không chạy được"
        r.stopped -> "đã dừng"
        r.timedOut -> "quá thời gian"
        else -> "mã thoát ${r.exit}"
    }

    /** What the chat shows for one run: the command and the end of its output. */
    fun resultMessage(command: String, r: RunResult): String {
        val out = (r.error ?: r.output).trimEnd()
        val shown = if (out.length > 1500) "…\n" + out.takeLast(1500) else out.ifEmpty { "(không có kết quả in ra)" }
        return "```text\n$ ${command.take(300)}\n$shown\n```"
    }
}
