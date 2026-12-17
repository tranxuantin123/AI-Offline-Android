package com.example.aioffline

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** An APK that GitHub Actions built and published to the branch's prerelease. */
internal data class UpdateInfo(
    val commit: String,
    val commitTime: Long?,
    val run: Int?,
    val apkUrl: String,
    val size: Long,
    val sha256: String?,
    val updatedAt: String
) {
    val shortCommit get() = commit.take(7)
}

internal sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class Latest(val info: UpdateInfo?, val newerHere: Boolean = false) : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val done: Long) : UpdateState
    data class Ready(val info: UpdateInfo, val file: File) : UpdateState
    data class Failed(val message: String, val info: UpdateInfo? = null) : UpdateState
    /** The followed branch has no CI release yet (still building, or only docs changed). */
    data class NoBuild(val branch: String) : UpdateState
}

/**
 * In-app update from the public prerelease `apk-<branch>` that `.github/workflows/a05-apk.yml` publishes.
 * Reads only the public release (no GitHub token is sent), downloads the APK into the app's cache,
 * checks size, SHA-256 and signing certificate, then hands it to Android's installer.
 */
internal object AppUpdate {
    const val REPO = "tranxuantin123/AI-Offline-Android"
    /** Claude's reviewed branch: the update channel to return to after trying an `ai/…` build. */
    const val MAIN_BRANCH = "claude/ui-chatgpt-20261216"
    private const val DOWNLOAD_PREFIX = "https://github.com/$REPO/releases/download/"
    private const val MAX_APK_BYTES = 200L * 1024 * 1024
    private val MACHINE = Regex("axt:commit=([0-9a-f]{40});time=(\\d+);run=(\\d+)")
    private val COMMIT = Regex("commit ([0-9a-f]{40})")
    private val RUN = Regex("lần chạy (\\d+)")

    /** Same rule as the workflow: `/` in the branch name becomes `-`. */
    const val NO_BUILD = "GitHub chưa có bản tự build cho nhánh này."

