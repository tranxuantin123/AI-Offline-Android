package com.example.aioffline

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager

internal data class InferenceBudget(val slot: ModelSlot?, val threads: Int, val reason: String)

internal data class DeviceBudget(val free: Long, val low: Boolean, val percent: Int, val plugged: Boolean,
    val temperature: Int, val thermal: Int, val saving: Boolean) {
    // Deci-degrees Celsius from the battery sensor, not CPU temperature.
    val stopReason: String? get() = when {
        thermal >= 3 || temperature >= 450 -> "Máy đang nóng, hãy chờ nguội rồi thử lại."
        low || free in 0 until RESERVE -> "Thiếu RAM trống cho Qwen."
        !plugged && percent in 0..7 -> "Pin quá thấp, hãy cắm sạc."
        else -> null
    }

    fun choose(status: EmbeddedStatus, coding: Boolean): InferenceBudget {
        stopReason?.let { return InferenceBudget(null, 0, it) }
        val preferred = status.slot(coding) ?: return InferenceBudget(null, 0, "Chưa nhập GGUF.")
        val conserve = thermal >= 2 || temperature >= 410 || saving || (!plugged && percent in 0..20)
        fun fits(slot: ModelSlot, reserve: Long) =
            status.bytes(slot) > 0 && (slot == status.loaded || status.need(slot) <= free - reserve)
        // A05.56 (Tín 07:48: "python" used the coding model and Android closed the app with 8.4 GB "free"): the model asked
        // for runs only when it leaves SAFE free, and a model Android closed the app with only when there is CLOSED_MARGIN
        // more free than then. Otherwise the smallest model that fits is used, as before.
        fun closedBefore(slot: ModelSlot) =
            slot != status.loaded && status.closedAt(slot).let { it > 0 && free < it + CLOSED_MARGIN }
        fun roomy(slot: ModelSlot) = fits(slot, SAFE) && !closedBefore(slot)
        val smaller = ModelSlot.entries.filter { fits(it, RESERVE) }.minByOrNull(status::need)
        val selected = if (!roomy(preferred) || conserve) smaller else preferred
        if (selected == null) return InferenceBudget(null, 0, "RAM hiện không đủ. Đóng ứng dụng khác hoặc nhập mô hình nhỏ hơn.")
        fun label(slot: ModelSlot) = if (slot == ModelSlot.CHAT) "Trò chuyện" else "Lập trình"
        val reason = when {
            selected != preferred && closedBefore(preferred) ->
                "mô hình ${label(preferred)} từng làm app bị đóng khi RAM trống ${mb(status.closedAt(preferred))} MB, " +
                    "dùng lại khi trống từ ${mb(status.closedAt(preferred) + CLOSED_MARGIN)} MB"
            selected != preferred && !fits(preferred, SAFE) ->
                "đổi mô hình vì thiếu RAM (mô hình ${label(preferred)} cần ${mb(status.need(preferred) + SAFE)} MB RAM trống, " +
                    "đang có ${mb(free)} MB)"
            conserve -> "giảm tải để tiết kiệm pin và nhiệt"
            roomy(preferred) -> "bình thường"
            else -> "RAM trống thấp (${mb(free)} MB)"
        }
        return InferenceBudget(selected, if (conserve) 3 else 6, "${label(selected)} · $reason")
    }

    fun display(): String = listOfNotNull(
        "RAM trống ${free / (1024 * 1024)} MiB",
        if (percent >= 0) "pin $percent%" else null,
        if (temperature > 0) "pin ${temperature / 10f} °C" else null
    ).joinToString(" · ")

    companion object {
        private const val MB = 1024L * 1024
        const val RESERVE = 1024L * MB
        /** A05.56: what a model asked for must leave free while it runs (the system and other apps need it too). */
        const val SAFE = 3072L * MB
        /** A05.56: a model's context (KV cache, work buffers) on top of its weights, for up to 8192 tokens. */
        const val CONTEXT = 600L * MB
        /** A05.56: a model Android closed the app with runs again only with this much more free memory than then. */
        const val CLOSED_MARGIN = 2048L * MB
        fun mb(bytes: Long): Long = bytes / MB
        /** A05.55: memory Android says is free (MB), for the turn journal. */
        fun freeMb(context: Context): Long {
            val info = ActivityManager.MemoryInfo()
            context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
            return info.availMem / (1024 * 1024)
        }
        fun read(context: Context): DeviceBudget {
            val info = ActivityManager.MemoryInfo()
            context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
            val power = context.getSystemService(PowerManager::class.java)
            val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val percent = if (level >= 0 && scale > 0) level * 100 / scale else -1
            return DeviceBudget(info.availMem, info.lowMemory, percent,
                (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) > 0,
                battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0,
                if (Build.VERSION.SDK_INT >= 29) runCatching { power.currentThermalStatus }.getOrDefault(0) else 0,
                power.isPowerSaveMode)
        }
    }
}
