package com.example.aioffline

import android.content.Context

internal enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Only green / yellow / red are used as accent colours, and only for status lights. */
internal enum class StatusLight { GREEN, YELLOW, RED }

internal data class ConnectionState(
    val checked: Boolean = false,
    val gateway: GatewayStatus = GatewayStatus(false, false, false),
    val bridge: Boolean = false,
    val embedded: EmbeddedStatus = EmbeddedStatus()
) {
    /** Light for the currently selected assistant mode. */
    fun light(mode: AssistantMode): StatusLight = when {
        mode != AssistantMode.GPT && embedded.enabled && embedded.available && embedded.loaded != null -> StatusLight.GREEN
        mode != AssistantMode.GPT && embedded.enabled && embedded.available && embedded.configured -> StatusLight.YELLOW
        !checked -> StatusLight.YELLOW
        !gateway.reachable -> StatusLight.RED
        mode == AssistantMode.GPT -> if (gateway.gptConfigured) StatusLight.GREEN else StatusLight.RED
        !embedded.enabled && gateway.localReady -> StatusLight.GREEN
        mode == AssistantMode.AUTO_GPT && gateway.gptConfigured -> StatusLight.GREEN
        else -> StatusLight.YELLOW
    }

    fun summary(mode: AssistantMode): String = when {
        mode != AssistantMode.GPT && embedded.enabled && embedded.available && embedded.loaded != null -> "Qwen trong ứng dụng đã nạp"
        mode != AssistantMode.GPT && embedded.enabled && embedded.available && embedded.configured -> "Qwen đã nhập — nạp khi trò chuyện"
        mode != AssistantMode.GPT && embedded.enabled && !embedded.available -> "APK chưa có bộ máy Qwen trực tiếp"
        mode != AssistantMode.GPT && embedded.enabled && !embedded.configured -> "Chưa nhập mô hình GGUF"
        !checked -> "Đang kiểm tra kết nối…"
        !gateway.reachable -> "Cổng AI chưa kết nối — chỉ dùng bộ nhớ trên máy"
        mode == AssistantMode.GPT && !gateway.gptConfigured -> "GPT chưa cấu hình trên cổng AI"
        !embedded.enabled && gateway.localReady -> "Mô hình ngoại tuyến sẵn sàng"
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

