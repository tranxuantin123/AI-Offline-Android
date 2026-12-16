package com.example.aioffline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aioffline.ConnectionState
import com.example.aioffline.GatewayClient
import com.example.aioffline.RunResult
import com.example.aioffline.StatusLight
import com.example.aioffline.Terminal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class TermEntry(val id: Long, val command: String, val prompt: String, val result: RunResult? = null)

/** Scrollback, working directory and command history; kept by the caller so they survive leaving the screen. */
internal class TerminalState {
    val entries = mutableStateListOf<TermEntry>()
    var cwd by mutableStateOf<String?>(null)
    var home by mutableStateOf<String?>(null)
    var input by mutableStateOf("")
    var running by mutableStateOf(false)
    val history = mutableListOf<String>()
    var historyIndex = 0
    private var nextId = 1L

    fun run(command: String, pairing: String, scope: CoroutineScope) {
        val cmd = command.trim()
        if (cmd.isEmpty() || running) return
        if (history.lastOrNull() != cmd) history += cmd
        if (history.size > 100) history.removeAt(0)
        historyIndex = history.size
        input = ""
        if (cmd == "clear") { entries.clear(); return }
        val entry = TermEntry(nextId++, cmd, Terminal.label(cwd, home))
        entries += entry
        while (entries.size > 100) entries.removeAt(0)
        running = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { GatewayClient(pairing).run(cmd, cwd) }
            r.cwd?.let { cwd = it }
            r.home?.let { home = it }
            val i = entries.indexOfFirst { it.id == entry.id }
            if (i >= 0) entries[i] = entry.copy(result = r)
            running = false
        }
    }

    fun recall(step: Int) {
        if (history.isEmpty()) return
        historyIndex = (historyIndex + step).coerceIn(0, history.size)
        input = history.getOrNull(historyIndex).orEmpty()
    }
}

private val Mono = FontFamily.Monospace

@Composable
internal fun TerminalScreen(
    state: TerminalState,
    pairing: String,
    connection: ConnectionState,
    allowed: Boolean,
    paused: Boolean,
    scope: CoroutineScope,
    onAllow: () -> Unit,
    onRefresh: () -> Unit,
    onAskAi: (TermEntry) -> Unit,
    onMenu: () -> Unit
) {
    val c = LocalChatColors.current
    val ready = connection.gateway.reachable && connection.gateway.runEnabled

    Column(Modifier.fillMaxSize().background(c.background).systemBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(AppIcons.Menu, "Mở thanh bên", onClick = onMenu)
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Text("Terminal", style = MaterialTheme.typography.titleMedium, color = c.text)
                Text(Terminal.label(state.cwd, state.home), style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.clip(CircleShape).clickable(onClick = onRefresh).padding(12.dp)) {
                StatusDot(
                    when {
                        !connection.checked -> StatusLight.YELLOW
                        ready -> StatusLight.GREEN
                        connection.gateway.reachable -> StatusLight.YELLOW
                        else -> StatusLight.RED
                    }.color(), 10
                )
            }
            IconAction(AppIcons.Delete, "Xóa màn hình", enabled = state.entries.isNotEmpty() && !state.running) { state.entries.clear() }
        }

        if (!allowed) {
            AllowPanel(
                AppIcons.Terminal, "Chạy lệnh Termux",
                "Gõ lệnh như Termux, kết quả hiện ngay trong app. Lệnh chạy trong Termux qua cổng ai-on, chỉ khi bạn bấm chạy.",
                "Cho phép Terminal", paused, onAllow
            )
        } else TerminalBody(state, pairing, connection, ready, scope, onRefresh, onAskAi)
    }
}

