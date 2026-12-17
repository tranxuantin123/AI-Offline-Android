package com.example.aioffline.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.aioffline.AppUpdate
import com.example.aioffline.AssistantReply
import com.example.aioffline.BuildConfig
import com.example.aioffline.CodeEdit
import com.example.aioffline.FileContext
import com.example.aioffline.GhEntry
import com.example.aioffline.GhFile
import com.example.aioffline.GhRepo
import com.example.aioffline.GitHubClient
import com.example.aioffline.StatusLight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Browsing position, kept by the caller so it survives a trip to the chat and back. */
internal class RepoBrowserState {
    var repo by mutableStateOf<String?>(null)
    var path by mutableStateOf("")
    var entries by mutableStateOf<List<GhEntry>>(emptyList())
    var file by mutableStateOf<GhFile?>(null)
    var repos by mutableStateOf<List<GhRepo>>(emptyList())
    var login by mutableStateOf<String?>(null)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var repoInput by mutableStateOf("tranxuantin123/AI-Offline-Android")
    /** Which source Kho mã shows: project files on the phone (Termux) or GitHub. */
    var onDevice by mutableStateOf(true)
    /** First line (0-based) of the page being read; "Hỏi AI" starts there when the question matches nothing. */
    var focusLine by mutableIntStateOf(0)
    /** Branch being read (A05.19); edits are sent from it to an `ai/…` branch. */
    var ref by mutableStateOf<String?>(null)
    var branches by mutableStateOf<List<String>>(emptyList())
    var editor by mutableStateOf<String?>(null)
    var proposal by mutableStateOf<EditProposal?>(null)
    var info by mutableStateOf<String?>(null)
    /** What the user asked the AI to change, reused as the commit message. */
    var request by mutableStateOf("")
    internal var job: Job? = null
}

