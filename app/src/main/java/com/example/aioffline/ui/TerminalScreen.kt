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
import com.example.aioffline.CommandHelp
import com.example.aioffline.ConnectionState
import com.example.aioffline.GatewayClient
import com.example.aioffline.RunResult
import com.example.aioffline.StatusLight
import com.example.aioffline.Terminal
import com.example.aioffline.TerminalAgent
import com.example.aioffline.OutputTranslator
import com.example.aioffline.Turn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class TermEntry(
    val id: Long, val command: String, val prompt: String, val result: RunResult? = null, val byAi: Boolean = false,
    val aiText: String? = null, val aiBusy: Boolean = false
)

/** How Terminal output is put into Vietnamese: off, offline notes, or offline notes plus the on-device model. */
internal enum class TranslateMode(val label: String) { OFF("Dịch: tắt"), FAST("Dịch: nhanh"), AI("Dịch: AI") }

/** Scrollback, working directory, history and options; kept by the caller so they survive leaving the screen. */
internal class TerminalState {
    val entries = mutableStateListOf<TermEntry>()
    var cwd by mutableStateOf<String?>(null)
    var home by mutableStateOf<String?>(null)
    var input by mutableStateOf("")
    var running by mutableStateOf(false)
    var timeout by mutableIntStateOf(Terminal.DEFAULT_TIMEOUT)
    var wrap by mutableStateOf(false)
    var showHelp by mutableStateOf(true)
    var translate by mutableStateOf(TranslateMode.FAST)
    val history = mutableListOf<String>()
    var historyIndex = 0
    private var nextId = 1L

    /** Runs [command] now and returns its result; also shown in the scrollback. Null when another command is running. */
    suspend fun execute(command: String, pairing: String, byAi: Boolean = false): RunResult? {
        val cmd = command.trim()
        if (cmd.isEmpty() || running) return null
        val entry = TermEntry(nextId++, cmd, Terminal.label(cwd, home), byAi = byAi)
        entries += entry
        while (entries.size > 100) entries.removeAt(0)
        running = true
        try {
            val r = withContext(Dispatchers.IO) { GatewayClient(pairing).run(cmd, cwd, timeout) }
            r.cwd?.let { cwd = it }
            r.home?.let { home = it }
            val i = entries.indexOfFirst { it.id == entry.id }
            if (i >= 0) entries[i] = entry.copy(result = r)
            return r
        } finally { running = false }
    }

    fun submit(pairing: String, scope: CoroutineScope) {
        val cmd = input.trim()
        if (cmd.isEmpty() || running) return
        if (history.lastOrNull() != cmd) history += cmd
        if (history.size > 100) history.removeAt(0)
        historyIndex = history.size
        input = ""
        if (cmd == "clear") { entries.clear(); return }
        scope.launch {
            val r = execute(cmd, pairing)
            if (r != null && translate == TranslateMode.AI && r.error == null && r.output.isNotBlank()) entries.lastOrNull()?.let { translateAi(it.id, pairing, scope) }
        }
    }

    private fun update(id: Long, change: (TermEntry) -> TermEntry) {
        val i = entries.indexOfFirst { it.id == id }
        if (i >= 0) entries[i] = change(entries[i])
    }

    /** Vietnamese translation/summary of one result by the on-device model (free, no internet). */
    fun translateAi(id: Long, pairing: String, scope: CoroutineScope) {
        val e = entries.firstOrNull { it.id == id } ?: return
        val r = e.result ?: return
        if (e.aiBusy) return
        update(id) { it.copy(aiBusy = true) }
        scope.launch {
            val prompt = OutputTranslator.aiPrompt(e.command, r.error ?: r.output)
            val res = withContext(Dispatchers.IO) { runCatching { GatewayClient(pairing).chat("local", listOf(Turn("user", prompt))) }.getOrNull() }
            update(id) { it.copy(aiBusy = false, aiText = res?.text?.trim()?.takeIf { t -> t.isNotEmpty() } ?: ("Không dịch được: " + (res?.error ?: "lỗi kết nối"))) }
        }
    }

