package com.example.aioffline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** What the assistant remembers on this phone, teaching it answers, and forgetting. */
@Composable
internal fun MemoryScreen(memoryQuery: suspend (String) -> String?, onTeach: () -> Unit, onMenu: () -> Unit) {
    val c = LocalChatColors.current
    val scope = rememberCoroutineScope()
    var facts by remember { mutableStateOf<String?>(null) }
    var confirmForget by remember { mutableStateOf(false) }
    suspend fun load() { facts = memoryQuery("Bạn nhớ gì về tôi?") ?: "Không đọc được bộ nhớ." }
    LaunchedEffect(Unit) { load() }

    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(AppIcons.Menu, "Mở thanh bên", onClick = onMenu)
            Text("Bộ nhớ", style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f).padding(start = 8.dp))
            IconAction(AppIcons.Refresh, "Tải lại") { scope.launch { load() } }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp)) {
            Section("AI đã ghi nhớ về bạn") {
                Text(facts ?: "Đang đọc…", style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.padding(14.dp))
            }
            Text(
                "Nói trong chat để AI ghi nhớ, vd \"Tôi tên Tín\", \"Tôi thích lập trình\". Bộ nhớ chỉ lưu trên điện thoại này.",
                style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(start = 6.dp, top = 8.dp)
            )
            Section("Dạy AI") {
                SettingRow("Dạy AI một câu trả lời", "Thêm cặp hỏi – đáp thủ công", onClick = onTeach) { Chevron() }
            }
            Section("Xóa") {
                SettingRow("Quên thông tin đã ghi nhớ", null, destructive = true, onClick = { confirmForget = true }) {}
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (confirmForget) MonoDialog(
        "Quên thông tin đã ghi nhớ?", "Các thông tin AI tự ghi nhớ về bạn sẽ bị xóa khỏi điện thoại.", "Quên", destructive = true,
        onConfirm = {
            confirmForget = false
            scope.launch { memoryQuery("Quên thông tin đã ghi nhớ"); load() }
        },
        onDismiss = { confirmForget = false }
    )
}
