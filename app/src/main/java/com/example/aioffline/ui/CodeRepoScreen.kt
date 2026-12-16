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
    local: @Composable () -> Unit = {}
) {
    val c = LocalChatColors.current
    val scope = rememberCoroutineScope()
    val client = remember(token) { GitHubClient(token) }

    fun run(block: suspend () -> Unit) {
        state.job?.cancel()
        state.error = null
        state.loading = true
        state.job = scope.launch {
            try { block() } catch (e: com.example.aioffline.GhException) { state.error = e.message }
            finally { state.loading = false }
        }
    }
    fun openFile(repo: String, path: String) = run {
        state.file = withContext(Dispatchers.IO) { client.file(repo, path) }
    }
    fun openDir(repo: String, path: String) = run {
        val list = withContext(Dispatchers.IO) { client.list(repo, path) }
        state.repo = repo
        if (list == null) {
            state.path = path.substringBeforeLast('/', "")
            state.file = withContext(Dispatchers.IO) { client.file(repo, path) }
        } else { state.path = path; state.entries = list; state.file = null }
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

        when {
            !allowed -> AllowPanel(
                AppIcons.Branch, "Kết nối GitHub",
                "Xem kho, duyệt thư mục và đọc tệp qua GitHub API (chỉ đọc, miễn phí). AI chỉ đọc tệp khi bạn bấm \"Hỏi AI về tệp này\".",
                "Cho phép GitHub", paused, onAllow
            )
            state.repo == null -> RepoHome(state, token, onOpen = { openDir(it, "") }, onVerify = { loadAccount(it, save = true) },
                onClearToken = { onSaveToken(""); state.login = null; state.repos = emptyList(); state.error = null })
            state.file != null -> FileView(state.file!!, onFocus = { state.focusLine = it }, onAsk = { onAskAi(state.repo!!, state.file!!) })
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
                    "Tạo token: github.com/settings/personal-access-tokens → Fine-grained → chọn kho → Permissions: Contents = Read-only. Token chỉ lưu mã hóa trên máy này, không gửi cho AI.",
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
private fun FileView(file: GhFile, onFocus: (Int) -> Unit, onAsk: () -> Unit) {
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
            PillButton("Hỏi AI về tệp này", primary = true, enabled = text != null, onClick = onAsk)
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