    /** Mirrors the CI trigger's paths-ignore (docs/**, **/*.md): true when a push of [paths] starts a build. */
    fun triggersBuild(paths: Collection<String>) = paths.any { p ->
        val path = p.trimStart('/')
        !path.startsWith("docs/") && !path.endsWith(".md", ignoreCase = false)
    }

    /** Follow a pushed branch for updates only for this app's own repo and only when the push gets a build. */
    fun shouldFollow(repo: String?, paths: Collection<String>) =
        repo != null && repo.equals(REPO, ignoreCase = true) && triggersBuild(paths)

    fun tagFor(branch: String) = if (branch.isBlank()) "" else "apk-" + branch.trim().replace('/', '-')

    fun releaseApi(tag: String) = "https://api.github.com/repos/$REPO/releases/tags/$tag"

    fun parse(json: String): UpdateInfo? {
        val o = JSONObject(json)
        val notes = o.optString("body")
        val machine = MACHINE.find(notes)
        val commit = machine?.groupValues?.get(1) ?: COMMIT.find(notes)?.groupValues?.get(1) ?: return null
        val assets = o.optJSONArray("assets") ?: return null
        val apk = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
            .firstOrNull { it.optString("name").endsWith(".apk") } ?: return null
        val url = apk.optString("browser_download_url")
        val size = apk.optLong("size")
        if (!url.startsWith(DOWNLOAD_PREFIX) || size <= 0 || size > MAX_APK_BYTES) return null
        val sha = apk.optString("digest").removePrefix("sha256:").lowercase().takeIf { it.matches(Regex("[0-9a-f]{64}")) }
        return UpdateInfo(
            commit = commit,
            commitTime = machine?.groupValues?.get(2)?.toLongOrNull(),
            run = (machine?.groupValues?.get(3) ?: RUN.find(notes)?.groupValues?.get(1))?.toIntOrNull(),
            apkUrl = url, size = size, sha256 = sha,
            updatedAt = apk.optString("updated_at", o.optString("published_at"))
        )
    }

    /** What the published build means for the installed one ([installedCommit] at [installedTime], seconds). */
    fun compare(info: UpdateInfo, installedCommit: String, installedTime: Long): UpdateState = when {
        installedCommit.isNotEmpty() && info.commit == installedCommit -> UpdateState.Latest(info)
        info.commitTime != null && installedTime > 0 && info.commitTime < installedTime -> UpdateState.Latest(info, newerHere = true)
        else -> UpdateState.Available(info)
    }

    fun sizeLabel(bytes: Long) = String.format(java.util.Locale.ROOT, "%.1f MB", bytes / 1_048_576.0).replace('.', ',')

    fun check(tag: String): Pair<UpdateInfo?, String?> {
        if (tag.isEmpty()) return null to "Bản này không gắn với nhánh tự build."
        val c = URL(releaseApi(tag)).openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = 10_000; c.readTimeout = 20_000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "AI-Offline-Android")
            when (val code = c.responseCode) {
                200 -> parse(c.inputStream.use { String(it.readBytes(), Charsets.UTF_8) })
                    ?.let { it to null } ?: (null to "Bản phát hành chưa có APK hợp lệ.")
                404 -> null to NO_BUILD
                403, 429 -> null to "GitHub tạm giới hạn lượt kiểm tra, thử lại sau ít phút."
                else -> null to "GitHub báo lỗi $code."
            }
        } catch (e: Exception) {
            null to "Không kết nối được GitHub."
        } finally { c.disconnect() }
    }

    fun apkFile(context: Context) = File(File(context.cacheDir, "updates"), "A-XT-AI.apk")

    /** Downloads the APK; returns an error message, or null when [dest] holds the verified file. */
    fun download(info: UpdateInfo, dest: File, cancelled: () -> Boolean, progress: (Long) -> Unit): String? {
        dest.parentFile?.mkdirs()
        val part = File(dest.parentFile, dest.name + ".part")
        part.delete()
        val c = URL(info.apkUrl).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000; c.readTimeout = 30_000
            c.setRequestProperty("Accept", "application/octet-stream")
            c.setRequestProperty("User-Agent", "AI-Offline-Android")
            if (c.responseCode != 200) return "Tải APK lỗi (GitHub báo ${c.responseCode})."
            val digest = MessageDigest.getInstance("SHA-256")
            var done = 0L
            c.inputStream.use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (cancelled()) return "Đã dừng tải."
                        val n = input.read(buf)
                        if (n < 0) break
                        done += n
                        if (done > info.size) return "Tệp tải về lớn hơn dự kiến, đã hủy."
                        out.write(buf, 0, n); digest.update(buf, 0, n)
                        progress(done)
                    }
                }
            }
            if (done != info.size) return "Tải chưa đủ (${sizeLabel(done)}/${sizeLabel(info.size)}), thử lại."
            val sha = digest.digest().joinToString("") { "%02x".format(it) }
            if (info.sha256 != null && sha != info.sha256) return "Mã kiểm tra SHA-256 không khớp, đã hủy."
            dest.delete()
            if (!part.renameTo(dest)) return "Không lưu được tệp APK."
            return null
        } catch (e: Exception) {
            return if (cancelled()) "Đã dừng tải." else "Mất kết nối khi tải, thử lại."
        } finally {
            c.disconnect()
            part.delete()
        }
    }

    /** Null when the APK is this app, signed with the same key as the installed copy. */
    fun verify(context: Context, apk: File): String? {
        val pm = context.packageManager
        val archive = archiveInfo(pm, apk.path) ?: return "Tệp tải về không phải APK hợp lệ."
        if (archive.packageName != context.packageName) return "APK thuộc ứng dụng khác (${archive.packageName}), đã hủy."
        val mine = runCatching { certs(installedInfo(pm, context.packageName)) }.getOrNull().orEmpty()
        val theirs = certs(archive)
        // When Android cannot read the certificates here, its installer still refuses a different key.
        if (mine.isNotEmpty() && theirs.isNotEmpty() && mine != theirs) return "APK ký bằng khóa khác, không cài đè được. Đã hủy."
        return null
    }

    fun canInstall(context: Context) = context.packageManager.canRequestPackageInstalls()

    fun unknownSourcesIntent(context: Context) =
        Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:" + context.packageName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun installIntent(context: Context, apk: File): Intent {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".updates", apk)
        return Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    @Suppress("DEPRECATION")
    private fun archiveInfo(pm: PackageManager, path: String): PackageInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNING_CERTIFICATES)
        else pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNATURES)

    @Suppress("DEPRECATION")
    private fun installedInfo(pm: PackageManager, name: String): PackageInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pm.getPackageInfo(name, PackageManager.GET_SIGNING_CERTIFICATES)
        else pm.getPackageInfo(name, PackageManager.GET_SIGNATURES)

    @Suppress("DEPRECATION")
    private fun certs(info: PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.signingInfo?.apkContentsSigners else info.signatures
        val sha = MessageDigest.getInstance("SHA-256")
        return sigs.orEmpty().map { s -> sha.digest(s.toByteArray()).joinToString("") { "%02x".format(it) } }.toSet()
    }
}