@Composable
internal fun CodeRepoScreen(
    state: RepoBrowserState,
    token: String,
    allowed: Boolean,
    paused: Boolean,
    onAllow: () -> Unit,
    onSaveToken: (String) -> Unit,
    onAskAi: (String, GhFile) -> Unit,
    onMenu: () -> Unit,
    readAllowed: Boolean = false,
    onAllowRead: () -> Unit = {},
    askAi: (suspend (String) -> AssistantReply)? = null,
    onSent: (repo: String, branch: String, paths: List<String>) -> Unit = { _, _, _ -> },
    local: @Composable () -> Unit = {}
) {
    val c = LocalChatColors.current
    val scope = rememberCoroutineScope()
    val client = remember(token) { GitHubClient(token) }

    var editDialog by remember { mutableStateOf(false) }
    var sendText by remember { mutableStateOf<String?>(null) }
    var branchDialog by remember { mutableStateOf(false) }

    fun run(block: suspend () -> Unit) {
        state.job?.cancel()
        state.error = null
        state.info = null
        state.loading = true
        state.job = scope.launch {
            try { block() } catch (e: com.example.aioffline.GhException) { state.error = e.message }
            finally { state.loading = false }
        }
    }
    fun openFile(repo: String, path: String) = run {
        state.file = withContext(Dispatchers.IO) { client.file(repo, path, state.ref) }
        state.editor = null; state.proposal = null
    }
    fun openDir(repo: String, path: String) = run {
        val list = withContext(Dispatchers.IO) { client.list(repo, path, state.ref) }
        state.repo = repo
        state.editor = null; state.proposal = null
        if (list == null) {
            state.path = path.substringBeforeLast('/', "")
            state.file = withContext(Dispatchers.IO) { client.file(repo, path, state.ref) }
        } else { state.path = path; state.entries = list; state.file = null }
    }
    /** Opens a repository on its default branch; this app's own repository opens on the branch the APK came from. */
    fun openRepo(repo: String) = run {
        val (default, branches) = withContext(Dispatchers.IO) { client.defaultBranch(repo) to client.branches(repo) }
        val own = BuildConfig.GIT_BRANCH.takeIf { repo.equals(AppUpdate.REPO, ignoreCase = true) && it in branches }
        state.branches = branches
        state.ref = own ?: default
        state.entries = withContext(Dispatchers.IO) { client.list(repo, "", state.ref) } ?: emptyList()
        state.repo = repo; state.path = ""; state.file = null; state.editor = null; state.proposal = null
    }
    fun aiEdit(file: GhFile, range: IntRange, request: String) {
        val ask = askAi ?: return
        val original = file.text ?: return
        state.request = request
        run {
            state.info = "AI đang sửa dòng ${range.first}–${range.last}…"
            val reply = ask(CodeEdit.prompt(file.path, original, range, request))
            state.info = null
            val seg = CodeEdit.extract(reply.text)
            when {
                seg == null -> state.error = "AI không trả về khối mã (${reply.source}). Thử lại hoặc chọn đoạn ngắn hơn."
                else -> {
                    val updated = CodeEdit.apply(original, range, seg)
                    if (updated == original) state.info = "AI không thay đổi gì."
                    else state.proposal = EditProposal(updated, CodeEdit.diff(original, updated), CodeEdit.note(reply.text), reply.source,
                        CodeEdit.looksTruncated(CodeEdit.segment(original, range), seg))
                }
            }
        }
    }
    fun send(file: GhFile, text: String, target: String, message: String) {
        val repo = state.repo ?: return
        val base = state.ref ?: return
        run {
            val commit = withContext(Dispatchers.IO) { client.sendEdit(repo, base, target, file.path, file.text.orEmpty(), text, message) }
            state.ref = target
            if (target !in state.branches) state.branches = state.branches + target
            state.file = withContext(Dispatchers.IO) { client.file(repo, file.path, target) }
            state.editor = null; state.proposal = null
            state.info = "Đã gửi commit ${commit.take(7)} lên nhánh $target. " +
                if (AppUpdate.shouldFollow(repo, listOf(file.path))) "GitHub đang build APK (khoảng 7 phút); xong, Cài đặt → Cập nhật ứng dụng sẽ báo bản mới."
                else "Tệp này không tạo bản APK mới; app vẫn cập nhật theo nhánh cũ."
            onSent(repo, target, listOf(file.path))
        }
    }
    fun loadAccount(t: String = token, save: Boolean = false) = run {
        val c2 = GitHubClient(t)
        val (login, repos) = withContext(Dispatchers.IO) { c2.login() to c2.repos() }
        if (save) onSaveToken(t)
        state.login = login; state.repos = repos
    }

    LaunchedEffect(allowed, token) {
        if (allowed && token.isNotEmpty() && state.login == null && state.error == null) loadAccount()
    }
    BackHandler(enabled = !state.onDevice && state.repo != null) {
        when {
            state.proposal != null -> state.proposal = null
            state.editor != null -> state.editor = null
            state.file != null -> state.file = null
            state.path.isNotEmpty() -> openDir(state.repo!!, state.path.substringBeforeLast('/', ""))
            else -> { state.job?.cancel(); state.repo = null; state.entries = emptyList(); state.error = null }
        }
    }

    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(AppIcons.Menu, "Mở thanh bên", onClick = onMenu)
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Text(if (state.onDevice) "Kho mã" else state.repo?.substringAfter('/') ?: "Kho mã", style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!state.onDevice && state.repo != null) Text(
                    "/" + (state.file?.path ?: state.path), style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (!state.onDevice && state.repo != null) IconAction(AppIcons.Refresh, "Tải lại", enabled = !state.loading) {
                val f = state.file
                if (f != null) openFile(state.repo!!, f.path) else openDir(state.repo!!, state.path)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Trên máy", primary = state.onDevice) { state.onDevice = true }
            PillButton("GitHub", primary = !state.onDevice) { state.onDevice = false }
        }
        if (state.onDevice) {
            if (readAllowed) local() else AllowPanel(
                AppIcons.Folder, "Đọc dự án trên máy",
                "Xem thư mục và tệp dự án trong Termux, hỏi AI và sửa mã (luôn xem khác biệt, có sao lưu). Cần cổng ai-on --allow-run.",
                "Cho phép đọc tệp", paused, onAllowRead
            )
        } else {
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = c.text, trackColor = c.composer)
        else Spacer(Modifier.height(2.dp))
        state.error?.let { ErrorLine(it) }
        state.info?.let { Note(it, StatusLight.GREEN) }
        if (allowed && state.repo != null && state.ref != null) Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            PillButton("Nhánh: " + state.ref, enabled = !state.loading && state.editor == null && state.proposal == null) { branchDialog = true }
        }

        when {
            !allowed -> AllowPanel(
                AppIcons.Branch, "Kết nối GitHub",
                "Xem kho, duyệt thư mục và đọc tệp qua GitHub API (miễn phí). AI chỉ đọc tệp khi bạn bấm \"Hỏi AI về tệp này\". Mã chỉ được gửi lên nhánh ai/… khi bạn bấm Gửi.",
                "Cho phép GitHub", paused, onAllow
            )
            state.repo == null -> RepoHome(state, token, onOpen = { openRepo(it) }, onVerify = { loadAccount(it, save = true) },
                onClearToken = { onSaveToken(""); state.login = null; state.repos = emptyList(); state.error = null })
            state.proposal != null -> ProposalView(state.proposal!!, onWrite = { sendText = state.proposal!!.newText },
                onEdit = { state.editor = state.proposal!!.newText; state.proposal = null }, onDiscard = { state.proposal = null },
                writeLabel = "Gửi lên GitHub")
            state.editor != null && state.file != null -> EditorView(state.file!!.path.substringAfterLast('/'), state.file!!.text, state.editor!!,
                onChange = { state.editor = it }, onSave = { state.request = ""; sendText = state.editor }, onCancel = { state.editor = null },
                saveLabel = "Gửi lên GitHub")
            state.file != null -> FileView(state.file!!, onFocus = { state.focusLine = it }, onAsk = { onAskAi(state.repo!!, state.file!!) },
                canEdit = askAi != null, onAiEdit = { editDialog = true }, onManual = { state.editor = state.file!!.text })
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 4.dp)) {
                if (state.entries.isEmpty() && !state.loading) item {
                    Text("Thư mục trống.", color = c.textSecondary, modifier = Modifier.padding(20.dp))
                }
                items(state.entries, key = { it.path }) { e ->
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = !state.loading) {
                            if (e.isDir) openDir(state.repo!!, e.path) else openFile(state.repo!!, e.path)
                        }.padding(horizontal = 18.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(if (e.isDir) AppIcons.Folder else AppIcons.Code, null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(14.dp))
                        Text(e.name, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (e.isDir) Chevron() else Text(sizeLabel(e.size), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                }
            }
        }
        }
    }

    val file = state.file
    if (editDialog && file?.text != null) AiEditDialog(file.text, onDismiss = { editDialog = false }) { range, request ->
        editDialog = false
        aiEdit(file, range, request)
    }
    val pending = sendText
    if (pending != null && file != null) SendDialog(
        path = file.path, base = state.ref.orEmpty(), hasToken = token.isNotEmpty(),
        defaultMessage = (if (state.request.isNotBlank()) "AI: " + state.request else "Sửa " + file.path.substringAfterLast('/')).take(120),
        onDismiss = { sendText = null }
    ) { target, message -> sendText = null; send(file, pending, target, message) }
    if (branchDialog) BranchDialog(state.branches, state.ref, onDismiss = { branchDialog = false }) { b ->
        branchDialog = false
        state.ref = b
        state.repo?.let { openDir(it, state.file?.path ?: state.path) }
    }
}

