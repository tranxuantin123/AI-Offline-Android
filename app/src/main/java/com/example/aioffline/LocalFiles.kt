package com.example.aioffline

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL

internal data class FsEntry(val name: String, val path: String, val isDir: Boolean, val size: Long)
internal data class FsListing(val path: String, val home: String, val entries: List<FsEntry>, val truncated: Boolean)
internal data class FsHit(val path: String, val line: Int, val text: String)
internal data class FsSearch(val path: String, val names: List<String>, val hits: List<FsHit>, val truncated: Boolean)
internal data class FsFile(val path: String, val size: Long, val sha: String, val text: String?, val binary: Boolean, val tooLarge: Boolean)
/** [setup]: the gateway must be started or updated in Termux (ai-on --update --allow-run) before files can be opened. */
internal class FsException(message: String, val setup: Boolean = false) : Exception(message)

internal interface ProjectFiles {
    fun list(path: String?): FsListing
    fun mkdir(root: String, relative: String): String
    fun read(path: String): FsFile
    fun search(path: String, query: String): FsSearch
    fun write(path: String, text: String, sha: String): Pair<String, String>
}

/** Project files in Termux through the gateway (/fs/list, /fs/read, /fs/write): read, and write with a backup of the old version. */
internal class LocalFiles(private val pairing: String) : ProjectFiles {
    companion object {
        private const val BASE = "http://127.0.0.1:18787"
        private const val MAX_RESPONSE = 4_000_000
        const val OLD_GATEWAY = "Cổng Termux trên máy là bản cũ, chưa có đọc tệp."

        fun error(code: Int, error: String?): String = when {
            code == 403 && error == "run_disabled" -> Terminal.NOT_ENABLED
            code == 403 -> "Chỉ mở được tệp trong thư mục Termux và bộ nhớ điện thoại."
            code == 404 && error == "no_such_path" -> "Không tìm thấy tệp/thư mục."
            code == 404 -> OLD_GATEWAY
            code == 409 -> "Tệp đã bị sửa ở nơi khác sau khi mở. Mở lại tệp rồi sửa tiếp."
            code == 401 -> "Chưa ghép nối với cổng Termux."
            code == 400 -> "Yêu cầu không hợp lệ (tệp quá lớn hoặc sai loại)."
            else -> "Cổng Termux báo lỗi $code."
        }

        fun parseListing(o: JSONObject): FsListing {
            val path = o.optString("path")
            val a = o.optJSONArray("entries")
            val entries = (0 until (a?.length() ?: 0)).mapNotNull { a!!.optJSONObject(it) }.map {
                val name = it.optString("name")
                FsEntry(name, path.trimEnd('/') + "/" + name, it.optBoolean("dir"), it.optLong("size"))
            }
            return FsListing(path, o.optString("home"), entries, o.optBoolean("truncated"))
        }

        fun parseFile(o: JSONObject) = FsFile(
            o.optString("path"), o.optLong("size"), o.optString("sha"),
            if (o.isNull("text")) null else o.optString("text"), o.optBoolean("binary"), o.optBoolean("too_large")
        )

        fun parseSearch(o: JSONObject): FsSearch {
            val names = o.optJSONArray("names").let { a -> (0 until (a?.length() ?: 0)).map { a!!.optString(it) } }
            val hits = o.optJSONArray("hits").let { a ->
                (0 until (a?.length() ?: 0)).mapNotNull { a!!.optJSONObject(it) }.map { FsHit(it.optString("path"), it.optInt("line"), it.optString("text")) }
            }
            return FsSearch(o.optString("path"), names, hits, o.optBoolean("truncated"))
        }

        /** Like Termux: the home folder shows as "~". */
        fun label(path: String, home: String) = Terminal.label(path, home.ifEmpty { null })
    }

    private fun call(path: String, body: JSONObject, readTimeoutMs: Int = 20_000): JSONObject {
        if (!pairing.matches(Regex("[A-Za-z0-9_-]{24,100}"))) throw FsException(error(401, null))
        val c = try { URL(BASE + path).openConnection(Proxy.NO_PROXY) as HttpURLConnection } catch (e: Exception) { throw FsException("Không kết nối được cổng Termux.", setup = true) }
        try {
            c.instanceFollowRedirects = false; c.connectTimeout = 2000; c.readTimeout = readTimeoutMs; c.useCaches = false
            val bytes = body.toString().toByteArray(Charsets.UTF_8)
            c.requestMethod = "POST"; c.doOutput = true
            c.setRequestProperty("Authorization", "Bearer $pairing")
            c.setRequestProperty("Content-Type", "application/json")
            c.setFixedLengthStreamingMode(bytes.size)
            c.outputStream.use { it.write(bytes) }
            val code = c.responseCode
            val stream = if (code == 200) c.inputStream else c.errorStream
            val out = ByteArrayOutputStream()
            stream?.use { input ->
                val buf = ByteArray(8192)
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    if (out.size() + n > MAX_RESPONSE) throw FsException("Kết quả quá lớn.")
                    out.write(buf, 0, n)
                }
            }
            val json = runCatching { JSONObject(out.toString(Charsets.UTF_8.name())) }.getOrNull()
            if (code != 200) {
                val err = json?.optString("error")
                throw FsException(error(code, err), setup = (code == 404 && err != "no_such_path") || err == "run_disabled")
            }
            return json ?: throw FsException("Cổng Termux trả kết quả lỗi.")
        } catch (e: FsException) { throw e }
        catch (e: Exception) { throw FsException("Không kết nối được cổng Termux.", setup = true) }
        finally { c.disconnect() }
    }

    override fun list(path: String?): FsListing = parseListing(call("/fs/list", JSONObject().put("path", path ?: "~")))
    override fun mkdir(root: String, relative: String): String =
        call("/fs/mkdir", JSONObject().put("root", root).put("path", relative)).getString("path")
    override fun read(path: String): FsFile = parseFile(call("/fs/read", JSONObject().put("path", path)))
    /** File names and lines under [path] containing [query] (case and Vietnamese marks ignored). */
    override fun search(path: String, query: String): FsSearch = parseSearch(call("/fs/search", JSONObject().put("path", path).put("query", query), 30_000))
    /** [sha] is the hash the file had when read ("" for a new file); returns the backup path ("" when new). */
    override fun write(path: String, text: String, sha: String): Pair<String, String> {
        val o = call("/fs/write", JSONObject().put("path", path).put("text", text).put("sha", sha), 60_000)
        return o.optString("sha") to o.optString("backup")
    }
}
