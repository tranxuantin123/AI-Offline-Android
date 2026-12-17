package com.example.aioffline

/**
 * A05.20 "AI tự đọc & sửa kho GitHub": the repository as the AI sees it.
 * One tree listing (every path, no extra calls), files fetched when READ, edits kept here until the user sends them.
 */
internal class GitHubWorkspace(private val client: GitHubClient, val repo: String, val branch: String, private val pinFiles: Boolean = false) {
    data class Staged(val original: String?, val text: String, val readSha: String?)

    var tree: GhTree? = null
        private set
    val pinnedCommit: String? get() = if (pinFiles) checkNotNull(tree).commit else null
    private val cache = mutableMapOf<String, Pair<String, String>>()   // path -> (text, blob sha)
    /** Files the AI changed, in the order it changed them. */
    val staged = linkedMapOf<String, Staged>()

    fun load() { tree = client.tree(repo, branch) }

    private fun entriesMap() = tree?.entries.orEmpty()

    fun isDir(path: String) = path.isEmpty() || entriesMap()[path]?.isDir == true
    fun isFile(path: String) = staged.containsKey(path) || entriesMap()[path]?.isDir == false

    /** The folder's entries (paths start with "/", as in the Termux project agent). */
    fun entries(dir: String): List<FsEntry> {
        val prefix = if (dir.isEmpty()) "" else "$dir/"
        val fromTree = entriesMap().values.filter { it.path.startsWith(prefix) && !it.path.substring(prefix.length).contains('/') && it.path.length > prefix.length }
            .map { FsEntry(it.path.substringAfterLast('/'), "/" + it.path, it.isDir, it.size) }
        val created = staged.keys.filter { it.startsWith(prefix) && !it.substring(prefix.length).contains('/') && entriesMap()[it] == null }
            .map { FsEntry(it.substringAfterLast('/'), "/$it", false, staged.getValue(it).text.length.toLong()) }
        return (fromTree + created).sortedWith(compareBy<FsEntry>({ !it.isDir }, { it.name.lowercase() }))
    }

    /** Current text of [path] (with the AI's edits) and the blob sha it was read at (null for a new file). */
    fun text(path: String): Pair<String, String?> {
        staged[path]?.let { return it.text to it.readSha }
        cache[path]?.let { return it.first to it.second }
        val f = client.file(repo, path, pinnedCommit ?: branch)
        val text = f.text ?: throw GhException(if (f.binary) "Tệp nhị phân, không đọc được." else "Tệp lớn hơn 1 MB, GitHub không gửi nội dung.")
        cache[path] = text to f.sha
        return text to f.sha
    }

    fun stage(path: String, text: String) {
        val before = staged[path]
        staged[path] = if (before != null) before.copy(text = text)
        else cache[path]?.let { Staged(it.first, text, it.second) } ?: Staged(null, text, null)
    }

    /** Names anywhere in the repository; contents only of files already read (GitHub has no search on other branches). */
    fun find(query: String): FsSearch {
        val q = query.lowercase()
        val names = entriesMap().values.filter { !it.isDir && it.path.lowercase().contains(q) }.map { "/" + it.path }.take(8)
        val texts = cache.mapValues { it.value.first } + staged.mapValues { it.value.text }
        val hits = texts.flatMap { (path, text) ->
            CodeEdit.lines(text).mapIndexedNotNull { i, l -> if (l.lowercase().contains(q)) FsHit("/$path", i + 1, l.trim()) else null }
        }.take(20)
        return FsSearch("/", names, hits, false)
    }

    /** What would be sent: files whose text really differs. */
    fun changes(): List<GhChange> = staged.filter { it.value.text != it.value.original }.map { (p, s) -> GhChange(p, s.text, s.readSha) }
}

/** The AI's edits shown for review in the chat message [messageId]; kept in memory only. */
internal class PendingChanges(val workspace: GitHubWorkspace, val task: String, val messageId: Long)

