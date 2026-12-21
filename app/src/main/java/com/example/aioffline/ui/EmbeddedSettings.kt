package com.example.aioffline.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.aioffline.EmbeddedStatus
import com.example.aioffline.ModelSlot
import java.util.Locale

@Composable
internal fun EmbeddedSettings(
    status: EmbeddedStatus,
    busy: Boolean,
    message: String,
    canChange: Boolean,
    onEnable: (Boolean) -> Unit,
    onImport: (ModelSlot, Uri) -> Unit,
    onRemove: (ModelSlot) -> Unit,
    onUnload: () -> Unit,
    onRetry: (ModelSlot) -> Unit = {}
) {
    if (!status.available && !status.enabled) return
    val c = LocalChatColors.current
    val chatPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImport(ModelSlot.CHAT, uri)
    }
    val codePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImport(ModelSlot.CODER, uri)
    }
    fun label(bytes: Long): String = if (bytes <= 0) "Chưa nhập"
        else String.format(Locale.US, "%.2f GiB", bytes / 1073741824.0)
    /** A05.47: "Gemma 4 · 4.97 GiB". */
    fun model(name: String, bytes: Long): String = if (bytes > 0 && name.isNotEmpty()) "$name · ${label(bytes)}" else label(bytes)
    /** A05.56: what the model needs in memory while it runs, and a model Android closed the app with. */
    @Composable fun memory(slot: ModelSlot) {
        if (status.bytes(slot) <= 0) return
        val other = if (slot == ModelSlot.CHAT) ModelSlot.CODER else ModelSlot.CHAT
        val fallback = status.bytes(other) > 0 && status.need(other) < status.need(slot)
        Text("Cần khoảng ${status.need(slot) / 1048576} MB RAM khi chạy" + if (!fallback) "." else
            "; app chỉ dùng khi RAM trống từ ${(status.need(slot) + com.example.aioffline.DeviceBudget.SAFE) / 1048576} MB, " +
                "nếu không thì dùng mô hình ${if (other == ModelSlot.CHAT) "trò chuyện" else "lập trình"} (nhẹ hơn) để app không bị đóng.",
            color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
        val closed = status.closedAt(slot)
        if (closed > 0) {
            Text("Mô hình này từng làm app bị Android đóng khi RAM trống ${closed / 1048576} MB. App chỉ dùng lại khi RAM trống từ " +
                "${(closed + com.example.aioffline.DeviceBudget.CLOSED_MARGIN) / 1048576} MB (trừ khi đây là mô hình duy nhất).",
                color = c.text, style = MaterialTheme.typography.bodySmall)
            PillButton("Dùng lại", enabled = canChange) { onRetry(slot) }
        }
    }
    var removing by remember { mutableStateOf<ModelSlot?>(null) }
    removing?.let { slot ->
        val name = if (slot == ModelSlot.CHAT) "trò chuyện" else "lập trình"
        val other = if (slot == ModelSlot.CHAT) status.coderBytes else status.chatBytes
        AlertDialog(
            onDismissRequest = { removing = null },
            containerColor = c.drawer,
            title = { Text("Xóa mô hình $name?", style = MaterialTheme.typography.titleMedium, color = c.text) },
            text = {
                Text("Xóa bản sao trong app (${label(if (slot == ModelSlot.CHAT) status.chatBytes else status.coderBytes)}). Tệp gốc ngoài app không bị xóa. " +
                    if (other > 0) "Mô hình còn lại sẽ dùng cho cả trò chuyện và lập trình." else "Không còn mô hình nào: chat sẽ quay về Termux.",
                    color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
            },
            confirmButton = { TextButton(onClick = { removing = null; onRemove(slot) }) { Text("Xóa", color = c.text) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Hủy", color = c.textSecondary) } }
        )
    }
    Section("Qwen trong ứng dụng") {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (status.enabled) "Chạy trực tiếp trong Android" else "Hiện dùng Termux",
                style = MaterialTheme.typography.bodyLarge, color = c.text)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Trực tiếp", primary = status.enabled, enabled = canChange && status.available && status.configured) { onEnable(true) }
                PillButton("Termux", primary = !status.enabled, enabled = canChange) { onEnable(false) }
            }
            Text("Nhập GGUF đơn Qwen2.5, Qwen3, Qwen3.5 hoặc Gemma 4 (tối đa 8 GiB). Sao chép vào app, không xóa bản gốc. Mỗi lần chỉ nạp một mô hình để giữ RAM. Chỉ cần một mô hình: ô kia để trống thì app dùng nó cho mọi việc.",
                color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
            Text("Mô hình trò chuyện: ${model(status.chatModel, status.chatBytes)}" + if (status.loaded == ModelSlot.CHAT) " • đã nạp" else "",
                color = c.text)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(if (status.chatBytes > 0) "Thay GGUF trò chuyện" else "Nhập GGUF trò chuyện", enabled = canChange && status.available) {
                    chatPicker.launch(arrayOf("*/*"))
                }
                if (status.chatBytes > 0) PillButton("Xóa", enabled = canChange) { removing = ModelSlot.CHAT }
            }
            memory(ModelSlot.CHAT)
            Text("Mô hình lập trình (tùy chọn): ${model(status.coderModel, status.coderBytes)}" + if (status.loaded == ModelSlot.CODER) " • đã nạp" else "",
                color = c.text)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(if (status.coderBytes > 0) "Thay GGUF lập trình" else "Nhập GGUF lập trình", enabled = canChange && status.available) {
                    codePicker.launch(arrayOf("*/*"))
                }
                if (status.coderBytes > 0) PillButton("Xóa", enabled = canChange) { removing = ModelSlot.CODER }
            }
            memory(ModelSlot.CODER)
            PillButton("Giải phóng RAM", enabled = canChange && status.loaded != null, onClick = onUnload)
            if (busy || message.isNotBlank()) Text(message.ifBlank { "Đang xử lý…" }, color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
            Text("Chat không cần Termux. Đọc/sửa dự án trong Termux, chạy lệnh và kiểm thử vẫn cần cổng và quyền hiện có.",
                color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}
