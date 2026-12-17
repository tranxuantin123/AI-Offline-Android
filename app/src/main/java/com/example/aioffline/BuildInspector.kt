package com.example.aioffline

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

internal enum class BuildState(val label: String) {
    MISSING("Chưa tìm thấy lượt chạy"), RUNNING("Đang chờ GitHub Actions"),
    PASSED("Quy trình đã đạt"), FAILED("Quy trình bị lỗi"), OTHER("Chưa xác nhận đạt")
}

internal data class BuildReport(val sha: String, val state: BuildState, val url: String = "",
    val diagnostic: String = "", val apk: Boolean = false) {
    val summary: String get() = (if (apk) "Bản dựng A05" else "GitHub Actions") +
        " · ${sha.take(7)} · ${state.label}" +
        if (state != BuildState.FAILED) "" else "\n" + diagnostic.ifEmpty { "Chưa có chú thích chỉ rõ lỗi trong mã." }
    fun repair(): String? = diagnostic.takeIf { state == BuildState.FAILED && it.isNotBlank() }?.let {
        "Đọc tệp và kiểm tra lỗi $it. Chỉ đề xuất sửa mã tối thiểu có căn cứ. Không sửa quy trình, không tự gửi. Nếu thiếu dữ liệu hãy dừng."
    }
}

/** Never download logs/artifacts or follow URLs in a workflow. Only a validated path, line
 * and locally classified error reach Qwen. A red build alone is not a repair instruction. */
internal object BuildInspector {
    private fun JSONArray?.objects() = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
    private val code = Regex("""(?:[A-Za-z0-9_-][A-Za-z0-9_.-]{0,59}/){0,18}[A-Za-z0-9_-][A-Za-z0-9_.-]{0,64}\.(?:kt|kts|java|cpp|h|py|js|ts|xml)""")

    fun diagnostic(row: JSONObject): String? {
        val path = row.optString("path")
        val line = row.optInt("start_line")
        if (row.optString("annotation_level") != "failure" || path.length > 140 ||
            !code.matches(path) || line !in 1..1_000_000 || GitHubClient.isProtectedPath(path)) return null
        val message = row.optString("message").take(1600).lowercase()
        val reason = when {
            "unresolved reference" in message || "cannot find symbol" in message -> "không tìm thấy ký hiệu"
            "type mismatch" in message || "incompatible types" in message -> "sai kiểu dữ liệu"
            "assert" in message || "expected:" in message -> "kiểm thử sai kết quả"
            "syntax" in message || "expecting" in message -> "sai cú pháp"
            "nullpointer" in message || "nullable" in message -> "giá trị null"
            "duplicate" in message || "conflicting overloads" in message -> "khai báo trùng"
            else -> "cần kiểm tra"
        }
        return "$reason tại $path dòng $line"
    }

    fun inspect(repo: String, branch: String, sha: String, read: (String) -> String): BuildReport {
        if (!sha.matches(Regex("[a-f0-9]{40}"))) throw GhException("Mã phiên bản không hợp lệ.")
        val base = "/repos/$repo"
        val filter = "branch=" + URLEncoder.encode(branch, "UTF-8") + "&head_sha=$sha&per_page=30"
        val rows = JSONObject(read("$base/actions/runs?$filter")).optJSONArray("workflow_runs").objects()
            .filter { it.optString("head_sha") == sha && it.optString("head_branch") == branch &&
                it.optLong("id") > 0 && it.optJSONObject("head_repository")?.optString("full_name")?.equals(repo, true) != false }
            .sortedByDescending { it.optLong("id") }
        val build = rows.firstOrNull { it.optString("path") == ".github/workflows/a05-apk.yml" }
        val run = build ?: rows.firstOrNull() ?: return BuildReport(sha, BuildState.MISSING)
        val id = run.optLong("id")
        val state = when {
            run.optString("status") != "completed" -> BuildState.RUNNING
            run.optString("conclusion") == "success" -> BuildState.PASSED
            run.optString("conclusion") == "failure" -> BuildState.FAILED
            else -> BuildState.OTHER
        }
        val result = BuildReport(sha, state, "https://github.com/$repo/actions/runs/$id", apk = build != null)
        if (state != BuildState.FAILED) return result
        return try {
            val jobs = JSONObject(read("$base/actions/runs/$id/jobs?filter=latest&per_page=50")).optJSONArray("jobs").objects()
            for (job in jobs.filter { it.optString("conclusion") == "failure" && it.optString("head_sha") == sha }.take(3)) {
                val checkId = job.optString("check_run_url").substringAfterLast('/').toLongOrNull()?.takeIf { it > 0 } ?: continue
                val rowsOfCheck = JSONArray(read("$base/check-runs/$checkId/annotations?per_page=50"))
                val problem = rowsOfCheck.objects().firstNotNullOfOrNull(::diagnostic) ?: continue
                return result.copy(diagnostic = problem)
            }
            result
        } catch (_: GhException) { result } // Actions read access need not include Checks
    }
}
