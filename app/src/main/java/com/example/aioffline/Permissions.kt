package com.example.aioffline

import android.content.Context

/** What the AI may do. Only features that exist in this build are marked available. */
internal enum class AiPermission(val title: String, val available: Boolean) {
    READ_FILES("Đọc tệp dự án", true),
    WRITE_CODE("Ghi và sửa mã", true),
    RUN_TERMUX("Chạy lệnh Termux", true),
    INTERNET("Truy cập Internet", true),
    GITHUB("GitHub", true),
    DRIVE("Google Drive", false)
}

internal enum class ConfirmAction(val title: String) {
    DELETE_OVERWRITE("Xóa hoặc ghi đè tệp"),
    INSTALL_APP("Cài đặt ứng dụng"),
    PAID_API("Dùng API tính phí"),
    RUN_AI_COMMAND("AI tự chạy lệnh Terminal"),
    AI_EDIT_FILE("AI tự sửa tệp dự án")
}

internal data class PermissionSettings(
    val granted: Set<AiPermission> = emptySet(),
    val confirm: Set<ConfirmAction> = ConfirmAction.entries.toSet(),
    val paused: Boolean = false
) {
    fun allows(p: AiPermission) = !paused && p in granted
    fun mustConfirm(a: ConfirmAction) = paused || a in confirm

    companion object {
        /** "Chế độ lập trình" preset: read, write, internet, GitHub. Terminal and Drive stay off. */
        val CODING_PRESET = setOf(AiPermission.READ_FILES, AiPermission.WRITE_CODE, AiPermission.INTERNET, AiPermission.GITHUB)

        fun encode(set: Set<Enum<*>>) = set.joinToString(",") { it.name }
        fun decodePermissions(raw: String?) = raw.orEmpty().split(',').mapNotNull { n -> AiPermission.entries.firstOrNull { it.name == n } }.toSet()
        fun decodeConfirm(raw: String?) = if (raw == null) ConfirmAction.entries.toSet()
            else raw.split(',').mapNotNull { n -> ConfirmAction.entries.firstOrNull { it.name == n } }.toSet()
    }
}

internal class PermissionStore(context: Context) {
    private val prefs = context.getSharedPreferences("ai_permissions", Context.MODE_PRIVATE)
    fun load() = PermissionSettings(
        PermissionSettings.decodePermissions(prefs.getString("granted", null)),
        // Confirmations added after the user last saved start switched on (always ask), never silently off.
        PermissionSettings.decodeConfirm(prefs.getString("confirm", null)) +
            ConfirmAction.entries.filter { prefs.contains("confirm") && it.name !in prefs.getString("confirm_known", "DELETE_OVERWRITE,INSTALL_APP,PAID_API")!!.split(',') },
        prefs.getBoolean("paused", false)
    )
    fun save(s: PermissionSettings) {
        prefs.edit().putString("granted", PermissionSettings.encode(s.granted))
            .putString("confirm", PermissionSettings.encode(s.confirm))
            .putString("confirm_known", ConfirmAction.entries.joinToString(",") { it.name })
            .putBoolean("paused", s.paused).apply()
    }
}
