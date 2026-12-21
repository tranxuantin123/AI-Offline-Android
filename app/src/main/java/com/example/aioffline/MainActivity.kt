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

internal enum class Screen { CHAT, CODE, TERMINAL, MEMORY, SETTINGS, PERMISSIONS, STUDIO }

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
        CrashLog.install(filesDir)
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
    val autoAvailable = BuildConfig.BUILD_TYPE == "uiTest"
    var autoOn by remember { mutableStateOf(autoAvailable && prefs.autoOn && permissions.allows(AiPermission.INTERNET) && mode == AssistantMode.OFFLINE) }
    var askAuto by remember { mutableStateOf(false) }
    var showTasks by remember { mutableStateOf(false) }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var lookupStarted by remember { mutableLongStateOf(0L) }
    var webOn by rememberSaveable { mutableStateOf(prefs.webOn) }
    var askInternet by remember { mutableStateOf(false) }
    var agentOn by rememberSaveable { mutableStateOf(prefs.agentOn) }
    var askTerminal by remember { mutableStateOf(false) }
    var askAll by remember { mutableStateOf(false) }
    var askWrite by remember { mutableStateOf(false) }
    // "AI tự đọc & sửa dự án": the AI works in the folder open in Kho mã → Trên máy.
    var projectOn by rememberSaveable { mutableStateOf(prefs.projectOn) }
    var askProject by remember { mutableStateOf(false) }
    /** A new-project request waiting for the "Cho AI tự đọc & sửa dự án?" answer. */
    var pendingNewProject by remember { mutableStateOf<String?>(null) }
    /** "Ghi tất cả" in the edit dialog: the rest of this project run writes without asking again. */
    var acceptAllEdits by remember { mutableStateOf(false) }
    /** Files the AI created in the current project run: changing them again is not overwriting the user's files. */
    val createdThisRun = remember { mutableSetOf<String>() }
    /** A05.30 Xưởng game: the game the next messages change, and the game open in "Chơi thử". */
    var activeGame by rememberSaveable { mutableStateOf<String?>(null) }
    /** A05.40: a chat opened while the AI works in another one (the busy chat keeps `messages` and `currentId`). */
    var view by remember { mutableStateOf<ChatView?>(null) }
    /** Messages written in other chats while the AI was busy; answered one by one when it is free. */
    val waiting = remember { mutableStateListOf<WaitingMessage>() }
    var playing by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingEdit by remember { mutableStateOf<PendingEdit?>(null) }
    // A command the AI wants to run, waiting for the user's answer in a dialog.
    var pendingRun by remember { mutableStateOf<Pair<String, CompletableDeferred<Boolean>>?>(null) }
    var approveRepeat by remember { mutableStateOf<(() -> Unit)?>(null) }
    var testInProgress by remember { mutableStateOf(false) }
    val repoState = remember { RepoBrowserState() }
    val localState = remember { LocalBrowserState() }
    // A05.20: the AI's GitHub edits waiting for one review in the chat ("Gửi lên GitHub" / "Bỏ").
    var pendingChanges by remember { mutableStateOf<PendingChanges?>(null) }
    var sendChangesDialog by remember { mutableStateOf(false) }
    /** "AI đọc & sửa" works on GitHub when Kho mã shows an open GitHub repository, else on the phone (Termux). */
    fun onGitHub() = !repoState.onDevice && repoState.repo != null && repoState.ref != null && permissions.allows(AiPermission.GITHUB)
    fun projectAllowed() = if (onGitHub()) permissions.allows(AiPermission.GITHUB) else permissions.allows(AiPermission.READ_FILES)
    /** A05.33 "Bật tất cả": tự hành only runs Offline (no GPT cost), so in GPT modes "all" means the other three. */
    fun autoPossible() = autoAvailable && mode == AssistantMode.OFFLINE
    fun allToolsOn() = webOn && permissions.allows(AiPermission.INTERNET) && agentOn && permissions.allows(AiPermission.RUN_TERMUX) &&
        projectOn && projectAllowed() && (autoOn || !autoPossible())
    fun allToolsOff() { autoOn = false; webOn = false; agentOn = false; projectOn = false; prefs.toolsAuto = false }
    /** Turns every allowed tool on; false when a permission is still missing (then "Bật tất cả" asks once). */
    fun toolsOnIfAllowed(): Boolean {
        if (permissions.paused || !permissions.allows(AiPermission.INTERNET) || !permissions.allows(AiPermission.RUN_TERMUX) ||
            !permissions.allows(AiPermission.READ_FILES)) return false
        webOn = true; agentOn = true; projectOn = projectAllowed()
        if (autoPossible()) autoOn = true
        return true
    }
    var githubToken by remember { mutableStateOf("") }
    val terminal = remember { TerminalState() }
    // Context (GitHub file, terminal result) the next message asks about; used once, then cleared.
    var attachment by remember { mutableStateOf<ChatAttachment?>(null) }
    LaunchedEffect(mode, webOn, agentOn, projectOn, currentId, autoOn) {
        prefs.autoOn = autoOn
        prefs.mode = mode; prefs.webOn = webOn; prefs.agentOn = agentOn; prefs.projectOn = projectOn; prefs.lastChat = currentId
    }
    // Each answer has a turn number: "Dừng" moves to the next turn, so a late partial text from the old one is ignored.
    val turn = remember { AtomicInteger(0) }
    /** A05.40: afterTurn (defined below, after send) is called from the end of every turn. */
    val afterTurnRef = remember { arrayOfNulls<() -> Unit>(1) }
    val running = remember { arrayOfNulls<Job>(1) }
    var startedAt by remember { mutableLongStateOf(0L) }
    // A05.54: what the AI writes, kept on disk while it works (put back in the chat if the app is closed meanwhile).
    val journalContext = LocalContext.current.applicationContext
    val journal = remember { TurnJournal(journalContext.filesDir, freeMb = { DeviceBudget.freeMb(journalContext) }) }
    // A05.54: the AI's text so far reaches the screen on the main thread (the model's thread wrote the state itself: the
    // Compose state race seen in LearnChatUiTest, "Reading a state that was created after the snapshot was taken", a
    // suspect for the phone closing the app while Gemma wrote a game). Posts are in order, so the last text shows before
    // the turn clears it; only the newest text waits.
    val liveNext = remember { java.util.concurrent.atomic.AtomicReference<String?>(null) }
    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    fun partial(): (String) -> Unit {
        val t = turn.get()
        return { s ->
            if (turn.get() == t) {
                journal.progress(s)
                if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) liveText.value = s
                else if (liveNext.getAndSet(s) == null) mainHandler.post { liveNext.getAndSet(null)?.let { if (turn.get() == t) liveText.value = it } }
            }
        }
    }
    fun took(): String = if (startedAt > 0) " • " + elapsedLabel(System.currentTimeMillis() - startedAt) else ""
    val appContext = LocalContext.current.applicationContext
    val games = remember { GameStore(java.io.File(appContext.filesDir, "games")) }
    // A05.41 Xưởng đồ họa: pictures the games draw as SPRITES.<name>, kept in the app (the starters are put there once).
    val spriteStore = remember { SpriteStore(java.io.File(appContext.filesDir, "sprites")) }
    var art by remember { mutableStateOf<List<Sprite>>(emptyList()) }
    /** A05.42: the picture "Sửa trong Xưởng" asked for, opened by the Xưởng once it is on screen. */
    var studioOpen by remember { mutableStateOf<String?>(null) }
    /** A05.44: the Xưởng's "AI vẽ" and the picture being edited live here, so leaving the Xưởng does not stop or lose them. */
    val studio = remember { com.example.aioffline.ui.StudioState() }
    var gameList by remember { mutableStateOf<List<String>>(emptyList()) }
    fun reloadArt() { scope.launch { art = withContext(Dispatchers.IO) { runCatching { spriteStore.seed(); spriteStore.list() }.getOrDefault(emptyList()) } } }
    LaunchedEffect(Unit) { reloadArt() }
    /** A05.46 "AI tự học": the Sổ kinh nghiệm (the game check's findings, the user's reminders and rules, notes from the web). */
    val lessons = remember { LessonBook(java.io.File(appContext.filesDir, "lessons.json")) }
    var lessonList by remember { mutableStateOf<List<Lesson>>(emptyList()) }
    fun reloadLessons() { scope.launch { lessonList = withContext(Dispatchers.IO) { runCatching { lessons.all() }.getOrDefault(emptyList()) } } }
    LaunchedEffect(Unit) { reloadLessons() }
    /** Keeps a lesson (off the main thread); null when there was nothing to keep. */
    suspend fun learn(kind: LessonKind, from: LessonFrom, text: String, topic: String = "", title: String = "", url: String = ""): Lesson? =
        withContext(Dispatchers.IO) { runCatching { lessons.add(kind, from, text, topic, title, url) }.getOrNull() }.also { if (it != null) reloadLessons() }
    /** The lessons that fit this work, for its prompt (empty when none). */
    suspend fun lessonsFor(kind: LessonKind, about: String, budget: Int): String =
        withContext(Dispatchers.IO) { runCatching { lessons.prompt(setOf(kind), about, budget) }.getOrDefault("") }.also { if (it.isNotEmpty()) reloadLessons() }
    val speaker = remember { Speaker(appContext) }
    val notebook = remember { ProjectNotebook(appContext) }
    val night = remember { NightQueue(appContext) }
    fun autoEnabled() = autoOn && permissions.allows(AiPermission.INTERNET) && mode == AssistantMode.OFFLINE
    fun networkWindow(since: Long = 0L) = NetworkWindow(
        connected = { AutoTaskService.connected(appContext) },
        allowed = { autoEnabled() },
        status = partial(),
        remainingMs = if (since == 0L) 120_000L else 120_000L - (System.currentTimeMillis() - since)
    )
    val community = remember { CommunityResearch() }
    /** Why the last [communityReport] looked nothing up (empty: it did, or no reason is known). */
    val communityProblem = remember { java.util.concurrent.atomic.AtomicReference("") }
    /** The report last shown for each topic: a lookup from the cache is not shown again on every game change. */
    val communityShown = remember { HashMap<CodeTopic, CodeReport>() }

    /**
     * The GitHub report for [request], or null when none was looked up ([communityProblem] then says why, when it is known).
     * An explicit lookup never enters an edit/terminal turn. Automatic advice uses the existing opt-in.
     */
    suspend fun communityReport(request: String, explicit: Boolean = false, fallback: String = ""): CodeReport? {
        communityProblem.set("")
        fun allowed() = permissions.allows(AiPermission.GITHUB) && permissions.allows(AiPermission.INTERNET) &&
            (explicit || autoEnabled())
        fun say(text: String) { messages += ChatMessage(nextMessageId++, text, false, COMMUNITY_SOURCE) }
        val selected = CodeTopic.detect(request)
        val topic = selected?.takeUnless { it == CodeTopic.CANVAS } ?: CodeTopic.detect(fallback) ?: selected
        val problem = when {
            CodeTopic.localOnly(request) -> "Đã giữ yêu cầu trên máy, không tra GitHub."
            !allowed() -> "Để tra kho công khai, bật Internet và GitHub trong Cài đặt → Quyền của AI."
            topic == null -> "Thử “Tìm kho GitHub game rắn săn mồi”, hoặc chọn chủ đề Android Compose, Python, Pygame, game web."
            !AutoTaskService.connected(appContext) -> "Chưa có mạng để tra GitHub."
            else -> null
        }
        if (problem != null || topic == null) {
            if (explicit && problem != null) say(problem)
            communityProblem.set(problem.orEmpty())
            return null
        }
        val update = partial()
        update("Đang tìm và phân tích mã công khai trên GitHub · " + topic.label)
        val report = try { community.lookup(topic, ::allowed) } finally { update("") }
        if (report == null || !allowed()) {
            if (explicit) say("Đã dừng tra cứu vì quyền đã tắt.")
            communityProblem.set("đã dừng vì quyền đã tắt")
            return null
        }
        // Asked for: always shown. Looked up by itself while working: shown once per new result, and not when nothing was read.
        if (explicit || (communityShown[topic] !== report && report.samples.isNotEmpty())) say(report.describe())
        communityShown[topic] = report
        return report
    }

    suspend fun communityHint(request: String, explicit: Boolean = false, fallback: String = ""): String =
        communityReport(request, explicit, fallback)?.hint.orEmpty()

    suspend fun reference(forTask: String, network: NetworkWindow?): String {
        if (network == null || CodeTopic.localOnly(forTask)) return ""
        val request = AutoPlan.plan(forTask, project = true) ?: return ""
        val research = network.lookup(request)
        liveText.value = ""
        val note = if (research.results.isEmpty()) "Chưa lấy được tài liệu. Tiếp tục bằng Qwen trên máy."
            else research.hint.ifBlank { "Đã mở tài liệu, chưa đối chiếu được API." } + WebLookup.sources(research.results)
        messages += ChatMessage(nextMessageId++, note, false, "AI tự hành")
        return research.hint
    }
    fun withReference(prompt: String, hint: String, advice: String): String {
        val base = if (hint.isEmpty()) prompt else ("Tham khảo: $hint\n" + prompt).take(2000)
        return if (advice.isBlank() || base.length + advice.length + 12 > 2000) base else "Gợi ý: $advice\n" + base
    }
    val activeService = remember { arrayOfNulls<String>(1) }
    DisposableEffect(Unit) {
        onDispose {
            if (responding) embedded.stop()
            AutoTaskService.finish(appContext, activeService[0])
            speaker.shutdown()
        }
    }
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
        if (responding) return
        if (m != AssistantMode.OFFLINE && !permissions.mustConfirm(ConfirmAction.PAID_API)) autoOn = false
        // GPT modes may cost money: ask unless the user turned off "Dùng API tính phí" confirmation.
        if (m == AssistantMode.OFFLINE || !permissions.mustConfirm(ConfirmAction.PAID_API)) mode = m
        else if (m != mode) consentMode = m
        if (m == AssistantMode.OFFLINE && prefs.toolsAuto && autoAvailable && permissions.allows(AiPermission.INTERNET) && !permissions.paused) autoOn = true
    }

    /** The game made or changed in one of the last [n] messages (its "Xưởng game · slug" reply), if it is still in the app. */
    fun recentGame(n: Int): String? = messages.takeLast(n).lastOrNull { it.source.startsWith(com.example.aioffline.ui.GAME_SOURCE) }
        ?.source?.removePrefix(com.example.aioffline.ui.GAME_SOURCE)?.substringBefore(' ')?.takeIf { it in games.list() }

    fun show(conversation: Conversation?) {
        speaker.stop()
        messages.clear()
        conversation?.messages?.forEach { messages += ChatMessage(nextMessageId++, it.text, it.fromUser, it.source) }
        currentId = conversation?.id
        // A05.38: back in a chat that just made a game (e.g. after an app update), messages still change that game.
        activeGame = recentGame(2)
        projectCheckpoint = conversation?.project
        lookupStarted = 0L
    }

    fun saveChat(id: String, list: List<ChatMessage>, project: ProjectCheckpoint?, lookup: Long) {
        val existing = conversations.firstOrNull { it.id == id }
        val updated = Conversation(
            id = id,
            title = existing?.title ?: ConversationStore.titleFrom((list.firstOrNull { it.fromUser } ?: list.first()).text),
            updatedAt = System.currentTimeMillis(),
            messages = list.map { StoredMessage(it.text, it.fromUser, it.source) },
            project = project,
            lookupStarted = lookup
        )
        conversations.removeAll { it.id == id }
        conversations.add(0, updated)
        val snapshot = conversations.toList()
        scope.launch(writer) { store.save(snapshot) }
    }

    fun persist() {
        if (messages.isEmpty()) return
        val id = currentId ?: UUID.randomUUID().toString().also { currentId = it }
        saveChat(id, messages, projectCheckpoint, lookupStarted)
    }

    /** A05.40 (Tín: "đang chạy ko chạy thêm cửa sổ khác được"): another chat opens while the AI works; the work goes on. */
    fun openChat(c: Conversation?) {
        if (!responding) { view = null; show(c); return }
        if (c != null && c.id == currentId) { view = null; return }
        val list = mutableStateListOf<ChatMessage>()
        c?.messages?.forEach { list += ChatMessage(nextMessageId++, it.text, it.fromUser, it.source) }
        view = ChatView(c?.id, list, c?.project)
    }

    /** A message written in another chat while the AI is busy: shown there now, answered when the AI is free. */
    fun waitFor(v: ChatView, question: String) {
        val att = attachment?.takeIf { it.needs == null || permissions.allows(it.needs) }
        attachment = null
        val id = v.id ?: UUID.randomUUID().toString().also { v.id = it }
        val text = if (att != null) "${att.label}\n$question" else question
        val (list, joined) = ChatQueue.add(waiting, id, question, att)
        waiting.clear(); waiting.addAll(list)
        val last = v.messages.lastIndex
        if (joined && last >= 0 && v.messages[last].fromUser) v.messages[last] = v.messages[last].copy(text = v.messages[last].text + "\n" + text)
        else v.messages += ChatMessage(nextMessageId++, text, true)
        saveChat(id, v.messages, v.project, 0L)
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

    suspend fun confirmRun(command: String, repeatGrant: (() -> Unit)? = null): Boolean {
        val answer = CompletableDeferred<Boolean>()
        approveRepeat = repeatGrant
        pendingRun = command to answer
        return try { answer.await() } finally {
            if (pendingRun?.second === answer) { pendingRun = null; approveRepeat = null }
        }
    }

    /** Shows the diff of a write the AI wants; true when the user accepts (which also grants "Ghi và sửa mã" if missing). */
    suspend fun confirmEdit(path: String, diff: List<CodeEdit.DiffLine>, isNew: Boolean): Boolean {
        val grants = !permissions.allows(AiPermission.WRITE_CODE)
        if (permissions.paused) return false
        val confirmOverwrite = !isNew && path !in createdThisRun && (autoOn || permissions.mustConfirm(ConfirmAction.DELETE_OVERWRITE))
        if (!grants && !confirmOverwrite && (acceptAllEdits || !permissions.mustConfirm(ConfirmAction.AI_EDIT_FILE))) {
            if (isNew) createdThisRun += path
            return true
        }
        val answer = CompletableDeferred<Boolean>()
        pendingEdit = PendingEdit(path, diff, isNew, grants, answer)
        val ok = try { answer.await() } finally { if (pendingEdit?.answer === answer) pendingEdit = null }
        if (permissions.paused || (!grants && !permissions.allows(AiPermission.WRITE_CODE))) return false
        if (ok && grants) {
            permissions = permissions.copy(granted = permissions.granted + AiPermission.WRITE_CODE)
            permissionStore.save(permissions)
        }
        if (ok && isNew) createdThisRun += path
        return ok
    }

    /** The AI reads (LIST/READ/FIND, no confirmation) and edits (EDIT/CREATE, diff + backup) files in one project folder. */
    suspend fun runProject(question: String, selectedMode: AssistantMode, explore: Boolean = false, startAt: String? = null) {
        acceptAllEdits = false
        createdThisRun.clear()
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
        val automatic = autoEnabled()
        val hint = reference(task, if (automatic) networkWindow() else null)
        val advice = if (automatic && resume == null) communityHint(task) else ""
        val client = GatewayClient(pairing)
        var approvedTest: Pair<String, String>? = null
        suspend fun allowTest(command: String, root: String): Boolean {
            val target = command to root
            if (automatic && approvedTest == target) return true
            val grant: (() -> Unit)? = if (automatic) ({ approvedTest = target }) else null
            return confirmRun("$command\n# Thư mục: $root\n# Kiểm thử chạy mã của dự án, chỉ đồng ý nếu tin cậy.", grant)
        }
        val runner = ProjectRunner(
            LocalFiles(pairing),
            ask = { prompt ->
                liveText.value = ""
                withContext(Dispatchers.IO) {
                    runCatching { HybridAssistant(engine, models(client, coding = true)).reply(question, emptyList(), selectedMode, partial(), withReference(prompt, hint, advice)) }
                        .getOrElse { AssistantReply("Mình gặp lỗi kết nối. Hãy thử lại.", "Cục bộ") }
                }
            },
            confirm = { path, diff, isNew -> confirmEdit(path, diff, isNew) },
            say = { text, source -> liveText.value = ""; messages += ChatMessage(nextMessageId++, text, false, source); persist() },
            canRead = { permissions.allows(AiPermission.READ_FILES) },
            runTest = { command, root ->
                if (!permissions.allows(AiPermission.RUN_TERMUX)) RunResult(error = "Bật quyền Chạy lệnh Termux để kiểm thử.")
                else if (!allowTest(command, root)) null
                else if (!permissions.allows(AiPermission.RUN_TERMUX)) RunResult(error = "Quyền chạy lệnh đã tắt.")
                else {
                    testInProgress = true
                    try { withContext(Dispatchers.IO) { client.run(command, root, 120) } }
                    finally { testInProgress = false }
                }
            },
            autoVerify = automatic,
            requireNewFolder = automatic && startAt != null,
            observe = { path, entries -> if (automatic) notebook.observe(ProjectNotebook.local(path), entries) else "" },
            onCheckpoint = { saved -> projectCheckpoint = saved; persist() }
        )
        val final = try { runner.run(task, start, resume, explore && resume == null) } finally { acceptAllEdits = false; createdThisRun.clear() } ?: return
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
    suspend fun runGitHubProject(question: String, selectedMode: AssistantMode, explore: Boolean, expectedCommit: String? = null) {
        val repo = repoState.repo ?: return
        val branch = repoState.ref ?: return
        if (pendingChanges != null) {
            messages += ChatMessage(nextMessageId++, "Hãy duyệt hoặc bỏ thay đổi GitHub đang chờ trước khi giao việc mới.", false, "GitHub")
            return
        }
        val network = if (autoEnabled()) networkWindow() else null
        val hint = if (expectedCommit == null) reference(question, network) else ""
        val advice = if (network != null && expectedCommit == null) communityHint(question) else ""
        val workspace = GitHubWorkspace(GitHubClient(githubToken), repo, branch, pinFiles = expectedCommit != null)
        val client = GatewayClient(pairing)
        pendingChanges = null
        val runner = GitHubProjectRunner(
            workspace,
            ask = { prompt ->
                liveText.value = ""
                withContext(Dispatchers.IO) {
                    runCatching { HybridAssistant(engine, models(client, coding = true)).reply(question, emptyList(), selectedMode, partial(), withReference(prompt, hint, advice)) }
                        .getOrElse { AssistantReply("Mình gặp lỗi kết nối. Hãy thử lại.", "Cục bộ") }
                }
            },
            say = { text, source -> liveText.value = ""; messages += ChatMessage(nextMessageId++, text, false, source); persist() },
            network = network,
            expectedCommit = expectedCommit,
            observe = { entries -> if (network != null) notebook.observe(ProjectNotebook.remote(repo, branch), entries) else "" },
            canRead = { permissions.allows(AiPermission.GITHUB) && (expectedCommit == null || autoEnabled()) }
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
        if (!permissions.allows(AiPermission.GITHUB) || !GitHubClient.isAiBranch(target)) return
        val changes = pc.workspace.changes()
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { GitHubClient(githubToken).commitChanges(pc.workspace.repo, pc.workspace.branch, target, changes, message, pc.workspace.pinnedCommit) }
            }
            result.onSuccess { commit ->
                pendingChanges = null
                val follow = AppUpdate.shouldFollow(pc.workspace.repo, changes.map { it.path })
                if (follow) followBranch(target)
                val watch = if (follow && autoEnabled()) {
                    val error = night.add(NightTask(NightKind.CI, System.currentTimeMillis() + 120_000,
                        repo = pc.workspace.repo, branch = target, sha = commit, charging = false, unmetered = false))
                    if (error == null) "Đã hẹn kiểm tra đúng phiên bản trong Nhiệm vụ → Hẹn giờ.\n" else "$error\n"
                } else ""
                if (target !in repoState.branches) repoState.branches = repoState.branches + target
                messages += ChatMessage(nextMessageId++,
                    "Đã gửi commit `${commit.take(7)}` (${changes.size} tệp) lên nhánh `$target`.\n" +
                        watch + (if (follow) "Đang chờ GitHub dựng APK. Khi thành công, vào **Cài đặt → Cập nhật ứng dụng**.\n"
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

    /** "Dừng": keep what was written so far, free the AI (in-app model stops at the next token). */
    fun stopReply(reason: String = "Đã dừng.") {
        if (!responding) return
        turn.incrementAndGet()
        embedded.stop()
        running[0]?.cancel(); running[0] = null
        AutoTaskService.finish(appContext, activeService[0])
        activeService[0] = null
        if (agentOn || testInProgress) scope.launch(Dispatchers.IO) { GatewayClient(pairing).stopRun() }
        lookupStarted = 0L
        val text = liveText.value
        messages += ChatMessage(nextMessageId++, text.ifBlank { reason }, false, reason + took())
        responding = false
        liveText.value = ""
        updateEmbedded()
        persist()
        afterTurnRef[0]?.invoke()
    }

    fun runTurn(block: suspend () -> Unit) {
        liveText.value = ""
        responding = true
        startedAt = System.currentTimeMillis()
        val number = turn.incrementAndGet()
        journal.begin(number, messages.lastOrNull { it.fromUser }?.text.orEmpty(), currentId)
        val automatic = autoEnabled()
        val service = if (automatic) AutoTaskService.start(appContext) { if (number == turn.get()) stopReply() } else null
        activeService[0] = service
        if (automatic && service == null) {
            messages += ChatMessage(nextMessageId++, "Không bật được chạy nền. Giữ ứng dụng mở trong lượt này.", false, "AI tự hành")
        }
        // A05.42: the AI works until done; it only stops itself when nothing new comes for 20 minutes (stuck), or after 3 hours.
        val deadline = if (automatic) scope.launch {
            val began = System.currentTimeMillis()
            var seen = -1L
            var changed = began
            while (turn.get() == number) {
                kotlinx.coroutines.delay(30_000L)
                if (turn.get() != number) break
                val now = System.currentTimeMillis()
                val progress = liveText.value.length * 100_003L + messages.size
                if (progress != seen) { seen = progress; changed = now }
                val reason = AutoTaskService.stopReason(now, began, changed)
                if (reason != null) { stopReply(reason); break }
            }
        } else null
        running[0] = scope.launch {
            try {
                block()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                messages += ChatMessage(nextMessageId++, "Nhiệm vụ bị gián đoạn. Kiểm tra kết quả đã lưu trước khi thử lại.", false, "Đã dừng")
            } finally {
                deadline?.cancel()
                journal.end(number)
                AutoTaskService.finish(appContext, service)
                if (turn.get() == number) {
                    activeService[0] = null
                    lookupStarted = 0L
                    responding = false
                    updateEmbedded()
                    liveText.value = ""
                    persist()
                    refreshStatus()
                    afterTurnRef[0]?.invoke()
                }
            }
        }
    }

    fun inspectBuild(repair: Boolean) {
        val repo = repoState.repo ?: return
        val branch = repoState.ref ?: return
        if (!autoEnabled() || !onGitHub() || responding) return
        val title = if (repair) "Kiểm tra và đề xuất sửa" else "Kiểm tra bản dựng"
        messages += ChatMessage(nextMessageId++, "$title · $repo @ $branch", true)
        persist()
        runTurn {
            fun allowed() = autoEnabled() && onGitHub() && repoState.repo == repo && repoState.ref == branch
            val report = try {
                withContext(Dispatchers.IO) { GitHubClient(githubToken).buildReport(repo, branch, allowed = ::allowed) }
            } catch (e: GhException) {
                messages += ChatMessage(nextMessageId++, e.message ?: "Chưa đọc được GitHub Actions.", false, "GitHub")
                return@runTurn
            }
            if (!allowed()) return@runTurn
            val link = if (report.url.isBlank()) "" else "\n[Xem trên GitHub](${report.url})"
            messages += ChatMessage(nextMessageId++, report.summary + link, false, "GitHub")
            val task = report.repair()
            if (repair && task != null) runGitHubProject(task, AssistantMode.OFFLINE, false, report.sha)
        }
    }

    /** One answer for the studio: in-app Qwen (no Termux), or GPT through the gateway only when the user chose a GPT mode. */
    suspend fun writeGame(prompt: String, tokens: Int = GameStudio.tokensFor(prompt)): AssistantReply? {
        val number = turn.get()
        return when {
            embedded.enabled && embedded.status().configured -> withContext(Dispatchers.IO) {
                val r = runCatching {
                    embedded.inferWhile(true, listOf(Turn("user", prompt)), partial(), { turn.get() == number }, tokens,
                        done = if (GameStudio.wholeFile(prompt)) GameStudio::wholeFileDone else null)
                }.getOrElse { ModelResult(error = "Mã game quá dài cho AI trong máy, hãy yêu cầu game nhỏ hơn.") }
                r.text?.let { AssistantReply(it, "AI trong ứng dụng") } ?: AssistantReply(r.error, "Cục bộ")
            }
            mode != AssistantMode.OFFLINE -> withContext(Dispatchers.IO) {
                val r = runCatching { GatewayClient(pairing).chat("gpt", listOf(Turn("user", prompt))) }
                    .getOrElse { ModelResult(error = "Không kết nối được GPT qua cổng Termux.") }
                r.text?.let { AssistantReply(it, "GPT trực tuyến") } ?: AssistantReply(r.error, "Cục bộ")
            }
            else -> null
        }
    }

    /**
     * A05.41 "AI vẽ" (in-app Qwen; GPT through the gateway only in a GPT mode). A05.43: [size] 100 asks for SVG shapes
     * (a 100×100 picture), 16 for the grid of colour characters. The error is kept only when there is no reply: ModelResult
     * always carries one ("Mô hình chưa sẵn sàng." by default), which showed even when the AI had drawn.
     */
    suspend fun drawSprite(draw: com.example.aioffline.ui.DrawJob, onPartial: (String) -> Unit): com.example.aioffline.ui.AiDrawing {
        val svg = draw.size > 16
        // A05.45: changing a template comes with its own prompt (the template's SVG in it).
        val prompt = draw.prompt ?: if (svg) Sprites.svgPrompt(draw.request, lessonsFor(LessonKind.DRAW, draw.request, 300)) else Sprites.drawPrompt(draw.request)
        val tokens = draw.tokens ?: if (svg) Sprites.svgTokens() else Sprites.drawTokens()
        val job = kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]
        fun answer(r: ModelResult) = com.example.aioffline.ui.AiDrawing(r.text, r.error.takeIf { r.text.isNullOrBlank() })
        val inApp = embedded.enabled && embedded.status().configured
        if (!inApp && mode == AssistantMode.OFFLINE)
            return com.example.aioffline.ui.AiDrawing(null, "AI vẽ cần Qwen chạy trong ứng dụng: Cài đặt → Qwen trong ứng dụng → nhập tệp GGUF → chọn Trực tiếp.")
        // A05.44: a drawing takes minutes; the app keeps working while it is in the background (a notification with Dừng).
        val service = if (activeService[0] == null) AutoTaskService.start(appContext) { job?.cancel() } else null
        try {
            return withContext(Dispatchers.IO) {
                if (inApp) {
                    // Some chance in each token (A05.44): "Vẽ lại" gives another picture, not the same one again.
                    answer(runCatching { embedded.inferWhile(true, listOf(Turn("user", prompt)), onPartial, { job?.isActive != false }, tokens, temperature = 0.7f) }
                        .getOrElse { ModelResult(error = "AI trong máy chưa vẽ được lúc này, thử lại.") })
                } else {
                    answer(runCatching { GatewayClient(pairing).chat("gpt", listOf(Turn("user", prompt))) }
                        .getOrElse { ModelResult(error = "Không kết nối được GPT qua cổng Termux.") })
                }
            }
        } finally { AutoTaskService.finish(appContext, service) }
    }

    /**
     * Write → run in the sandbox → send the real errors back → fix (at most twice) → save in the app.
     * A05.40: changes and fixes come back as line edits (only the lines that change), not the whole file again.
     * A05.50: returns what it made (null: no model, or no code came out; the chat says why).
     */
    suspend fun buildGame(request: String, slug: String, prompt: String, previous: String?): GameStudio.Outcome? {
        val reply = writeGame(prompt, if (previous == null) GameStudio.tokensFor(prompt) else GameStudio.editTokens(prompt))
        if (reply == null) {
            messages += ChatMessage(nextMessageId++, "Xưởng game cần Qwen chạy trong ứng dụng (không cần Termux): **Cài đặt → Qwen trong ứng dụng** → nhập tệp GGUF → chọn **Trực tiếp**. " +
                "Nên nhập Qwen3.5 9B (hoặc Qwen2.5-Coder 7B) ở ô **Lập trình** để code tốt hơn.", false, "Xưởng game")
            return null
        }
        var revision = GameStudio.revise(reply.text, previous)
        if (revision == null && previous != null && GameStudio.lineEdits(reply.text).isNotEmpty()) {
            // The line numbers did not fit the file: once, the whole file (slower, but any model manages it).
            liveText.value = ""
            messages += ChatMessage(nextMessageId++, "Chỗ sửa theo số dòng không khớp tệp, AI viết lại cả tệp…", false, "Xưởng game")
            persist()
            val again = GameStudio.improvePrompt(request, previous, if ("SPRITES" in previous) Sprites.promptNames(art) else "")
            revision = writeGame(again)?.let { GameStudio.revise(it.text, null) }
        }
        if (revision == null) {
            liveText.value = ""
            messages += ChatMessage(nextMessageId++, "AI chưa viết ra mã game (${reply.source}).\n\n${reply.text.take(300)}\n\n" +
                "Thử lại, yêu cầu game đơn giản hơn, hoặc nhập mô hình **Lập trình** (Qwen3.5 9B) ở Cài đặt.", false, "Xưởng game")
            return null
        }
        var html = revision.html
        var edits = revision.edits
        var errors: List<String> = emptyList()
        var firstErrors: List<String> = emptyList()
        var fixes = 0
        for (attempt in 0..GameStudio.MAX_FIXES) {
            // A05.41: the pictures the game names are put in for the run (the saved file stays short).
            errors = GameStudio.problems(html, art.map { it.name }.toSet()).ifEmpty { com.example.aioffline.ui.GameSandbox.check(appContext, Sprites.inject(html, art)) }
            if (attempt == 0) firstErrors = errors.filterNot { it.startsWith(com.example.aioffline.ui.GameSandbox.LOAD_FAILED) }
            // A05.53: a bracket missing or extra at the line of a SyntaxError is put right by the app (seconds, no AI round).
            val syntax = errors.firstOrNull(GameStudio::isSyntaxError)
            syntax?.let { GameStudio.syntaxRepairs(html, it) }.orEmpty().firstNotNullOfOrNull { candidate ->
                val found = GameStudio.problems(candidate, art.map { it.name }.toSet())
                    .ifEmpty { com.example.aioffline.ui.GameSandbox.check(appContext, Sprites.inject(candidate, art)) }
                (candidate to found).takeIf { found.count(GameStudio::isSyntaxError) < errors.count(GameStudio::isSyntaxError) }
            }?.let { (candidate, found) ->
                messages += ChatMessage(nextMessageId++, "Chạy thử thấy lỗi: $syntax\nApp đã tự sửa (một dấu ngoặc), không cần AI.", false, "Xưởng game")
                html = candidate; errors = found; edits++; fixes++
            }
            // The page not loading at all is the app's sandbox, not the AI's code: don't spend a fix round on it.
            if (errors.isEmpty() || attempt == GameStudio.MAX_FIXES ||
                errors.all { it.startsWith(com.example.aioffline.ui.GameSandbox.LOAD_FAILED) }) break
            liveText.value = ""
            messages += ChatMessage(nextMessageId++, "Chạy thử thấy lỗi: ${errors.first()}\nAI đang sửa (lần ${attempt + 1}/${GameStudio.MAX_FIXES})…", false, "Xưởng game")
            persist()
            val fix = GameStudio.fixPrompt(request, html, errors, if ("SPRITES" in html || errors.any { "SPRITES" in it }) Sprites.promptNames(art) else "")
            val fixed = writeGame(fix, GameStudio.editTokens(fix))?.let { GameStudio.revise(it.text, html) } ?: break
            html = fixed.html
            edits += fixed.edits
            fixes++
        }
        val code = html
        withContext(Dispatchers.IO) { games.save(slug, code) }
        activeGame = slug
        liveText.value = ""
        // A05.46: what the check found in the AI's own work is a lesson for its next games.
        val learnt = firstErrors.take(3).mapNotNull { learn(LessonKind.GAME, LessonFrom.CHECK, GameStudio.lesson(it)) }
        val check = (if (errors.isEmpty()) "chạy thử không thấy lỗi" else "còn lỗi: ${errors.first()}") +
            (if (learnt.isEmpty()) "" else " · AI ghi ${learnt.size} bài học vào Sổ kinh nghiệm")
        val how = if (previous != null && edits > 0) ", sửa $edits chỗ" else ""
        // A05.40: short replies (Tín: "bố cục tin nhắn chưa được tốt"); how to go on is said once, with the first version.
        val next = if (previous == null) "\nNhắn tiếp để sửa, ví dụ: *cho rắn chạy chậm hơn*. Chạm ✕ ở nhãn \"Sửa game\" để quay lại trò chuyện." else ""
        messages += ChatMessage(nextMessageId++, "${if (previous == null) "Đã tạo" else "Đã sửa"} game **$slug** · ${GameStudio.lines(code)} dòng$how · $check.$next",
            false, "Xưởng game · $slug" + took())
        return GameStudio.Outcome(slug, GameStudio.lines(code), errors, fixes, learnt.size)
    }

    /** A05.34: "Chơi thử" on any HTML code block in chat; kept as a game in the app so "AI sửa lỗi này" can fix it. */
    fun playHtml(html: String) {
        scope.launch {
            // The code of the game being edited (shown by "gửi lại code") plays as that game, not as a copy.
            val current = activeGame?.takeIf { withContext(Dispatchers.IO) { games.load(it) } == html }
            val slug = current ?: ("html-" + Integer.toHexString(html.hashCode()))
            if (current == null) runCatching { withContext(Dispatchers.IO) { games.save(slug, html) } }
            // A05.38: after playing, "thiếu nút di chuyển"… goes to the studio and changes this game.
            if (!responding) activeGame = slug
            playing = slug to html
        }
    }

    /**
     * A new game; [drawn] (A05.42): pictures just drawn for it, which it is told to use first. [research] (A05.50): the
     * message asked to study GitHub first: the lookup is shown whatever the AI tự hành setting, its techniques become lessons,
     * and a report ends the turn. [spec]: what to build when the request only names the kind of game.
     */
    suspend fun buildNewGame(request: String, drawn: List<Sprite> = emptyList(), research: String? = null, spec: String? = null) {
        // A05.40: "làm game khác" names no game: a kind not made yet, not the snake again.
        val (slug, planned) = GameStudio.plan(request, withContext(Dispatchers.IO) { games.list() })
        val what = spec ?: planned
        // A05.46: what the AI learnt from earlier games (its mistakes, the user's reminders and rules, notes from the web).
        val learnt = lessonsFor(LessonKind.GAME, "$request $what", 520)
        val found = communityReport(research ?: request, explicit = research != null, fallback = what)
        val advice = found?.hint.orEmpty()
        val used = learnt.lines().count { it.startsWith("- ") }
        messages += ChatMessage(nextMessageId++, "Xưởng game: AI viết game *${GameStudio.title(what)}* chạy ngay trong app (không cần Termux)" +
            (if (used > 0) ", dùng $used kinh nghiệm đã học" else "") + ". Có thể mất vài phút, mã hiện dần bên dưới.", false, "Xưởng game")
        // A05.42: the Xưởng's pictures that fit the game ("rắn săn mồi" → apple…) are named as the ones to use.
        val prefer = drawn + Sprites.relevant("$request $what", art).take(4)
        val made = buildGame(what, slug, GameStudio.createPrompt(what, Sprites.promptList(art, prefer), gameHints(learnt, advice)), null)
        if (research == null || made == null) return
        // Tín: "Lưu lại kinh nghiệm để sử dụng cho dự án sau": the techniques seen on GitHub are kept for later games
        // (our own words for them; nothing fetched goes into a prompt).
        val kept = found?.advised.orEmpty().count { e ->
            learn(LessonKind.GAME, LessonFrom.WEB, e.finding.name + ": " + e.finding.hint, "github:" + found!!.topic.name.lowercase(),
                "GitHub · " + found.topic.label, e.url) != null
        }
        val code = withContext(Dispatchers.IO) { runCatching { games.load(made.slug) }.getOrNull() }.orEmpty()
        messages += ChatMessage(nextMessageId++, GameStudio.researchReport(made, found, code, kept, communityProblem.get()), false, "Xưởng game · báo cáo" + took())
    }

    fun startGame(request: String) {
        persist()
        runTurn { buildNewGame(request) }
    }

    /** A05.42: the game pictures are for: the one being edited, one the message names, the one just made, the newest. */
    fun artTarget(question: String): String? {
        activeGame?.let { return it }
        val folded = ChatIntent.fold(question)
        val all = runCatching { games.list() }.getOrDefault(emptySet())
        return all.firstOrNull { it.contains('-') && it.replace('-', ' ') in folded }
            ?: recentGame(12) ?: runCatching { games.newest() }.getOrNull()
    }

    /**
     * A05.42: the AI draws [subject] in the chat (the picture fills in as it writes) and keeps it in the Xưởng.
     * A05.45: a subject the template library knows is drawn from it at once (the message says so); asking more than the
     * template has, the AI changes it; "AI tự vẽ …" ([aiOnly]) or anything else, the AI draws alone.
     */
    suspend fun drawInChat(subject: String, aiOnly: Boolean = false): Sprite? {
        val label = subject.take(60)
        val number = turn.get()
        val pick = if (aiOnly) null else MauVe.find(subject)
        suspend fun keep(sprite: Sprite, text: String): Sprite {
            withContext(Dispatchers.IO) { spriteStore.save(sprite) }
            art = listOf(sprite) + art.filter { it.name != sprite.name }
            messages += ChatMessage(nextMessageId++, "$text\n\n```sprite\n${Sprites.write(sprite).trimEnd()}\n```", false, "Xưởng đồ họa" + took())
            persist()
            return sprite
        }
        val taken = withContext(Dispatchers.IO) { runCatching { spriteStore.list().map { it.name }.toSet() }.getOrDefault(emptySet()) }
        val name = Sprites.nameFrom(subject, taken)
        if (pick != null && pick.extra.isEmpty()) {
            val made = withContext(Dispatchers.Default) { MauVe.sprite(pick, 0, name, label) }
            // The same picture already in the Xưởng ("quả táo" is the starter SPRITES.tao): that one, not a copy.
            val same = withContext(Dispatchers.IO) { runCatching { spriteStore.load(Sprites.nameFrom(subject)) }.getOrNull() }
                ?.takeIf { s -> s.size == made.size && s.frames.size == made.frames.size && s.frames.indices.all { s.frames[it].contentEquals(made.frames[it]) } }
            if (same != null) {
                art = listOf(same) + art.filter { it.name != same.name }
                messages += ChatMessage(nextMessageId++, "Xưởng đã có **$label** (vẽ từ mẫu): `SPRITES.${same.name}`.\n\n```sprite\n${Sprites.write(same).trimEnd()}\n```",
                    false, "Xưởng đồ họa" + took())
                persist()
                return same
            }
            return keep(made, "Đã vẽ **$label** từ mẫu có sẵn (${MauVe.label(pick)}), lưu vào Xưởng: `SPRITES.$name`. " +
                "Muốn AI tự vẽ thì nhắn: *AI tự vẽ $label*.")
        }
        // A05.43: a 100×100 picture written as SVG; the chat block shows each shape as it comes.
        val job = if (pick != null) com.example.aioffline.ui.DrawJob(subject, SvgArt.SIZE, MauVe.adaptPrompt(pick, subject, 0), MauVe.ADAPT_TOKENS)
            else com.example.aioffline.ui.DrawJob(subject, SvgArt.SIZE)
        val doing = if (pick != null) "AI đang sửa mẫu ${pick.mau.note} thành **$label**…" else "Đang vẽ **$label**…"
        val r = drawSprite(job) { raw ->
            val sofar = (SvgArt.source(raw) ?: Sprites.liveRows(raw)).replace("```", "")
            if (turn.get() == number) liveText.value = "$doing\n\n```sprite\n$sofar\n```"
        }
        if (turn.get() != number) return null
        liveText.value = ""
        if (pick != null) {
            val changed = withContext(Dispatchers.Default) { r.text?.let { MauVe.adapted(it, pick, 0, name, label) } }
            return if (changed != null) keep(changed, "AI sửa từ mẫu ${pick.mau.note} thành **$label**, lưu vào Xưởng: `SPRITES.$name`.")
            else keep(withContext(Dispatchers.Default) { MauVe.sprite(pick, 0, name, label) }, "AI chưa thêm được «${pick.extra}»" + (r.error?.let { " ($it)" } ?: "") +
                ", đã vẽ từ mẫu có sẵn (${MauVe.label(pick)}), lưu vào Xưởng: `SPRITES.$name`. Có thể sửa tay: tab **Xưởng**.")
        }
        val sprite = withContext(Dispatchers.Default) { r.text?.let { Sprites.fromReply(it, name, label) } }
        if (sprite == null) {
            messages += ChatMessage(nextMessageId++, (r.error ?: ("AI chưa vẽ ra ảnh. Thử lại hoặc tả đơn giản hơn." + Sprites.replyHint(r.text))) +
                "\n\nCũng có thể tự vẽ: tab **Xưởng** → **Vẽ mới**.", false, "Xưởng đồ họa")
            return null
        }
        return keep(sprite, "Đã vẽ **$label**, lưu vào Xưởng: `SPRITES.${sprite.name}`.")
    }

    /**
     * A05.42 (Tín: "chat tự động sử dụng xưởng"): "vẽ con mèo" draws in the chat; "vẽ nhân vật cho game" (or any drawing while a
     * game is being edited) also puts the picture in that game; "làm game …, vẽ máy bay" draws first, then makes the game with it.
     */
    fun drawFromChat(ask: DrawAsk.Draw, question: String) {
        // Only the rest of the message can ask for a new game ("táo" and "tạo" are the same without accents).
        val newGame = ask.rest.isNotBlank() && GameStudio.wantsNewGame(ask.rest, editing = activeGame != null, current = activeGame)
        val target = if (newGame || !(ask.forGame || activeGame != null)) null else artTarget(question)
        persist()
        runTurn {
            val sprite = drawInChat(ask.subject, ask.aiOnly) ?: return@runTurn
            val html = target?.let { withContext(Dispatchers.IO) { games.load(it) } }
            when {
                newGame -> buildNewGame(question, listOf(sprite))
                target != null && html != null -> {
                    activeGame = target
                    messages += ChatMessage(nextMessageId++, "Đưa ảnh vào game **$target**…", false, "Xưởng game")
                    persist()
                    val change = "Dùng ảnh SPRITES.${sprite.name} cho ${ask.subject.take(60)}, thay hình vẽ tay của nó"
                    val how = "Ảnh có sẵn trong app: ctx.imageSmoothingEnabled=false; ctx.drawImage(SPRITES.${sprite.name}, x, y, rộng, cao), vẽ to 32–64px. " +
                        Sprites.promptNames(art)
                    buildGame(change, target, GameStudio.editPrompt(change, html, how), html)
                }
                ask.forGame -> messages += ChatMessage(nextMessageId++, "Chưa có game để đưa ảnh vào. Nhắn **làm game …**: game mới tự dùng ảnh trong Xưởng.",
                    false, "Xưởng game")
            }
        }
    }

    /** A05.42 "làm đồ họa cho game", "game xấu quá": the game draws with the Xưởng's pictures (the ones that fit it first). */
    fun gameArt(question: String) {
        val target = artTarget(question)
        val html = target?.let { games.load(it) }
        if (target == null || html == null) {
            messages += ChatMessage(nextMessageId++, "Chưa có game nào để làm đồ họa. Nhắn **làm game …** (ví dụ: *làm game bắn thiên thạch*): " +
                "game mới tự dùng ảnh trong **Xưởng**.", false, "Xưởng game")
            persist()
            return
        }
        activeGame = target
        persist()
        val prefer = Sprites.relevant("$question ${target.replace('-', ' ')}", art)
        val change = question.trim().take(120) + " — vẽ bằng ảnh pixel trong app thay hình vẽ tay, giữ nguyên cách chơi"
        runTurn { buildGame(change, target, GameStudio.editPrompt(change, html, Sprites.promptList(art, prefer, limit = 10)), html) }
    }

    /** A05.42 "dùng tính năng vẽ", "mở xưởng": the Xưởng opens; the chat says how to draw from here too. */
    fun openStudio() {
        messages += ChatMessage(nextMessageId++, "Mở **Xưởng**: chạm **AI vẽ** rồi gõ thứ cần vẽ, hoặc **Vẽ mới** để tự vẽ. " +
            "Trong Chat cũng nhắn được, ví dụ: *vẽ con mèo cam*, *vẽ nhân vật cho game*, *làm đồ họa cho game*.", false, "Xưởng đồ họa")
        persist()
        screen = Screen.STUDIO
    }

    fun improveGame(slug: String, change: String) {
        val html = games.load(slug)
        if (html == null) {
            activeGame = null
            messages += ChatMessage(nextMessageId++, "Không tìm thấy game $slug trong app.", false, "Xưởng game")
            persist()
            return
        }
        persist()
        val names = if (Sprites.wantsArt(change) || "SPRITES" in html) Sprites.promptNames(art) else ""
        runTurn {
            val learnt = gameHints(lessonsFor(LessonKind.GAME, change, 360),
                communityHint(change, fallback = slug.replace('-', ' ') + " game"))
            // A05.46 (Tín had to say "ko có nút duy chuyển"): what the user had to ask for, the next games do by themselves.
            if (LearnIntent.complaint(change)) learn(LessonKind.GAME, LessonFrom.USER, change)
            buildGame(change, slug, GameStudio.editPrompt(change, html, names, learnt), html)
        }
    }

    /** Creates a project from [request] in the Termux home folder; asks for the file permission first if needed. */
    fun startNewProject(request: String) {
        if (GameStudio.isWebGame(request)) { startGame(request); return }
        if (!permissions.allows(AiPermission.READ_FILES) || permissions.paused) {
            pendingNewProject = request
            askProject = true
            persist()
            return
        }
        projectOn = true
        persist()
        runTurn {
            messages += ChatMessage(nextMessageId++, "Mình tự tạo dự án: *${request.take(80)}* trong Termux (`~`). " +
                "Mỗi tệp sẽ hiện để anh xem, bấm **Ghi tất cả** nếu muốn AI làm liền một mạch.", false, "Dự án")
            // The project plan shortens the message. Preserve a local-only instruction even at the end.
            val plan = if (autoEnabled()) AutoPlan.projectTask(request) else ChatIntent.newProjectTask(request)
            val task = if (CodeTopic.localOnly(request)) "Offline. $plan" else plan
            runProject(task, mode, startAt = "~")
        }
    }

    fun workOf(kind: LessonKind) = when (kind) {
        LessonKind.GAME -> "làm game"; LessonKind.DRAW -> "vẽ"; LessonKind.CODE -> "lập trình"; LessonKind.CHAT -> "trò chuyện"
    }

    /** A05.46: reads about [topic] on the web (null: what fits its mistakes, else the next page of its course) and keeps notes. */
    suspend fun study(topic: String?) {
        if (!permissions.allows(AiPermission.INTERNET) || permissions.paused) {
            messages += ChatMessage(nextMessageId++, "AI tự học cần quyền **Truy cập Internet**: Cài đặt → Quyền của AI → bật Truy cập Internet, rồi nhắn lại.",
                false, "AI tự học")
            return
        }
        val page = withContext(Dispatchers.IO) { runCatching { if (topic == null) SelfStudy.next(lessons) else SelfStudy.pageFor(topic) }.getOrNull() }
        if (topic == null && page == null) {
            messages += ChatMessage(nextMessageId++, "AI đã học hết các bài về làm game trên điện thoại. Nhắn *tự học về <chủ đề>* để học thêm.", false, "AI tự học")
            return
        }
        val what = topic ?: page!!.title
        messages += ChatMessage(nextMessageId++, "AI tự học: **$what**. Đang đọc ${if (page != null) "MDN (tài liệu web cho game)" else "Wikipedia"}…", false, "AI tự học")
        persist()
        // A page of the course is read on MDN only; a topic of the user's goes to Wikipedia when MDN has no page for it.
        val sources = withContext(Dispatchers.IO) { SelfStudy.gather(topic, page) }
        if (sources.isEmpty()) {
            messages += ChatMessage(nextMessageId++, "Chưa đọc được tài liệu về «$what» (mất mạng hoặc không có trang phù hợp). Thử chủ đề khác hoặc lúc khác.",
                false, "AI tự học")
            return
        }
        val fromPage = page != null && sources.first().url == SelfStudy.site(page)
        val kind = if (fromPage) LessonKind.GAME else LearnIntent.kindOf(what)
        // The AI writes the notes itself; with no AI on, a few sentences of the page are kept instead.
        val written = writeGame(SelfStudy.notesPrompt(what, sources, kind == LessonKind.GAME), 500)?.text?.let { SelfStudy.parseNotes(it) }.orEmpty()
        liveText.value = ""
        val notes = written.ifEmpty { SelfStudy.fallbackNotes(sources) }
        val key = if (fromPage) SelfStudy.key(page!!) else SelfStudy.topicKey(what)
        val kept = withContext(Dispatchers.IO) {
            notes.mapNotNull { runCatching { lessons.add(kind, LessonFrom.WEB, it, key, sources.first().title, sources.first().url) }.getOrNull() }
        }
        reloadLessons()
        val links = "Nguồn: " + sources.joinToString(" · ") { "[${it.title.replace("]", "")}](${it.url})" }
        if (kept.isEmpty()) {
            messages += ChatMessage(nextMessageId++, "Đã đọc về «$what» nhưng chưa rút ra được ghi chú nào.\n\n$links", false, "AI tự học" + took())
            return
        }
        val how = if (written.isEmpty()) " (chưa có AI để tóm tắt nên chép vài câu của tài liệu)" else ""
        messages += ChatMessage(nextMessageId++, "Đã tự học **$what**, ghi ${kept.size} ghi chú vào Sổ kinh nghiệm$how:\n" +
            kept.joinToString("\n") { "- " + it.text } + "\n\n$links\n\nAI dùng các ghi chú này khi ${workOf(kind)}" +
            (if (kind == LessonKind.CHAT) " về chủ đề này" else "") + "." + (if (topic == null) " Nhắn *AI tự học* để học bài tiếp." else ""),
            false, "AI tự học" + took())
    }

    val learnHow = "AI tự học bằng **Sổ kinh nghiệm** (trên điện thoại, không tốn phí):\n" +
        "- Lỗi AI tự gặp khi chạy thử game được ghi lại để lần sau tránh.\n" +
        "- Điều bạn phải nhắc (*thiếu nút…*, *vẽ không giống…*) và điều bạn dặn (*nhớ là …*, *lần sau …*): lần sau AI tự làm theo.\n" +
        "- Nhắn *tự học về <chủ đề>* hoặc *AI tự học*: AI đọc tài liệu trên mạng (MDN, Wikipedia) rồi tự viết ghi chú.\n" +
        "Mô hình Qwen không được huấn luyện lại trên điện thoại (việc đó cần máy có GPU). Mỗi lần làm việc, AI đọc các bài học hợp với việc đó. " +
        "Xem hoặc xóa ở **Bộ nhớ → Sổ kinh nghiệm**."

    /** A05.46: a message that teaches the AI, asks it to study or to show what it learnt, or finds fault with the picture just drawn. */
    fun learnFromChat(question: String): Boolean {
        fun say(text: String) { messages += ChatMessage(nextMessageId++, text, false, "AI tự học"); persist() }
        when (val ask = LearnIntent.detect(question)) {
            LearnAsk.Explain -> { say(learnHow); return true }
            LearnAsk.Show -> {
                val all = runCatching { lessons.all() }.getOrDefault(emptyList())
                say(if (all.isEmpty()) "Sổ kinh nghiệm chưa có bài học. AI tự ghi khi chạy thử game gặp lỗi, khi bạn nhắc hoặc dặn (*nhớ là …*), " +
                    "hoặc khi bạn nhắn *AI tự học*."
                else "Sổ kinh nghiệm có ${all.size} bài học (mới nhất trước):\n" +
                    all.take(8).joinToString("\n") { "- ${it.kind.title} · ${it.from.title}: ${it.text}" } + (if (all.size > 8) "\n- …" else "") +
                    "\n\nXem đủ và xóa ở **Bộ nhớ → Sổ kinh nghiệm**.")
                return true
            }
            is LearnAsk.Remember -> {
                if (LessonBook.secret(ask.rule)) {
                    say("Không ghi mật khẩu, mã khóa hay thông tin bí mật vào Sổ kinh nghiệm.")
                    return true
                }
                scope.launch { learn(ask.kind, LessonFrom.RULE, ask.rule) }
                say("Đã ghi vào Sổ kinh nghiệm: «${ask.rule}». Từ giờ AI làm theo khi ${workOf(ask.kind)}.")
                return true
            }
            is LearnAsk.Study -> {
                persist()
                runTurn { study(ask.topic) }
                return true
            }
            null -> Unit
        }
        // The picture just drawn found wanting (Tín: "này đâu phải con mèo", "nó vẽ cái gì vậy").
        val last = messages.dropLast(1).lastOrNull { !it.fromUser } ?: return false
        if (!last.source.startsWith("Xưởng đồ họa") || !LearnIntent.complaint(question) || DrawIntent.detect(question) != null) return false
        val name = Regex("SPRITES\\.([a-z0-9_]+)").find(last.text)?.groupValues?.get(1) ?: return false
        val label = Regex("\\*\\*([^*\\n]{1,40})\\*\\*").find(last.text)?.groupValues?.get(1) ?: name.replace('_', ' ')
        val fromTemplate = "từ mẫu" in last.text
        scope.launch { learn(LessonKind.DRAW, LessonFrom.USER, "Ảnh «$label»" + (if (fromTemplate) " (vẽ từ mẫu)" else "") + ": " + question.trim().take(150)) }
        say("Ảnh vừa rồi là **$label** (`SPRITES.$name`, ${if (fromTemplate) "vẽ từ mẫu có sẵn" else "AI tự vẽ"}). " +
            "Mình đã ghi lời nhận xét vào Sổ kinh nghiệm để lần sau vẽ kỹ hơn. Muốn đổi: mở **Xưởng** → AI vẽ → **Vẽ lại**" +
            (if (fromTemplate) ", hoặc nhắn *AI tự vẽ $label*." else ", hoặc tả rõ hơn (màu, dáng, chi tiết)."))
        return true
    }

    fun send(question: String, restore: Boolean = false, queued: Boolean = false) {
        if (responding) return
        lastQuestion = question
        // restore: the unanswered question after a restart; queued (A05.40): a message that waited while the AI was busy.
        val history = messages.dropLast(if (restore || queued) 1 else 0).map { Turn(if (it.fromUser) "user" else "assistant", Sprites.stripBlocks(it.text)) }.takeLast(12)
        val hasAttachment = attachment != null
        val attached = attachment?.takeIf { !restore && (it.needs == null || permissions.allows(it.needs)) }
        attachment = null
        if (!restore && !queued) messages += ChatMessage(nextMessageId++, if (attached != null) "${attached.label}\n$question" else question, true)
        // Explicit Agent Reach commands are read-only; never route malformed input or attachments to the model.
        if (AgentReach.isRequest(question)) {
            val request = if (!hasAttachment && !restore) AgentReach.parse(question) else null
            persist()
            runTurn {
                val reply = when {
                    restore -> "Lượt Agent Reach trước bị gián đoạn. Gửi lại nếu muốn tra tiếp."
                    hasAttachment -> "Bỏ tệp đính kèm trước khi tra Agent Reach. Không gửi tệp lên mạng."
                    request == null -> AgentReach.usage
                    !AgentReach.allowed(request, permissions) -> "Bật Internet và Chạy lệnh Termux (thêm GitHub nếu tra kho) trong Quyền của AI."
                    !AutoTaskService.connected(appContext) -> "Chưa có mạng để tra Agent Reach."
                    else -> {
                        liveText.value = "Agent Reach • đang tra nguồn công khai"
                        val result = withContext(Dispatchers.IO) { GatewayClient(pairing).reach(request) }
                        if (AgentReach.allowed(request, permissions)) result.describe() else "Đã tắt quyền Agent Reach."
                    }
                }
                messages += ChatMessage(nextMessageId++, reply, false, "Agent Reach" + took())
            }
            return
        }
        // A05.50, phone 23:25: "tự tìm … trên GitHub … rồi tự viết game, chạy thử, sửa lỗi … báo cáo" is the studio's whole job.
        val researched = if (!restore && !hasAttachment) GameStudio.researchedGame(question) else null
        if (researched != null) {
            persist()
            runTurn { buildNewGame(researched.first, research = question, spec = researched.second) }
            return
        }
        if (!restore && !hasAttachment && CodeTopic.asks(question)) {
            persist()
            runTurn { communityHint(question, explicit = true) }
            return
        }
        val github = onGitHub()
        val projectReady = !restore && projectOn && projectAllowed()
        val terminalReady = agentOn && permissions.allows(AiPermission.RUN_TERMUX)
        // A05.33: several tools can be on together; each message goes to the one it needs (one tool on: as before).
        val route = ToolRouter.route(question, ToolSet(auto = autoEnabled(), web = webOn && permissions.allows(AiPermission.INTERNET),
            terminal = terminalReady, project = projectReady))
        // A folder/file from Bộ nhớ máy (or from the open GitHub repository) is the project itself: with "AI đọc & sửa" on, the project AI takes it.
        val useProject = projectReady &&
            (if (attached == null) route == ToolRoute.PROJECT else attached.needs == (if (github) AiPermission.GITHUB else AiPermission.READ_FILES))
        val toolsOn = projectReady || terminalReady
        val detected = if (!restore && !hasAttachment) ChatIntent.detect(question) else null
        val createProject = if (autoEnabled()) {
            AutoPlan.newProject(question) || (detected == ChatIntentKind.NEW_PROJECT &&
                ChatIntent.genericNew(question) && '?' !in question && !ChatIntent.fold(question).contains("khong"))
        } else detected == ChatIntentKind.NEW_PROJECT
        // A05.46 "AI tự học": teaching the AI, asking it to study, showing what it learnt, finding fault with a picture.
        if (!restore && !hasAttachment && learnFromChat(question)) return
        if (!restore && !hasAttachment && GameStudio.wantsPlay(question)) {
            // A05.34 "chạy thử": open the game being edited, or the newest playable reply; a pygame reply is rebuilt for the web.
            val slug = activeGame
            val saved = slug?.let { games.load(it) }
            // Newest first: the reply with a game may be several messages back (e.g. behind an "ai-on" bash block).
            val found = GameStudio.findGame(messages.dropLast(1).takeLast(16).asReversed().filter { !it.fromUser }.map { it.text })
            val html = saved ?: found?.takeIf { !it.second }?.first
            val pygame = if (saved == null && found?.second == true) found.first else null
            if (html != null) {
                messages += ChatMessage(nextMessageId++, "Mở game để chơi thử. Nếu có lỗi, bấm **AI sửa lỗi này** trong màn hình game.", false, "Xưởng game")
                persist()
                if (slug != null && saved != null) playing = slug to saved else playHtml(html)
                return
            }
            if (pygame != null) {
                messages += ChatMessage(nextMessageId++, "Game này viết bằng Python **pygame**: cần cửa sổ đồ họa nên Termux trên điện thoại không chạy được, cài thêm thư viện cũng không hiện được. " +
                    "Mình làm lại thành game web để chơi ngay trong app.", false, "Xưởng game")
                startGame(pygame)
                return
            }
        }
        val codeSlug = if (!restore && !hasAttachment && GameStudio.wantsCode(question)) activeGame ?: recentGame(8) else null
        val gameCode = codeSlug?.let { games.load(it) }
        if (codeSlug != null && gameCode != null) {
            // A05.38 "gửi lại code mới": the game's file itself, not a Termux project task.
            activeGame = codeSlug
            messages += ChatMessage(nextMessageId++, "Mã game **$codeSlug** (${GameStudio.lines(gameCode)} dòng, lưu trong app):\n\n```html\n$gameCode\n```\n" +
                "Nhắn để sửa game. Chạm ✕ ở nhãn \"Sửa game\" để quay lại trò chuyện.", false, "Xưởng game")
            persist()
            return
        }
        // A05.42: drawing goes to the Xưởng, never to the project AI ("dùng tính năng vẽ" had it adding features for 10 minutes).
        when (val ask = if (!restore && !hasAttachment) DrawIntent.detect(question) else null) {
            is DrawAsk.Draw -> { drawFromChat(ask, question); return }
            DrawAsk.GameArt -> { gameArt(question); return }
            DrawAsk.Open -> { openStudio(); return }
            null -> Unit
        }
        if (!restore && !hasAttachment && GameStudio.wantsNewGame(question, editing = activeGame != null, current = activeGame)) {
            // A05.34: any request for a web game is built and checked in the app, then "Chơi thử".
            startGame(question)
            return
        }
        if (!restore && !hasAttachment && createProject && ChatIntent.wantsAnother(question) && recentGame(12) != null) {
            // A05.40: "tạo dự án khác" right after making games here: another game, not the earlier request again.
            startGame(question)
            return
        }
        if (!restore && !hasAttachment && createProject) {
            // "làm một game", "tự tạo dự án đi": the AI creates the project itself in Termux, no Kho mã steps.
            val earlier = messages.dropLast(1).filter { it.fromUser }.map { it.text }
            startNewProject(ChatIntent.newProjectRequest(question, earlier))
            return
        }
        // "Sửa game" chip on: messages change that game (tap ✕ on the chip to leave), whatever tools are on.
        // A05.39: chip off but a game was just made, and the message is about it ("ko có nút duy chuyển"): change it too.
        val game = if (restore || hasAttachment) null
            else activeGame ?: recentGame(12)?.takeIf { GameStudio.aboutGame(question, it) }
        if (game != null) {
            activeGame = game
            improveGame(game, question)
            return
        }
        val intent = if (!toolsOn) detected else null
        if (intent != null) {
            // A bare "sửa mã"/"sữa mã" etc.: guide the user and offer the project switch instead of asking the model.
            messages += ChatMessage(nextMessageId++, ChatIntent.guide(intent, projectLabel()), false, "A XT AI • hướng dẫn", animate = true, projectActions = true)
            persist()
            return
        }
        val lookup = if (route == ToolRoute.AUTO && !useProject) AutoPlan.plan(question, project = false, attached = hasAttachment) else null
        if (lookup != null && !restore) lookupStarted = System.currentTimeMillis()
        persist()
        runTurn {
            val selectedMode = if (autoEnabled()) AssistantMode.OFFLINE else mode
            if (useProject) {
                val openFile = attached?.label?.takeIf { it.startsWith("Tệp: ") && !ProjectAgent.wantsResume(question) }?.removePrefix("Tệp: ")
                // "sữa", "sửa mã"…: nothing concrete asked, so the AI explores the project itself (like a programmer would).
                val explore = ChatIntent.vagueEdit(question)
                val task = (if (explore) ChatIntent.EXPLORE_TASK else ChatIntent.fixTypos(question)) + (openFile?.let { "\n(Tệp đang mở: $it)" } ?: "")
                if (github) runGitHubProject(task, selectedMode, explore) else runProject(task, selectedMode, explore)
                return@runTurn
            }
            if (!restore && attached == null && route == ToolRoute.TERMINAL) {
                runAgent(question, history, selectedMode)
                return@runTurn
            }
            val client = GatewayClient(pairing)
            val fixed = if (attached == null) ChatIntent.fixTypos(question) else question
            val heard = if (fixed != question) " • hiểu là “${fixed.take(40)}”" else ""
            val filePrompt = attached?.prompt?.let { p -> withContext(Dispatchers.Default) { p(question) } }
            val useWeb = !hasAttachment && route == ToolRoute.WEB
            var research = lookup?.let { networkWindow(lookupStarted).lookup(it) }
            // Built-in readers first. Only the already-vetted short public topic may reach Exa.
            // Do not replay on restart and never give downloaded data to a shell/project-edit agent.
            if (!restore && lookup is Lookup.Topic && research?.results.isNullOrEmpty() &&
                autoEnabled() && !CodeTopic.localOnly(question) && AutoTaskService.connected(appContext)) {
                val req = AgentReach.fallback(lookup)
                if (req != null && AgentReach.allowed(req, permissions)) {
                    liveText.value = "Agent Reach • tra web bổ sung"
                    val extra = withContext(Dispatchers.IO) { client.reach(req) }
                    if (autoEnabled() && AgentReach.allowed(req, permissions) && extra.results.isNotEmpty())
                        research = Research(extra.results)
                }
            }
            if (lookup != null) {
                lookupStarted = 0L
                liveText.value = ""
                persist()
            }
            val results = research?.results ?: if (useWeb) withContext(Dispatchers.IO) { WebLookup().search(fixed) } else emptyList()
            val prompt = filePrompt ?: research?.prompt(fixed) ?: if (useWeb && results.isNotEmpty()) WebLookup.buildPrompt(fixed, results) else null
            // A05.46: the user's rules for the chat and the notes the AI wrote when it studied this topic.
            val notes = if (filePrompt == null) lessonsFor(LessonKind.CHAT, fixed, 600).ifEmpty { null } else null
            var reply = withContext(Dispatchers.IO) {
                runCatching { HybridAssistant(engine, models(client, coding = lookup is Lookup.Reference || QwenPrompt.isCoding(fixed))).reply(fixed, history, selectedMode, partial(), prompt, notes) }
                    .getOrElse { AssistantReply("Mình gặp lỗi đọc, lưu hoặc kết nối. Hãy thử lại.", "Cục bộ") }
            }
            if (notes != null && reply.source != "Bộ nhớ" && reply.source != "Cục bộ") reply = reply.copy(source = reply.source + " • Sổ kinh nghiệm")
            if (results.isNotEmpty() && reply.source != "Bộ nhớ") {
                val base = when {
                    reply.source != "Cục bộ" -> reply
                    lookup is Lookup.Reference -> AssistantReply(results.first().extract.take(600), lookup.manual.title)
                    research != null -> AssistantReply(results.joinToString("\n\n") { "${it.title} — ${it.extract.take(350)}" }, "Trích nguồn")
                    else -> AssistantReply(WebLookup.fallbackAnswer(results), "Wikipedia")
                }
                val limited = if (results.size == 1 && (lookup is Lookup.Pages || (lookup is Lookup.Topic && lookup.compare)))
                    "\n\nChỉ đọc được một nguồn, chưa thể đối chiếu." else ""
                reply = AssistantReply(base.text + limited + WebLookup.sources(results), base.source + " • Web")
            } else if (lookup != null && reply.source != "Bộ nhớ") {
                reply = reply.copy(source = reply.source + " • chưa xác minh qua mạng")
            } else if (useWeb && results.isEmpty() && reply.source != "Bộ nhớ") {
                reply = reply.copy(source = reply.source + " • không tìm thấy trên web")
            } else if (attached != null && reply.source != "Bộ nhớ") {
                reply = reply.copy(source = reply.source + " • " + attached.label.take(40))
            }
            val streamed = liveText.value.isNotBlank()
            messages += ChatMessage(nextMessageId++, reply.text + (if (reply.cut) AssistantReply.CUT_NOTE else ""), false,
                reply.source + heard + took(), animate = !streamed)
        }
    }

    /**
     * A05.40: when the AI is free, the next waiting message is answered in its own chat (the user keeps seeing the chat they
     * are on); with nothing waiting, the chat on screen becomes the working chat again.
     */
    fun afterTurn() {
        while (!responding) {
            val looking = view
            val next = waiting.firstOrNull()
            if (next == null) {
                if (looking != null) { view = null; show(conversations.firstOrNull { it.id == looking.id }) }
                return
            }
            waiting.removeAt(0)
            val chat = conversations.firstOrNull { it.id == next.chatId } ?: continue
            val keep = looking ?: ChatView(currentId, mutableStateListOf<ChatMessage>().apply { messages.forEach { add(it.copy(animate = false)) } }, projectCheckpoint)
            show(chat)
            view = if (keep.id == chat.id) null else keep
            attachment = next.attachment
            send(next.question, queued = true)
        }
    }
    afterTurnRef[0] = ::afterTurn

    fun submit(question: String) {
        val v = view
        if (responding && v != null) waitFor(v, question) else send(question)
    }

    LaunchedEffect(Unit) {
        // A05.34: tools start on by themselves; the first time, one dialog grants what they need.
        if (prefs.toolsAuto && !permissions.paused && !allToolsOn() && !toolsOnIfAllowed()) askAll = true
        val (loaded, code) = withContext(Dispatchers.IO) { store.load() to pairingStore.load() }
        githubToken = withContext(Dispatchers.IO) { githubBox.load() }
        conversations.clear(); conversations.addAll(loaded)
        pairing = code
        val previous = loaded.firstOrNull { it.id == currentId }
        if (previous != null && messages.isEmpty() && !responding) {
            show(previous)
            if (autoEnabled() && !projectOn && !agentOn && attachment == null) {
                previous.recoverLookup(System.currentTimeMillis())?.let {
                    lookupStarted = previous.lookupStarted
                    send(it, restore = true)
                }
            }
        }
        // A05.54 (Tín 06:41: "Bung ra mất đoạn chat"): the app was closed while the AI worked; what it had written goes
        // back in the chat, with why Android says the app ended and the app's own crash report.
        val lost = withContext(Dispatchers.IO) {
            val draft = journal.recover()
            Triple(draft, draft?.let { TurnJournal.exitReason(appContext, it.started) }, CrashLog.take(appContext.filesDir))
        }
        val (draft, why, crash) = lost
        if (draft != null || crash != null) {
            if (draft != null && !responding) conversations.firstOrNull { it.id == draft.chatId && it.id != currentId }?.let { show(it) }
            val text = draft?.let { TurnJournal.message(it, why, crash) } ?: "Lần trước app bị đóng vì gặp lỗi. Chi tiết lỗi: $crash"
            messages += ChatMessage(nextMessageId++, text, false, "A XT AI")
            persist()
        }
        refreshStatus(code)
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
        gesturesEnabled = (screen != Screen.SETTINGS && screen != Screen.PERMISSIONS && screen != Screen.STUDIO) || drawerState.isOpen,
        drawerContent = {
            DrawerContent(
                conversations = conversations,
                currentId = if (screen != Screen.CHAT) null else if (view != null) view?.id else currentId,
                busyId = if (responding) currentId else null,
                waitingIds = waiting.map { it.chatId }.toSet(),
                onNewChat = {
                    openChat(null)
                    screen = Screen.CHAT
                    scope.launch { drawerState.close() }
                },
                onOpen = { c ->
                    openChat(c)
                    screen = Screen.CHAT
                    scope.launch { drawerState.close() }
                },
                onDelete = { c ->
                    if (responding && c.id == currentId) {
                        android.widget.Toast.makeText(appContext, "AI đang làm việc trong cuộc trò chuyện này: dừng trước rồi xóa.", android.widget.Toast.LENGTH_LONG).show()
                    } else {
                        conversations.removeAll { it.id == c.id }
                        waiting.removeAll { it.chatId == c.id }
                        if (view?.id == c.id) view = null
                        if (currentId == c.id && !responding) show(null)
                        val snapshot = conversations.toList()
                        scope.launch(writer) { store.save(snapshot) }
                    }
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
            Screen.CHAT -> CompositionLocalProvider(
                LocalRunCommand provides { cmd: String -> terminal.input = cmd; screen = Screen.TERMINAL },
                com.example.aioffline.ui.LocalPlayHtml provides { html: String -> playHtml(html) },
                com.example.aioffline.ui.LocalOpenSprite provides { name: String -> studioOpen = name; screen = Screen.STUDIO }
            ) { ChatScreen(
                messages = view?.messages ?: messages,
                liveText = liveText,
                responding = responding && view == null,
                busy = responding,
                busyTitle = if (responding && view != null) conversations.firstOrNull { it.id == currentId }?.title ?: "cuộc trò chuyện khác" else null,
                onOpenBusy = { view = null },
                waitingHere = view?.id?.let { id -> waiting.any { it.chatId == id } } == true,
                mode = mode,
                connection = connection,
                onMenu = { scope.launch { drawerState.open() } },
                onNewChat = { openChat(null) },
                onModeSelect = ::selectMode,
                onStatus = { screen = Screen.SETTINGS },
                autoAvailable = autoAvailable,
                autoOn = autoEnabled(),
                onToggleAuto = { if (autoOn) { autoOn = false; prefs.toolsAuto = false } else askAuto = true },
                allOn = allToolsOn(),
                onToggleAll = { if (allToolsOn()) allToolsOff() else if (toolsOnIfAllowed()) prefs.toolsAuto = true else askAll = true },
                onAllOff = { allToolsOff() },
                onTasks = { showTasks = true },
                gameLabel = if (view == null) activeGame else null,
                onClearGame = { activeGame = null },
                onPlayGame = { slug ->
                    val html = games.load(slug)
                    // A05.38: after "Chơi thử", the next messages change this game (chip "Sửa game").
                    if (html != null) { if (!responding) activeGame = slug; playing = slug to html }
                    else { messages += ChatMessage(nextMessageId++, "Game $slug không còn trong app.", false, "Xưởng game"); persist() }
                },
                webOn = webOn && permissions.allows(AiPermission.INTERNET),
                onToggleWeb = {
                    if (permissions.allows(AiPermission.INTERNET)) { webOn = !webOn; if (!webOn) prefs.toolsAuto = false } else askInternet = true
                },
                agentOn = agentOn && permissions.allows(AiPermission.RUN_TERMUX),
                agentAsks = permissions.mustConfirm(ConfirmAction.RUN_AI_COMMAND),
                onToggleAgent = {
                    when {
                        agentOn && permissions.allows(AiPermission.RUN_TERMUX) -> { agentOn = false; prefs.toolsAuto = false }
                        permissions.allows(AiPermission.RUN_TERMUX) -> agentOn = true
                        else -> askTerminal = true
                    }
                },
                projectOn = projectOn && projectAllowed(),
                projectLabel = projectLabel(),
                projectAsks = permissions.mustConfirm(ConfirmAction.AI_EDIT_FILE),
                onToggleProject = {
                    when {
                        projectOn && projectAllowed() -> { projectOn = false; prefs.toolsAuto = false }
                        projectAllowed() -> projectOn = true
                        else -> askProject = true
                    }
                },
                attachment = attachment?.label,
                onClearAttachment = { attachment = null },
                onOpenCode = { repoState.onDevice = true; screen = Screen.CODE },
                startedAt = startedAt,
                onStop = { stopReply() },
                speakingId = speaker.speakingId,
                onSpeak = { m -> speaker.toggle(m.id, m.text) },
                notice = imageNotice ?: speaker.error,
                onPickImage = {
                    imageNotice = null
                    pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                pendingChangesId = if (view == null) pendingChanges?.messageId else null,
                onSendChanges = { sendChangesDialog = true },
                onDiscardChanges = {
                    pendingChanges = null
                    messages += ChatMessage(nextMessageId++, "Đã bỏ các thay đổi, không gửi gì lên GitHub.", false, "GitHub")
                    persist()
                },
                onSend = { submit(it) },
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
            Screen.STUDIO -> {
                LaunchedEffect(Unit) { gameList = withContext(Dispatchers.IO) { runCatching { games.list().sorted() }.getOrDefault(emptyList()) } }
                com.example.aioffline.ui.StudioScreen(
                    sprites = art,
                    games = gameList,
                    onSave = { sprite, old ->
                        scope.launch {
                            withContext(Dispatchers.IO) { spriteStore.save(sprite); if (old != null && old != sprite.name) spriteStore.delete(old) }
                            reloadArt()
                        }
                    },
                    onDelete = { name -> scope.launch { withContext(Dispatchers.IO) { spriteStore.delete(name) }; reloadArt() } },
                    studio = studio,
                    onStartDrawing = { aiOnly ->
                        studio.start(scope,
                            existing = { withContext(Dispatchers.IO) { runCatching { spriteStore.list().map { it.name }.toSet() }.getOrDefault(emptySet()) } },
                            draw = { job, onPartial -> drawSprite(job, onPartial) },
                            save = { sprite -> withContext(Dispatchers.IO) { spriteStore.save(sprite) }; reloadArt() },
                            aiOnly = aiOnly)
                    },
                    onPlay = { slug -> scope.launch { withContext(Dispatchers.IO) { games.load(slug) }?.let { playing = slug to it } } },
                    // The chat's "Sửa game" label turns on: the next message changes this game.
                    onEditGame = { slug -> activeGame = slug; screen = Screen.CHAT },
                    openSprite = studioOpen,
                    onOpened = { studioOpen = null }
                )
            }
            Screen.MEMORY -> MemoryScreen(
                memoryQuery = { command -> withContext(Dispatchers.IO) { runCatching { engine.handleMemory(command) }.getOrNull() } },
                onTeach = { teaching = true },
                onMenu = { scope.launch { drawerState.open() } },
                lessons = lessonList,
                onRemoveLesson = { id -> scope.launch { withContext(Dispatchers.IO) { runCatching { lessons.remove(id) } }; reloadLessons() } },
                onClearLessons = { scope.launch { withContext(Dispatchers.IO) { runCatching { lessons.clear() } }; reloadLessons() } },
                // A05.46: studying is a chat turn (its notes and sources show there).
                onStudy = { topic ->
                    screen = Screen.CHAT
                    submit(if (topic.isNullOrBlank()) "AI tự học" else "Tự học về ${topic.trim()}")
                }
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
                    notebook.clear()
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
                        onRemove = { slot ->
                            if (!modelBusy && !responding) {
                                modelBusy = true
                                scope.launch {
                                    modelMessage = withContext(Dispatchers.IO) { embedded.removeModel(slot) }
                                        ?: if (embedded.status().configured) "Đã xóa. Mô hình còn lại dùng cho mọi việc." else "Đã xóa. Chưa có mô hình: chat dùng Termux."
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
                onChange = {
                    val revoked = permissions.granted.any { p -> !it.allows(p) }
                    permissions = it
                    permissionStore.save(it)
                    if (responding && (it.paused || revoked)) stopReply()
                    if (!it.allows(AiPermission.INTERNET)) { autoOn = false; webOn = false }
                },
                onBack = { screen = Screen.SETTINGS }
            )
        }
        }
        if (!keyboardOpen) BottomBar(
            selected = when (screen) {
                Screen.CHAT -> Tab.CHAT; Screen.TERMINAL -> Tab.TERMINAL; Screen.CODE -> Tab.CODE; Screen.STUDIO -> Tab.STUDIO
                Screen.MEMORY -> null; Screen.SETTINGS, Screen.PERMISSIONS -> Tab.SETTINGS
            },
            onSelect = { tab ->
                screen = when (tab) {
                    Tab.CHAT -> Screen.CHAT; Tab.TERMINAL -> Screen.TERMINAL; Tab.CODE -> Screen.CODE
                    Tab.STUDIO -> Screen.STUDIO; Tab.SETTINGS -> Screen.SETTINGS
                }
            }
        )
        }
    }

    playing?.let { (slug, html) ->
        // Pictures not loaded yet (just after start): read them now, the game must not miss SPRITES.
        com.example.aioffline.ui.GameScreen(slug, Sprites.inject(html, art.ifEmpty { if ("SPRITES" in html) spriteStore.list() else art }),
            onFix = { errors ->
                playing = null
                if (!responding) {
                    activeGame = slug
                    messages += ChatMessage(nextMessageId++, "Sửa lỗi game $slug", true)
                    improveGame(slug, "Sửa lỗi khi chạy: " + errors.joinToString("; "))
                }
            },
            onDismiss = { playing = null })
    }
    if (showTasks && autoAvailable) com.example.aioffline.ui.TaskCenter(
        projectCheckpoint, notebook, night, embedded, autoEnabled(), permissions.allows(AiPermission.READ_FILES),
        repoState.repo.takeIf { onGitHub() }, repoState.ref.takeIf { onGitHub() },
        onEnable = { showTasks = false; askAuto = true },
        onResume = {
            showTasks = false
            if (autoEnabled() && !responding && projectCheckpoint != null && permissions.allows(AiPermission.READ_FILES)) {
                attachment = null
                repoState.onDevice = true
                localState.path = projectCheckpoint?.root
                projectOn = true
                send("Tiếp tục dự án")
            }
        },
        onBuild = { repair -> showTasks = false; inspectBuild(repair) },
        onDismiss = { showTasks = false }
    )
    consentMode?.let { pending ->
        ConsentDialog(onConfirm = { autoOn = false; mode = pending; consentMode = null }, onDismiss = { consentMode = null })
    }
    if (askAuto) MonoDialog(
        "Bật AI tự hành?",
        if (permissions.paused) "Quyền đang tạm dừng. Mở Quyền của AI để tiếp tục."
        else "Dùng Qwen trên máy, tắt GPT. Tra chủ đề ngắn trên Wikipedia, thêm Wikidata khi chọn đối chiếu. Chỉ đọc liên kết tài liệu được hỗ trợ. " +
            "Khi có quyền GitHub, AI tìm mẫu công khai theo chủ đề cố định lúc lập trình. Chỉ gửi từ khóa chung. " +
            "Lưu cấu trúc dự án trên máy. Theo dõi bản dựng khi bạn gửi mã A05. Sửa và kiểm thử tệp trên máy cần Termux.\n\n" +
            "AI làm đến khi xong, kể cả khi tắt màn hình; chỉ tự dừng khi 20 phút không có tiến triển hoặc sau 3 giờ. Mất mạng chờ tối đa 2 phút. Bấm Dừng trong Chat hoặc trên thông báo.",
        if (permissions.paused) "Đóng" else "Cho phép và bật",
        onConfirm = {
            askAuto = false
            if (!permissions.paused && !responding) {
                permissions = permissions.copy(granted = permissions.granted + AiPermission.INTERNET)
                permissionStore.save(permissions)
                mode = AssistantMode.OFFLINE
                autoOn = true
                if (android.os.Build.VERSION.SDK_INT >= 33 &&
                    appContext.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        onDismiss = { askAuto = false }
    )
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
                permissionStore.save(permissions); agentOn = true
            }
        },
        onDismiss = { askTerminal = false }
    )
    if (askAll) MonoDialog(
        "Luôn bật tất cả công cụ?",
        if (permissions.paused) "Mọi quyền đang tạm dừng. Vào Cài đặt → Quyền của AI để tiếp tục."
        else "AI tự chọn công cụ cho từng tin nhắn: lệnh → Terminal; mã, lỗi, dự án → AI đọc & sửa thư mục đang mở ở Kho mã; " +
            (if (autoPossible()) "câu hỏi khác → AI tự hành (Qwen trên máy, tra cứu, không tốn phí GPT)."
            else "câu hỏi khác → tra cứu web. AI tự hành chỉ chạy ở chế độ Offline nên chưa bật.") +
            "\n\nCấp quyền: Internet, chạy lệnh Termux, đọc tệp. Ghi tệp và chạy lệnh vẫn hỏi trước theo Quyền của AI. " +
            "Chạm nhãn \"AI tự chọn\" trên ô nhập để tắt hết.",
        if (permissions.paused) "Đóng" else "Bật tất cả",
        onConfirm = {
            askAll = false
            if (!permissions.paused && !responding) {
                permissions = permissions.copy(granted = permissions.granted + AiPermission.INTERNET + AiPermission.RUN_TERMUX + AiPermission.READ_FILES)
                permissionStore.save(permissions)
                prefs.toolsAuto = true
                webOn = true; agentOn = true
                projectOn = projectAllowed()
                if (autoPossible()) {
                    autoOn = true
                    if (android.os.Build.VERSION.SDK_INT >= 33 &&
                        appContext.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                    ) askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        },
        onDismiss = { askAll = false; prefs.toolsAuto = false }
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
                permissionStore.save(permissions); projectOn = true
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
            if (approveRepeat != null) append("\n\n“Cả lượt” cho phép chạy lại đúng lệnh này trong cùng thư mục sau khi sửa mã, tối đa 3 lần tính cả lần này.")
            else append("\n\nTắt hỏi: Cài đặt → Quyền của AI → bỏ chọn \"AI tự chạy lệnh Terminal\".")
        }
        MonoDialog(
            "AI muốn chạy lệnh", notes, "Chạy", destructive = TerminalAgent.isDestructive(command),
            onConfirm = { answer.complete(true) }, onDismiss = { answer.complete(false) }, dismiss = "Bỏ qua",
            alternative = approveRepeat?.let { grant -> "Cả lượt" to { grant(); answer.complete(true); Unit } }
        )
    }
    if (teaching) {
        TeachDialog(engine, lastQuestion, onDismiss = { teaching = false }, onSaved = { teaching = false })
    }
}

