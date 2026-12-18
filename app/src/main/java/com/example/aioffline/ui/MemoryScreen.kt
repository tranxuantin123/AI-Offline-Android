package com.example.aioffline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.aioffline.Lesson
import kotlinx.coroutines.launch

/**
 * What the assistant remembers on this phone, teaching it answers, and forgetting.
 * A05.46: the Sổ kinh nghiệm (what the AI learnt by itself) — each lesson with where it came from and how often it was used,
 * deleted one by one or all; "Tự học" has the AI study a topic (or pick one itself) in the chat.
 */
@Composable
internal fun MemoryScreen(
    memoryQuery: suspend (String) -> String?, onTeach: () -> Unit, onMenu: () -> Unit,
    lessons: List<Lesson> = emptyList(), onRemoveLesson: (Long) -> Unit = {}, onClearLessons: () -> Unit = {},
    onStudy: (String?) -> Unit = {}
) {
    val c = LocalChatColors.current
    val scope = rememberCoroutineScope()
    var facts by remember { mutableStateOf<String?>(null) }
    var confirmForget by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var topic by rememberSaveable { mutableStateOf("") }
    var showAll by rememberSaveable { mutableStateOf(false) }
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
            Section("AI tự học · Sổ kinh nghiệm (${lessons.size})") {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        "AI ghi lại lỗi tự gặp khi chạy thử game, điều bạn phải nhắc hoặc dặn (nhớ là …, lần sau …), và ghi chú khi tự đọc " +
                            "tài liệu trên mạng. Lần sau làm việc, AI đọc các bài học hợp với việc đó.",
                        style = MaterialTheme.typography.bodySmall, color = c.textSecondary
                    )
                    MonoField(topic, { topic = it.take(80) }, "Tự học về… (để trống: AI tự chọn)", singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                    Row(Modifier.padding(top = 10.dp)) {
                        PillButton("Tự học", primary = true) {
                            onStudy(topic.trim().ifEmpty { null })
                            topic = ""
                        }
                    }
                }
                if (lessons.isEmpty()) {
                    RowDivider()
                    Text("Chưa có bài học nào.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary,
                        modifier = Modifier.padding(14.dp))
                }
                for (l in lessons.take(if (showAll) lessons.size else 20)) {
                    RowDivider()
                    Row(Modifier.fillMaxWidth().padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(l.text, style = MaterialTheme.typography.bodyMedium, color = c.text)
                            Text(
                                "${l.kind.title} · ${l.from.title}" + (if (l.seen > 1) " · gặp ${l.seen} lần" else "") +
                                    (if (l.used > 0) " · đã dùng ${l.used} lần" else "") +
                                    (if (l.title.isNotBlank()) " · ${l.title}" else ""),
                                style = MaterialTheme.typography.bodySmall, color = c.textSecondary
                            )
                        }
                        IconAction(AppIcons.Delete, "Xóa bài học") { onRemoveLesson(l.id) }
                    }
                }
                if (!showAll && lessons.size > 20) {
                    RowDivider()
                    SettingRow("Xem tất cả ${lessons.size} bài học", null, onClick = { showAll = true }) { Chevron() }
                }
            }
            Section("Dạy AI") {
                SettingRow("Dạy AI một câu trả lời", "Thêm cặp hỏi – đáp thủ công", onClick = onTeach) { Chevron() }
            }
            Section("Xóa") {
                SettingRow("Quên thông tin đã ghi nhớ", null, destructive = true, onClick = { confirmForget = true }) {}
                if (lessons.isNotEmpty()) {
                    RowDivider()
                    SettingRow("Xóa Sổ kinh nghiệm", "AI quên mọi bài học đã tự ghi", destructive = true, onClick = { confirmClear = true }) {}
                }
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
    if (confirmClear) MonoDialog(
        "Xóa Sổ kinh nghiệm?", "AI sẽ quên ${lessons.size} bài học đã tự ghi (lỗi đã gặp, điều bạn dặn, ghi chú tự học).", "Xóa", destructive = true,
        onConfirm = {
            confirmClear = false
            onClearLessons()
        },
        onDismiss = { confirmClear = false }
    )
}
