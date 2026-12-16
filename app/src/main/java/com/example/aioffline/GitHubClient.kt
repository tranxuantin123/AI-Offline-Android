package com.example.aioffline

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal data class GhRepo(val fullName: String, val private: Boolean, val defaultBranch: String)
internal data class GhEntry(val name: String, val path: String, val isDir: Boolean, val size: Long)
internal data class GhFile(val path: String, val size: Long, val text: String?, val tooLarge: Boolean = false, val binary: Boolean = false)
internal class GhException(message: String) : Exception(message)

/** Read-only GitHub REST client. The token is sent only to api.github.com in the Authorization header. */
internal class GitHubClient(private val token: String, private val base: String = "https://api.github.com") {
    companion object {
        const val MAX_FILE_BYTES = 200_000L
        const val AI_CONTEXT_CHARS = 1500
        private val REPO = Regex("[A-Za-z0-9_.-]{1,100}/[A-Za-z0-9_.-]{1,100}")

        fun isValidRepo(fullName: String) = REPO.matches(fullName.trim())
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
            if (size > MAX_FILE_BYTES || o.optString("encoding") != "base64") return GhFile(path, size, null, tooLarge = true)
            val bytes = java.util.Base64.getMimeDecoder().decode(o.optString("content"))
            if (bytes.take(8000).any { it == 0.toByte() }) return GhFile(path, size, null, binary = true)
            return GhFile(path, size, String(bytes, Charsets.UTF_8))
        }

        fun languageOf(path: String) = when (path.substringAfterLast('.', "").lowercase()) {
            "kt", "kts" -> "kotlin"; "py" -> "python"; "js", "mjs" -> "javascript"; "ts" -> "typescript"
            "java" -> "java"; "sh" -> "bash"; "md" -> "markdown"; "json" -> "json"; "xml" -> "xml"
            "yml", "yaml" -> "yaml"; "html" -> "html"; "css" -> "css"; "gradle" -> "groovy"; else -> ""
        }

        /** The file as context for a model, bounded by the gateway's 2000-character message limit. */
        fun filePrompt(repo: String, file: GhFile, question: String): String {
            val text = file.text.orEmpty()
            val cut = if (text.length > AI_CONTEXT_CHARS) text.take(AI_CONTEXT_CHARS) + "\n… (đã cắt, tệp dài ${text.length} ký tự)" else text
            return "Tệp ${file.path} trong kho $repo:\n```\n$cut\n```\n\nCâu hỏi: ${question.take(300)}"
        }

        fun errorMessage(code: Int): String = when (code) {
            401 -> "Token GitHub không hợp lệ hoặc đã hết hạn."
            403 -> "GitHub từ chối (hết lượt gọi hoặc token thiếu quyền)."
            404 -> "Không tìm thấy (kho riêng tư cần token có quyền đọc kho đó)."
            else -> "GitHub báo lỗi $code."
        }
    }

    private fun get(path: String): String {
        val c = URL(base + path).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000; c.readTimeout = 20_000; c.instanceFollowRedirects = false
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            c.setRequestProperty("User-Agent", "AI-Offline-Android")
            if (token.isNotEmpty()) c.setRequestProperty("Authorization", "Bearer $token")
            val code = c.responseCode
            if (code != 200) {
                val limited = c.getHeaderField("x-ratelimit-remaining") == "0"
                throw GhException(if (limited) "Hết lượt gọi GitHub (60/giờ khi chưa có token, 5000/giờ khi có)." else errorMessage(code))
            }
            return c.inputStream.use { String(it.readBytes(), Charsets.UTF_8) }
        } catch (e: GhException) { throw e }
        catch (e: Exception) { throw GhException("Không kết nối được GitHub.") }
        finally { c.disconnect() }
    }

    private fun contentsPath(repo: String, path: String) =
        "/repos/${repo.trim()}/contents" + encodePath(path).let { if (it.isEmpty()) "" else "/$it" }

    fun login(): String = JSONObject(get("/user")).optString("login")
    fun repos(): List<GhRepo> = parseRepos(get("/user/repos?per_page=100&sort=updated"))

    /** Directory listing, or null when [path] is a file. */
    fun list(repo: String, path: String): List<GhEntry>? {
        val raw = get(contentsPath(repo, path))
        return if (raw.trimStart().startsWith("[")) parseDir(raw) else null
    }

    fun file(repo: String, path: String): GhFile =
        decodeFile(JSONObject(get(contentsPath(repo, path))))
}
