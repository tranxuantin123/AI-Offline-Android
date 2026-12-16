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
    val error: String? = null
)

/** Something attached to the next chat message (a GitHub file, a terminal result); used once. */
internal class ChatAttachment(val label: String, val needs: AiPermission, val prompt: (String) -> String)

internal object Terminal {
    const val DEFAULT_TIMEOUT = 120
    const val NOT_ENABLED = "Cổng Termux chưa bật chạy lệnh. Trong Termux chạy: ai-on --allow-run"

    fun parse(code: Int, body: String?): RunResult = when (code) {
        200 -> runCatching {
            val o = JSONObject(body.orEmpty())
            RunResult(
                o.optString("output"), if (o.has("exit") && !o.isNull("exit")) o.optInt("exit") else null,
                o.optBoolean("timed_out"), o.optLong("ms"),
                o.optString("cwd").ifEmpty { null }, o.optString("home").ifEmpty { null }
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
            result.timedOut -> "quá thời gian, đã dừng"
            result.exit != null -> "mã thoát ${result.exit}"
            else -> "không chạy được"
        }
        return "Lệnh Termux: ${command.take(200)}\nKết quả ($status):\n```\n$tail\n```\n\nCâu hỏi: ${question.take(300)}"
    }
}
