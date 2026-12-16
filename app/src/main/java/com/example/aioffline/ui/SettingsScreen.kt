package com.example.aioffline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.aioffline.AssistantMode
import com.example.aioffline.ConnectionState
import com.example.aioffline.StatusLight
import com.example.aioffline.ThemeMode
import com.example.aioffline.description
import com.example.aioffline.label
import kotlinx.coroutines.launch

@Composable
internal fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    mode: AssistantMode,
    onModeSelect: (AssistantMode) -> Unit,
    connection: ConnectionState,
    checking: Boolean,
    pairing: String,
    onSavePairing: (String) -> Unit,
    onRefresh: () -> Unit,
    onTeach: () -> Unit,
    memoryQuery: suspend (String) -> String?,
    onClearHistory: () -> Unit,
    historyCount: Int,
    appInfo: String,
    onPermissions: () -> Unit,
    onBack: () -> Unit
) {
    val c = LocalChatColors.current
    val scope = rememberCoroutineScope()
    var draft by remember(pairing) { mutableStateOf(pairing) }
    var memoryText by remember { mutableStateOf<String?>(null) }
    var confirmForget by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(c.background).systemBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(AppIcons.Back, "Quay lại", onClick = onBack)
            Text("Cài đặt", style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.padding(start = 8.dp))
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Section("Giao diện") {
                Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(ThemeMode.SYSTEM to "Hệ thống", ThemeMode.LIGHT to "Sáng", ThemeMode.DARK to "Tối").forEach { (value, label) ->
                        val selected = value == themeMode
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                .background(if (selected) c.accent else c.composer)
                                .clickable { onThemeChange(value) }.padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) c.onAccent else c.text)
                        }
                    }
                }
            }

            Section("Trợ lý AI") {
                AssistantMode.entries.forEachIndexed { i, m ->
                    if (i > 0) RowDivider()
                    SettingRow(m.label(), m.description(), onClick = { onModeSelect(m) }) {
                        if (m == mode) Icon(AppIcons.Check, null, tint = c.text, modifier = Modifier.size(20.dp))
                    }
                }
            }

            Section("Quyền truy cập") {
                SettingRow("Quyền của AI", "Đọc/sửa mã, Termux, Internet, GitHub, Drive", onClick = onPermissions) { Chevron() }
            }

            Section("Kết nối") {
                StatusRow("Cổng AI (Termux)", when {
                    !connection.checked -> StatusLight.YELLOW
                    connection.gateway.reachable -> StatusLight.GREEN
                    else -> StatusLight.RED
                }, when {
                    !connection.checked -> "Đang kiểm tra"
                    connection.gateway.reachable -> "Đã ghép nối"
                    else -> "Chưa kết nối"
                })
                RowDivider()
                StatusRow("Mô hình ngoại tuyến", when {
                    !connection.checked -> StatusLight.YELLOW
                    connection.gateway.localReady -> StatusLight.GREEN
                    connection.gateway.reachable -> StatusLight.YELLOW
                    else -> StatusLight.RED
                }, if (connection.gateway.localReady) "Sẵn sàng" else "Chưa sẵn sàng")
                RowDivider()
                StatusRow("GPT", if (connection.gateway.gptConfigured) StatusLight.GREEN else if (connection.checked) StatusLight.RED else StatusLight.YELLOW,
                    if (connection.gateway.gptConfigured) "Đã cấu hình" else "Chưa cấu hình")
                RowDivider()
                StatusRow("Termux Bridge", if (connection.bridge) StatusLight.GREEN else if (connection.checked) StatusLight.RED else StatusLight.YELLOW,
                    if (connection.bridge) "HTTP 200 (chỉ đọc)" else "Chưa phản hồi")
                RowDivider()
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Bật cổng bằng lệnh ai-on trong Termux rồi mở lại app: app tự kết nối trong 2 phút đầu. Chỉ dán mã khi tự kết nối không được. Không nhập API key vào ứng dụng.",
                        style = MaterialTheme.typography.bodySmall, color = c.textSecondary
                    )
                    MonoField(
                        draft, { if (it.length <= 100) draft = it }, "Mã ghép nối", singleLine = true,
                        visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton(if (checking) "Đang kiểm tra…" else "Lưu & kiểm tra", primary = true, enabled = !checking) { onSavePairing(draft.trim()) }
                        PillButton("Kiểm tra lại", enabled = !checking, onClick = onRefresh)
                    }
                }
            }

            Section("Bộ nhớ") {
                SettingRow("Dạy AI một câu trả lời", "Thêm cặp hỏi – đáp thủ công", onClick = onTeach) { Chevron() }
                RowDivider()
                SettingRow("Thông tin AI đã ghi nhớ", "Tên, quê quán, nghề nghiệp, sở thích…", onClick = {
                    scope.launch { memoryText = memoryQuery("Bạn nhớ gì về tôi?") ?: "Không đọc được bộ nhớ." }
                }) { Chevron() }
                RowDivider()
                SettingRow("Quên thông tin đã ghi nhớ", null, destructive = true, onClick = { confirmForget = true }) {}
            }

            Section("Lịch sử trò chuyện") {
                SettingRow("Xóa tất cả cuộc trò chuyện", "$historyCount cuộc trò chuyện lưu trên máy", destructive = true,
                    onClick = { confirmClear = true }) {}
            }

            Section("Giới thiệu") {
                SettingRow("AI Ngoại Tuyến", appInfo, onClick = null) {}
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    memoryText?.let {
        MonoDialog("Thông tin đã ghi nhớ", it, "Đóng", onConfirm = { memoryText = null }, onDismiss = { memoryText = null }, dismiss = null)
    }
    if (confirmForget) MonoDialog(
        "Quên thông tin đã ghi nhớ?", "Các thông tin AI tự ghi nhớ về bạn sẽ bị xóa khỏi điện thoại.", "Quên", destructive = true,
        onConfirm = {
            confirmForget = false
            scope.launch { memoryText = memoryQuery("Quên thông tin đã ghi nhớ") ?: "Không xóa được bộ nhớ." }
        },
        onDismiss = { confirmForget = false }
    )
    if (confirmClear) MonoDialog(
        "Xóa tất cả cuộc trò chuyện?", "Lịch sử trò chuyện sẽ bị xóa khỏi điện thoại. Không ảnh hưởng thông tin đã ghi nhớ.", "Xóa", destructive = true,
        onConfirm = { confirmClear = false; onClearHistory() },
        onDismiss = { confirmClear = false }
    )
}

