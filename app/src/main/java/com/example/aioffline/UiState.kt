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
        // A05.47: the model's own name (Qwen3.5, Gemma 4) when it is known.
        mode != AssistantMode.GPT && embedded.enabled && embedded.available && embedded.loaded != null ->
            "${(if (embedded.loaded == ModelSlot.CODER) embedded.coderModel else embedded.chatModel).ifEmpty { "Qwen" }} trong ứng dụng đã nạp"
        mode != AssistantMode.GPT && embedded.enabled && embedded.available && embedded.configured ->
            "${embedded.chatModel.ifEmpty { embedded.coderModel }.ifEmpty { "Qwen" }} đã nhập — nạp khi trò chuyện"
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

/** "0,8 giây", "12 giây", "1 phút 05 giây": how long the AI took, shown under the answer. */
internal fun elapsedLabel(ms: Long): String {
    val s = (ms.coerceAtLeast(0) + 500) / 1000
    return when {
        ms < 950 -> "0," + (ms.coerceAtLeast(100) / 100) + " giây"
        s < 60 -> "$s giây"
        else -> "${s / 60} phút " + (s % 60).toString().padStart(2, '0') + " giây"
    }
}

/** Choices that stay after the app is closed: theme, AI mode, chat tools and the open conversation. */
internal class UiPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("ui_settings", Context.MODE_PRIVATE)
    var themeMode: ThemeMode
        get() = runCatching { ThemeMode.valueOf(prefs.getString("theme", null) ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM)
        set(value) { prefs.edit().putString("theme", value.name).apply() }
    var mode: AssistantMode
        get() = runCatching { AssistantMode.valueOf(prefs.getString("mode", null) ?: "OFFLINE") }.getOrDefault(AssistantMode.OFFLINE)
        set(value) { prefs.edit().putString("mode", value.name).apply() }
    var autoOn: Boolean
        get() = prefs.getBoolean("auto_on", false)
        set(value) { prefs.edit().putBoolean("auto_on", value).apply() }
    var webOn: Boolean
        get() = prefs.getBoolean("web_on", false)
        set(value) { prefs.edit().putBoolean("web_on", value).apply() }
    var agentOn: Boolean
        get() = prefs.getBoolean("agent_on", false)
        set(value) { prefs.edit().putBoolean("agent_on", value).apply() }
    var projectOn: Boolean
        get() = prefs.getBoolean("project_on", false)
        set(value) { prefs.edit().putBoolean("project_on", value).apply() }
    /** A05.34 (Tín: "Các công cụ nên auto bật"): keep every tool on; false once the user turns tools off or declines. */
    var toolsAuto: Boolean
        get() = prefs.getBoolean("tools_auto", true)
        set(value) { prefs.edit().putBoolean("tools_auto", value).apply() }
    var lastChat: String?
        get() = prefs.getString("last_chat", null)
        set(value) { prefs.edit().putString("last_chat", value).apply() }
    /** Branch whose GitHub build the app offers as an update; null = the branch this APK was built from. */
    var updateBranch: String?
        get() = prefs.getString("update_branch", null)
        set(value) { prefs.edit().putString("update_branch", value).apply() }
}

