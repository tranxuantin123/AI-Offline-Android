package com.example.aioffline

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobParameters
import android.app.job.JobService
import android.content.Intent
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Deliberately no agent, shell, publication, paid API, installer or automatic code execution here. */
internal class NightService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val running = mutableMapOf<Int, Job>()
    private val serial = Mutex()
    private val queue by lazy { NightQueue(applicationContext) }

    override fun onStartJob(params: JobParameters): Boolean {
        val id = params.jobId
        running.remove(id)?.cancel()
        running[id] = scope.launch(start = CoroutineStart.LAZY) {
            val row = withContext(Dispatchers.IO) { queue.begin(id, System.currentTimeMillis()) }
            var retry = false
            if (row != null) {
                val text = try {
                    withTimeoutOrNull(240_000L) {
                        serial.withLock { withContext(Dispatchers.IO) { execute(row) } }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) { "Chưa đọc được dữ liệu. Kiểm tra kết nối và quyền truy cập." }
                ensureActive()
                retry = text == null && row.attempts < 4 && queue.active(row)
                if (!retry) {
                    val result = if (!queue.permitted(row)) "Quyền đã thay đổi, kết quả không được lưu."
                        else text ?: "Hết thời gian chờ. Hãy kiểm tra lại khi máy sẵn sàng."
                    if (queue.finish(row, result)) notifyReady()
                }
            }
            running.remove(id)
            jobFinished(params, retry)
        }.also { it.start() }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running.remove(params.jobId)?.cancel()
        // Android may interrupt the job when charging or network constraints stop being met.
        return queue.find(params.jobId)?.pending == true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    /** A null result requests bounded backoff for read-only work. */
    private suspend fun execute(row: NightTask): String? {
        val job = currentCoroutineContext()
        fun allowed() = job.isActive && queue.active(row)
        if (!allowed()) return "Đã dừng."
        if (row.kind == NightKind.CI) {
            val token = SecretBox(this, "github_secret", "github_token_v1").load()
            val report = GitHubClient(token).buildReport(row.repo, row.branch, row.sha.ifBlank { null }, ::allowed)
            if (report.state in setOf(BuildState.MISSING, BuildState.RUNNING) && row.attempts < 4) return null
            return report.summary + "\n" + report.url
        }
        val models = EmbeddedModels.get(applicationContext)
        val research = if (row.kind == NightKind.WEB) {
            val plan = AutoPlan.plan(row.input, false) ?: return "Chủ đề chưa phù hợp để gửi đi."
            PublicResearch.fetch(plan, ::allowed).also { if (it.results.isEmpty()) return null }
        } else null
        val sources = research?.results.orEmpty().joinToString("\n") { "${it.title} · ${it.url}" }
        val prompt = research?.prompt(row.input)
            ?: "Chia việc thành các bước bằng tiếng Việt. Ghi cách kiểm chứng và phần cần hỏi chủ máy. Chỉ lập kế hoạch. Yêu cầu: ${row.input}"
        if (!allowed()) return "Đã dừng."
        if (!models.enabled || !models.status().configured) {
            return if (research != null) research.results.joinToString("\n\n") { "${it.title}\n${it.extract.take(500)}\n${it.url}" }
                else "Hãy nhập GGUF và chọn Qwen trực tiếp để lập kế hoạch trên máy."
        }
        val budget = DeviceBudget.read(this)
        budget.stopReason?.let { return if (row.attempts < 4) null else it }
        val reply = models.inferWhile(false, listOf(Turn("user", prompt)), {}, ::allowed)
        return if (reply.text == null && row.attempts < 4) null
            else ((reply.text ?: reply.error).take(3100) + "\n" + sources).trim()
    }

    private fun notifyReady() {
        runCatching {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = "a05_schedule"
            manager.createNotificationChannel(NotificationChannel(channel, "Kết quả nhiệm vụ", NotificationManager.IMPORTANCE_LOW))
            val open = PendingIntent.getActivity(this, 29, Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE)
            manager.notify(529, Notification.Builder(this, channel).setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentTitle("A XT AI đã cập nhật nhiệm vụ").setContentText("Xem trong Chat → + → Nhiệm vụ.")
                .setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).setContentIntent(open).build())
        }
    }
}
