package com.example.aioffline

import android.content.Context

internal enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Only green / yellow / red are used as accent colours, and only for status lights. */
internal enum class StatusLight { GREEN, YELLOW, RED }

internal data class ConnectionState(
    val checked: Boolean = false,
    val gateway: GatewayStatus = GatewayStatus(false, false, false),
    val bridge: Boolean = false
) {
    /** Light for the currently selected assistant mode. */
    fun light(mode: AssistantMode): StatusLight = when {
        !checked -> StatusLight.YELLOW
        !gateway.reachable -> StatusLight.RED
        mode == AssistantMode.GPT -> if (gateway.gptConfigured) StatusLight.GREEN else StatusLight.RED
        gateway.localReady -> StatusLight.GREEN
        mode == AssistantMode.AUTO_GPT && gateway.gptConfigured -> StatusLight.GREEN
        else -> StatusLight.YELLOW
    }

    fun summary(mode: AssistantMode): String = when {
        !checked -> "Đang kiểm tra kết nối…"
        !gateway.reachable -> "Cổng AI chưa kết nối — chỉ dùng bộ nhớ trên máy"
        mode == AssistantMode.GPT && !gateway.gptConfigured -> "GPT chưa cấu hình trên cổng AI"
        gateway.localReady -> "Mô hình ngoại tuyến sẵn sàng"
        mode == AssistantMode.AUTO_GPT && gateway.gptConfigured -> "Mô hình ngoại tuyến chưa chạy — sẽ dùng GPT"
        else -> "Cổng AI đã kết nối, mô hình ngoại tuyến chưa sẵn sàng"
    }
}

internal fun AssistantMode.label(): String = when (this) {
    AssistantMode.OFFLINE -> "Offline"
    AssistantMode.AUTO_GPT -> "Tự động + GPT"
    AssistantMode.GPT -> "GPT"
}

internal fun AssistantMode.description(): String = when (this) {
    AssistantMode.OFFLINE -> "Chỉ dùng mô hình trên điện thoại"
    AssistantMode.AUTO_GPT -> "Ngoại tuyến trước, GPT khi cần"
    AssistantMode.GPT -> "Gửi tin nhắn hiện tại tới GPT"
}

internal class UiPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("ui_settings", Context.MODE_PRIVATE)
    var themeMode: ThemeMode
        get() = runCatching { ThemeMode.valueOf(prefs.getString("theme", null) ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM)
        set(value) { prefs.edit().putString("theme", value.name).apply() }
}
