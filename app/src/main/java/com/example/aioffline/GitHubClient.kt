package com.example.aioffline

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal data class GhRepo(val fullName: String, val private: Boolean, val defaultBranch: String)
internal data class GhEntry(val name: String, val path: String, val isDir: Boolean, val size: Long)
internal data class GhFile(val path: String, val size: Long, val text: String?, val tooLarge: Boolean = false, val binary: Boolean = false, val sha: String = "")
internal class GhException(message: String, val disconnected: Boolean = false) : Exception(message)
internal data class GhTreeEntry(val path: String, val mode: String, val isDir: Boolean, val sha: String, val size: Long)
/** Every path of a branch at one commit (A05.20: the AI reads the repository from it). */
internal data class GhTree(val commit: String, val tree: String, val entries: Map<String, GhTreeEntry>, val truncated: Boolean)
/** One file the AI changed: [readSha] is the blob it read (null for a new file). */
internal data class GhChange(val path: String, val text: String, val readSha: String?)

/**
 * GitHub REST client. The token is sent only to api.github.com in the Authorization header.
 * Writes (A05.19) go only to branches named `ai/…` and never touch `.github/` (CI and signing stay as reviewed).
 */
internal class GitHubClient(private val token: String, private val base: String = "https://api.github.com") {
    companion object {
        /** The contents API sends file bodies only up to 1 MB. */
        const val MAX_FILE_BYTES = 1_048_576L
        const val AI_CONTEXT_CHARS = 1500
        private val REPO = Regex("[A-Za-z0-9_.-]{1,100}/[A-Za-z0-9_.-]{1,100}")

        private val AI_BRANCH = Regex("ai/[a-z0-9][a-z0-9._-]{0,60}")

        fun isValidRepo(fullName: String) = REPO.matches(fullName.trim())

        /** The only branches the app may write to. */
        fun isAiBranch(name: String) = AI_BRANCH.matches(name) && !name.contains("..") && !name.endsWith(".") && !name.endsWith(".lock")

        /** Paths the app never writes: workflows decide how APKs are built and signed. */
        fun isProtectedPath(path: String) = path.trimStart('/').let { it == ".github" || it.startsWith(".github/") }

        /** Default branch for an AI change, e.g. ai/sua-1712-0930 (day, month, hour, minute). */
        fun defaultAiBranch(now: java.util.Calendar = java.util.Calendar.getInstance(), kind: String = "sua") =
            String.format(java.util.Locale.ROOT, "ai/$kind-%02d%02d-%02d%02d", now.get(java.util.Calendar.DAY_OF_MONTH),
                now.get(java.util.Calendar.MONTH) + 1, now.get(java.util.Calendar.HOUR_OF_DAY), now.get(java.util.Calendar.MINUTE))

        /** Body of PUT /contents: the whole new file, base64 of its UTF-8 bytes. */
        fun putBody(text: String, message: String, branch: String, blobSha: String?): String = JSONObject().apply {
            put("message", message.take(200))
            put("content", java.util.Base64.getEncoder().encodeToString(text.toByteArray(Charsets.UTF_8)))
            put("branch", branch)
            if (!blobSha.isNullOrEmpty()) put("sha", blobSha)
        }.toString()

        fun parseTree(commit: String, json: String): GhTree {
            val o = JSONObject(json)
            val a = o.optJSONArray("tree") ?: JSONArray()
            val entries = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.associate {
                val path = it.optString("path")
                path to GhTreeEntry(path, it.optString("mode"), it.optString("type") == "tree", it.optString("sha"), it.optLong("size"))
            }
            return GhTree(commit, o.optString("sha"), entries, o.optBoolean("truncated"))
        }

        /** Body of POST /git/trees: new contents on top of [baseTree], keeping each file's mode (e.g. executable gradlew). */
        fun treeBody(baseTree: String, changes: List<GhChange>, modes: Map<String, String>): String = JSONObject().apply {
            put("base_tree", baseTree)
            put("tree", JSONArray().apply {
                for (ch in changes) put(JSONObject().put("path", ch.path).put("mode", modes[ch.path] ?: "100644").put("type", "blob").put("content", ch.text))
            })
        }.toString()

        fun parseBranches(json: String): List<String> {
            val a = JSONArray(json)
            return (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optString("name") }.filter { it.isNotEmpty() }
        }
        fun isValidToken(token: String) = token.matches(Regex("[A-Za-z0-9_]{20,255}"))

        fun encodePath(path: String) = path.split('/').filter { it.isNotEmpty() }
            .joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

        fun parseRepos(json: String): List<GhRepo> {
            val a = JSONArray(json)
            return (0 until a.length()).mapNotNull { i -> a.optJSONObject(i) }.map {
                GhRepo(it.optString("full_name"), it.optBoolean("private"), it.optString("default_branch", "main"))
            }
        }

        fun parseDir(json: String): List<GhEntry> {
            val a = JSONArray(json)
            return (0 until a.length()).mapNotNull { i -> a.optJSONObject(i) }.map {
                GhEntry(it.optString("name"), it.optString("path"), it.optString("type") == "dir", it.optLong("size"))
            }.sortedWith(compareBy<GhEntry>({ !it.isDir }, { it.name.lowercase() }))
        }

        fun decodeFile(o: JSONObject): GhFile {
            val size = o.optLong("size")
            val path = o.optString("path")
            if (size > MAX_FILE_BYTES || o.optString("encoding") != "base64" || (size > 0 && o.optString("content").isEmpty())) return GhFile(path, size, null, tooLarge = true)
            val bytes = java.util.Base64.getMimeDecoder().decode(o.optString("content"))
            if (bytes.take(8000).any { it == 0.toByte() }) return GhFile(path, size, null, binary = true)
            return GhFile(path, size, String(bytes, Charsets.UTF_8), sha = o.optString("sha"))
        }

        fun languageOf(path: String) = when (path.substringAfterLast('.', "").lowercase()) {
            "kt", "kts" -> "kotlin"; "py" -> "python"; "js", "mjs" -> "javascript"; "ts" -> "typescript"
            "java" -> "java"; "sh" -> "bash"; "md" -> "markdown"; "json" -> "json"; "xml" -> "xml"
            "yml", "yaml" -> "yaml"; "html" -> "html"; "css" -> "css"; "gradle" -> "groovy"; else -> ""
        }

        /** The file as context for a model: the part matching the question, else from [focusLine]; within the gateway's limit. */
        fun filePrompt(repo: String, file: GhFile, question: String, focusLine: Int = 0): String =
            FileContext.prompt("Tệp ${file.path} trong kho $repo", file.text.orEmpty(), question, focusLine)

        fun errorMessage(code: Int): String = when (code) {
            401 -> "Token GitHub không hợp lệ hoặc đã hết hạn."
            403 -> "GitHub từ chối (hết lượt gọi hoặc token thiếu quyền)."
            404 -> "Không tìm thấy (kho riêng tư cần token có quyền đọc kho đó)."
            409 -> "Tệp trên GitHub vừa thay đổi. Mở lại tệp rồi sửa lại."
            422 -> "GitHub không nhận thay đổi (nhánh hoặc tệp không hợp lệ)."
            else -> "GitHub báo lỗi $code."
        }
    }

