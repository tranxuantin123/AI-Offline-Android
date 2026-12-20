package com.example.aioffline

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal const val COMMUNITY_SOURCE = "GitHub · tham khảo"

/** Only these public search terms leave the phone. Never send the request, a path or a fragment of a project. */
internal enum class CodeTopic(val label: String, val query: String, words: String) {
    COMPOSE("Android Compose", "jetpack compose language:Kotlin", "compose|android|kotlin"),
    PYGAME("Pygame", "pygame game language:Python", "pygame"),
    PYTHON("Python", "python examples language:Python", "python"),
    SNAKE("Rắn săn mồi", "snake game language:JavaScript", "ran san moi|snake"),
    BRICKS("Bắn gạch", "breakout game language:JavaScript", "ban gach|pha gach|breakout"),
    BIRD("Chim bay", "bird game canvas language:JavaScript", "chim bay|flappy"),
    CARDS("Lật thẻ", "memory game language:JavaScript", "lat the|ghep cap"),
    BOARD("Cờ ca rô", "tic tac toe language:JavaScript", "co caro|ca ro|tic tac toe"),
    PLATFORM("Game đi cảnh", "platformer canvas language:JavaScript", "di canh|platformer|nhay qua"),
    SHOOTER("Bắn súng", "shooter canvas language:JavaScript", "ban sung|ban may bay|ban thien thach|shooter|ban ga"),
    RPG("Nhập vai 2D", "rpg canvas language:JavaScript", "kiem hiep|tu tien|nhap vai|rpg"),
    CANVAS("Game trên web", "game canvas language:JavaScript", "game|tro choi|canvas|javascript|html5");

    private val pattern = Regex("""\b($words)\b""")

    companion object {
        private val stop = Regex("""\b(offline|ngoai tuyen|chi ((?:dung|use|chay|lam) )?(cuc bo|tren may)|(?:khong|ko|k|dung|khoi|cam|tat)(?: [a-z0-9]+){0,6} (?:mang|web|internet|github|tra cuu|tham khao|tim kiem|online))\b""")
        fun localOnly(text: String): Boolean {
            // "Dùng GitHub" and "đừng GitHub" would otherwise fold to the same words.
            val normalized = java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFC).replace("dùng", "use")
            return stop.containsMatchIn(ChatIntent.fold(normalized).replace(Regex("""\s+"""), " "))
        }
        fun detect(text: String): CodeTopic? {
            val s = ChatIntent.fold(text)
            return entries.firstOrNull { it.pattern.containsMatchIn(s) }
        }

        // A search is informational even when the user has a game or an editable project open.
        fun asks(text: String): Boolean {
            val s = ChatIntent.fold(text.trim())
            return Regex("""^(?:(?:hay|tu|giup toi|ban) )*(?:tim|tra cuu|phan tich|so sanh|tham khao)\b""").containsMatchIn(s) &&
                Regex("""\b(github|kho ma cong dong|ma nguon mo)\b""").containsMatchIn(s)
        }
    }
}

internal data class CodeFinding(val name: String, val pattern: Regex, val hint: String)
private val commentLine = Regex("""^\s*(//|/\*|\*|#|<!--)""")
internal data class CodeEvidence(val finding: CodeFinding, val url: String, val line: Int)
internal data class CodeSample(val repo: String, val license: String, val files: Int, val evidence: List<CodeEvidence>)

internal data class CodeReport(val topic: CodeTopic, val samples: List<CodeSample>, val warning: String = "") {
    private val ranked = samples.sortedByDescending { it.evidence.size }
    /** The techniques the hint advises (at most 3, the best-supported sample first), each with where it was seen. */
    val advised: List<CodeEvidence> get() = ranked.flatMap { it.evidence }.distinctBy { it.finding.name }.take(3)
    // Use only locally defined hints in the agent. No fetched text, file names, or repository metadata.
    val hint: String get() = advised.joinToString(" ") { it.finding.hint }

    /**
     * A05.50: which advised techniques [code] (the game written after the lookup) uses, with the 1-based line of the first
     * use (comment lines skipped), or null where it does not.
     */
    fun applied(code: String): List<Pair<CodeFinding, Int?>> {
        val lines = code.lines()
        return advised.map { e ->
            e.finding to lines.indexOfFirst { !commentLine.containsMatchIn(it) && e.finding.pattern.containsMatchIn(it) }.takeIf { it >= 0 }?.plus(1)
        }
    }

    /** The repositories read, best-supported first: (name, license, techniques found). */
    val sources: List<Triple<String, String, Int>> get() = ranked.map { Triple(it.repo, it.license, it.evidence.size) }

