package com.example.aioffline

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL

internal data class FsEntry(val name: String, val path: String, val isDir: Boolean, val size: Long)
internal data class FsListing(val path: String, val home: String, val entries: List<FsEntry>, val truncated: Boolean)
internal data class FsFile(val path: String, val size: Long, val sha: String, val text: String?, val binary: Boolean, val tooLarge: Boolean)
internal class FsException(message: String) : Exception(message)

/** Project files in Termux through the gateway (/fs/list, /fs/read, /fs/write): read, and write with a backup of the old version. */
internal class LocalFiles(private val pairing: String) {
    companion object {
        private const val BASE = "http://127.0.0.1:18787"
        private const val MAX_RESPONSE = 2_000_000

        fun error(code: Int, error: String?): String = when {
            code == 403 && error == "run_disabled" -> Terminal.NOT_ENABLED
            code == 403 -> "Chỉ mở được tệp trong thư mục Termux và bộ nhớ điện thoại."
            code == 404 -> "Không tìm thấy tệp/thư mục."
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

        /** Like Termux: the home folder shows as "~". */
        fun label(path: String, home: String) = Terminal.label(path, home.ifEmpty { null })
    }

    private fun call(path: String, body: JSONObject, readTimeoutMs: Int = 20_000): JSONObject {
        if (!pairing.matches(Regex("[A-Za-z0-9_-]{24,100}"))) throw FsException(error(401, null))
        val c = try { URL(BASE + path).openConnection(Proxy.NO_PROXY) as HttpURLConnection } catch (e: Exception) { throw FsException("Không kết nối được cổng Termux.") }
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
            if (code != 200) throw FsException(error(code, json?.optString("error")))
            return json ?: throw FsException("Cổng Termux trả kết quả lỗi.")
        } catch (e: FsException) { throw e }
        catch (e: Exception) { throw FsException("Không kết nối được cổng Termux. Trong Termux chạy: ai-on --allow-run") }
        finally { c.disconnect() }
    }

    fun list(path: String?): FsListing = parseListing(call("/fs/list", JSONObject().put("path", path ?: "~")))
    fun read(path: String): FsFile = parseFile(call("/fs/read", JSONObject().put("path", path)))
    /** [sha] is the hash the file had when read ("" for a new file); returns the backup path ("" when new). */
    fun write(path: String, text: String, sha: String): Pair<String, String> {
        val o = call("/fs/write", JSONObject().put("path", path).put("text", text).put("sha", sha), 60_000)
        return o.optString("sha") to o.optString("backup")
    }
}
