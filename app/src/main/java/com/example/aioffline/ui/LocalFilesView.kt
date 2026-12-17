package com.example.aioffline.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aioffline.AssistantReply
import com.example.aioffline.CodeEdit
import com.example.aioffline.FsEntry
import com.example.aioffline.FsException
import com.example.aioffline.FsFile
import com.example.aioffline.LocalFiles
import com.example.aioffline.StatusLight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class EditProposal(val newText: String, val diff: List<CodeEdit.DiffLine>, val note: String, val source: String, val truncated: Boolean)

/** Where the user is among the project files on the phone; kept by the caller across screens. */
internal class LocalBrowserState {
    var path by mutableStateOf<String?>(null)
    var home by mutableStateOf("")
    var entries by mutableStateOf<List<FsEntry>>(emptyList())
    var truncated by mutableStateOf(false)
    var file by mutableStateOf<FsFile?>(null)
    var editor by mutableStateOf<String?>(null)
    var proposal by mutableStateOf<EditProposal?>(null)
    var showHidden by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var info by mutableStateOf<String?>(null)
    /** The gateway is missing, old, or started without --allow-run: show the Termux command. */
    var setup by mutableStateOf(false)
    /** First line (0-based) on screen; "Hỏi AI" starts there when the question matches nothing. */
    var focusLine by mutableIntStateOf(0)
    /** A folder to open next time the pane is shown (set when the AI creates a project). */
    var request by mutableStateOf<String?>(null)
    internal var job: Job? = null
}

private val Mono = FontFamily.Monospace