    fun describe(): String = buildString {
        append("**" + topic.label + "** · GitHub công khai")
        if (samples.isEmpty()) append("\nChưa đọc được tệp mã phù hợp.")
        for (sample in ranked) {
            append("\n\n[" + sample.repo + "](https://github.com/" + sample.repo + ") · " + sample.license + " · " + sample.files + " tệp đã đọc")
            if (sample.evidence.isEmpty()) append("\nChưa nhận diện được kỹ thuật phù hợp trong mẫu.")
            for (e in sample.evidence.take(3)) append("\n- [" + e.finding.name + " · dòng " + e.line + "](" + e.url + ")")
        }
        if (ranked.size > 1 && ranked.first().evidence.size > ranked.last().evidence.size) {
            append("\n\nNên xem " + ranked.first().repo + " trước vì mẫu có nhiều kỹ thuật nhận diện được hơn.")
        }
        if (hint.isNotBlank()) append("\n\n**Gợi ý áp dụng** " + hint)
        if (samples.isNotEmpty()) append("\nChỉ nhận diện dấu hiệu trong mã, chưa chạy hay đo hiệu năng.")
        if (warning.isNotEmpty()) append("\n" + warning)
    }
}

internal class CommunityResearch(
    private val read: (String, () -> Unit) -> String = ::publicGitHub,
    private val now: () -> Long = { System.nanoTime() / 1_000_000 }
) {
    private val cache = java.util.concurrent.ConcurrentHashMap<CodeTopic, Pair<Long, CodeReport>>()

    suspend fun lookup(topic: CodeTopic, allowed: () -> Boolean): CodeReport? = withContext(Dispatchers.IO) {
        val context = currentCoroutineContext()
        context.ensureActive()
        if (!allowed()) return@withContext null
        val start = now()
        cache[topic]?.let { if (start - it.first in 0 until 900_000L) return@withContext it.second }
        fun checkAccess() {
            context.ensureActive()
            if (!allowed()) throw Denied()
            if (now() - start >= 12_000) throw Budget()
        }
        fun get(path: String): String {
            checkAccess()
            return read(path, ::checkAccess).also { checkAccess() }
        }
        val samples = mutableListOf<CodeSample>()
        var warning = ""
        try {
            val q = URLEncoder.encode(topic.query + " is:public archived:false fork:false size:5..8000", "UTF-8")
            val results = JSONObject(get("/search/repositories?q=" + q + "&sort=stars&order=desc&per_page=10"))
            val items = results.getJSONArray("items")
            if (results.optBoolean("incomplete_results")) warning = "GitHub chỉ trả về một phần kết quả."
            val repos = (0 until items.length()).mapNotNull { items.optJSONObject(it) }.filter {
                !it.optBoolean("private", true) && !it.optBoolean("archived") && !it.optBoolean("fork") &&
                    validName.matches(it.optString("full_name"))
            }.distinctBy { it.getString("full_name") }.take(2)
            for (repo in repos) {
                try {
                    inspect(repo, topic, ::get)?.let { samples += it }
                } catch (e: CancellationException) { throw e }
                catch (e: Stop) { throw e }
                catch (_: Exception) { warning = "Không đọc được đầy đủ các kho." }
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Denied) { return@withContext null }
        catch (_: Budget) { warning = "Đã hết thời gian tra cứu." }
        catch (_: RateLimit) { warning = "GitHub đang giới hạn lượt tra cứu, hãy thử lại sau." }
        catch (_: Exception) { warning = "Chưa tra được GitHub. Kiểm tra mạng và thử lại." }
        context.ensureActive()
        if (!allowed()) return@withContext null
        CodeReport(topic, samples, warning).also {
            if (samples.isNotEmpty() && warning.isBlank()) cache[topic] = start to it
        }
    }

    private fun inspect(item: JSONObject, topic: CodeTopic, get: (String) -> String): CodeSample? {
        val repo = item.getString("full_name")
        val base = "/repos/" + repo
        val commit = JSONArray(get(base + "/commits?per_page=1")).getJSONObject(0)
        val rev = commit.getString("sha")
        val tree = commit.getJSONObject("commit").getJSONObject("tree").getString("sha")
        if (!sha.matches(rev) || !sha.matches(tree)) return null
        val index = GitHubClient.parseTree(rev, get(base + "/git/trees/" + tree + "?recursive=1"))
        val extensions = when (topic) {
            CodeTopic.COMPOSE -> setOf("kt")
            CodeTopic.PYGAME, CodeTopic.PYTHON -> setOf("py")
            else -> setOf("js", "mjs", "html")
        }
        val files = index.entries.values.filter { f ->
            !f.isDir && f.mode in setOf("100644", "100755") && f.size in 32..65536 && sha.matches(f.sha) &&
                f.path.length <= 200 && f.path.split('/').all { safeSegment.matches(it) && it.lowercase() !in excluded } &&
                f.path.substringAfterLast('.').lowercase() in extensions && !generated.containsMatchIn(f.path)
        }.sortedWith(compareByDescending<GhTreeEntry> { preferred.containsMatchIn(it.path) }
            .thenBy { it.path.count { ch -> ch == '/' } }.thenBy { it.path }).take(2)
        val hits = mutableListOf<CodeEvidence>()
        var count = 0
        for (file in files) {
            val blob = JSONObject(get(base + "/git/blobs/" + file.sha))
            if (blob.optString("sha") != file.sha) continue
            val src = GitHubClient.decodeFile(blob).text ?: continue
            if (src.toByteArray().size.toLong() != file.size) continue
            count++
            val link = "https://github.com/" + repo + "/blob/" + rev + "/" + file.path
            val lines = src.lines()
            for (rule in rules) {
                if (hits.any { it.finding == rule }) continue
                val line = lines.indexOfFirst { it.length < 600 && !comment.containsMatchIn(it) && rule.pattern.containsMatchIn(it) }
                if (line >= 0) hits += CodeEvidence(rule, link + "#L" + (line + 1), line + 1)
            }
        }
        if (count == 0) return null
        val license = item.optJSONObject("license")?.optString("spdx_id")?.takeIf {
            it.matches(Regex("[A-Za-z0-9.+-]{1,36}")) && it !in setOf("NONE", "NOASSERTION", "null")
        } ?: "chưa rõ giấy phép"
        return CodeSample(repo, license, count, hits)
    }

    private companion object {
        val sha = Regex("[a-f0-9]{40}")
        val validName = Regex("[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9_-][A-Za-z0-9._-]{0,99}")
        val safeSegment = Regex("[A-Za-z0-9_][A-Za-z0-9._-]*")
        val excluded = setOf("node_modules", "vendor", "dist", "build", "third_party", "generated", "out", "libs", "test", "tests")
        val generated = Regex("""(?i)\.(min|bundle|generated|test|spec)\.""")
        val preferred = Regex("""(?i)(^|/)(main(activity)?|game|snake|app|player|engine|loop|board|index)\.""")
        val comment = Regex("""^\s*(//|/\*|\*|#|<!--)""")
        val rules = listOf(
            CodeFinding("Đồng bộ khung hình", Regex("""\brequestAnimationFrame\s*\("""), "Cập nhật theo thời gian giữa hai khung hình và chỉ duy trì một vòng vẽ."),
            CodeFinding("Điều khiển cảm ứng", Regex("""\b(pointerdown|touchstart|onpointerdown|ontouchstart)\b"""), "Xử lý cả khi nhả và hủy chạm để tránh kẹt nút."),
            CodeFinding("Bước thời gian cố định", Regex("""\bsetInterval\s*\("""), "Tách nhịp cập nhật logic khỏi tốc độ vẽ, dừng bộ hẹn giờ khi chơi lại."),
            CodeFinding("Vẽ ảnh", Regex("""\.drawImage\s*\("""), "Nạp ảnh một lần trước vòng vẽ."),
            CodeFinding("Kiểm tra va chạm", Regex("""(?i)\b(?:checkCollision|collidesWith|colliderect|spritecollide|collision)\s*\("""), "Tách hàm va chạm và thử cả trường hợp chạm cạnh."),
            CodeFinding("Lưu điểm cục bộ", Regex("""\blocalStorage\.setItem\s*\("""), "Chỉ lưu điểm khi kết thúc lượt, vẫn chạy nếu không lưu được."),
            CodeFinding("Nhịp Pygame", Regex("""\.tick\s*\("""), "Giới hạn tốc độ vòng lặp và dùng thời gian thực khi di chuyển."),
            CodeFinding("Trạng thái Compose", Regex("""\b(?:rememberSaveable|remember|mutableStateOf)\b"""), "Tách trạng thái khỏi phần vẽ, giữ trạng thái cần thiết khi xoay màn hình."),
            CodeFinding("Danh sách tải theo vùng nhìn", Regex("""\bLazy(?:Column|Row)\b"""), "Dùng khóa ổn định cho từng phần tử danh sách."),
            CodeFinding("Tác vụ bất đồng bộ", Regex("""\b(?:async def|withContext|LaunchedEffect)\b"""), "Gắn tác vụ với vòng đời và xử lý hủy khi rời màn hình."),
            CodeFinding("Đọc tệp theo phạm vi", Regex("""\bwith open\s*\("""), "Đóng tệp sau khi đọc và xử lý trường hợp tệp không tồn tại.")
        )
    }
}

private open class Stop : IOException()
private class Denied : Stop()
private class Budget : Stop()
private class RateLimit : Stop()

/** Anonymous public requests only. No token from the user's repo browser, redirects or unbounded reads. */
private fun publicGitHub(path: String, checkAccess: () -> Unit): String {
    val connection = URL("https://api.github.com" + path).openConnection() as HttpURLConnection
    try {
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 3000
        connection.readTimeout = 3500
        connection.useCaches = false
        connection.setRequestProperty("User-Agent", "A-XT-AI")
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        checkAccess()
        when (connection.responseCode) {
            200 -> Unit
            403, 429 -> throw RateLimit()
            else -> throw IOException()
        }
        val out = ByteArrayOutputStream()
        connection.inputStream.use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                checkAccess()
                val n = input.read(buffer)
                if (n < 0) break
                if (out.size() + n > 768 * 1024) throw IOException()
                out.write(buffer, 0, n)
            }
        }
        return out.toString("UTF-8")
    } finally { connection.disconnect() }
}

internal fun gameHints(lessons: String, advice: String) =
    if (advice.isBlank()) lessons else (lessons + "\nGợi ý kỹ thuật, tự viết mã phù hợp: " + advice).trim()