@Composable
internal fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalChatColors.current
    Text(title, style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(start = 6.dp, top = 18.dp, bottom = 8.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.drawer), content = content)
}

@Composable
internal fun RowDivider() = HorizontalDivider(color = LocalChatColors.current.border, modifier = Modifier.padding(start = 14.dp))

@Composable
internal fun Chevron() = Icon(AppIcons.ChevronRight, null, tint = LocalChatColors.current.textSecondary, modifier = Modifier.size(20.dp))

@Composable
internal fun SettingRow(title: String, subtitle: String?, destructive: Boolean = false, onClick: (() -> Unit)?, trailing: @Composable () -> Unit) {
    val c = LocalChatColors.current
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (destructive) StatusLight.RED.color() else c.text)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        trailing()
    }
}

@Composable
private fun StatusRow(title: String, light: StatusLight, value: String) {
    val c = LocalChatColors.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        Spacer(Modifier.width(10.dp))
        StatusDot(light.color(), 10)
    }
}

@Composable
internal fun PillButton(label: String, primary: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val c = LocalChatColors.current
    Box(
        Modifier.clip(RoundedCornerShape(20.dp)).background(
            when { !enabled -> c.disabled; primary -> c.accent; else -> c.composer }
        ).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (primary || !enabled) c.onAccent else c.text)
    }
}