    fun buildReport(repo: String, branch: String, expected: String? = null, allowed: () -> Boolean = { true }): BuildReport {
        if (!allowed() || !isValidRepo(repo) || repo.split('/').any { it == "." || it == ".." } ||
            branch.isBlank() || branch.split('/').any { it == "." || it == ".." }) throw GhException("Kiểm tra quyền và nhánh GitHub.")
        val sha = branchSha(repo, branch) ?: throw GhException("Không tìm thấy nhánh đã chọn.")
        if (expected != null && sha != expected) throw GhException("Nhánh đã đổi. Hãy chọn lại bản dựng.")
        return BuildInspector.inspect(repo, branch, sha) { path ->
            if (!allowed()) throw GhException("Đã tắt quyền tra cứu.")
            get(path)
        }
    }

    private fun get(path: String): String = request("GET", path, null)

    /** One API call; [write] errors explain the token permission needed to send code. */
    private fun request(method: String, path: String, body: String?, write: Boolean = false): String {
        val c = URL(base + path).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000; c.readTimeout = 20_000; c.instanceFollowRedirects = false
            c.requestMethod = method
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            c.setRequestProperty("User-Agent", "AI-Offline-Android")
            if (token.isNotEmpty()) c.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = c.responseCode
            if (code !in 200..201) {
                val limited = c.getHeaderField("x-ratelimit-remaining") == "0"
                throw GhException(when {
                    limited -> "Hết lượt gọi GitHub (60/giờ khi chưa có token, 5000/giờ khi có)."
                    write && token.isEmpty() -> "Cần token GitHub để gửi mã."
                    write && (code == 403 || code == 404) -> "Token chưa có quyền ghi kho này. Tạo token Fine-grained: chọn kho, Contents = Read and write."
                    else -> errorMessage(code)
                })
            }
            return c.inputStream.use { String(it.readBytes(), Charsets.UTF_8) }
        } catch (e: GhException) { throw e }
        catch (e: Exception) { throw GhException("Không kết nối được GitHub.", disconnected = e is java.io.IOException) }
        finally { c.disconnect() }
    }

    private fun contentsPath(repo: String, path: String, ref: String? = null) =
        "/repos/${repo.trim()}/contents" + encodePath(path).let { if (it.isEmpty()) "" else "/$it" } +
            (ref?.takeIf { it.isNotEmpty() }?.let { "?ref=" + URLEncoder.encode(it, "UTF-8") } ?: "")

    fun login(): String = JSONObject(get("/user")).optString("login")
    fun repos(): List<GhRepo> = parseRepos(get("/user/repos?per_page=100&sort=updated"))

    /** Directory listing, or null when [path] is a file. */
    fun list(repo: String, path: String, ref: String? = null): List<GhEntry>? {
        val raw = get(contentsPath(repo, path, ref))
        return if (raw.trimStart().startsWith("[")) parseDir(raw) else null
    }

    fun file(repo: String, path: String, ref: String? = null): GhFile =
        decodeFile(JSONObject(get(contentsPath(repo, path, ref))))

    fun defaultBranch(repo: String): String = JSONObject(get("/repos/${repo.trim()}")).optString("default_branch", "main")

    fun branches(repo: String): List<String> = parseBranches(get("/repos/${repo.trim()}/branches?per_page=100"))

    /** Head commit of [branch], or null when the branch does not exist. */
    fun branchSha(repo: String, branch: String): String? = try {
        JSONObject(get("/repos/${repo.trim()}/git/ref/heads/" + encodePath(branch))).optJSONObject("object")?.optString("sha")
    } catch (e: GhException) {
        if (e.message == errorMessage(404)) null else throw e
    }

    /** All paths of [branch] (one listing, so the AI can see the whole repository without more calls). */
    fun tree(repo: String, branch: String): GhTree {
        val commit = branchSha(repo, branch) ?: throw GhException("Không tìm thấy nhánh $branch.")
        val tree = JSONObject(get("/repos/${repo.trim()}/git/commits/$commit")).optJSONObject("tree")?.optString("sha").orEmpty()
        return parseTree(commit, get("/repos/${repo.trim()}/git/trees/$tree?recursive=1"))
    }

    /**
     * Sends several files as ONE commit on a NEW `ai/…` branch [target], made on top of [base]'s current head.
     * Stops without writing when a file changed on [base] since the AI read it, or a new file already exists.
     * Returns the commit sha.
     */
    fun commitChanges(repo: String, base: String, target: String, changes: List<GhChange>, message: String, expectedCommit: String? = null): String {
        if (!isAiBranch(target)) throw GhException("Chỉ gửi được lên nhánh ai/… (chữ thường, số, - . _).")
        if (changes.isEmpty()) throw GhException("Không có thay đổi để gửi.")
        changes.firstOrNull { isProtectedPath(it.path) }?.let { throw GhException("Không sửa thư mục .github/ từ ứng dụng (${it.path}).") }
        if (branchSha(repo, target) != null) throw GhException("Nhánh $target đã có. Đặt tên nhánh khác.")
        val now = tree(repo, base)
        if (expectedCommit != null && expectedCommit != now.commit)
            throw GhException("Nhánh đã đổi sau khi đọc lỗi. Hãy kiểm tra bản dựng mới trước khi gửi.")
        for (ch in changes) {
            val e = now.entries[ch.path]
            if (ch.readSha == null && e != null) throw GhException("Tệp ${ch.path} đã có trên $base, không tạo mới được.")
            if (ch.readSha != null && e?.sha != ch.readSha) throw GhException("Tệp ${ch.path} trên $base đã đổi sau khi AI đọc. Giao lại nhiệm vụ để AI đọc bản mới.")
        }
        val r = "/repos/${repo.trim()}/git"
        val tree = JSONObject(request("POST", "$r/trees", treeBody(now.tree, changes, now.entries.mapValues { it.value.mode }), write = true)).optString("sha")
        val commit = JSONObject(request("POST", "$r/commits", JSONObject().put("message", message.take(200)).put("tree", tree)
            .put("parents", JSONArray().put(now.commit)).toString(), write = true)).optString("sha")
        request("POST", "$r/refs", JSONObject().put("ref", "refs/heads/$target").put("sha", commit).toString(), write = true)
        return commit
    }

    /**
     * Commits [text] as [path] on the `ai/…` branch [target], creating it from [base] when missing.
     * [original] is the text the edit started from: if the file on [target] differs, nothing is written.
     * Returns the new commit's sha.
     */
    fun sendEdit(repo: String, base: String, target: String, path: String, original: String, text: String, message: String): String {
        if (!isAiBranch(target)) throw GhException("Chỉ gửi được lên nhánh ai/… (chữ thường, số, - . _).")
        if (isProtectedPath(path)) throw GhException("Không sửa thư mục .github/ từ ứng dụng (quy trình build và ký APK).")
        val blob = if (branchSha(repo, target) == null) {
            val from = branchSha(repo, base) ?: throw GhException("Không tìm thấy nhánh gốc $base.")
            request("POST", "/repos/${repo.trim()}/git/refs", JSONObject().put("ref", "refs/heads/$target").put("sha", from).toString(), write = true)
            file(repo, path, target)
        } else file(repo, path, target)
        if (blob.text != original) throw GhException("Tệp ${path.substringAfterLast('/')} trên nhánh $target đã khác bản đang sửa. Mở tệp trên nhánh đó rồi sửa lại.")
        val out = JSONObject(request("PUT", contentsPath(repo, path), putBody(text, message, target, blob.sha), write = true))
        return out.optJSONObject("commit")?.optString("sha").orEmpty()
    }
}