/** Runs [ProjectAgent] turns on a [GitHubWorkspace]: reads freely, keeps edits for one review, never writes to GitHub itself. */
internal class GitHubProjectRunner(
    private val workspace: GitHubWorkspace,
    private val ask: suspend (prompt: String) -> AssistantReply,
    private val say: (text: String, source: String) -> Unit,
    private val canRead: () -> Boolean = { true },
    private val network: NetworkWindow? = null,
    private val expectedCommit: String? = null,
    private val observe: (List<FsEntry>) -> String = { "" }
) {
    /** Only the runner's GET operations may retry. The commit path is deliberately separate. */
    private suspend fun <T> io(block: () -> T): T {
        suspend fun read(): T {
            if (network != null && !network.ready()) throw GhException("Chưa có mạng hoặc đã tắt tra cứu.")
            if (!canRead()) throw GhException("Quyền GitHub đã tắt.")
            return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { block() }
        }
        return try { read() } catch (error: GhException) {
            if (network == null || !error.disconnected) throw error
            read()
        }
    }

    suspend fun run(task: String, explore: Boolean = false): AssistantReply? {
        if (!canRead()) { say("Quyền GitHub đã tắt.", "GitHub"); return null }
        try { io { workspace.load() } } catch (e: GhException) { say(e.message.orEmpty(), "GitHub"); return null }
        if (expectedCommit != null && expectedCommit != workspace.tree?.commit) {
            say("Nhánh đã đổi sau lần kiểm tra. Hãy kiểm tra lại bản dựng.", "GitHub")
            return null
        }
        val project = "${workspace.repo} (nhánh ${workspace.branch})"
        val top = workspace.entries("")
        val scan = ProjectScan.of(top)
        val known = scan.summary(project)
        if (explore && !scan.hasCode) { say("$known\nMở đúng kho có mã trong Kho mã → GitHub rồi gõ lại.", "GitHub"); return null }
        val cut = if (workspace.tree?.truncated == true) " (kho rất lớn: danh sách tệp bị cắt)" else ""
        say("Đã đọc kho: $known$cut", "GitHub")
        var prompt = ProjectAgent.githubFirstPrompt(task, project, "Nhận diện: $known\n" + observe(top) + ProjectAgent.listingView(FsListing("/", "/", top, false), "/"))
        val done = mutableListOf<String>()
        val seen = mutableSetOf<String>()
        var writes = 0
        while (true) {
            val reply = ask(prompt)
            val noModel = reply.source == "Bộ nhớ" || reply.source == "Cục bộ"
            val action = if (noModel || done.size >= ProjectAgent.MAX_STEPS) null else ProjectAgent.parse(reply.text)
            if (action == null) {
                val n = workspace.changes().size
                val end = if (done.size >= ProjectAgent.MAX_STEPS) "Đã hết giới hạn bước." else "Đã kết thúc lượt."
                return reply.copy(text = reply.text + "\n\nTiến độ: ${done.size} bước, $n tệp thay đổi (chưa gửi). $end")
            }
            if (!canRead()) { say("Quyền GitHub đã tắt, AI dừng.", "GitHub"); return null }
            val label = ProjectAgent.label(action, "/", "/")
            fun rel(p: String) = ProjectAgent.resolve("/", "/", p)?.trimStart('/')
            val outside = "Đường dẫn không hợp lệ."
            var wrote = false
            val view: String = try {
                when (action) {
                    is ProjectAction.Plan -> "Kế hoạch đã ghi trong cuộc trò chuyện. Tiếp tục thực hiện."
                    is ProjectAction.NewProject, is ProjectAction.Mkdir, is ProjectAction.Test ->
                        "Không dùng được với kho GitHub (GitHub tự build và kiểm thử sau khi gửi). Dùng READ, EDIT hoặc CREATE."
                    is ProjectAction.Invalid -> action.problem
                    is ProjectAction.ListDir -> rel(action.path)?.let { p ->
                        if (!workspace.isDir(p)) "Không có thư mục $p." else ProjectAgent.listingView(FsListing("/$p", "/", workspace.entries(p), false), "/")
                    } ?: outside
                    is ProjectAction.Read -> rel(action.path)?.let { p ->
                        if (!workspace.isFile(p)) "Không có tệp $p. Dùng LIST hoặc FIND để tìm."
                        else { val (text, _) = io { workspace.text(p) }; seen += p; ProjectAgent.readView(text, action.from, action.to).first }
                    } ?: outside
                    is ProjectAction.Find -> ProjectAgent.findView(workspace.find(action.query), "/")
                    is ProjectAction.Edit -> rel(action.path)?.let { p ->
                        when {
                            writes >= ProjectAgent.MAX_WRITES -> "Hết lượt sửa trong câu hỏi này."
                            GitHubClient.isProtectedPath(p) -> "Không sửa thư mục .github/."
                            p !in seen -> "Hãy READ các dòng cần sửa trước khi EDIT."
                            else -> {
                                val (text, _) = io { workspace.text(p) }
                                val total = CodeEdit.lines(text).size
                                if (action.from > total + 1) "Tệp chỉ có $total dòng."
                                else {
                                    val updated = CodeEdit.apply(text, action.from..action.to, action.code)
                                    if (updated == text) "Không có thay đổi."
                                    else {
                                        workspace.stage(p, updated); writes++; wrote = true
                                        say("**Đã sửa (chưa gửi)** `$p` dòng ${action.from}–${action.to}\n" + ProjectAgent.diffBlock(CodeEdit.diff(text, updated)), reply.source + " • GitHub")
                                        val lines = CodeEdit.lines(updated).size
                                        "Đã sửa (giữ trong ứng dụng, chưa gửi). Tệp giờ có $lines dòng. Quanh chỗ sửa:\n" +
                                            ProjectAgent.readView(updated, maxOf(1, action.from - 1), minOf(lines, action.from + CodeEdit.lines(action.code).size)).first
                                    }
                                }
                            }
                        }
                    } ?: outside
                    is ProjectAction.Create -> rel(action.path)?.let { p ->
                        when {
                            writes >= ProjectAgent.MAX_WRITES -> "Hết lượt sửa trong câu hỏi này."
                            GitHubClient.isProtectedPath(p) -> "Không sửa thư mục .github/."
                            p.isEmpty() || workspace.isDir(p) -> outside
                            workspace.isFile(p) -> "Tệp $p đã có: READ rồi EDIT thay vì CREATE."
                            else -> {
                                workspace.stage(p, action.code); seen += p; writes++; wrote = true
                                say("**Tạo (chưa gửi)** `$p`\n" + ProjectAgent.diffBlock(CodeEdit.diff("", action.code)), reply.source + " • GitHub")
                                "Đã tạo $p (${CodeEdit.lines(action.code).size} dòng, chưa gửi)."
                            }
                        }
                    } ?: outside
                }
            } catch (e: GhException) { "Lỗi: " + e.message }
            val explain = action is ProjectAction.Edit || action is ProjectAction.Create || action is ProjectAction.Invalid ||
                view.startsWith("Lỗi") || view == outside || view.startsWith("Không")
            if (!wrote) say(label + if (explain) ": " + view.take(200) else "", reply.source + " • GitHub")
            done += label + if (action is ProjectAction.Find) " → " + view.lineSequence().count() + " dòng kết quả" else ""
            prompt = ProjectAgent.nextPrompt(task, project, done, view, ProjectAgent.MAX_STEPS - done.size, ProjectAgent.MAX_WRITES - writes, ProjectAgent.GITHUB_RULES)
        }
    }

    companion object {
        /** The review shown in the chat before sending: each file with its line counts and diff (kept short). */
        fun review(workspace: GitHubWorkspace, maxChars: Int = 6000): String {
            val changes = workspace.staged.filter { it.value.text != it.value.original }
            val sb = StringBuilder("**Thay đổi chờ gửi (${changes.size} tệp)** trên ${workspace.repo}, từ nhánh `${workspace.branch}`:\n")
            for ((path, s) in changes) {
                val diff = CodeEdit.diff(s.original.orEmpty(), s.text)
                val added = diff.count { it.kind == '+' }; val removed = diff.count { it.kind == '-' }
                val block = "\n`$path` ${if (s.original == null) "(tệp mới) " else ""}+$added −$removed\n" + ProjectAgent.diffBlock(diff) + "\n"
                if (sb.length + block.length > maxChars) { sb.append("\n… còn tệp khác, xem đủ trên GitHub sau khi gửi.\n"); break }
                sb.append(block)
            }
            sb.append("\nBấm **Gửi lên GitHub** để gửi tất cả thành 1 commit trên nhánh ai/… mới (GitHub tự build APK), hoặc **Bỏ**.")
            return sb.toString()
        }
    }
}
