package com.example.aioffline

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalLifecycleOwner
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Job
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.aioffline.ui.AppTheme
import com.example.aioffline.ui.ChatMessage
import com.example.aioffline.ui.ChatScreen
import com.example.aioffline.ui.CodeRepoScreen
import com.example.aioffline.ui.ConsentDialog
import com.example.aioffline.ui.DrawerContent
import com.example.aioffline.ui.MonoDialog
import com.example.aioffline.ui.PermissionsScreen
import com.example.aioffline.ui.RepoBrowserState
import com.example.aioffline.ui.LocalRunCommand
import com.example.aioffline.ui.TerminalScreen
import com.example.aioffline.ui.TerminalState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.ui.Modifier
import com.example.aioffline.ui.BottomBar
import com.example.aioffline.ui.MemoryScreen
import com.example.aioffline.ui.LocalBrowserState
import com.example.aioffline.ui.LocalFilesPane
import com.example.aioffline.ui.PendingEdit
import com.example.aioffline.ui.EditConfirmDialog
import com.example.aioffline.ui.Tab
import kotlinx.coroutines.CompletableDeferred
import com.example.aioffline.ui.EmbeddedSettings
import com.example.aioffline.ui.SettingsScreen
import com.example.aioffline.ui.UpdateSettings
import com.example.aioffline.ui.SendDialog
import com.example.aioffline.ui.TeachDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private class LocalAnswerMemory(context: Context) : AnswerMemory {
    private val prefs = context.getSharedPreferences("offline_answers", Context.MODE_PRIVATE)
    override fun get(key: String): String? = prefs.getString(key, null)
    override fun put(key: String, answer: String): Boolean =
        prefs.edit().putString(key, answer).commit()
    override fun remove(key: String): Boolean = prefs.edit().remove(key).commit()
}

internal enum class Screen { CHAT, CODE, TERMINAL, MEMORY, SETTINGS, PERMISSIONS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val engine = OfflineEngine(LocalAnswerMemory(applicationContext))
        val pairingStore = PairingStore(applicationContext)
        val prefs = UiPrefs(applicationContext)
        val store = ConversationStore(File(filesDir, "conversations.json"))
        val permissionStore = PermissionStore(applicationContext)
        val githubBox = SecretBox(applicationContext, "github_secret", "github_token_v1")
        val version = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "?"
        setContent {
            var themeMode by remember { mutableStateOf(prefs.themeMode) }
            val dark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            AppTheme(dark) {
                AppRoot(
                    engine, pairingStore, store, permissionStore, githubBox, EmbeddedModels.get(applicationContext), prefs, themeMode,
                    onThemeChange = { themeMode = it; prefs.themeMode = it },
                    appInfo = "$packageName • v$version"
                )
            }
        }
    }
}