@Composable
private fun ColumnScope.TerminalBody(
    state: TerminalState,
    pairing: String,
    connection: ConnectionState,
    ready: Boolean,
    scope: CoroutineScope,
    onRefresh: () -> Unit,
    onAskAi: (TermEntry) -> Unit
) {
    val c = LocalChatColors.current
    val listState = rememberLazyListState()
    LaunchedEffect(state.entries.size, state.running) {
        if (state.entries.isNotEmpty()) listState.animateScrollToItem(state.entries.size - 1)
    }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
            if (connection.checked && !ready) item { SetupCard(connection.gateway.reachable, onRefresh) }
            if (state.entries.isEmpty()) item {
                Text(
                    "Mỗi lệnh chạy riêng trong Termux, giữ thư mục sau lệnh cd. Không dùng được lệnh cần tương tác (nano, vim, top); thêm -y khi cài gói. Tối đa ${Terminal.DEFAULT_TIMEOUT} giây/lệnh.",
                    style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            items(state.entries, key = { it.id }) { e -> EntryView(e, onAskAi = { onAskAi(e) }) }
        }

        // Quick keys: history and common commands, like Termux's extra keys row.
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Key("↑") { state.recall(-1) }
            Key("↓") { state.recall(1) }
            listOf("ls -la", "pwd", "cd ~", "cd ..", "df -h", "pkg list-installed", "clear").forEach { k ->
                Key(k) { state.input = k }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp).clip(RoundedCornerShape(22.dp))
                .background(c.composer).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("$", fontFamily = Mono, fontSize = 15.sp, color = c.textSecondary)
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f).padding(vertical = 8.dp)) {
                if (state.input.isEmpty()) Text("Nhập lệnh", fontFamily = Mono, fontSize = 15.sp, color = c.textSecondary)
                BasicTextField(
                    value = state.input,
                    onValueChange = { if (it.length <= 2000) state.input = it },
                    textStyle = TextStyle(fontFamily = Mono, fontSize = 15.sp, color = c.text),
                    cursorBrush = SolidColor(c.text),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrect = false, imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { state.run(state.input, pairing, scope) }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            val canRun = state.input.isNotBlank() && !state.running
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(if (canRun) c.accent else c.disabled)
                    .clickable(enabled = canRun) { state.run(state.input, pairing, scope) },
                contentAlignment = Alignment.Center
            ) { Icon(AppIcons.Send, "Chạy", tint = c.onAccent, modifier = Modifier.size(20.dp)) }
        }
}

@Composable
private fun Key(label: String, onClick: () -> Unit) {
    val c = LocalChatColors.current
    Box(
        Modifier.clip(RoundedCornerShape(10.dp)).background(c.drawer).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) { Text(label, fontFamily = Mono, fontSize = 13.sp, color = c.text) }
}

@Composable
private fun EntryView(e: TermEntry, onAskAi: () -> Unit) {
    val c = LocalChatColors.current
    val r = e.result
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        SelectionContainer {
            Text(
                buildString { append(e.prompt); append(" $ "); append(e.command) },
                fontFamily = Mono, fontSize = 13.5.sp, lineHeight = 19.sp, color = c.textSecondary
            )
        }
        when {
            r == null -> Text("đang chạy…", fontFamily = Mono, fontSize = 13.sp, color = c.textSecondary, modifier = Modifier.padding(top = 2.dp))
            else -> {
                val text = r.error ?: r.output.trimEnd()
                if (text.isNotEmpty()) SelectionContainer {
                    Text(text, fontFamily = Mono, fontSize = 13.sp, lineHeight = 19.sp, color = c.text, modifier = Modifier.padding(top = 2.dp))
                }
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    val ok = r.error == null && !r.timedOut && r.exit == 0
                    StatusDot((if (ok) StatusLight.GREEN else StatusLight.RED).color(), 7)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            r.error != null -> "không chạy"
                            r.timedOut -> "quá ${Terminal.DEFAULT_TIMEOUT} giây, đã dừng"
                            else -> "mã thoát ${r.exit} • " + "%.1f giây".format(r.ms / 1000.0)
                        },
                        style = MaterialTheme.typography.labelSmall, color = c.textSecondary
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Hỏi AI", style = MaterialTheme.typography.labelMedium, color = c.text,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAskAi).padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupCard(reachable: Boolean, onRefresh: () -> Unit) {
    val c = LocalChatColors.current
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(16.dp)).background(c.drawer).padding(14.dp)) {
        Text(
            if (reachable) "Cổng Termux đang chạy nhưng chưa bật chạy lệnh." else "Chưa kết nối cổng Termux.",
            style = MaterialTheme.typography.bodyMedium, color = c.text
        )
        Text("Mở Termux, dừng cổng cũ (Ctrl+C) rồi chạy:", style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
        CodeBlock("bash", "ai-on --allow-run")
        Spacer(Modifier.height(10.dp))
        PillButton("Kiểm tra lại", onClick = onRefresh)
    }
}