@Composable
internal fun LocalFilesPane(
    state: LocalBrowserState,
    pairing: String,
    writeAllowed: Boolean,
    confirmOverwrite: Boolean,
    onAllowWrite: () -> Unit,
    askAi: suspend (String) -> AssistantReply,
    onAskChat: (label: String, prompt: (String) -> String) -> Unit
) {
    val c = LocalChatColors.current
    val scope = rememberCoroutineScope()
    val files = remember(pairing) { LocalFiles(pairing) }
    var editDialog by remember { mutableStateOf(false) }
    var pendingWrite by remember { mutableStateOf<String?>(null) }
    var discardEditor by remember { mutableStateOf(false) }

    fun run(block: suspend () -> Unit) {
        state.job?.cancel()
        state.error = null; state.info = null; state.loading = true
        state.job = scope.launch {
            try { block(); state.setup = false } catch (e: FsException) { state.error = e.message; state.setup = e.setup } finally { state.loading = false }
        }
    }
    fun openDir(path: String?) = run {
        val l = withContext(Dispatchers.IO) { files.list(path) }
        state.path = l.path; state.home = l.home; state.entries = l.entries; state.truncated = l.truncated
        state.file = null; state.editor = null; state.proposal = null
    }
    fun openFile(path: String) = run { state.file = withContext(Dispatchers.IO) { files.read(path) } }
    fun write(text: String) {
        val f = state.file ?: return
        run {
            val (_, backup) = withContext(Dispatchers.IO) { files.write(f.path, text, f.sha) }
            state.file = withContext(Dispatchers.IO) { files.read(f.path) }
            state.editor = null; state.proposal = null
            state.info = if (backup.isEmpty()) "Đã lưu." else "Đã lưu. Bản cũ: " + LocalFiles.label(backup, state.home)
        }
    }
    fun requestWrite(text: String) {
        when {
            !writeAllowed -> onAllowWrite()
            confirmOverwrite -> pendingWrite = text
            else -> write(text)
        }
    }

    LaunchedEffect(Unit) { if (state.path == null && state.request == null && !state.loading) openDir(null) }
    LaunchedEffect(state.request) { state.request?.let { state.request = null; openDir(it) } }
    BackHandler(enabled = (state.proposal != null || state.editor != null || state.file != null || (state.path != null && state.path != state.home && state.path != "/storage/emulated/0"))) {
        when {
            state.proposal != null -> state.proposal = null
            state.editor != null -> if (state.editor != state.file?.text) discardEditor = true else state.editor = null
            state.file != null -> state.file = null
            else -> openDir(state.path!!.substringBeforeLast('/', "/").ifEmpty { "/" })
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = c.text, trackColor = c.composer)
        if (!state.setup || state.file != null) state.error?.let { Note(it, StatusLight.RED) }
        state.info?.let { Note(it, StatusLight.GREEN) }
        val file = state.file
        val proposal = state.proposal
        val editor = state.editor
        when {
            proposal != null -> ProposalView(proposal, onWrite = { requestWrite(proposal.newText) },
                onEdit = { state.editor = proposal.newText; state.proposal = null }, onDiscard = { state.proposal = null })
            editor != null && file != null -> EditorView(file.path.substringAfterLast('/'), file.text, editor, onChange = { state.editor = it }, onSave = { requestWrite(editor) },
                onCancel = { if (editor != file.text) discardEditor = true else state.editor = null })
            state.setup && file == null -> GatewaySetup(state.error ?: "", onRetry = { openDir(state.path) })
            file != null -> FileLines(file, state.home, onFocus = { state.focusLine = it },
                onAsk = { f ->
                    val focus = state.focusLine
                    onAskChat("Tệp: " + f.path.substringAfterLast('/')) { q -> CodeEdit.filePrompt(LocalFiles.label(f.path, state.home), f.text.orEmpty(), q, focus) }
                },
                onAiEdit = { editDialog = true },
                onManual = { state.editor = file.text })
            else -> FolderView(state, onOpen = { e -> if (e.isDir) openDir(e.path) else openFile(e.path) }, onGo = { openDir(it) }, onUp = {
                state.path?.let { p -> openDir(p.substringBeforeLast('/', "/").ifEmpty { "/" }) }
            }, onAsk = {
                val readme = state.entries.firstOrNull { !it.isDir && it.name.lowercase().startsWith("readme") }
                scope.launch {
                    val text = readme?.let { r -> runCatching { withContext(Dispatchers.IO) { files.read(r.path).text } }.getOrNull() }
                    val label = LocalFiles.label(state.path.orEmpty(), state.home)
                    val entries = state.entries
                    onAskChat("Thư mục: $label") { q -> CodeEdit.folderPrompt(label, entries, text, q) }
                }
            })
        }
    }

    val file = state.file
    if (editDialog && file?.text != null) AiEditDialog(file.text, onDismiss = { editDialog = false }) { range, request ->
        editDialog = false
        val original = file.text
        run {
            state.info = "AI đang sửa dòng ${range.first}–${range.last}…"
            val reply = askAi(CodeEdit.prompt(file.path, original, range, request))
            state.info = null
            val seg = CodeEdit.extract(reply.text)
            when {
                seg == null -> state.error = "AI không trả về khối mã (${reply.source}). Thử lại hoặc chọn đoạn ngắn hơn." +
                    reply.text.takeIf { it.isNotBlank() }?.let { "\nAI: " + it.take(200) }.orEmpty()
                else -> {
                    val updated = CodeEdit.apply(original, range, seg)
                    if (updated == original) state.info = "AI không thay đổi gì."
                    else state.proposal = EditProposal(updated, CodeEdit.diff(original, updated), CodeEdit.note(reply.text), reply.source,
                        CodeEdit.looksTruncated(CodeEdit.segment(original, range), seg))
                }
            }
        }
    }
    pendingWrite?.let { text ->
        MonoDialog(
            "Ghi đè tệp?", "${file?.path?.substringAfterLast('/')} sẽ được ghi đè. Bản cũ được sao lưu trong ~/.a03/backups.", "Ghi",
            onConfirm = { pendingWrite = null; write(text) }, onDismiss = { pendingWrite = null }
        )
    }
    if (discardEditor) MonoDialog(
        "Bỏ thay đổi?", "Nội dung đang sửa chưa được lưu.", "Bỏ", destructive = true,
        onConfirm = { discardEditor = false; state.editor = null }, onDismiss = { discardEditor = false }
    )
}

