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
        fun size(slot: ModelSlot) = if (slot == ModelSlot.CHAT) status.chatBytes else status.coderBytes
        fun fits(slot: ModelSlot) = size(slot) > 0 && (slot == status.loaded || size(slot) <= free - RESERVE)
        val smaller = ModelSlot.entries.filter(::fits).minByOrNull(::size)
        val selected = if (!fits(preferred) || conserve) smaller else preferred
        if (selected == null) return InferenceBudget(null, 0, "RAM hiện không đủ. Đóng ứng dụng khác hoặc nhập mô hình nhỏ hơn.")
        val label = if (selected == ModelSlot.CHAT) "Trò chuyện" else "Lập trình"
        val reason = when {
            !fits(preferred) -> "đổi mô hình vì thiếu RAM"
            conserve -> "giảm tải để tiết kiệm pin và nhiệt"
            else -> "bình thường"
        }
        return InferenceBudget(selected, if (conserve) 3 else 6, "$label · $reason")
    }

    fun display(): String = listOfNotNull(
        "RAM trống ${free / (1024 * 1024)} MiB",
        if (percent >= 0) "pin $percent%" else null,
        if (temperature > 0) "pin ${temperature / 10f} °C" else null
    ).joinToString(" · ")

    companion object {
        const val RESERVE = 1024L * 1024 * 1024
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
