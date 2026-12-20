package com.example.aioffline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.aioffline.AiPermission
import com.example.aioffline.ConfirmAction
import com.example.aioffline.PermissionSettings
import com.example.aioffline.StatusLight

private fun AiPermission.icon(): ImageVector = when (this) {
    AiPermission.READ_FILES -> AppIcons.Folder
    AiPermission.WRITE_CODE -> AppIcons.Pencil
    AiPermission.RUN_TERMUX -> AppIcons.Terminal
    AiPermission.INTERNET -> AppIcons.Globe
    AiPermission.GITHUB -> AppIcons.Branch
    AiPermission.DRIVE -> AppIcons.Drive
}

@Composable
internal fun PermissionsScreen(settings: PermissionSettings, onChange: (PermissionSettings) -> Unit, onBack: () -> Unit) {
    val c = LocalChatColors.current
    val red = StatusLight.RED.color()
    var confirmPreset by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(AppIcons.Back, "Quay lại", onClick = onBack)
            Text("Quyền truy cập", style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.padding(start = 8.dp))
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.drawer).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(AppIcons.Shield, null, tint = c.text, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Chế độ lập trình", style = MaterialTheme.typography.titleSmall, color = c.text)
                    Text("Bật nhanh: đọc tệp, sửa mã, Internet, GitHub", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
                PillButton("Thiết lập", enabled = !settings.paused) { confirmPreset = true }
            }

            if (settings.paused) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(red, 10)
                    Spacer(Modifier.width(8.dp))
                    Text("Mọi quyền đang tạm dừng. AI chỉ trò chuyện.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
            }

            Section("Quyền của AI") {
                AiPermission.entries.forEachIndexed { i, p ->
                    if (i > 0) RowDivider()
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(p.icon(), null, tint = c.text, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.title, style = MaterialTheme.typography.bodyLarge, color = c.text)
                            if (p == AiPermission.INTERNET) Text("Chat → + → AI tự hành hoặc Tìm trên web", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            else if (p == AiPermission.READ_FILES) Text("Kho mã → Trên máy: xem tệp trong Termux", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            else if (p == AiPermission.WRITE_CODE) Text("Lưu tệp sau khi xem khác biệt, có sao lưu", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            else if (p == AiPermission.RUN_TERMUX) Text("Terminal: cần ai-on --allow-run trong Termux", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            else if (p == AiPermission.GITHUB) Text("Kho mã: xem kho, đọc tệp (chỉ đọc). Chat: “Tìm kho GitHub game rắn săn mồi”; AI tự hành tự tra khi lập trình nếu có Internet.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            else if (!p.available) Text("Chưa khả dụng trong bản này", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        }
                        Switch(
                            checked = p in settings.granted,
                            enabled = !settings.paused,
                            onCheckedChange = { on -> onChange(settings.copy(granted = if (on) settings.granted + p else settings.granted - p)) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = c.onAccent, checkedTrackColor = c.accent, checkedBorderColor = c.accent,
                                uncheckedThumbColor = c.textSecondary, uncheckedTrackColor = c.composer, uncheckedBorderColor = c.border,
                                disabledCheckedTrackColor = c.disabled, disabledCheckedThumbColor = c.composer,
                                disabledUncheckedTrackColor = c.composer, disabledUncheckedThumbColor = c.disabled
                            )
                        )
                    }
                }
            }

            Section("Luôn hỏi trước khi") {
                ConfirmAction.entries.forEachIndexed { i, a ->
                    if (i > 0) RowDivider()
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            onChange(settings.copy(confirm = if (a in settings.confirm) settings.confirm - a else settings.confirm + a))
                        }.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = a in settings.confirm, onCheckedChange = null,
                            colors = CheckboxDefaults.colors(checkedColor = c.accent, checkmarkColor = c.onAccent, uncheckedColor = c.textSecondary),
                            modifier = Modifier.padding(12.dp)
                        )
                        Text(a.title, style = MaterialTheme.typography.bodyLarge, color = c.text)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, red, RoundedCornerShape(14.dp))
                    .clickable { onChange(settings.copy(paused = !settings.paused)) }.padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
            ) {
                if (!settings.paused) Icon(AppIcons.Pause, null, tint = red, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (settings.paused) "Tiếp tục các quyền" else "Tạm dừng mọi quyền", style = MaterialTheme.typography.labelLarge, color = red)
            }
            Text(
                "Quyền chỉ có hiệu lực khi tính năng tương ứng được phát hành. Mặc định AI không có quyền nào.",
                style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(top = 10.dp, bottom = 24.dp)
            )
        }
    }
    if (confirmPreset) MonoDialog(
        "Bật chế độ lập trình?",
        "Cho phép AI: đọc tệp dự án, ghi và sửa mã, truy cập Internet, GitHub. Chạy lệnh Termux và Google Drive vẫn tắt. Các mục \"Luôn hỏi trước khi\" giữ nguyên.",
        "Bật",
        onConfirm = { confirmPreset = false; onChange(settings.copy(granted = settings.granted + PermissionSettings.CODING_PRESET)) },
        onDismiss = { confirmPreset = false }
    )
}
