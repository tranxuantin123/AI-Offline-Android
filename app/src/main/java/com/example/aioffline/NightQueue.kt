package com.example.aioffline

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import org.json.JSONObject
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random

internal enum class NightKind(val title: String) {
    PLAN("Lập kế hoạch"), WEB("Đọc web"), CI("GitHub Actions")
}

internal data class NightTask(
    val kind: NightKind, val at: Long, val input: String = "", val repo: String = "", val branch: String = "",
    val sha: String = "", val charging: Boolean = true, val unmetered: Boolean = true,
    val id: Int = Random.nextInt(100_000, Int.MAX_VALUE), val result: String = "", val attempts: Int = 0
) {
    val pending get() = result.isBlank()
    val label get() = if (kind == NightKind.CI) "$repo @ $branch" else input
    fun allowed(p: PermissionSettings, auto: Boolean, mode: AssistantMode): Boolean =
        auto && mode == AssistantMode.OFFLINE && p.allows(AiPermission.INTERNET) &&
            (kind != NightKind.CI || p.allows(AiPermission.GITHUB))
    fun valid(): Boolean = when (kind) {
        NightKind.CI -> GitHubClient.isValidRepo(repo) && branch.isNotBlank() && branch.length <= 255 &&
            (sha.isEmpty() || sha.matches(Regex("[0-9a-f]{40}")))
        NightKind.WEB -> AutoPlan.plan(input, false) != null
        NightKind.PLAN -> input.isNotBlank() && input.length <= 600
    }

    fun encode() = JSONObject().put("kind", kind.name).put("at", at).put("input", input)
        .put("repo", repo).put("branch", branch).put("sha", sha).put("id", id)
        .put("charging", charging).put("unmetered", unmetered).put("result", result.take(4800))
        .put("attempts", attempts).toString()

    companion object {
        fun decode(text: String?): NightTask? = runCatching {
            val o = JSONObject(text ?: return null)
            NightTask(NightKind.valueOf(o.getString("kind")), o.getLong("at"), o.getString("input"),
                o.getString("repo"), o.getString("branch"), o.getString("sha"), o.getBoolean("charging"),
                o.getBoolean("unmetered"), o.getInt("id"), o.getString("result"), o.optInt("attempts"))
        }.getOrNull()

        fun nextTime(hhmm: String, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Long? {
            if (!hhmm.matches(Regex("""(?:[01]\d|2[0-3]):[0-5]\d"""))) return null
            val local = Instant.ofEpochMilli(now).atZone(zone)
            val today = local.toLocalDate().atTime(LocalTime.parse(hhmm)).atZone(zone)
            return (if (today > local) today else today.plusDays(1)).toInstant().toEpochMilli()
        }
    }
}

/** Work is one-shot. JobInfo contains only an opaque number. No chat, token or code in system extras. */
internal class NightQueue(private val context: Context) {
    private val prefs = context.getSharedPreferences("a05_night", Context.MODE_PRIVATE)
    private val scheduler get() = context.getSystemService(JobScheduler::class.java)
    fun rows() = prefs.all.values.mapNotNull { NightTask.decode(it as? String) }.sortedByDescending { it.at }
    fun find(id: Int) = NightTask.decode(prefs.getString(id.toString(), null))
    fun permitted(row: NightTask): Boolean {
        val settings = UiPrefs(context)
        return row.allowed(PermissionStore(context).load(), settings.autoOn, settings.mode)
    }
    fun active(row: NightTask) = find(row.id)?.pending == true && permitted(row)

    fun add(row: NightTask): String? = synchronized(guard) {
        if (!row.valid() || !row.pending || row.at <= 0 || !permitted(row)) return "Kiểm tra nội dung, AI tự hành và quyền truy cập."
        val tasks = rows()
        if (tasks.size >= 12) return "Đã lưu 12 mục. Hãy xóa kết quả cũ để thêm lịch."
        if (tasks.any { it.id == row.id || (it.pending && it.label == row.label && it.kind == row.kind && it.at == row.at) })
            return "Lịch này đã có."
        val saved = runCatching {
            val network = when {
                row.kind == NightKind.PLAN -> JobInfo.NETWORK_TYPE_NONE
                row.unmetered -> JobInfo.NETWORK_TYPE_UNMETERED
                else -> JobInfo.NETWORK_TYPE_ANY
            }
            val job = JobInfo.Builder(row.id, ComponentName(context, NightService::class.java))
                .setMinimumLatency((row.at - System.currentTimeMillis()).coerceAtLeast(1000))
                .setRequiredNetworkType(network).setRequiresCharging(row.charging)
                .setRequiresBatteryNotLow(true).setPersisted(true)
                .setBackoffCriteria(120_000, JobInfo.BACKOFF_POLICY_LINEAR).build()
            prefs.edit().putString(row.id.toString(), row.encode()).apply()
            scheduler.schedule(job) == JobScheduler.RESULT_SUCCESS
        }.getOrDefault(false)
        if (saved) null else {
            prefs.edit().remove(row.id.toString()).apply()
            "Android chưa nhận lịch. Hãy thử lại."
        }
    }

    fun cancel(id: Int) = synchronized(guard) {
        prefs.edit().remove(id.toString()).apply()
        scheduler.cancel(id)
    }

    fun finish(row: NightTask, result: String): Boolean = synchronized(guard) {
        if (find(row.id) != row || !row.pending) return false
        prefs.edit().putString(row.id.toString(), row.copy(result = result.ifBlank { "Chưa có kết quả." }).encode()).apply()
        true
    }

    fun begin(id: Int, now: Long): NightTask? = synchronized(guard) {
        val row = find(id)?.takeIf { it.pending } ?: return null
        val error = when {
            !row.valid() || !permitted(row) -> "Đã bỏ qua do thay đổi quyền hoặc chế độ."
            row.at > now || now - row.at > 12 * 3600_000L -> "Giờ hẹn đã thay đổi hoặc quá hạn."
            row.attempts >= 4 -> "Hết lượt chờ. Hãy kiểm tra lại thủ công."
            else -> null
        }
        if (error != null) { finish(row, error); return null }
        row.copy(attempts = row.attempts + 1).also { prefs.edit().putString(id.toString(), it.encode()).apply() }
    }
    private companion object { val guard = Any() }
}