/** Where the change goes: always an `ai/…` branch, created from the branch being read when it does not exist yet. */
@Composable
internal fun SendDialog(
    path: String, base: String, hasToken: Boolean, defaultMessage: String, onDismiss: () -> Unit,
    initialBranch: String? = null, newBranchOnly: Boolean = false, protected: Boolean = GitHubClient.isProtectedPath(path),
    onSend: (String, String) -> Unit
) {
    val c = LocalChatColors.current
    var branch by remember { mutableStateOf(initialBranch ?: if (GitHubClient.isAiBranch(base)) base else GitHubClient.defaultAiBranch()) }
    var message by remember { mutableStateOf(defaultMessage) }
    val reused = newBranchOnly && branch == base
    val ok = hasToken && !protected && GitHubClient.isAiBranch(branch) && message.isNotBlank() && !reused
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.drawer,
        title = { Text("Gửi lên GitHub", style = MaterialTheme.typography.titleMedium, color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(path, style = MaterialTheme.typography.bodySmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                MonoField(branch, { branch = it.trim().lowercase().take(63) }, "Nhánh (ai/…)", singleLine = true, modifier = Modifier.fillMaxWidth())
                MonoField(message, { message = it.take(200) }, "Ghi chú commit", minLines = 2, modifier = Modifier.fillMaxWidth())
                Text(
                    when {
                        !hasToken -> "Cần token GitHub có quyền ghi (Contents: Read and write): dán ở trang chủ Kho mã → GitHub."
                        protected -> "Không sửa thư mục .github/ từ ứng dụng."
                        !GitHubClient.isAiBranch(branch) -> "Chỉ gửi lên nhánh bắt đầu bằng ai/ (chữ thường, số, - . _)."
                        reused -> "Đặt tên nhánh mới (khác $base): mỗi lần gửi tạo 1 nhánh mới từ $base."
                        newBranchOnly -> "Tạo nhánh mới từ $base, gửi tất cả thành 1 commit. Nhánh chính không bị đổi. GitHub tự build APK, ký khóa A05."
                        branch == base -> "Gửi tiếp lên nhánh $branch. GitHub tự build APK, ký khóa A05."
                        else -> "Nhánh mới tạo từ $base nếu chưa có. Nhánh chính không bị đổi. GitHub tự build APK, ký khóa A05."
                    },
                    style = MaterialTheme.typography.bodySmall, color = c.textSecondary
                )
            }
        },
        confirmButton = { TextButton(onClick = { if (ok) onSend(branch, message.trim()) }, enabled = ok) { Text("Gửi", color = if (ok) c.text else c.disabled) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy", color = c.textSecondary) } }
    )
}

@Composable
private fun BranchDialog(branches: List<String>, current: String?, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val c = LocalChatColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.drawer,
        title = { Text("Chọn nhánh", style = MaterialTheme.typography.titleMedium, color = c.text) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                items(branches.sortedWith(compareBy<String>({ !it.startsWith("ai/") && it != current }, { it })), key = { it }) { b ->
                    Row(Modifier.fillMaxWidth().clickable { onPick(b) }.padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(b, style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (b == current) Icon(AppIcons.Check, null, tint = c.text, modifier = Modifier.size(18.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng", color = c.textSecondary) } }
    )
}

private fun sizeLabel(bytes: Long) = if (bytes < 1024) "$bytes B" else "%.1f KB".format(bytes / 1024.0)

@Composable
private fun ErrorLine(text: String) {
    val c = LocalChatColors.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        StatusDot(StatusLight.RED.color())
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = c.text)
    }
}

@Composable
internal fun AllowPanel(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, text: String, button: String, paused: Boolean, onAllow: () -> Unit) {
    val c = LocalChatColors.current
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = c.textSecondary, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = c.text)
        Spacer(Modifier.height(8.dp))
        Text(
            if (paused) "Mọi quyền đang tạm dừng. Vào Cài đặt → Quyền truy cập để tiếp tục."
            else text,
            style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, textAlign = TextAlign.Center
        )
        if (!paused) {
            Spacer(Modifier.height(20.dp))
            PillButton(button, primary = true, onClick = onAllow)
        }
    }
}

@Composable
private fun RepoHome(state: RepoBrowserState, token: String, onOpen: (String) -> Unit, onVerify: (String) -> Unit, onClearToken: () -> Unit) {
    val c = LocalChatColors.current
    var tokenInput by remember { mutableStateOf("") }
    var formatError by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp)) {
        Section("Tài khoản GitHub") {
            SettingRow(
                title = when { state.login != null -> state.login!!; token.isNotEmpty() -> "Đã lưu token"; else -> "Chưa có token" },
                subtitle = when {
                    state.login != null -> "Đã kết nối • ${state.repos.size} kho"
                    token.isNotEmpty() -> "Chưa kiểm tra được"
                    else -> "Chỉ mở được kho công khai (60 lượt/giờ)"
                },
                onClick = null
            ) {
                StatusDot(when { state.login != null -> StatusLight.GREEN; token.isNotEmpty() -> StatusLight.RED; else -> StatusLight.YELLOW }.color(), 10)
            }
            RowDivider()
            Column(Modifier.padding(14.dp)) {
                MonoField(
                    tokenInput, { tokenInput = it.trim(); formatError = false },
                    if (token.isEmpty()) "Dán token GitHub" else "Thay token mới",
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (formatError) Text("Token không đúng định dạng.", style = MaterialTheme.typography.bodySmall, color = c.text, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(10.dp))
                Row {
                    PillButton("Lưu & kiểm tra", primary = true, enabled = tokenInput.isNotEmpty() && !state.loading) {
                        if (GitHubClient.isValidToken(tokenInput)) { onVerify(tokenInput); tokenInput = "" } else formatError = true
                    }
                    if (token.isNotEmpty()) { Spacer(Modifier.width(8.dp)); PillButton("Xóa token", onClick = onClearToken) }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Tạo token: github.com/settings/personal-access-tokens → Fine-grained → chọn kho → Permissions: Contents = Read-only (chỉ đọc) hoặc Read and write (để gửi mã lên nhánh ai/…). Token chỉ lưu mã hóa trên máy này, không gửi cho AI.",
                    style = MaterialTheme.typography.bodySmall, color = c.textSecondary
                )
            }
        }
        Section("Mở kho") {
            Column(Modifier.padding(14.dp)) {
                MonoField(state.repoInput, { state.repoInput = it.trim() }, "chủ/kho", singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                PillButton("Mở", primary = true, enabled = GitHubClient.isValidRepo(state.repoInput) && !state.loading) { onOpen(state.repoInput.trim()) }
            }
        }
        if (state.repos.isNotEmpty()) Section("Kho của bạn") {
            state.repos.forEachIndexed { i, r ->
                if (i > 0) RowDivider()
                SettingRow(r.fullName, (if (r.private) "Riêng tư" else "Công khai") + " • " + r.defaultBranch, onClick = { onOpen(r.fullName) }) { Chevron() }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun FileView(file: GhFile, onFocus: (Int) -> Unit, onAsk: () -> Unit, canEdit: Boolean = false, onAiEdit: () -> Unit = {}, onManual: () -> Unit = {}) {
    val c = LocalChatColors.current
    val text = file.text
    val lines = remember(text) { text?.let { FileContext.lines(it) } ?: emptyList() }
    val starts = remember(lines) { FileContext.pages(lines) }
    var page by remember(file) { mutableIntStateOf(0) }
    val scroll = rememberScrollState()
    LaunchedEffect(file, page) { scroll.scrollTo(0); onFocus(starts.getOrElse(page) { 0 }) }
    val from = starts.getOrElse(page) { 0 }
    val to = starts.getOrElse(page + 1) { lines.size }
    val shown = remember(lines, page) { if (starts.size == 1) text.orEmpty() else lines.subList(from, to).joinToString("\n") }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(sizeLabel(file.size) + if (lines.size > 1) " • ${lines.size} dòng" else "", style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary, modifier = Modifier.weight(1f))
            PillButton("Hỏi AI về tệp này", primary = !canEdit, enabled = text != null, onClick = onAsk)
        }
        if (canEdit && text != null && !GitHubClient.isProtectedPath(file.path)) Row(
            Modifier.padding(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PillButton("Sửa bằng AI", primary = true, onClick = onAiEdit)
            PillButton("Sửa tay", enabled = text.length <= 100_000, onClick = onManual)
        }
        if (starts.size > 1) {
            FindBar(lines, { from }) { line -> page = FileContext.pageOf(starts, line) }
            PageBar(page, starts.size, from, to) { page = it }
        }
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 8.dp)) {
            when {
                file.tooLarge -> Text("Tệp lớn hơn 1 MB: GitHub không gửi nội dung qua API. Tải tệp về máy rồi mở ở thẻ \"Trên máy\".", color = c.textSecondary)
                file.binary -> Text("Tệp nhị phân, không hiển thị được.", color = c.textSecondary)
                GitHubClient.languageOf(file.path) == "markdown" -> MarkdownView(shown)
                else -> CodeBlock(GitHubClient.languageOf(file.path).ifEmpty { file.path.substringAfterLast('/') }, shown)
            }
            if (starts.size > 1 && page < starts.size - 1) Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                PillButton("Trang sau ›") { page++ }
            }
            if (text != null && text.length > GitHubClient.AI_CONTEXT_CHARS) Text(
                "Tệp dài: mỗi câu hỏi AI đọc khoảng ${GitHubClient.AI_CONTEXT_CHARS} ký tự — đoạn khớp câu hỏi nhất, nếu không khớp thì từ trang đang xem.",
                style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(top = 10.dp)
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** "Tìm trong tệp": jumps to the next line containing the text (marks and case ignored). */
@Composable
internal fun FindBar(lines: List<String>, startLine: () -> Int, onFound: (Int) -> Unit) {
    val c = LocalChatColors.current
    var query by remember(lines) { mutableStateOf("") }
    var last by remember(lines) { mutableStateOf<Int?>(null) }
    var note by remember(lines) { mutableStateOf<String?>(null) }
    fun go() {
        val hit = FileContext.find(lines, query, last ?: (startLine() - 1))
        last = hit
        note = if (hit == null) "Không thấy." else "Dòng ${hit + 1}"
        if (hit != null) onFound(hit)
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MonoField(query, { query = it; last = null; note = null }, "Tìm trong tệp", singleLine = true, modifier = Modifier.weight(1f))
        PillButton(if (last == null) "Tìm" else "Tiếp", enabled = query.isNotBlank()) { go() }
    }
    note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp)) }
}

@Composable
private fun PageBar(page: Int, count: Int, from: Int, to: Int, onPage: (Int) -> Unit) {
    val c = LocalChatColors.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillButton("‹", enabled = page > 0) { onPage(page - 1) }
        Text("Trang ${page + 1}/$count • dòng ${from + 1}–$to", style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
            textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        PillButton("›", enabled = page < count - 1) { onPage(page + 1) }
    }
}