@Composable
private fun AppRoot(
    engine: OfflineEngine,
    pairingStore: PairingStore,
    store: ConversationStore,
    permissionStore: PermissionStore,
    githubBox: SecretBox,
    embedded: EmbeddedModels,
    prefs: UiPrefs,
    themeMode: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    appInfo: String
) {
    val scope = rememberCoroutineScope()
    // One writer so history snapshots reach disk in the order they were taken.
    @OptIn(ExperimentalCoroutinesApi::class)
    val writer = remember { Dispatchers.IO.limitedParallelism(1) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var screen by rememberSaveable { mutableStateOf(Screen.CHAT) }
    val conversations = remember { mutableStateListOf<Conversation>() }
    // The open conversation, mode and chat tools come back after the app is closed (UiPrefs).
    var currentId by rememberSaveable { mutableStateOf(prefs.lastChat) }
    var projectCheckpoint by remember { mutableStateOf<ProjectCheckpoint?>(null) }
    val messages = remember { mutableStateListOf<ChatMessage>() }
    var nextMessageId by remember { mutableLongStateOf(1L) }
    var responding by remember { mutableStateOf(false) }
    val liveText = remember { MutableStateFlow("") }
    var mode by remember { mutableStateOf(prefs.mode) }
    var consentMode by remember { mutableStateOf<AssistantMode?>(null) }
    var pairing by remember { mutableStateOf("") }
    var connection by remember { mutableStateOf(ConnectionState(embedded = embedded.status())) }
    var modelBusy by remember { mutableStateOf(false) }
    var modelMessage by remember { mutableStateOf("") }
    fun updateEmbedded() { connection = connection.copy(embedded = embedded.status()) }
    fun models(client: GatewayClient, coding: Boolean = false): ModelGateway =
        EmbeddedModelGateway(client, embedded, embedded.enabled, coding)
    var checking by remember { mutableStateOf(false) }
    var teaching by remember { mutableStateOf(false) }
    var lastQuestion by rememberSaveable { mutableStateOf("") }
    var permissions by remember { mutableStateOf(permissionStore.load()) }
    var webOn by rememberSaveable { mutableStateOf(prefs.webOn) }
    var askInternet by remember { mutableStateOf(false) }
    var agentOn by rememberSaveable { mutableStateOf(prefs.agentOn) }
    var askTerminal by remember { mutableStateOf(false) }
    var askWrite by remember { mutableStateOf(false) }
    // "AI tự đọc & sửa dự án": the AI works in the folder open in Kho mã → Trên máy.
    var projectOn by rememberSaveable { mutableStateOf(prefs.projectOn) }
    var askProject by remember { mutableStateOf(false) }
    /** A new-project request waiting for the "Cho AI tự đọc & sửa dự án?" answer. */
    var pendingNewProject by remember { mutableStateOf<String?>(null) }
    /** "Ghi tất cả" in the edit dialog: the rest of this project run writes without asking again. */
    var acceptAllEdits by remember { mutableStateOf(false) }
    var pendingEdit by remember { mutableStateOf<PendingEdit?>(null) }
    // A command the AI wants to run, waiting for the user's answer in a dialog.
    var pendingRun by remember { mutableStateOf<Pair<String, CompletableDeferred<Boolean>>?>(null) }
    val repoState = remember { RepoBrowserState() }
    val localState = remember { LocalBrowserState() }
    // A05.20: the AI's GitHub edits waiting for one review in the chat ("Gửi lên GitHub" / "Bỏ").
    var pendingChanges by remember { mutableStateOf<PendingChanges?>(null) }
    var sendChangesDialog by remember { mutableStateOf(false) }
    /** "AI đọc & sửa" works on GitHub when Kho mã shows an open GitHub repository, else on the phone (Termux). */
    fun onGitHub() = !repoState.onDevice && repoState.repo != null && repoState.ref != null && permissions.allows(AiPermission.GITHUB)
    fun projectAllowed() = if (onGitHub()) permissions.allows(AiPermission.GITHUB) else permissions.allows(AiPermission.READ_FILES)
    var githubToken by remember { mutableStateOf("") }
    val terminal = remember { TerminalState() }
    // Context (GitHub file, terminal result) the next message asks about; used once, then cleared.
    var attachment by remember { mutableStateOf<ChatAttachment?>(null) }
    LaunchedEffect(mode, webOn, agentOn, projectOn, currentId) {
        prefs.mode = mode; prefs.webOn = webOn; prefs.agentOn = agentOn; prefs.projectOn = projectOn; prefs.lastChat = currentId
    }
    // Each answer has a turn number: "Dừng" moves to the next turn, so a late partial text from the old one is ignored.
    val turn = remember { AtomicInteger(0) }
    val running = remember { arrayOfNulls<Job>(1) }
    var startedAt by remember { mutableLongStateOf(0L) }
    fun partial(): (String) -> Unit { val t = turn.get(); return { s -> if (turn.get() == t) liveText.value = s } }
    fun took(): String = if (startedAt > 0) " • " + elapsedLabel(System.currentTimeMillis() - startedAt) else ""
    val appContext = LocalContext.current.applicationContext
    val speaker = remember { Speaker(appContext) }
    DisposableEffect(Unit) { onDispose { speaker.shutdown() } }
    // A05.18: update from the APK GitHub Actions built for this branch (Settings → Cập nhật ứng dụng).
    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    val updateCancel = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    var updateBranch by remember { mutableStateOf(prefs.updateBranch ?: BuildConfig.GIT_BRANCH) }
    fun followBranch(branch: String) {
        prefs.updateBranch = branch
        updateBranch = branch
        if (updateState !is UpdateState.Downloading) updateState = UpdateState.Idle
    }
    val installedLabel = remember {
        val v = runCatching { appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName }.getOrNull() ?: "?"
        "v$v" + if (BuildConfig.GIT_COMMIT.isNotEmpty()) " · commit " + BuildConfig.GIT_COMMIT.take(7) else ""
    }
    fun checkUpdate() {
        if (updateState == UpdateState.Checking || updateState is UpdateState.Downloading) return
        updateState = UpdateState.Checking
        scope.launch {
            val (info, error) = withContext(Dispatchers.IO) { AppUpdate.check(AppUpdate.tagFor(updateBranch)) }
            updateState = if (info == null && error == AppUpdate.NO_BUILD) UpdateState.NoBuild(updateBranch)
            else if (info == null) UpdateState.Failed(error ?: "Không kiểm tra được.")
            else AppUpdate.compare(info, BuildConfig.GIT_COMMIT, BuildConfig.GIT_TIME)
        }
    }
    fun downloadUpdate(info: UpdateInfo) {
        if (updateState is UpdateState.Downloading) return
        updateCancel.set(false)
        updateState = UpdateState.Downloading(info, 0)
        scope.launch {
            val file = AppUpdate.apkFile(appContext)
            var shown = -1L
            val error = withContext(Dispatchers.IO) {
                AppUpdate.download(info, file, cancelled = { updateCancel.get() }) { done ->
                    val step = done * 50 / info.size.coerceAtLeast(1)
                    if (step != shown) { shown = step; updateState = UpdateState.Downloading(info, done) }
                } ?: AppUpdate.verify(appContext, file)
            }
            if (error != null) file.delete()
            updateState = if (error == null) UpdateState.Ready(info, file) else UpdateState.Failed(error, info)
        }
    }
    fun installUpdate() {
        val ready = updateState as? UpdateState.Ready ?: return
        runCatching {
            if (!AppUpdate.canInstall(appContext)) appContext.startActivity(AppUpdate.unknownSourcesIntent(appContext))
            else appContext.startActivity(AppUpdate.installIntent(appContext, ready.file))
        }.onFailure { updateState = UpdateState.Failed("Không mở được trình cài đặt của Android.", ready.info) }
    }
    /** One code edit by the AI (Kho mã: files on the phone or on GitHub), with the coder model when there is one. */
    suspend fun askEditAi(prompt: String): AssistantReply {
        val selected = mode
        val reply = withContext(Dispatchers.IO) {
            runCatching { HybridAssistant(engine, models(GatewayClient(pairing), coding = true)).reply("Sửa tệp mã", emptyList(), selected, {}, prompt) }
                .getOrElse { AssistantReply("Lỗi kết nối.", "Cục bộ") }
        }
        updateEmbedded()
        return reply
    }
    // Checks once when Settings opens; GitHub allows 60 checks an hour without a token.
    LaunchedEffect(screen) {
        if (screen == Screen.SETTINGS && updateState == UpdateState.Idle && BuildConfig.UPDATE_TAG.isNotEmpty()) checkUpdate()
    }
    // Photo → text on the phone (ML Kit); the text goes with the next question as an attachment.
    var imageNotice by remember { mutableStateOf<String?>(null) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            imageNotice = "Đang đọc chữ trong ảnh…"
            scope.launch {
                val text = runCatching { ImageText.read(appContext, uri) }.getOrNull()?.trim()
                imageNotice = when {
                    text == null -> "Không đọc được ảnh này."
                    text.isEmpty() -> "Không thấy chữ trong ảnh."
                    else -> { attachment = ChatAttachment(ImageText.label(text), null) { q -> ImageText.prompt(text, q) }; null }
                }
            }
        }
    }
    fun selectMode(m: AssistantMode) {
        // GPT modes may cost money: ask unless the user turned off "Dùng API tính phí" confirmation.
        if (m == AssistantMode.OFFLINE || !permissions.mustConfirm(ConfirmAction.PAID_API)) mode = m
        else if (m != mode) consentMode = m
    }

    fun show(conversation: Conversation?) {
        speaker.stop()
        messages.clear()
        conversation?.messages?.forEach { messages += ChatMessage(nextMessageId++, it.text, it.fromUser, it.source) }
        currentId = conversation?.id
        projectCheckpoint = conversation?.project
    }

    fun persist() {
        if (messages.isEmpty()) return
        val id = currentId ?: UUID.randomUUID().toString().also { currentId = it }
        val existing = conversations.firstOrNull { it.id == id }
        val updated = Conversation(
            id = id,
            title = existing?.title ?: ConversationStore.titleFrom(messages.first { it.fromUser }.text),
            updatedAt = System.currentTimeMillis(),
            messages = messages.map { StoredMessage(it.text, it.fromUser, it.source) },
            project = projectCheckpoint
        )
        conversations.removeAll { it.id == id }
        conversations.add(0, updated)
        val snapshot = conversations.toList()
        scope.launch(writer) { store.save(snapshot) }
    }

    fun refreshStatus(code: String = pairing) {
        if (checking) return
        checking = true
        scope.launch {
            val (usedCode, result) = withContext(Dispatchers.IO) {
                var current = code
                var gateway = GatewayClient(current).status()
                // Auto-pair: a gateway started moments ago hands its token to the app once.
                if (!gateway.reachable) GatewayClient.pair()?.let { token ->
                    if (pairingStore.save(token)) { current = token; gateway = GatewayClient(token).status() }
                }
                current to ConnectionState(true, gateway, GatewayClient.bridgeHealth())
            }
            if (usedCode != pairing) pairing = usedCode
            connection = result.copy(embedded = embedded.status())
            checking = false
        }
    }

    LaunchedEffect(Unit) {
        val (loaded, code) = withContext(Dispatchers.IO) { store.load() to pairingStore.load() }
        githubToken = withContext(Dispatchers.IO) { githubBox.load() }
        conversations.clear(); conversations.addAll(loaded)
        pairing = code
        currentId?.let { id -> loaded.firstOrNull { it.id == id }?.let { show(it) } }
        refreshStatus(code)
    }

    suspend fun confirmRun(command: String): Boolean {
        val answer = CompletableDeferred<Boolean>()
        pendingRun = command to answer
        return try { answer.await() } finally { pendingRun = null }
    }

    /** Shows the diff of a write the AI wants; true when the user accepts (which also grants "Ghi và sửa mã" if missing). */
    suspend fun confirmEdit(path: String, diff: List<CodeEdit.DiffLine>, isNew: Boolean): Boolean {
        val grants = !permissions.allows(AiPermission.WRITE_CODE)
        if (!grants && (acceptAllEdits || !permissions.mustConfirm(ConfirmAction.AI_EDIT_FILE))) return true
        val answer = CompletableDeferred<Boolean>()
        pendingEdit = PendingEdit(path, diff, isNew, grants, answer)
        val ok = try { answer.await() } finally { pendingEdit = null }
        if (ok && grants) {
            permissions = permissions.copy(granted = permissions.granted + AiPermission.WRITE_CODE)
            permissionStore.save(permissions)
        }
        return ok
    }

    /** The AI reads (LIST/READ/FIND, no confirmation) and edits (EDIT/CREATE, diff + backup) files in one project folder. */
    suspend fun runProject(question: String, selectedMode: AssistantMode, explore: Boolean = false, startAt: String? = null) {
        acceptAllEdits = false
        val previous = projectCheckpoint
        val wantsResume = ProjectAgent.wantsResume(question)
        val resume = previous.takeIf { wantsResume }
        if (wantsResume && resume == null) {
            messages += ChatMessage(nextMessageId++, "Chưa có dự án đã lưu trong cuộc trò chuyện này. Mở thư mục ở Kho mã rồi giao nhiệm vụ mới.", false, "Dự án")
            persist()
            return
        }
        val task = resume?.task ?: question
        val start = startAt ?: resume?.root ?: localState.path ?: previous?.root ?: "~"
        val client = GatewayClient(pairing)
        val runner = ProjectRunner(
            LocalFiles(pairing),
            ask = { prompt ->
                liveText.value = ""
                withContext(Dispatchers.IO) {
                    runCatching { HybridAssistant(engine, models(client, coding = true)).reply(question, emptyList(), selectedMode, partial(), prompt) }
                        .getOrElse { AssistantReply("Mình gặp lỗi kết nối. Hãy thử lại.", "Cục bộ") }
                }
            },
            confirm = { path, diff, isNew -> confirmEdit(path, diff, isNew) },
            say = { text, source -> liveText.value = ""; messages += ChatMessage(nextMessageId++, text, false, source); persist() },
            canRead = { permissions.allows(AiPermission.READ_FILES) },
            runTest = { command, root ->
                if (!permissions.allows(AiPermission.RUN_TERMUX)) RunResult(error = "Bật quyền Chạy lệnh Termux để kiểm thử.")
                else if (!confirmRun("$command\n# Thư mục: $root\n# Kiểm thử chạy mã của dự án, chỉ đồng ý nếu tin cậy.")) null
                else if (!permissions.allows(AiPermission.RUN_TERMUX)) RunResult(error = "Quyền chạy lệnh đã tắt.")
                else withContext(Dispatchers.IO) { client.run(command, root, 120) }
            },
            onCheckpoint = { saved -> projectCheckpoint = saved; persist() }
        )
        val final = try { runner.run(task, start, resume, explore && resume == null) } finally { acceptAllEdits = false } ?: return
        val streamed = liveText.value.isNotBlank()
        liveText.value = ""
        messages += ChatMessage(nextMessageId++, final.text, false, final.source + " • Dự án" + took(), animate = !streamed)
        // A new project: Kho mã → Bộ nhớ máy opens it and the next messages keep working in it.
        val created = projectCheckpoint?.root?.takeIf { startAt != null && it != previous?.root && it != start }
        if (created != null) {
            localState.path = created; localState.request = created; repoState.onDevice = true
            messages += ChatMessage(nextMessageId++, "Dự án mới ở `${LocalFiles.label(created, localState.home.ifEmpty { "~" })}`. " +
                "Nhắn tiếp để AI sửa thêm (ví dụ: *thêm điểm số*), hoặc xem tệp ở **Kho mã → Bộ nhớ máy**.", false, "Dự án")
        }
        persist()
    }

    fun needsConfirm(command: String) = permissions.mustConfirm(ConfirmAction.RUN_AI_COMMAND) ||
        (permissions.mustConfirm(ConfirmAction.DELETE_OVERWRITE) && TerminalAgent.isDestructive(command)) ||
        (permissions.mustConfirm(ConfirmAction.INSTALL_APP) && TerminalAgent.installs(command))

    /** The AI works in Terminal: each ```bash block in its reply is run (after confirmation), the result goes back to it. */
    suspend fun runAgent(question: String, history: List<Turn>, selectedMode: AssistantMode) {
        val client = GatewayClient(pairing)
        var prompt = TerminalAgent.firstPrompt(question, Terminal.label(terminal.cwd, terminal.home))
        val done = mutableListOf<Pair<String, RunResult>>()
        while (true) {
            liveText.value = ""
            val reply = withContext(Dispatchers.IO) {
                runCatching { HybridAssistant(engine, models(client, coding = true)).reply(question, history, selectedMode, partial(), prompt) }
                    .getOrElse { AssistantReply("Mình gặp lỗi kết nối. Hãy thử lại.", "Cục bộ") }
            }
            val streamed = liveText.value.isNotBlank()
            messages += ChatMessage(nextMessageId++, reply.text, false, reply.source + " • Terminal" + took(), animate = !streamed)
            liveText.value = ""
            persist()
            val command = TerminalAgent.commandIn(reply.text)
            if (command == null || reply.source == "Bộ nhớ" || reply.source == "Cục bộ" || done.size >= TerminalAgent.MAX_COMMANDS) break
            if (!permissions.allows(AiPermission.RUN_TERMUX)) break
            if (needsConfirm(command) && !confirmRun(command)) {
                messages += ChatMessage(nextMessageId++, "Đã bỏ qua lệnh, AI dừng tại đây.", false, "Terminal")
                break
            }
            val result = terminal.execute(command, pairing, byAi = true) ?: RunResult(error = "Terminal đang chạy lệnh khác.")
            messages += ChatMessage(nextMessageId++, TerminalAgent.resultMessage(command, result), false, "Terminal • " + TerminalAgent.status(result))
            persist()
            done += command to result
            if (result.error != null) break
            prompt = TerminalAgent.nextPrompt(question, done)
        }
    }

    /** The AI reads a GitHub branch and edits in the app; nothing reaches GitHub until the user sends the reviewed changes. */
    suspend fun runGitHubProject(question: String, selectedMode: AssistantMode, explore: Boolean) {
        val repo = repoState.repo ?: return
        val branch = repoState.ref ?: return
        val workspace = GitHubWorkspace(GitHubClient(githubToken), repo, branch)
        val client = GatewayClient(pairing)
        pendingChanges = null
        val runner = GitHubProjectRunner(
            workspace,
            ask = { prompt ->
                liveText.value = ""
                withContext(Dispatchers.IO) {
                    runCatching { HybridAssistant(engine, models(client, coding = true)).reply(question, emptyList(), selectedMode, partial(), prompt) }
                        .getOrElse { AssistantReply("Mình gặp lỗi kết nối. Hãy thử lại.", "Cục bộ") }
                }
            },
            say = { text, source -> liveText.value = ""; messages += ChatMessage(nextMessageId++, text, false, source); persist() },
            canRead = { permissions.allows(AiPermission.GITHUB) }
        )
        val final = runner.run(question, explore) ?: return
        val streamed = liveText.value.isNotBlank()
        liveText.value = ""
        messages += ChatMessage(nextMessageId++, final.text, false, final.source + " • GitHub" + took(), animate = !streamed)
        if (workspace.changes().isNotEmpty()) {
            val id = nextMessageId++
            messages += ChatMessage(id, GitHubProjectRunner.review(workspace), false, "GitHub • chờ duyệt", changeActions = true)
            pendingChanges = PendingChanges(workspace, question, id)
        }
        persist()
    }

    fun sendChanges(target: String, message: String) {
        val pc = pendingChanges ?: return
        val changes = pc.workspace.changes()
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { GitHubClient(githubToken).commitChanges(pc.workspace.repo, pc.workspace.branch, target, changes, message) }
            }
            result.onSuccess { commit ->
                pendingChanges = null
                val follow = AppUpdate.shouldFollow(pc.workspace.repo, changes.map { it.path })
                if (follow) followBranch(target)
                if (target !in repoState.branches) repoState.branches = repoState.branches + target
                messages += ChatMessage(nextMessageId++,
                    "Đã gửi commit `${commit.take(7)}` (${changes.size} tệp) lên nhánh `$target`.\n" +
                        (if (follow) "GitHub đang build APK (khoảng 7 phút). Xong, vào **Cài đặt → Cập nhật ứng dụng** (app đã chuyển sang theo dõi nhánh này).\n"
                        else "Lần gửi này không tạo bản APK mới (chỉ đổi tài liệu hoặc kho khác), app vẫn cập nhật theo nhánh cũ.\n") +
                        "Muốn AI sửa tiếp trên nhánh này: Kho mã → GitHub → Nhánh → chọn `$target`.", false, "GitHub")
            }.onFailure { e ->
                messages += ChatMessage(nextMessageId++, "Chưa gửi được: ${(e as? GhException)?.message ?: "lỗi kết nối GitHub."} Thay đổi vẫn chờ, bấm Gửi lên GitHub để thử lại.", false, "GitHub")
            }
            persist()
        }
    }

    fun projectLabel(): String = if (onGitHub()) "${repoState.repo} (${repoState.ref})" else
        (localState.path ?: projectCheckpoint?.root)?.let { LocalFiles.label(it, localState.home) } ?: "~"

    /** Creates a project from [request] in the Termux home folder; asks for the file permission first if needed. */
    fun startNewProject(request: String) {
        if (!permissions.allows(AiPermission.READ_FILES) || permissions.paused) {
            pendingNewProject = request
            askProject = true
            persist()
            return
        }
        projectOn = true; agentOn = false; webOn = false
        persist()
        liveText.value = ""
        responding = true
        startedAt = System.currentTimeMillis()
        turn.incrementAndGet()
        running[0] = scope.launch {
            messages += ChatMessage(nextMessageId++, "Mình tự tạo dự án: *${request.take(80)}* trong Termux (`~`). " +
                "Mỗi tệp sẽ hiện để anh xem, bấm **Ghi tất cả** nếu muốn AI làm liền một mạch.", false, "Dự án")
            runProject(ChatIntent.newProjectTask(request), mode, startAt = "~")
            responding = false
            updateEmbedded()
            liveText.value = ""
            persist()
            refreshStatus()
        }
    }

    fun send(question: String) {
        lastQuestion = question
        val history = messages.map { Turn(if (it.fromUser) "user" else "assistant", it.text) }.takeLast(12)
        val attached = attachment?.takeIf { it.needs == null || permissions.allows(it.needs) }
        attachment = null
        messages += ChatMessage(nextMessageId++, if (attached != null) "${attached.label}\n$question" else question, true)
        val github = onGitHub()
        val projectReady = projectOn && projectAllowed()
        // A folder/file from Bộ nhớ máy (or from the open GitHub repository) is the project itself: with "AI đọc & sửa" on, the project AI takes it.
        val useProject = projectReady && (attached == null || attached.needs == (if (github) AiPermission.GITHUB else AiPermission.READ_FILES))
        val toolsOn = projectReady || (agentOn && permissions.allows(AiPermission.RUN_TERMUX))
        val detected = if (attached == null) ChatIntent.detect(question) else null
        if (detected == ChatIntentKind.NEW_PROJECT) {
            // "làm một game", "tự tạo dự án đi": the AI creates the project itself in Termux, no Kho mã steps.
            val earlier = messages.dropLast(1).filter { it.fromUser }.map { it.text }
            startNewProject(ChatIntent.newProjectRequest(question, earlier))
            return
        }
        val intent = if (!toolsOn) detected else null
        if (intent != null) {
            // A bare "sửa mã"/"sữa mã" etc.: guide the user and offer the project switch instead of asking the model.
            messages += ChatMessage(nextMessageId++, ChatIntent.guide(intent, projectLabel()), false, "A XT AI • hướng dẫn", animate = true, projectActions = true)
            persist()
            return
        }
        persist()
        liveText.value = ""
        responding = true
        startedAt = System.currentTimeMillis()
        turn.incrementAndGet()
        running[0] = scope.launch {
            val selectedMode = mode
            if (useProject) {
                val openFile = attached?.label?.takeIf { it.startsWith("Tệp: ") && !ProjectAgent.wantsResume(question) }?.removePrefix("Tệp: ")
                // "sữa", "sửa mã"…: nothing concrete asked, so the AI explores the project itself (like a programmer would).
                val explore = ChatIntent.vagueEdit(question)
                val task = (if (explore) ChatIntent.EXPLORE_TASK else ChatIntent.fixTypos(question)) + (openFile?.let { "\n(Tệp đang mở: $it)" } ?: "")
                if (github) runGitHubProject(task, selectedMode, explore) else runProject(task, selectedMode, explore)
                responding = false
                updateEmbedded()
                liveText.value = ""
                persist()
                refreshStatus()
                return@launch
            }
            if (attached == null && agentOn && permissions.allows(AiPermission.RUN_TERMUX)) {
                runAgent(question, history, selectedMode)
                responding = false
                updateEmbedded()
                liveText.value = ""
                persist()
                refreshStatus()
                return@launch
            }
            val client = GatewayClient(pairing)
            val fixed = if (attached == null) ChatIntent.fixTypos(question) else question
            val heard = if (fixed != question) " • hiểu là “${fixed.take(40)}”" else ""
            val filePrompt = attached?.prompt?.let { p -> withContext(Dispatchers.Default) { p(question) } }
            val useWeb = filePrompt == null && webOn && permissions.allows(AiPermission.INTERNET)
            val results = if (useWeb) withContext(Dispatchers.IO) { WebLookup().search(fixed) } else emptyList()
            val prompt = filePrompt ?: if (results.isNotEmpty()) WebLookup.buildPrompt(fixed, results) else null
            var reply = withContext(Dispatchers.IO) {
                runCatching { HybridAssistant(engine, models(client, coding = QwenPrompt.isCoding(fixed))).reply(fixed, history, selectedMode, partial(), prompt) }
                    .getOrElse { AssistantReply("Mình gặp lỗi đọc, lưu hoặc kết nối. Hãy thử lại.", "Cục bộ") }
            }
            if (results.isNotEmpty() && reply.source != "Bộ nhớ") {
                val base = if (reply.source == "Cục bộ") AssistantReply(WebLookup.fallbackAnswer(results), "Wikipedia") else reply
                reply = AssistantReply(base.text + WebLookup.sources(results), base.source + " • Web")
            } else if (useWeb && results.isEmpty() && reply.source != "Bộ nhớ") {
                reply = reply.copy(source = reply.source + " • không tìm thấy trên web")
            } else if (attached != null && reply.source != "Bộ nhớ") {
                reply = reply.copy(source = reply.source + " • " + attached.label.take(40))
            }
            val streamed = liveText.value.isNotBlank()
            messages += ChatMessage(nextMessageId++, reply.text, false, reply.source + heard + took(), animate = !streamed)
            responding = false
            updateEmbedded()
            liveText.value = ""
            persist()
            refreshStatus()
        }
    }

    /** "Dừng": keep what was written so far, free the AI (in-app model stops at the next token). */
    fun stopReply() {
        if (!responding) return
        turn.incrementAndGet()
        embedded.stop()
        running[0]?.cancel(); running[0] = null
        if (agentOn || projectOn) scope.launch(Dispatchers.IO) { GatewayClient(pairing).stopRun() }
        val text = liveText.value
        messages += ChatMessage(nextMessageId++, text.ifBlank { "Đã dừng." }, false, "Đã dừng" + took())
        responding = false
        liveText.value = ""
        updateEmbedded()
        persist()
    }

    // Re-check whenever the user comes back to the app (e.g. after running ai-on in Termux).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var first = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) { if (first) first = false else refreshStatus() }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    BackHandler(enabled = !drawerState.isOpen && screen != Screen.CHAT) {
        screen = if (screen == Screen.PERMISSIONS) Screen.SETTINGS else Screen.CHAT
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = (screen != Screen.SETTINGS && screen != Screen.PERMISSIONS) || drawerState.isOpen,
        drawerContent = {
            DrawerContent(
                conversations = conversations,
                currentId = if (screen == Screen.CHAT) currentId else null,
                onNewChat = {
                    if (!responding) show(null)
                    screen = Screen.CHAT
                    scope.launch { drawerState.close() }
                },
                onOpen = { c ->
                    if (!responding) show(c)
                    screen = Screen.CHAT
                    scope.launch { drawerState.close() }
                },
                onDelete = { c ->
                    conversations.removeAll { it.id == c.id }
                    if (currentId == c.id && !responding) show(null)
                    val snapshot = conversations.toList()
                    scope.launch(writer) { store.save(snapshot) }
                },
                memorySelected = screen == Screen.MEMORY,
                onMemory = {
                    screen = Screen.MEMORY
                    scope.launch { drawerState.close() }
                }
            )
        }
    ) {
        @OptIn(ExperimentalLayoutApi::class)
        val keyboardOpen = WindowInsets.isImeVisible
        Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
        when (screen) {
            Screen.CHAT -> CompositionLocalProvider(LocalRunCommand provides { cmd: String -> terminal.input = cmd; screen = Screen.TERMINAL }) { ChatScreen(
                messages = messages,
                liveText = liveText,
                responding = responding,
                mode = mode,
                connection = connection,
                onMenu = { scope.launch { drawerState.open() } },
                onNewChat = { if (!responding) show(null) },
                onModeSelect = ::selectMode,
                onStatus = { screen = Screen.SETTINGS },
                webOn = webOn && permissions.allows(AiPermission.INTERNET),
                onToggleWeb = {
                    if (permissions.allows(AiPermission.INTERNET)) { webOn = !webOn; if (webOn) { agentOn = false; projectOn = false } } else askInternet = true
                },
                agentOn = agentOn && permissions.allows(AiPermission.RUN_TERMUX),
                agentAsks = permissions.mustConfirm(ConfirmAction.RUN_AI_COMMAND),
                onToggleAgent = {
                    when {
                        agentOn && permissions.allows(AiPermission.RUN_TERMUX) -> agentOn = false
                        permissions.allows(AiPermission.RUN_TERMUX) -> { agentOn = true; webOn = false; projectOn = false }
                        else -> askTerminal = true
                    }
                },
                projectOn = projectOn && projectAllowed(),
                projectLabel = projectLabel(),
                projectAsks = permissions.mustConfirm(ConfirmAction.AI_EDIT_FILE),
                onToggleProject = {
                    when {
                        projectOn && projectAllowed() -> projectOn = false
                        projectAllowed() -> { projectOn = true; agentOn = false; webOn = false }
                        else -> askProject = true
                    }
                },
                attachment = attachment?.label,
                onClearAttachment = { attachment = null },
                onOpenCode = { repoState.onDevice = true; screen = Screen.CODE },
                startedAt = startedAt,
                onStop = ::stopReply,
                speakingId = speaker.speakingId,
                onSpeak = { m -> speaker.toggle(m.id, m.text) },
                notice = imageNotice ?: speaker.error,
                onPickImage = {
                    imageNotice = null
                    pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                pendingChangesId = pendingChanges?.messageId,
                onSendChanges = { sendChangesDialog = true },
                onDiscardChanges = {
                    pendingChanges = null
                    messages += ChatMessage(nextMessageId++, "Đã bỏ các thay đổi, không gửi gì lên GitHub.", false, "GitHub")
                    persist()
                },
                onSend = ::send,
                onAnimationDone = { id ->
                    val i = messages.indexOfFirst { it.id == id }
                    if (i >= 0) messages[i] = messages[i].copy(animate = false)
                }
            ) }
            Screen.CODE -> CodeRepoScreen(
                state = repoState,
                token = githubToken,
                allowed = permissions.allows(AiPermission.GITHUB),
                paused = permissions.paused,
                onAllow = {
                    permissions = permissions.copy(granted = permissions.granted + AiPermission.GITHUB)
                    permissionStore.save(permissions)
                },
                onSaveToken = { t -> githubToken = t; scope.launch(Dispatchers.IO) { githubBox.save(t) } },
                onAskAi = { repo, file ->
                    val focus = repoState.focusLine
                    attachment = ChatAttachment("Tệp: " + file.path, AiPermission.GITHUB) { q -> GitHubClient.filePrompt(repo, file, q, focus) }
                    screen = Screen.CHAT
                },
                onMenu = { scope.launch { drawerState.open() } },
                askAi = ::askEditAi,
                onSent = { repo, branch, paths -> if (AppUpdate.shouldFollow(repo, paths)) followBranch(branch) },
                readAllowed = permissions.allows(AiPermission.READ_FILES),
                onAllowRead = {
                    permissions = permissions.copy(granted = permissions.granted + AiPermission.READ_FILES)
                    permissionStore.save(permissions)
                },
                local = {
                    LocalFilesPane(
                        state = localState,
                        pairing = pairing,
                        writeAllowed = permissions.allows(AiPermission.WRITE_CODE),
                        confirmOverwrite = permissions.mustConfirm(ConfirmAction.DELETE_OVERWRITE),
                        onAllowWrite = { askWrite = true },
                        askAi = ::askEditAi,
                        onAskChat = { label, prompt ->
                            attachment = ChatAttachment(label, AiPermission.READ_FILES, prompt)
                            screen = Screen.CHAT
                        }
                    )
                }
            )
            Screen.TERMINAL -> TerminalScreen(
                state = terminal,
                pairing = pairing,
                connection = connection,
                allowed = permissions.allows(AiPermission.RUN_TERMUX),
                paused = permissions.paused,
                scope = scope,
                onAllow = {
                    permissions = permissions.copy(granted = permissions.granted + AiPermission.RUN_TERMUX)
                    permissionStore.save(permissions)
                },
                onRefresh = { refreshStatus() },
                onAskAi = { e ->
                    val r = e.result ?: RunResult()
                    attachment = ChatAttachment("$ " + e.command.lineSequence().first().take(60), AiPermission.RUN_TERMUX) { q -> Terminal.prompt(e.command, r, q) }
                    screen = Screen.CHAT
                },
                onExplain = { cmd ->
                    attachment = ChatAttachment("$ " + cmd.lineSequence().first().take(60), AiPermission.RUN_TERMUX) { q ->
                        "Giải thích ngắn gọn bằng tiếng Việt lệnh Termux sau: lệnh, từng tùy chọn, tham số và tác dụng.\n`${cmd.take(500)}`\n\n${q.take(300)}"
                    }
                    screen = Screen.CHAT
                    if (!responding) send("Lệnh này làm gì?")
                },
                onMenu = { scope.launch { drawerState.open() } }
            )
            Screen.MEMORY -> MemoryScreen(
                memoryQuery = { command -> withContext(Dispatchers.IO) { runCatching { engine.handleMemory(command) }.getOrNull() } },
                onTeach = { teaching = true },
                onMenu = { scope.launch { drawerState.open() } }
            )
            Screen.SETTINGS -> SettingsScreen(
                themeMode = themeMode,
                onThemeChange = onThemeChange,
                mode = mode,
                onModeSelect = ::selectMode,
                connection = connection,
                checking = checking,
                pairing = pairing,
                onSavePairing = { code ->
                    scope.launch {
                        val saved = withContext(Dispatchers.IO) { pairingStore.save(code) }
                        if (saved) pairing = code
                        refreshStatus(code)
                    }
                },
                onRefresh = { refreshStatus() },
                onClearHistory = {
                    conversations.clear()
                    if (!responding) show(null)
                    scope.launch(writer) { store.save(emptyList()) }
                },
                historyCount = conversations.size,
                appInfo = appInfo,
                embeddedSettings = {
                    EmbeddedSettings(
                        status = connection.embedded, busy = modelBusy,
                        message = modelMessage, canChange = !responding && !modelBusy,
                        onEnable = { enabled ->
                            if (!modelBusy && !responding) {
                                embedded.enabled = enabled
                                updateEmbedded()
                                if (!enabled) {
                                    modelBusy = true
                                    scope.launch {
                                        modelMessage = withContext(Dispatchers.IO) { embedded.unload() } ?: "Đã chuyển sang Termux."
                                        modelBusy = false
                                        updateEmbedded()
                                    }
                                }
                            }
                        },
                        onImport = { slot, uri ->
                            if (!modelBusy && !responding) {
                                modelBusy = true
                                modelMessage = "Đang sao chép GGUF vào ứng dụng…"
                                scope.launch {
                                    val error = withContext(Dispatchers.IO) { embedded.importModel(slot, uri) }
                                    modelMessage = error ?: "Đã nhập GGUF. Chọn chạy trực tiếp, rồi thử chat."
                                    modelBusy = false
                                    updateEmbedded()
                                }
                            }
                        },
                        onUnload = {
                            modelBusy = true
                            scope.launch {
                                modelMessage = withContext(Dispatchers.IO) { embedded.unload() } ?: "Đã giải phóng mô hình; tệp GGUF vẫn còn."
                                modelBusy = false
                                updateEmbedded()
                            }
                        }
                    )
                },
                updateSettings = {
                    if (BuildConfig.UPDATE_TAG.isNotEmpty()) UpdateSettings(
                        installed = installedLabel, state = updateState, branch = updateBranch,
                        onMainBranch = { followBranch(AppUpdate.MAIN_BRANCH); checkUpdate() },
                        onCheck = ::checkUpdate, onDownload = ::downloadUpdate,
                        onCancel = { updateCancel.set(true) }, onInstall = ::installUpdate
                    )
                },
                onPermissions = { screen = Screen.PERMISSIONS },
                onBack = { screen = Screen.CHAT }
            )
            Screen.PERMISSIONS -> PermissionsScreen(
                settings = permissions,
                onChange = { permissions = it; permissionStore.save(it) },
                onBack = { screen = Screen.SETTINGS }
            )
        }
        }
        if (!keyboardOpen) BottomBar(
            selected = when (screen) {
                Screen.CHAT -> Tab.CHAT; Screen.TERMINAL -> Tab.TERMINAL; Screen.CODE -> Tab.CODE
                Screen.MEMORY -> null; Screen.SETTINGS, Screen.PERMISSIONS -> Tab.SETTINGS
            },
            onSelect = { tab ->
                screen = when (tab) {
                    Tab.CHAT -> Screen.CHAT; Tab.TERMINAL -> Screen.TERMINAL; Tab.CODE -> Screen.CODE
                    Tab.SETTINGS -> Screen.SETTINGS
                }
            }
        )
        }
    }

    consentMode?.let { pending ->
        ConsentDialog(onConfirm = { mode = pending; consentMode = null }, onDismiss = { consentMode = null })
    }
    if (askInternet) MonoDialog(
        "Cho phép truy cập Internet?",
        if (permissions.paused) "Mọi quyền đang tạm dừng. Vào Cài đặt → Quyền của AI để tiếp tục."
        else "AI sẽ gửi câu hỏi của bạn tới Wikipedia để tra cứu (miễn phí). Có thể tắt trong Cài đặt → Quyền của AI.",
        if (permissions.paused) "Đóng" else "Cho phép",
        onConfirm = {
            askInternet = false
            if (!permissions.paused) {
                permissions = permissions.copy(granted = permissions.granted + AiPermission.INTERNET)
                permissionStore.save(permissions); webOn = true
            }
        },
        onDismiss = { askInternet = false }
    )
    if (askTerminal) MonoDialog(
        "Cho AI dùng Terminal?",
        if (permissions.paused) "Mọi quyền đang tạm dừng. Vào Cài đặt → Quyền của AI để tiếp tục."
        else "AI sẽ tự đề xuất và chạy lệnh trong Termux (cổng ai-on --allow-run). Mặc định hỏi bạn trước mỗi lệnh.",
        if (permissions.paused) "Đóng" else "Cho phép",
        onConfirm = {
            askTerminal = false
            if (!permissions.paused) {
                permissions = permissions.copy(granted = permissions.granted + AiPermission.RUN_TERMUX)
                permissionStore.save(permissions); agentOn = true; webOn = false; projectOn = false
            }
        },
        onDismiss = { askTerminal = false }
    )
    if (askWrite) MonoDialog(
        "Cho phép AI ghi và sửa mã?",
        if (permissions.paused) "Mọi quyền đang tạm dừng. Vào Cài đặt → Quyền của AI để tiếp tục."
        else "Cho phép lưu tệp trong Termux (sửa tay hoặc thay đổi AI đề xuất sau khi bạn xem). Bản cũ luôn được sao lưu trong ~/.a03/backups.",
        if (permissions.paused) "Đóng" else "Cho phép",
        onConfirm = {
            askWrite = false
            if (!permissions.paused) {
                permissions = permissions.copy(granted = permissions.granted + AiPermission.WRITE_CODE)
                permissionStore.save(permissions)
            }
        },
        onDismiss = { askWrite = false }
    )
    if (askProject) MonoDialog(
        "Cho AI tự đọc & sửa dự án?",
        if (permissions.paused) "Mọi quyền đang tạm dừng. Vào Cài đặt → Quyền của AI để tiếp tục."
        else if (pendingNewProject != null) "AI tạo thư mục dự án mới trong Termux (~), viết tệp và chạy kiểm thử (cổng ai-on --allow-run). " +
            "Bạn xem từng tệp trước khi ghi (hoặc bấm Ghi tất cả)."
        else "AI tự xem thư mục, đọc và tìm trong tệp của thư mục đang mở ở Kho mã → Trên máy (cổng ai-on --allow-run). " +
            "Khi AI muốn sửa hoặc tạo tệp, bạn xem thay đổi trước; bản cũ luôn được sao lưu.",
        if (permissions.paused) "Đóng" else "Cho phép",
        onConfirm = {
            askProject = false
            val request = pendingNewProject
            pendingNewProject = null
            if (!permissions.paused) {
                permissions = permissions.copy(granted = permissions.granted + AiPermission.READ_FILES)
                permissionStore.save(permissions); projectOn = true; agentOn = false; webOn = false
                if (request != null) startNewProject(request)
            }
        },
        onDismiss = { askProject = false; pendingNewProject = null }
    )
    pendingEdit?.let { e ->
        EditConfirmDialog(e, onConfirm = { e.answer.complete(true) }, onDismiss = { e.answer.complete(false) },
            onConfirmAll = { acceptAllEdits = true; e.answer.complete(true) })
    }
    pendingChanges?.takeIf { sendChangesDialog }?.let { pc ->
        val changes = pc.workspace.changes()
        SendDialog(
            path = "${changes.size} tệp · ${pc.workspace.repo}", base = pc.workspace.branch, hasToken = githubToken.isNotEmpty(),
            defaultMessage = ("AI: " + pc.task).take(120), onDismiss = { sendChangesDialog = false },
            initialBranch = GitHubClient.defaultAiBranch(kind = "chat"), newBranchOnly = true,
            protected = changes.any { GitHubClient.isProtectedPath(it.path) }
        ) { target, message -> sendChangesDialog = false; sendChanges(target, message) }
    }
    pendingRun?.let { (command, answer) ->
        val notes = buildString {
            append("$ ").append(command.take(600))
            if (TerminalAgent.isDestructive(command)) append("\n\nLệnh này có thể XÓA hoặc GHI ĐÈ tệp.")
            if (TerminalAgent.installs(command)) append("\n\nLệnh này cài hoặc gỡ phần mềm.")
            append("\n\nTắt hỏi: Cài đặt → Quyền của AI → bỏ chọn \"AI tự chạy lệnh Terminal\".")
        }
        MonoDialog(
            "AI muốn chạy lệnh", notes, "Chạy", destructive = TerminalAgent.isDestructive(command),
            onConfirm = { answer.complete(true) }, onDismiss = { answer.complete(false) }, dismiss = "Bỏ qua"
        )
    }
    if (teaching) {
        TeachDialog(engine, lastQuestion, onDismiss = { teaching = false }, onSaved = { teaching = false })
    }
}