@Composable
internal fun Note(text: String, light: StatusLight) {
    val c = LocalChatColors.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 6.dp)) { StatusDot(light.color()) }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = c.text)
    }
}

@Composable
private fun FolderView(state: LocalBrowserState, onOpen: (FsEntry) -> Unit, onGo: (String) -> Unit, onUp: () -> Unit, onAsk: () -> Unit) {
    val c = LocalChatColors.current
    val shown = state.entries.filter { state.showHidden || !it.name.startsWith(".") }
    Column(Modifier.fillMaxSize()) {
        Text(LocalFiles.label(state.path.orEmpty(), state.home), fontFamily = Mono, fontSize = 13.sp, color = c.textSecondary,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Hỏi AI về thư mục", enabled = state.entries.isNotEmpty(), onClick = onAsk)
            PillButton("~ Termux") { onGo("~") }
            PillButton("Bộ nhớ máy") { onGo("/storage/emulated/0") }
            PillButton(if (state.showHidden) "Ẩn tệp ẩn" else "Hiện tệp ẩn") { state.showHidden = !state.showHidden }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 4.dp)) {
            if (state.path != null && state.path != state.home && state.path != "/storage/emulated/0") item {
                Row(Modifier.fillMaxWidth().clickable(enabled = !state.loading, onClick = onUp).padding(horizontal = 18.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(AppIcons.Back, null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(14.dp))
                    Text("..", style = MaterialTheme.typography.bodyLarge, color = c.text)
                }
            }
            items(shown, key = { it.path }) { e ->
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = !state.loading) { onOpen(e) }.padding(horizontal = 18.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(if (e.isDir) AppIcons.Folder else AppIcons.Code, null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(e.name, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (e.isDir) Chevron() else Text(fileSize(e.size), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
            }
            if (state.truncated) item { Text("… chỉ hiện 500 mục đầu", color = c.textSecondary, modifier = Modifier.padding(18.dp)) }
            if (shown.isEmpty() && !state.loading) item { Text("Thư mục trống.", color = c.textSecondary, modifier = Modifier.padding(18.dp)) }
        }
    }
}

private fun fileSize(bytes: Long) = if (bytes < 1024) "$bytes B" else "%.1f KB".format(bytes / 1024.0)

@Composable
private fun FileLines(file: FsFile, home: String, onFocus: (Int) -> Unit, onAsk: (FsFile) -> Unit, onAiEdit: () -> Unit, onManual: () -> Unit) {
    val c = LocalChatColors.current
    val lines = remember(file.text) { file.text?.let { CodeEdit.lines(it) } ?: emptyList() }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(list) { snapshotFlow { list.firstVisibleItemIndex }.collect { onFocus(it) } }
    Column(Modifier.fillMaxSize()) {
        Text(LocalFiles.label(file.path, home) + " • " + fileSize(file.size), fontFamily = Mono, fontSize = 12.sp, color = c.textSecondary,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val ok = file.text != null
            PillButton("Sửa bằng AI", primary = true, enabled = ok, onClick = onAiEdit)
            PillButton("Sửa tay", enabled = ok && file.text!!.length <= 100_000, onClick = onManual)
            PillButton("Hỏi AI", enabled = ok) { onAsk(file) }
        }
        when {
            file.tooLarge -> Text("Tệp quá lớn để mở (giới hạn 1 MB).", color = c.textSecondary, modifier = Modifier.padding(18.dp))
            file.binary -> Text("Tệp nhị phân, không hiển thị được.", color = c.textSecondary, modifier = Modifier.padding(18.dp))
            else -> {
                if (lines.size > 120) FindBar(lines, { list.firstVisibleItemIndex }) { line -> scope.launch { list.scrollToItem(line) } }
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp), state = list, contentPadding = PaddingValues(bottom = 16.dp)) {
                    itemsIndexed(lines) { i, line ->
                        Row {
                            Text("${i + 1}", fontFamily = Mono, fontSize = 12.sp, lineHeight = 18.sp, color = c.textSecondary, modifier = Modifier.width(44.dp).padding(end = 8.dp))
                            Text(line, fontFamily = Mono, fontSize = 12.5.sp, lineHeight = 18.sp, color = c.text)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun EditorView(name: String, original: String?, text: String, onChange: (String) -> Unit, onSave: () -> Unit, onCancel: () -> Unit, saveLabel: String = "Lưu") {
    val c = LocalChatColors.current
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Sửa: $name", style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            PillButton("Hủy", onClick = onCancel)
            PillButton(saveLabel, primary = true, enabled = text != original, onClick = onSave)
        }
        BasicTextField(
            value = text, onValueChange = onChange,
            textStyle = TextStyle(fontFamily = Mono, fontSize = 13.sp, lineHeight = 19.sp, color = c.text),
            cursorBrush = SolidColor(c.text),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrect = false, keyboardType = KeyboardType.Ascii),
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp).clip(RoundedCornerShape(12.dp)).background(c.codeBackground)
                .verticalScroll(rememberScrollState()).padding(12.dp)
        )
    }
}

@Composable
internal fun ProposalView(p: EditProposal, onWrite: () -> Unit, onEdit: () -> Unit, onDiscard: () -> Unit, writeLabel: String = "Ghi vào tệp") {
    val c = LocalChatColors.current
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(writeLabel, primary = true, onClick = onWrite)
            PillButton("Sửa thêm", onClick = onEdit)
            PillButton("Bỏ", onClick = onDiscard)
        }
        Text("Thay đổi do AI đề xuất (${p.source}) — − dòng bị bỏ, + dòng mới", style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
        if (p.truncated) Note("Đoạn AI trả về ngắn hơn nhiều so với bản gốc, có thể bị cắt. Kiểm tra kỹ trước khi ghi.", StatusLight.YELLOW)
        if (p.note.isNotBlank()) Text(p.note, style = MaterialTheme.typography.bodySmall, color = c.text, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(p.diff) { d -> DiffRow(d) }
        }
    }
}

@Composable
internal fun AiEditDialog(text: String, onDismiss: () -> Unit, onSend: (IntRange, String) -> Unit) {
    val c = LocalChatColors.current
    val total = remember(text) { CodeEdit.lines(text).size }
    val start = remember(text) { CodeEdit.defaultRange(text) }
    var request by remember { mutableStateOf("") }
    var from by remember { mutableStateOf(start.first.toString()) }
    var to by remember { mutableStateOf(start.last.toString()) }
    val range = from.toIntOrNull()?.let { f -> to.toIntOrNull()?.let { t -> if (f in 1..t && t <= total) f..t else null } }
    val size = range?.let { CodeEdit.segment(text, it).length } ?: 0
    val ok = range != null && size <= CodeEdit.MAX_SEGMENT && request.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.drawer,
        title = { Text("Sửa bằng AI", style = MaterialTheme.typography.titleMedium, color = c.text) },
        text = {
            Column {
                MonoField(request, { request = it.take(300) }, "Cần sửa gì?", minLines = 2, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MonoField(from, { from = it.filter(Char::isDigit).take(6) }, "Từ dòng", singleLine = true, modifier = Modifier.weight(1f))
                    MonoField(to, { to = it.filter(Char::isDigit).take(6) }, "Đến dòng", singleLine = true, modifier = Modifier.weight(1f))
                }
                Text(
                    when {
                        range == null -> "Dòng không hợp lệ (tệp có $total dòng)."
                        size > CodeEdit.MAX_SEGMENT -> "Đoạn dài $size ký tự, tối đa ${CodeEdit.MAX_SEGMENT}: chọn ít dòng hơn."
                        else -> "AI đọc $size ký tự (dòng ${range.first}–${range.last} / $total). Xem khác biệt trước khi ghi."
                    },
                    style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(top = 6.dp)
                )
            }
        },
        confirmButton = { TextButton(onClick = { if (ok) onSend(range!!, request.trim()) }, enabled = ok) { Text("Gửi cho AI", color = if (ok) c.text else c.disabled) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy", color = c.textSecondary) } }
    )
}

/** Shown when the gateway cannot serve files yet: the one Termux command that fixes it. */
@Composable
private fun GatewaySetup(problem: String, onRetry: () -> Unit) {
    val c = LocalChatColors.current
    Column(Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(16.dp)).background(c.drawer).padding(14.dp)) {
        Text(problem, style = MaterialTheme.typography.bodyMedium, color = c.text)
        Text("Mở Termux, dừng cổng đang chạy (Ctrl+C) rồi chạy lệnh dưới đây (bấm Sao chép):", style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
        CodeBlock("bash", "ai-on --update --allow-run")
        Spacer(Modifier.height(10.dp))
        PillButton("Kiểm tra lại", primary = true, onClick = onRetry)
    }
}

/** One diff line: − removed (struck through), + added (on the input background), unchanged lines dimmed. */
@Composable
internal fun DiffRow(d: CodeEdit.DiffLine, inDialog: Boolean = false) {
    val c = LocalChatColors.current
    Row(Modifier.fillMaxWidth().background(if (d.kind == '+') c.composer else if (inDialog) c.drawer else c.background)) {
        Text((d.newNo ?: d.oldNo)?.toString().orEmpty(), fontFamily = Mono, fontSize = 12.sp, lineHeight = 18.sp, color = c.textSecondary, modifier = Modifier.width(44.dp).padding(end = 6.dp))
        Text(if (d.kind == ' ') " " else if (d.kind == '+') "+" else "−", fontFamily = Mono, fontSize = 12.5.sp, lineHeight = 18.sp, color = c.text, modifier = Modifier.width(14.dp))
        Text(
            d.text, fontFamily = Mono, fontSize = 12.5.sp, lineHeight = 18.sp,
            color = if (d.kind == '-' || d.kind == ' ') c.textSecondary else c.text,
            textDecoration = if (d.kind == '-') TextDecoration.LineThrough else null
        )
    }
}

/** A write the AI wants to make, waiting for the user. */
internal class PendingEdit(val path: String, val diff: List<CodeEdit.DiffLine>, val isNew: Boolean, val grantsWrite: Boolean,
                           val answer: kotlinx.coroutines.CompletableDeferred<Boolean>)

@Composable
internal fun EditConfirmDialog(edit: PendingEdit, onConfirm: () -> Unit, onDismiss: () -> Unit, onConfirmAll: (() -> Unit)? = null) {
    val c = LocalChatColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.drawer,
        title = { Text(if (edit.isNew) "AI muốn tạo tệp" else "AI muốn sửa tệp", style = MaterialTheme.typography.titleMedium, color = c.text) },
        text = {
            Column {
                Text(edit.path, fontFamily = Mono, fontSize = 13.sp, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "− dòng bỏ, + dòng mới. Bản cũ được sao lưu trong ~/.a03/backups." +
                        (if (edit.grantsWrite) " Bấm Ghi cũng bật quyền \"Ghi và sửa mã\"." else "") +
                        " Tắt hỏi: Quyền của AI → \"AI tự sửa tệp dự án\".",
                    style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(vertical = 6.dp)
                )
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) { items(edit.diff) { DiffRow(it, inDialog = true) } }
            }
        },
        confirmButton = {
            Row {
                if (onConfirmAll != null) TextButton(onClick = onConfirmAll) { Text("Ghi tất cả", color = c.text) }
                TextButton(onClick = onConfirm) { Text("Ghi", color = c.text) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Bỏ qua", color = c.textSecondary) } }
    )
}

