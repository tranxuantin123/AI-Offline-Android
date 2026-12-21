package com.example.aioffline

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL
import java.io.ByteArrayOutputStream

internal data class GatewayStatus(val reachable: Boolean, val localReady: Boolean, val gptConfigured: Boolean, val runEnabled: Boolean = false, val reachInstalled: Boolean? = null)
internal class GatewayClient(private val pairing: String) : ModelGateway {
    companion object {
        private const val BASE = "http://127.0.0.1:18787"
        private const val BRIDGE_HEALTH = "http://127.0.0.1:8765/health"
        private const val MAX_BODY = 65536
        private fun connection(url: String): HttpURLConnection = (URL(url).openConnection(Proxy.NO_PROXY) as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 2000
            readTimeout = 120000
            useCaches = false
        }
        fun bridgeHealth(): Boolean = runCatching {
            val c = connection(BRIDGE_HEALTH)
            try { c.readTimeout = 2500; c.requestMethod = "GET"; c.responseCode == 200 }
            finally { c.disconnect() }
        }.getOrDefault(false)
        /** Asks a freshly started gateway for its pairing token (accepted once, within its pairing window). */
        fun pair(): String? = runCatching {
            val c = connection("$BASE/pair")
            try {
                val body = "{}".toByteArray(Charsets.UTF_8)
                c.requestMethod = "POST"; c.readTimeout = 3500; c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.setFixedLengthStreamingMode(body.size)
                c.outputStream.use { it.write(body) }
                if (c.responseCode != 200) return@runCatching null
                readJson(c).optString("token").takeIf { it.matches(Regex("[A-Za-z0-9_-]{24,100}")) }
            } finally { c.disconnect() }
        }.getOrNull()
        private fun readJson(c: HttpURLConnection): JSONObject {
            val output = ByteArrayOutputStream()
            c.inputStream.use { input ->
                val buffer = ByteArray(4096)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    require(output.size() + n <= MAX_BODY)
                    output.write(buffer, 0, n)
                }
            }
            return JSONObject(output.toString(Charsets.UTF_8.name()))
        }
    }
    private fun request(path: String, body: JSONObject? = null): JSONObject? {
        if (!pairing.matches(Regex("[A-Za-z0-9_-]{24,100}"))) return null
        val c = connection(BASE + path)
        try {
            c.setRequestProperty("Authorization", "Bearer $pairing")
            c.setRequestProperty("Accept", "application/json")
            if (body == null) { c.requestMethod = "GET"; c.readTimeout = 3500 }
            else {
                val bytes = body.toString().toByteArray(Charsets.UTF_8)
                require(bytes.size <= 32768)
                c.requestMethod = "POST"; c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.setFixedLengthStreamingMode(bytes.size)
                c.outputStream.use { it.write(bytes) }
            }
            if (c.responseCode != 200) return null
            return readJson(c)
        } finally { c.disconnect() }
    }
    /** Dedicated public-reader endpoint; never sends history, project contents or arbitrary shell. */
    fun reach(query: ReachRequest): ReachResult = runCatching {
        AgentReach.result(request("/reach", query.json()))
    }.getOrElse { AgentReach.result(null) }

    /** Runs one command in Termux; the gateway only accepts it when started with --allow-run. */
    fun run(command: String, cwd: String?, timeoutSeconds: Int = Terminal.DEFAULT_TIMEOUT): RunResult {
        if (!pairing.matches(Regex("[A-Za-z0-9_-]{24,100}"))) return Terminal.parse(401, null)
        return runCatching {
            val c = connection("$BASE/run")
            try {
                val body = JSONObject().put("command", command).put("timeout", timeoutSeconds)
                    .apply { if (cwd != null) put("cwd", cwd) }.toString().toByteArray(Charsets.UTF_8)
                c.requestMethod = "POST"; c.doOutput = true; c.readTimeout = (timeoutSeconds + 20) * 1000
                c.setRequestProperty("Authorization", "Bearer $pairing")
                c.setRequestProperty("Content-Type", "application/json")
                c.setFixedLengthStreamingMode(body.size)
                c.outputStream.use { it.write(body) }
                val code = c.responseCode
                Terminal.parse(code, if (code == 200) readJson(c).toString() else null)
            } finally { c.disconnect() }
        }.getOrElse { RunResult(error = "Không kết nối được cổng Termux. Mở Termux và chạy: ai-on --allow-run") }
    }

    /** Interrupts the command now running (like Ctrl+C). */
    fun stopRun(): Boolean = runCatching { request("/run-stop", JSONObject())?.optBoolean("stopped") == true }.getOrDefault(false)

    fun status(): GatewayStatus = runCatching {
        val data = request("/status") ?: return GatewayStatus(false, false, false)
        GatewayStatus(data.optBoolean("ok"), data.optBoolean("local_ready"), data.optBoolean("gpt_configured"), data.optBoolean("run_enabled"), if (data.has("reach_installed")) data.optBoolean("reach_installed") else null)
    }.getOrDefault(GatewayStatus(false, false, false))
    override fun chatStreaming(turns: List<Turn>, onPartial: (String) -> Unit): ModelResult {
        if (!pairing.matches(Regex("[A-Za-z0-9_-]{24,100}"))) return ModelResult(error = "Chưa ghép nối cổng AI.")
        val messages = JSONArray()
        turns.forEach { messages.put(JSONObject().put("role", it.role).put("content", it.text)) }
        val body = JSONObject().put("source", "local").put("messages", messages).toString().toByteArray(Charsets.UTF_8)
        val c = connection(BASE + "/chat-stream")
        val partial = StringBuilder()
        fun interrupted(error: String): ModelResult = if (partial.isNotBlank())
            ModelResult(partial.toString().trim() + "\n\n[Phản hồi bị gián đoạn]") else ModelResult(error = error)
        try {
            require(body.size <= 32768)
            c.setRequestProperty("Authorization", "Bearer $pairing")
            c.setRequestProperty("Accept", "application/x-ndjson")
            c.requestMethod = "POST"; c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setFixedLengthStreamingMode(body.size)
            c.outputStream.use { it.write(body) }
            val code = c.responseCode
            // Old gateway: safe fallback only when the stream endpoint does not exist.
            if (code == 404) { c.disconnect(); return chat("local", turns) }
            if (code != 200) return ModelResult(error = "Chưa kết nối được cổng AI. Kiểm tra ghép nối trong Termux.")
            c.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                var total = 0
                while (true) {
                    val line = reader.readLine() ?: break
                    total += line.length
                    require(total <= 131072 && line.length <= MAX_BODY)
                    val frame = JSONObject(line)
                    if (frame.has("delta")) {
                        val delta = frame.optString("delta", "")
                        require(partial.length + delta.length <= 8000)
                        partial.append(delta)
                        onPartial(partial.toString())
                    } else {
                        if (frame.optBoolean("ok")) {
                            val text = frame.optString("text", "").take(8000)
                            if (text.isNotBlank()) return ModelResult(text)
                        }
                        return interrupted(when (frame.optString("error")) {
                            "local_unavailable" -> "Mô hình GGUF ngoại tuyến chưa chạy."
                            "busy" -> "AI đang xử lý yêu cầu khác."
                            else -> "Mô hình không trả lời được lúc này."
                        })
                    }
                }
            }
            return interrupted("Không nhận được phản hồi hoàn chỉnh từ cổng AI.")
        } catch (_: Exception) { return interrupted("Không nhận được phản hồi từ cổng AI.") }
        finally { c.disconnect() }
    }
    override fun chat(source: String, turns: List<Turn>): ModelResult = runCatching {
        if (source != "local" && source != "gpt") return ModelResult(error = "Chế độ không hợp lệ.")
        val messages = JSONArray()
        turns.forEach { messages.put(JSONObject().put("role", it.role).put("content", it.text)) }
        val data = request("/chat", JSONObject().put("source", source).put("messages", messages))
            ?: return ModelResult(error = "Chưa kết nối được cổng AI. Kiểm tra ghép nối trong Termux.")
        val reply = data.optString("text", "").take(8000)
        if (data.optBoolean("ok") && reply.isNotBlank()) ModelResult(reply)
        else ModelResult(error = when (data.optString("error")) {
            "local_unavailable" -> "Mô hình GGUF ngoại tuyến chưa chạy."
            "gpt_unconfigured" -> "GPT chưa được thiết lập trong cổng AI."
            "gpt_limit" -> "Đã đạt giới hạn lượt GPT của phiên này."
            "busy" -> "AI đang xử lý yêu cầu khác."
            else -> "Mô hình không trả lời được lúc này."
        })
    }.getOrElse { ModelResult(error = "Không nhận được phản hồi từ cổng AI.") }
}
