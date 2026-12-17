package com.example.aioffline.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.aioffline.AssistantMode
import com.example.aioffline.ConnectionState
import com.example.aioffline.Conversation
import com.example.aioffline.Markdown
import com.example.aioffline.OfflineEngine
import com.example.aioffline.description
import com.example.aioffline.label
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import android.content.ActivityNotFoundException
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.example.aioffline.Voice
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

internal data class ChatMessage(
    val id: Long,
    val text: String,
    val fromUser: Boolean,
    val source: String = "",
    val animate: Boolean = false,
    /** Shows "Bật AI đọc & sửa dự án" / "Mở Kho mã" under a guide reply. */
    val projectActions: Boolean = false,
    /** A05.20: the review of the AI's GitHub changes; "Gửi lên GitHub" / "Bỏ" while they are still waiting. */
    val changeActions: Boolean = false
)

@Composable
internal fun StatusDot(color: androidx.compose.ui.graphics.Color, size: Int = 8) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(color))
}

@Composable
internal fun IconAction(icon: ImageVector, description: String, enabled: Boolean = true, onClick: () -> Unit) {
    val c = LocalChatColors.current
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(icon, description, tint = if (enabled) c.text else c.disabled, modifier = Modifier.size(24.dp))
    }
}

@Composable
internal fun ChatScreen(
    messages: List<ChatMessage>,
    liveText: StateFlow<String>,
    responding: Boolean,
    mode: AssistantMode,
    connection: ConnectionState,
    onMenu: () -> Unit,
    onNewChat: () -> Unit,
    onModeSelect: (AssistantMode) -> Unit,
    onStatus: () -> Unit,
    webOn: Boolean,
    onToggleWeb: () -> Unit,
    autoAvailable: Boolean = false,
    autoOn: Boolean = false,
    onToggleAuto: () -> Unit = {},
    allOn: Boolean = false,
    onToggleAll: () -> Unit = {},
    onAllOff: () -> Unit = {},
    onTasks: () -> Unit = {},
    gameLabel: String? = null,
    onClearGame: () -> Unit = {},
    onPlayGame: (String) -> Unit = {},
    attachment: String? = null,
    onClearAttachment: () -> Unit = {},
    agentOn: Boolean = false,
    agentAsks: Boolean = true,
    onToggleAgent: () -> Unit = {},
    projectOn: Boolean = false,
    projectLabel: String = "",
    projectAsks: Boolean = true,
    onToggleProject: () -> Unit = {},
    onOpenCode: () -> Unit = {},
    startedAt: Long = 0L,
    onStop: () -> Unit = {},
    speakingId: Long? = null,
    onSpeak: (ChatMessage) -> Unit = {},
    notice: String? = null,
    onPickImage: () -> Unit = {},
    pendingChangesId: Long? = null,
    onSendChanges: () -> Unit = {},
    onDiscardChanges: () -> Unit = {},
    onSend: (String) -> Unit,
    onAnimationDone: (Long) -> Unit
) {
    val c = LocalChatColors.current
    val preview by liveText.collectAsState()
    var input by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    // Voice input: Android's speech screen (Vietnamese); the words go into the message box to check before sending.
    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty().trim()
        if (heard.isNotEmpty()) input = (if (input.isBlank()) heard else input.trimEnd() + " " + heard).take(2000)
    }
    var modeMenu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, responding) { if (listState.firstVisibleItemIndex > 0) listState.animateScrollToItem(0) }

    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding().imePadding()) {
        // Top bar
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(AppIcons.Menu, "Mở thanh bên", onClick = onMenu)
            Box(Modifier.weight(1f)) {
                Row(
                    Modifier.clip(RoundedCornerShape(10.dp)).clickable { modeMenu = true }.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("A XT AI", style = MaterialTheme.typography.titleMedium, color = c.text)
                    Spacer(Modifier.width(6.dp))
                    Text(mode.label(), style = MaterialTheme.typography.titleMedium, color = c.textSecondary)
                    Icon(AppIcons.ChevronDown, null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(expanded = modeMenu, onDismissRequest = { modeMenu = false }, modifier = Modifier.background(c.drawer)) {
                    AssistantMode.entries.forEach { m ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(m.label(), style = MaterialTheme.typography.bodyLarge, color = c.text)
                                    Text(m.description(), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                }
                            },
                            trailingIcon = { if (m == mode) Icon(AppIcons.Check, null, tint = c.text, modifier = Modifier.size(20.dp)) },
                            enabled = !responding,
                            onClick = { modeMenu = false; onModeSelect(m) }
                        )
                    }
                }
            }
            IconButton(onClick = onStatus) { StatusDot(connection.light(mode).color(), 10) }
            IconAction(AppIcons.NewChat, "Cuộc trò chuyện mới", enabled = !responding, onClick = onNewChat)
        }

        // Messages (reverse layout keeps the newest content pinned to the bottom while it grows)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty() && !responding) {
                Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Mình có thể giúp gì cho bạn?", style = MaterialTheme.typography.titleLarge, color = c.text, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(connection.light(mode).color())
                        Spacer(Modifier.width(8.dp))
                        Text(connection.summary(mode), style = MaterialTheme.typography.bodySmall, color = c.textSecondary, textAlign = TextAlign.Center)
                    }
                }
            }
            LazyColumn(
                state = listState,
                reverseLayout = true,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.Bottom)
            ) {
                if (responding) item(key = "live") { LiveReply(preview, startedAt) }
                items(items = messages.asReversed(), key = { m: ChatMessage -> m.id }) { m: ChatMessage ->
                    if (m.fromUser) UserBubble(m.text)
                    else AssistantMessage(m, onAnimationDone, projectOn, onToggleProject, onOpenCode, speakingId == m.id,
                        changesWaiting = m.changeActions && m.id == pendingChangesId && !responding,
                        onSendChanges = onSendChanges, onDiscardChanges = onDiscardChanges,
                        onPlayGame = onPlayGame) { onSpeak(m) }
                }
            }
        }

        // Composer
        Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 6.dp)) {
            if (attachment != null) Row(
                Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(16.dp)).background(c.composer)
                    .clickable(enabled = !responding, onClick = onClearAttachment).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(AppIcons.Code, null, tint = c.text, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(attachment, style = MaterialTheme.typography.labelMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 240.dp))
                Spacer(Modifier.width(6.dp))
                Text("✕", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            }
            // A05.33: several tools on → one label "AI tự chọn: …"; tap it to turn them all off.
            val toolNames = listOfNotNull(
                "Tự hành".takeIf { autoOn }, "Dự án".takeIf { projectOn }, "Terminal".takeIf { agentOn }, "Web".takeIf { webOn }
            )
            val several = toolNames.size >= 2
            if (several && attachment == null) Row(
                Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(16.dp)).background(c.composer)
                    .clickable(enabled = !responding, onClick = onAllOff).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(AppIcons.Check, null, tint = c.text, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("AI tự chọn: " + toolNames.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = c.text,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 280.dp))
                Spacer(Modifier.width(6.dp))
                Text("✕", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            }
            if (autoOn && (!several || attachment != null)) Row(
                Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(16.dp)).background(c.composer)
                    .clickable(enabled = !responding, onClick = onToggleAuto).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(AppIcons.Globe, null, tint = c.text, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (attachment == null) "AI tự hành · Qwen + tra cứu" else "AI tự hành · tệp không gửi lên web",
                    style = MaterialTheme.typography.labelMedium, color = c.text)
                Spacer(Modifier.width(6.dp))
                Text("✕", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            }
            if (gameLabel != null && attachment == null) Row(
                Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(16.dp)).background(c.composer)
                    .clickable(enabled = !responding, onClick = onClearGame).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(AppIcons.Code, null, tint = c.text, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sửa game: $gameLabel", style = MaterialTheme.typography.labelMedium, color = c.text)
                Spacer(Modifier.width(6.dp))
                Text("✕", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            }
            if (agentOn && attachment == null && !several) Row(
                Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(16.dp)).background(c.composer)
                    .clickable(enabled = !responding, onClick = onToggleAgent).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(AppIcons.Terminal, null, tint = c.text, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("AI dùng Terminal", style = MaterialTheme.typography.labelMedium, color = c.text)
                Spacer(Modifier.width(6.dp))
                Text("✕", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            }
            if (projectOn && attachment == null && !several) Row(
                Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(16.dp)).background(c.composer)
                    .clickable(enabled = !responding, onClick = onToggleProject).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(AppIcons.Folder, null, tint = c.text, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("AI đọc & sửa: $projectLabel", style = MaterialTheme.typography.labelMedium, color = c.text, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 260.dp))
                Spacer(Modifier.width(6.dp))
                Text("✕", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            }
            if (webOn && attachment == null && !several) Row(
                Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(16.dp)).background(c.composer)
                    .clickable(enabled = !responding, onClick = onToggleWeb).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(AppIcons.Globe, null, tint = c.text, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Tìm trên web", style = MaterialTheme.typography.labelMedium, color = c.text)
                Spacer(Modifier.width(6.dp))
                Text("✕", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(c.composer)
                    .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                // Tools menu: features that change how the next message is answered open from here.
                var tools by remember { mutableStateOf(false) }
                Box(Modifier.padding(end = 6.dp)) {
                    Box(
                        Modifier.size(38.dp).clip(CircleShape).clickable(enabled = !responding) { tools = true },
                        contentAlignment = Alignment.Center
                    ) { Icon(AppIcons.Plus, "Công cụ", tint = c.text, modifier = Modifier.size(22.dp)) }
                    DropdownMenu(expanded = tools, onDismissRequest = { tools = false }, modifier = Modifier.background(c.drawer)) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(AppIcons.Check, null, tint = c.text, modifier = Modifier.size(20.dp)) },
                            text = {
                                Column {
                                    Text(if (allOn) "Tắt tất cả công cụ" else "Bật tất cả công cụ", style = MaterialTheme.typography.bodyLarge, color = c.text)
                                    Text("AI tự chọn: dự án, Terminal, web" + if (autoAvailable) ", tự hành" else "",
                                        style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                }
                            },
                            trailingIcon = { if (allOn) Icon(AppIcons.Check, null, tint = c.text, modifier = Modifier.size(20.dp)) },
                            onClick = { tools = false; onToggleAll() }
                        )
                        if (autoAvailable) DropdownMenuItem(
                            leadingIcon = { Icon(AppIcons.Globe, null, tint = c.text, modifier = Modifier.size(20.dp)) },
                            text = {
                                Column {
                                    Text("AI tự hành", style = MaterialTheme.typography.bodyLarge, color = c.text)
                                    Text("Qwen tự tra tài liệu và kiểm thử dự án", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                }
                            },
                            trailingIcon = { if (autoOn) Icon(AppIcons.Check, null, tint = c.text, modifier = Modifier.size(20.dp)) },
                            onClick = { tools = false; onToggleAuto() }
                        )
                        if (autoAvailable) DropdownMenuItem(
                            leadingIcon = { Icon(AppIcons.Check, null, tint = c.text, modifier = Modifier.size(20.dp)) },
                            text = {
                                Column {
                                    Text("Nhiệm vụ", style = MaterialTheme.typography.bodyLarge, color = c.text)
                                    Text("Tiếp tục, hẹn giờ và kiểm tra bản dựng", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                }
                            },
                            onClick = { tools = false; onTasks() }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(AppIcons.Image, null, tint = c.text, modifier = Modifier.size(20.dp)) },
                            text = {
                                Column {
                                    Text("Ảnh: đọc chữ trong ảnh", style = MaterialTheme.typography.bodyLarge, color = c.text)
                                    Text("Chọn ảnh, AI trả lời về chữ trong ảnh (không cần mạng)", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                }
                            },
                            onClick = { tools = false; onPickImage() }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(AppIcons.Globe, null, tint = c.text, modifier = Modifier.size(20.dp)) },
                            text = {
                                Column {
                                    Text("Tìm trên web", style = MaterialTheme.typography.bodyLarge, color = c.text)
                                    Text("Tra cứu Wikipedia, ghi nguồn", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                }
                            },
                            trailingIcon = { if (webOn) Icon(AppIcons.Check, null, tint = c.text, modifier = Modifier.size(20.dp)) },
                            onClick = { tools = false; onToggleWeb() }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(AppIcons.Terminal, null, tint = c.text, modifier = Modifier.size(20.dp)) },
                            text = {
                                Column {
                                    Text("AI dùng Terminal", style = MaterialTheme.typography.bodyLarge, color = c.text)
                                    Text(if (agentAsks) "AI tự chạy lệnh, hỏi bạn trước mỗi lệnh" else "AI tự chạy lệnh, không hỏi (lệnh xóa/cài vẫn hỏi nếu bật)",
                                        style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                }
                            },
                            trailingIcon = { if (agentOn) Icon(AppIcons.Check, null, tint = c.text, modifier = Modifier.size(20.dp)) },
                            onClick = { tools = false; onToggleAgent() }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(AppIcons.Folder, null, tint = c.text, modifier = Modifier.size(20.dp)) },
                            text = {
                                Column {
                                    Text("AI tự đọc & sửa dự án", style = MaterialTheme.typography.bodyLarge, color = c.text)
                                    Text("Thư mục đang mở ở Kho mã → Trên máy. " + if (projectAsks) "Hỏi trước khi ghi" else "Ghi không hỏi, có sao lưu",
                                        style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                }
                            },
                            trailingIcon = { if (projectOn) Icon(AppIcons.Check, null, tint = c.text, modifier = Modifier.size(20.dp)) },
                            onClick = { tools = false; onToggleProject() }
                        )
                    }
                }
                Box(Modifier.weight(1f).padding(vertical = 10.dp)) {
                    if (input.isEmpty()) Text(when { attachment != null -> "Hỏi về nội dung đính kèm"; gameLabel != null -> "Nhắn để sửa game"; several -> "Hỏi hoặc giao việc (AI tự chọn công cụ)"; agentOn -> "Giao việc cho AI (dùng Terminal)"; projectOn -> "Giao việc trong dự án"; autoOn -> "Hỏi hoặc tạo dự án mới"; webOn -> "Hỏi và tra cứu web"; else -> "Nhắn tin" }, style = MaterialTheme.typography.bodyLarge, color = c.textSecondary)
                    BasicTextField(
                        value = input,
                        onValueChange = { if (it.length <= 2000) input = it },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
                        cursorBrush = SolidColor(c.text),
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (!responding) Box(
                    Modifier.padding(start = 2.dp).size(38.dp).clip(CircleShape).clickable {
                        try { listen.launch(Voice.listenIntent()) }
                        catch (_: ActivityNotFoundException) { Toast.makeText(context, "Máy chưa có dịch vụ nhập bằng giọng nói (Google).", Toast.LENGTH_LONG).show() }
                    },
                    contentAlignment = Alignment.Center
                ) { Icon(AppIcons.Mic, "Nói để nhập", tint = c.text, modifier = Modifier.size(22.dp)) }
                val canSend = input.isNotBlank() && !responding
                Box(
                    Modifier.padding(start = 6.dp).size(38.dp).clip(CircleShape)
                        .background(if (canSend || responding) c.accent else c.disabled)
                        .clickable(enabled = canSend || responding) { if (responding) onStop() else { onSend(input.trim()); input = "" } },
                    contentAlignment = Alignment.Center
                ) {
                    if (responding) Icon(AppIcons.Stop, "Dừng", tint = c.onAccent, modifier = Modifier.size(18.dp))
                    else Icon(AppIcons.Send, "Gửi", tint = c.onAccent, modifier = Modifier.size(20.dp))
                }
            }
            if (!notice.isNullOrBlank()) Text(
                notice, style = MaterialTheme.typography.labelSmall, color = c.textSecondary, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
            Text(
                if (autoOn) "Chạm AI tự hành để tắt. Nút ■ dừng nhiệm vụ." else "AI có thể sai. Offline mặc định; GPT chỉ dùng khi bạn chọn.",
                style = MaterialTheme.typography.labelSmall, color = c.textSecondary, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun UserBubble(text: String) {
    val c = LocalChatColors.current
    Box(Modifier.fillMaxWidth().padding(start = 56.dp), contentAlignment = Alignment.CenterEnd) {
        SelectionContainer {
            Text(
                text, style = MaterialTheme.typography.bodyLarge, color = c.text,
                modifier = Modifier.clip(RoundedCornerShape(22.dp)).background(c.userBubble).padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}

/** Reveals the reply character by character (bounded to ~1.5 s for long replies). */
@Composable
private fun rememberTypewriter(full: String, animate: Boolean, onDone: () -> Unit): String {
    var shown by remember(full) { mutableIntStateOf(if (animate) 0 else full.length) }
    LaunchedEffect(full, animate) {
        if (!animate) return@LaunchedEffect
        val step = max(1, full.length / 90)
        while (shown < full.length) {
            delay(16)
            var next = min(full.length, shown + step)
            if (next < full.length && Character.isLowSurrogate(full[next])) next++
            shown = next
        }
        onDone()
    }
    return if (shown >= full.length) full else full.substring(0, shown)
}

/** A05.30: the source of a Xưởng game message ("Xưởng game · <slug> • time") carries the game to open. */
internal const val GAME_SOURCE = "Xưởng game · "

@Composable
private fun AssistantMessage(
    m: ChatMessage,
    onAnimationDone: (Long) -> Unit,
    projectOn: Boolean = false,
    onToggleProject: () -> Unit = {},
    onOpenCode: () -> Unit = {},
    speaking: Boolean = false,
    changesWaiting: Boolean = false,
    onSendChanges: () -> Unit = {},
    onDiscardChanges: () -> Unit = {},
    onPlayGame: (String) -> Unit = {},
    onSpeak: () -> Unit = {}
) {
    val c = LocalChatColors.current
    val clipboard = LocalClipboardManager.current
    val shown = rememberTypewriter(m.text, m.animate) { onAnimationDone(m.id) }
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1500); copied = false } }
    Column(Modifier.fillMaxWidth()) {
        SelectionContainer { MarkdownView(shown) }
        if (shown.length == m.text.length && m.projectActions) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                PillButton(if (projectOn) "Đã bật AI đọc & sửa" else "Bật AI đọc & sửa dự án", primary = !projectOn, enabled = !projectOn, onClick = onToggleProject)
                PillButton("Mở Kho mã", onClick = onOpenCode)
            }
        }
        val game = m.source.takeIf { it.startsWith(GAME_SOURCE) }?.removePrefix(GAME_SOURCE)?.substringBefore(' ')
        if (shown.length == m.text.length && game != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                PillButton("Chơi thử", primary = true) { onPlayGame(game) }
            }
        }
        if (shown.length == m.text.length && changesWaiting) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                PillButton("Gửi lên GitHub", primary = true, onClick = onSendChanges)
                PillButton("Bỏ", onClick = onDiscardChanges)
            }
        }
        if (shown.length == m.text.length) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                IconButton(onClick = { clipboard.setText(AnnotatedString(Markdown.toPlainText(m.text))); copied = true }, modifier = Modifier.size(36.dp)) {
                    Icon(if (copied) AppIcons.Check else AppIcons.Copy, "Sao chép", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onSpeak, modifier = Modifier.size(36.dp)) {
                    Icon(if (speaking) AppIcons.Stop else AppIcons.Speaker, if (speaking) "Dừng đọc" else "Đọc to", tint = if (speaking) c.text else c.textSecondary, modifier = Modifier.size(18.dp))
                }
                if (m.source.isNotBlank()) Text(m.source, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
            }
        }
    }
}

@Composable
private fun LiveReply(preview: String, startedAt: Long = 0L) {
    val c = LocalChatColors.current
    // "Đang xử lý · 12 giây", updated every second while the AI works.
    val seconds by produceState(0L, startedAt) {
        while (true) { value = if (startedAt > 0) (System.currentTimeMillis() - startedAt) / 1000 else 0; delay(1000) }
    }
    Column(Modifier.fillMaxWidth()) {
        if (preview.isBlank()) {
            val pulse by rememberInfiniteTransition(label = "typing").animateFloat(
                0.3f, 1f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "alpha"
            )
            Box(Modifier.padding(vertical = 6.dp).size(12.dp).alpha(pulse).clip(CircleShape).background(c.text))
        } else {
            MarkdownView(preview + " ●", Modifier.fillMaxWidth())
        }
        if (startedAt > 0) Text("Đang xử lý · $seconds giây", style = MaterialTheme.typography.labelSmall, color = c.textSecondary,
            modifier = Modifier.padding(top = 4.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DrawerContent(
    conversations: List<Conversation>,
    currentId: String?,
    onNewChat: () -> Unit,
    onOpen: (Conversation) -> Unit,
    onDelete: (Conversation) -> Unit,
    memorySelected: Boolean = false,
    onMemory: () -> Unit = {},
) {
    val c = LocalChatColors.current
    var pendingDelete by remember { mutableStateOf<Conversation?>(null) }
    ModalDrawerSheet(drawerContainerColor = c.drawer, drawerShape = RoundedCornerShape(topEnd = 0.dp, bottomEnd = 0.dp), modifier = Modifier.width(300.dp)) {
        Column(Modifier.fillMaxHeight().padding(horizontal = 10.dp)) {
            Spacer(Modifier.height(8.dp))
            DrawerRow(AppIcons.NewChat, "Cuộc trò chuyện mới", false, onNewChat)
            DrawerRow(AppIcons.Memory, "Bộ nhớ", memorySelected, onMemory)
            Text(
                "Gần đây", style = MaterialTheme.typography.labelMedium, color = c.textSecondary,
                modifier = Modifier.padding(start = 14.dp, top = 18.dp, bottom = 6.dp)
            )
            LazyColumn(Modifier.weight(1f)) {
                if (conversations.isEmpty()) item {
                    Text("Chưa có cuộc trò chuyện", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                }
                items(conversations, key = { it.id }) { conv ->
                    Text(
                        conv.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium, color = c.text,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .background(if (conv.id == currentId) c.selected else c.drawer)
                            .combinedClickable(onClick = { onOpen(conv) }, onLongClick = { pendingDelete = conv })
                            .padding(horizontal = 14.dp, vertical = 11.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
    pendingDelete?.let { conv ->
        MonoDialog(
            title = "Xóa cuộc trò chuyện?",
            text = "\"${conv.title}\" sẽ bị xóa khỏi điện thoại.",
            confirm = "Xóa", destructive = true,
            onConfirm = { onDelete(conv); pendingDelete = null },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun DrawerRow(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalChatColors.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (selected) c.selected else c.drawer)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = c.text, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = c.text)
    }
}

@Composable
internal fun MonoDialog(
    title: String,
    text: String,
    confirm: String,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismiss: String? = "Hủy",
    alternative: Pair<String, () -> Unit>? = null
) {
    val c = LocalChatColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.drawer,
        title = { Text(title, style = MaterialTheme.typography.titleMedium, color = c.text) },
        text = { Text(text, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary) },
        confirmButton = {
            alternative?.let { (label, action) ->
                TextButton(onClick = action) { Text(label, color = c.text) }
            }
            TextButton(onClick = onConfirm) {
                Text(confirm, color = if (destructive) com.example.aioffline.StatusLight.RED.color() else c.text)
            }
        },
        dismissButton = dismiss?.let { { TextButton(onClick = onDismiss) { Text(it, color = c.textSecondary) } } }
    )
}

@Composable
internal fun ConsentDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) = MonoDialog(
    title = "Cho phép GPT trực tuyến?",
    text = "GPT sẽ nhận riêng tin nhắn bạn gửi trong chế độ này. Không tự gửi bộ nhớ hoặc lịch sử cục bộ. API có thể tính phí. Tùy chọn có hiệu lực trong phiên mở ứng dụng này.",
    confirm = "Đồng ý",
    onConfirm = onConfirm,
    onDismiss = onDismiss
)

@Composable
internal fun MonoField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
                       enabled: Boolean = true, singleLine: Boolean = false, minLines: Int = 1, maxLines: Int = 4,
                       visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None) {
    val c = LocalChatColors.current
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text(label) }, enabled = enabled,
        singleLine = singleLine, minLines = minLines, maxLines = if (singleLine) 1 else maxLines,
        visualTransformation = visualTransformation,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.text, unfocusedBorderColor = c.border, focusedLabelColor = c.text,
            unfocusedLabelColor = c.textSecondary, cursorColor = c.text, focusedTextColor = c.text, unfocusedTextColor = c.text,
            focusedContainerColor = c.composer, unfocusedContainerColor = c.composer
        ),
        modifier = modifier
    )
}

@Composable
internal fun TeachDialog(engine: OfflineEngine, initialQuestion: String, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val c = LocalChatColors.current
    var question by rememberSaveable { mutableStateOf(initialQuestion) }
    var answer by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = c.drawer,
        title = { Text("Dạy AI một câu trả lời", style = MaterialTheme.typography.titleMedium, color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MonoField(question, { if (it.length <= 200) question = it }, "Câu hỏi", enabled = !saving, maxLines = 3)
                MonoField(answer, { if (it.length <= 1000) answer = it }, "Câu trả lời", enabled = !saving, minLines = 2, maxLines = 5)
                if (error) Text("Không lưu được. Hãy thử lại.", color = com.example.aioffline.StatusLight.RED.color())
            }
        },
        confirmButton = {
            TextButton(enabled = !saving && question.isNotBlank() && answer.isNotBlank(), onClick = {
                saving = true
                error = false
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { runCatching { engine.teach(question, answer) }.getOrDefault(false) }
                    saving = false
                    if (ok) onSaved() else error = true
                }
            }) { Text(if (saving) "Đang lưu…" else "Lưu", color = c.text) }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Hủy", color = c.textSecondary) } }
    )
}