    fun stop(pairing: String, scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) { GatewayClient(pairing).stopRun() }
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
    onExplain: (String) -> Unit,
    onMenu: () -> Unit
) {
    val c = LocalChatColors.current
    val ready = connection.gateway.reachable && connection.gateway.runEnabled
    var commandMenu by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding().imePadding()) {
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
            if (allowed) IconAction(AppIcons.Commands, "Danh sách lệnh") { commandMenu = true }
            IconAction(AppIcons.Delete, "Xóa màn hình", enabled = state.entries.isNotEmpty() && !state.running) { state.entries.clear() }
        }

        if (!allowed) AllowPanel(
            AppIcons.Terminal, "Chạy lệnh Termux",
            "Gõ lệnh như Termux, kết quả hiện ngay trong app. Lệnh chạy trong Termux qua cổng ai-on, chỉ khi bạn bấm chạy.",
            "Cho phép Terminal", paused, onAllow
        ) else TerminalBody(state, pairing, connection, ready, scope, onRefresh, onAskAi, onExplain) { commandMenu = true }
    }

    if (commandMenu) CommandMenu(onPick = { state.input = it; commandMenu = false }, onDismiss = { commandMenu = false })
}

@Composable
private fun ColumnScope.TerminalBody(
    state: TerminalState,
    pairing: String,
    connection: ConnectionState,
    ready: Boolean,
    scope: CoroutineScope,
    onRefresh: () -> Unit,
    onAskAi: (TermEntry) -> Unit,
    onExplain: (String) -> Unit,
    onCommands: () -> Unit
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
                "Mỗi lệnh chạy trong Termux; giữ thư mục (cd) và biến export. Lệnh cần tương tác (nano, vim, top) không dùng được; thêm -y khi cài gói. Bấm ☰ Lệnh để xem các lệnh hay dùng.",
                style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(vertical = 8.dp)
            )
        }
        items(state.entries, key = { it.id }) { e ->
            EntryView(e, state.wrap, state.timeout, state.translate != TranslateMode.OFF, onTranslate = { state.translateAi(e.id, pairing, scope) }, onAskAi = { onAskAi(e) })
        }
    }

    // Explanation of what is being typed (offline); unknown commands can be explained by the AI.
    val typed = state.input.trim()
    if (state.showHelp && typed.isNotEmpty()) {
        val help = remember(typed) { CommandHelp.explain(typed) }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(14.dp)).background(c.drawer)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (help.isEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Chưa có giải thích cho lệnh này.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.weight(1f))
                Text("Hỏi AI", style = MaterialTheme.typography.labelMedium, color = c.text,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onExplain(typed) }.padding(horizontal = 6.dp, vertical = 4.dp))
            } else help.forEach { line ->
                Text(line, fontFamily = Mono, fontSize = 12.5.sp, lineHeight = 17.sp, color = if (line.startsWith(" ")) c.textSecondary else c.text)
            }
        }
    }

    // Extra keys, like Termux's row above the keyboard.
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Key("☰ Lệnh", onClick = onCommands)
        Key("↑") { state.recall(-1) }
        Key("↓") { state.recall(1) }
        Key("⏱ " + Terminal.timeoutLabel(state.timeout)) {
            val i = Terminal.TIMEOUTS.indexOf(state.timeout)
            state.timeout = Terminal.TIMEOUTS[(i + 1) % Terminal.TIMEOUTS.size]
        }
        Key(if (state.wrap) "↵ Ngắt dòng" else "↔ Cuộn ngang") { state.wrap = !state.wrap }
        Key(if (state.showHelp) "? Giải thích: bật" else "? Giải thích: tắt") { state.showHelp = !state.showHelp }
        Key("VI " + state.translate.label) { state.translate = TranslateMode.entries[(state.translate.ordinal + 1) % TranslateMode.entries.size] }
        listOf("ls -la", "pwd", "cd ~", "cd ..", "df -h").forEach { k -> Key(k) { state.input = k } }
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp).clip(RoundedCornerShape(22.dp))
            .background(c.composer).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("$", fontFamily = Mono, fontSize = 15.sp, color = c.textSecondary)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f).padding(vertical = 8.dp)) {
            if (state.input.isEmpty()) Text(if (state.running) "Đang chạy… bấm ■ để dừng" else "Nhập lệnh", fontFamily = Mono, fontSize = 15.sp, color = c.textSecondary)
            BasicTextField(
                value = state.input,
                onValueChange = { if (it.length <= 2000) state.input = it },
                textStyle = TextStyle(fontFamily = Mono, fontSize = 15.sp, color = c.text),
                cursorBrush = SolidColor(c.text),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrect = false, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { state.submit(pairing, scope) }),
                modifier = Modifier.fillMaxWidth()
            )
        }
        val canRun = state.input.isNotBlank() && !state.running
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(if (canRun || state.running) c.accent else c.disabled)
                .clickable(enabled = canRun || state.running) { if (state.running) state.stop(pairing, scope) else state.submit(pairing, scope) },
            contentAlignment = Alignment.Center
        ) {
            if (state.running) Icon(AppIcons.Stop, "Dừng lệnh", tint = c.onAccent, modifier = Modifier.size(18.dp))
            else Icon(AppIcons.Send, "Chạy", tint = c.onAccent, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun Key(label: String, onClick: () -> Unit) {
    val c = LocalChatColors.current
    Box(
        Modifier.clip(RoundedCornerShape(10.dp)).background(c.drawer).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) { Text(label, fontFamily = Mono, fontSize = 13.sp, color = c.text, maxLines = 1) }
}

@Composable
private fun EntryView(e: TermEntry, wrap: Boolean, timeout: Int, notes: Boolean, onTranslate: () -> Unit, onAskAi: () -> Unit) {
    val c = LocalChatColors.current
    val r = e.result
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        SelectionContainer {
            Text(
                buildString { append(e.prompt); append(" $ "); append(e.command); if (e.byAi) append("   (AI)") },
                fontFamily = Mono, fontSize = 13.5.sp, lineHeight = 19.sp, color = c.textSecondary
            )
        }
        when {
            r == null -> Text("đang chạy…", fontFamily = Mono, fontSize = 13.sp, color = c.textSecondary, modifier = Modifier.padding(top = 2.dp))
            else -> {
                val text = r.error ?: r.output.trimEnd()
                if (text.isNotEmpty()) SelectionContainer {
                    Text(
                        text, fontFamily = Mono, fontSize = 13.sp, lineHeight = 19.sp, color = c.text, softWrap = wrap,
                        modifier = Modifier.padding(top = 2.dp).then(if (wrap) Modifier else Modifier.horizontalScroll(rememberScrollState()))
                    )
                }
                val vi = if (notes) remember(text) { OutputTranslator.translate(text) } else emptyList()
                if (vi.isNotEmpty() || e.aiText != null || e.aiBusy) Column(
                    Modifier.padding(top = 6.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.drawer).padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    vi.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = c.text) }
                    if (e.aiBusy) Text("AI đang dịch…", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    e.aiText?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.text, modifier = Modifier.padding(top = if (vi.isEmpty()) 0.dp else 4.dp)) }
                }
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    val ok = r.error == null && !r.timedOut && !r.stopped && r.exit == 0
                    StatusDot((if (ok) StatusLight.GREEN else StatusLight.RED).color(), 7)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            r.error != null -> "không chạy"
                            r.stopped -> "đã dừng"
                            r.timedOut -> "quá ${Terminal.timeoutLabel(timeout)}, đã dừng"
                            else -> TerminalAgent.status(r) + " • " + "%.1f giây".format(r.ms / 1000.0)
                        },
                        style = MaterialTheme.typography.labelSmall, color = c.textSecondary
                    )
                    Spacer(Modifier.width(12.dp))
                    if (e.aiText == null && !e.aiBusy && text.isNotEmpty()) Text(
                        "Dịch AI", style = MaterialTheme.typography.labelMedium, color = c.text,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onTranslate).padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    Text(
                        "Hỏi AI", style = MaterialTheme.typography.labelMedium, color = c.text,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAskAi).padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommandMenu(onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val c = LocalChatColors.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.drawer, contentColor = c.text) {
        LazyColumn(Modifier.fillMaxWidth().fillMaxHeight(0.85f), contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Text("Lệnh hay dùng", style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) }
            CommandHelp.CATALOG.forEach { (group, commands) ->
                item { Text(group, style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(start = 18.dp, top = 14.dp, bottom = 4.dp)) }
                items(commands) { (cmd, what) ->
                    Column(Modifier.fillMaxWidth().clickable { onPick(cmd) }.padding(horizontal = 18.dp, vertical = 9.dp)) {
                        Text(cmd, fontFamily = Mono, fontSize = 14.sp, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(what, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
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
        CodeBlock("bash", "ai-on --update --allow-run")
        Spacer(Modifier.height(10.dp))
        PillButton("Kiểm tra lại", onClick = onRefresh)
    }
}
