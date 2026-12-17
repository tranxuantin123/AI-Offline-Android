package com.example.aioffline

/** One step the model asks for while it works on a project by itself. Paths are as the model wrote them. */
internal sealed class ProjectAction {
    data class Plan(val description: String) : ProjectAction()
    data class NewProject(val name: String) : ProjectAction()
    data class Mkdir(val path: String) : ProjectAction()
    data class Test(val profile: String) : ProjectAction()
    data class ListDir(val path: String) : ProjectAction()
    data class Read(val path: String, val from: Int?, val to: Int?) : ProjectAction()
    data class Find(val query: String) : ProjectAction()
    data class Edit(val path: String, val from: Int, val to: Int, val code: String) : ProjectAction()
    data class Create(val path: String, val code: String) : ProjectAction()
    /** An action the app cannot carry out as written; [problem] goes back to the model. */
    data class Invalid(val problem: String) : ProjectAction()
}

/**
 * "AI tự đọc & sửa dự án": the model works in one project folder through five actions (LIST, READ, FIND, EDIT, CREATE).
 * Reading needs no confirmation; every write shows a diff first (unless the user turned that off) and is backed up by the gateway.
 * Each turn is one self-contained message within the gateway's 2000-character limit.
 */
internal object ProjectAgent {
    const val MAX_STEPS = 24
    const val MAX_WRITES = 10
    const val MAX_TESTS = 3
    /** The same step this many times in a row ends the run (a small model looping). */
    const val MAX_REPEATS = 3
    const val VIEW_CHARS = 900
    private const val LIMIT = 1990

    private val ACTION = Regex("(?m)^[ \\t>*`#-]*(PLAN|NEW|MKDIR|TEST|LIST|READ|FIND|EDIT|CREATE)\\b[*`:]*[ \\t]*(.*)$")
    private val BLOCK = Regex("```[^\\n`]*\\n([\\s\\S]*?)```")
    private val RANGE = Regex("^(.*?)(?:[: \\t]+|#L?)(\\d+)(?:\\s*(?:-|–|—|\\.\\.|đến|to)\\s*L?(\\d+))?$")

    private const val RULES = "Mỗi lượt trả lời ĐÚNG MỘT hành động ở đầu dòng (viết hoa):\n" +
        "PLAN <kế hoạch ngắn>\nNEW <tên dự án mới> (chỉ bước đầu, sau PLAN)\nMKDIR <thư mục con>\nTEST python hoặc TEST node\nLIST <thư mục>\nREAD <tệp> <từ>-<đến>\nFIND <chữ cần tìm>\n" +
        "EDIT <tệp> <từ>-<đến> rồi khối ``` chứa các dòng mới thay cho các dòng đó\n" +
        "CREATE <tệp> rồi khối ``` chứa nội dung tệp mới\n" +
        "Đường dẫn tính từ thư mục dự án. Phải READ đúng các dòng trước khi EDIT; mỗi lần chỉ sửa ít dòng. " +
        "Nếu tạo dự án: PLAN rồi NEW trước khi tạo tệp. TEST chạy bộ kiểm thử thực, nếu lỗi hãy READ/EDIT rồi TEST lại. " +
        "Không tự nhận PASS nếu chưa chạy. Khi xong: trả lời tiếng Việt, KHÔNG kèm hành động."

    /** A05.20: the same protocol on a GitHub repository; edits are kept in the app until the user sends them. */
    const val GITHUB_RULES = "Mỗi lượt trả lời ĐÚNG MỘT hành động ở đầu dòng (viết hoa):\n" +
        "PLAN <kế hoạch ngắn>\nLIST <thư mục>\nREAD <tệp> <từ>-<đến>\nFIND <chữ cần tìm>\n" +
        "EDIT <tệp> <từ>-<đến> rồi khối ``` chứa các dòng mới thay cho các dòng đó\n" +
        "CREATE <tệp> rồi khối ``` chứa nội dung tệp mới\n" +
        "Đường dẫn tính từ gốc kho. Phải READ đúng các dòng trước khi EDIT; mỗi lần chỉ sửa ít dòng. Không sửa .github/. " +
        "Thay đổi được giữ lại, người dùng duyệt rồi gửi lên GitHub; GitHub tự build APK sau khi gửi. " +
        "Không tự nhận đã kiểm thử. Khi xong: tóm tắt thay đổi bằng tiếng Việt, KHÔNG kèm hành động."

    fun githubFirstPrompt(task: String, project: String, view: String): String {
        val head = "Bạn là trợ lý lập trình, tự đọc và sửa kho GitHub ${project.take(120)}.\nNhiệm vụ: ${task.take(300)}\n$GITHUB_RULES\nKho gồm:\n"
        return head + view.take(maxOf(0, LIMIT - head.length))
    }

    /** The action in a reply, or null when the reply is a final answer. */
    fun parse(reply: String): ProjectAction? {
        val m = ACTION.find(reply) ?: return null
        val verb = m.groupValues[1]
        val arg = m.groupValues[2].trim().trim('`', '"', '\'', '*').trim()
        fun code(): String? {
            BLOCK.find(reply, m.range.last + 1)?.let { return it.groupValues[1].trimEnd('\n') }
            // The action line itself inside the block: take what follows it up to the closing fence.
            if (Regex("```").findAll(reply.substring(0, m.range.first)).count() % 2 == 1) {
                val rest = reply.substring(minOf(reply.length, m.range.last + 2))
                val end = rest.indexOf("```")
                if (end >= 0) return rest.substring(0, end).trimEnd('\n')
            }
            return null
        }
        return when (verb) {
            "PLAN" -> if (arg.isBlank()) ProjectAction.Invalid("PLAN cần kế hoạch.") else ProjectAction.Plan(arg.take(300))
            "NEW" -> if (arg.matches(Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,63}"))) ProjectAction.NewProject(arg) else ProjectAction.Invalid("NEW cần một tên dự án (chữ, số, _ hoặc -).")
            "MKDIR" -> if (arg.isBlank()) ProjectAction.Invalid("MKDIR cần thư mục con.") else ProjectAction.Mkdir(arg)
            "TEST" -> if (testCommand(arg) != null) ProjectAction.Test(arg) else ProjectAction.Invalid("TEST chỉ hỗ trợ python hoặc node.")
            "LIST" -> ProjectAction.ListDir(arg.ifEmpty { "." })
            "FIND" -> if (arg.isEmpty()) ProjectAction.Invalid("FIND cần chữ cần tìm.") else ProjectAction.Find(arg.take(100))
            "READ" -> {
                if (arg.isEmpty()) return ProjectAction.Invalid("READ cần tên tệp.")
                val r = RANGE.find(arg)
                if (r != null && r.groupValues[2].toIntOrNull() == null) return ProjectAction.Invalid("Số dòng READ không hợp lệ.")
                if (r == null || r.groupValues[1].isBlank()) ProjectAction.Read(arg, null, null)
                else ProjectAction.Read(r.groupValues[1].trim(), r.groupValues[2].toInt(), r.groupValues[3].toIntOrNull())
            }
            "EDIT" -> {
                val r = RANGE.find(arg) ?: return ProjectAction.Invalid("EDIT cần dạng: EDIT <tệp> <từ>-<đến> rồi khối ```.")
                val from = r.groupValues[2].toIntOrNull() ?: return ProjectAction.Invalid("Số dòng EDIT không hợp lệ."); val to = r.groupValues[3].toIntOrNull() ?: from
                if (r.groupValues[1].isBlank() || from < 1 || to < from) return ProjectAction.Invalid("Số dòng EDIT không hợp lệ.")
                val code = code() ?: return ProjectAction.Invalid("EDIT cần khối ``` chứa các dòng mới.")
                ProjectAction.Edit(r.groupValues[1].trim(), from, to, code)
            }
            else -> {
                if (arg.isEmpty()) return ProjectAction.Invalid("CREATE cần tên tệp.")
                val code = code() ?: return ProjectAction.Invalid("CREATE cần khối ``` chứa nội dung tệp.")
                ProjectAction.Create(arg, code)
            }
        }
    }

    /** Fixed profiles; never run model-generated arbitrary shell in project mode. */
    fun testCommand(profile: String): String? = when (profile) {
        "python" -> "python -B -m unittest discover -v"
        "node" -> "node --test"
        else -> null
    }

    fun testStatus(result: RunResult, profile: String): String = when {
        result.error != null || result.timedOut || result.stopped || result.exit == null -> "CHƯA HOÀN TẤT"
        // Python 3.12+: unittest exits 5 when it finds no tests; that is a missing test, not a failure.
        profile == "python" && result.exit == 5 -> "CHƯA CÓ KIỂM THỬ"
        result.exit != 0 -> "FAIL"
        profile == "python" && !Regex("Ran [1-9]\\d* tests?").containsMatchIn(result.output) -> "CHƯA CÓ KIỂM THỬ"
        profile == "node" && !Regex("(?m)^# tests [1-9]\\d*\\s*$").containsMatchIn(result.output) -> "CHƯA CÓ KIỂM THỬ"
        else -> "PASS"
    }

    /** Absolute path for [path] inside [root] ("~" is [home]); null when it would leave the project folder. */
    fun resolve(root: String, home: String, path: String): String? {
        val r = root.trimEnd('/').ifEmpty { "/" }
        val p = path.trim()
        val joined = when {
            p == "~" || p.startsWith("~/") -> home.trimEnd('/') + p.substring(1)
            p.startsWith("/") -> p
            else -> "$r/$p"
        }
        val parts = ArrayDeque<String>()
        for (s in joined.split('/')) when (s) {
            "", "." -> {}
            ".." -> if (parts.isEmpty()) return null else parts.removeLast()
            else -> parts.addLast(s)
        }
        val abs = "/" + parts.joinToString("/")
        return abs.takeIf { it == r || it.startsWith(if (r == "/") "/" else "$r/") }
    }

    fun relative(root: String, abs: String): String = abs.removePrefix(root.trimEnd('/')).trimStart('/').ifEmpty { "." }

    fun firstPrompt(task: String, project: String, view: String): String {
        val head = "Bạn là trợ lý lập trình, tự đọc và sửa dự án ${project.take(120)} trên điện thoại (Termux).\nNhiệm vụ: ${task.take(300)}\n$RULES\nThư mục dự án gồm:\n"
        return head + view.take(maxOf(0, LIMIT - head.length))
    }

    fun wantsResume(text: String): Boolean = text.trim().trimEnd('.', '!', '?').lowercase() in
        setOf("tiếp", "tiếp tục", "làm tiếp", "làm tiếp đi", "tiếp tục dự án", "tiếp tục công việc", "continue", "resume")

    fun resumePrompt(checkpoint: ProjectCheckpoint, project: String, view: String): String {
        val head = "Tiếp tục dự án ${project.take(120)}. Nhiệm vụ: ${checkpoint.task.take(300)}\n$RULES\n" +
            "Không dùng NEW: dự án đã tồn tại. READ lại trước EDIT. Kiểm thử lại nếu cần.\n" +
            "Tiến độ đã lưu (đọc lại tệp để xác minh): ${checkpoint.progress()}\n" + checkpoint.recent.takeLast(3).joinToString("\n") { it.take(80) } +
            "\nKiểm thử lần trước: ${checkpoint.verification.take(80)}\nThư mục hiện tại:\n"
        return (head + view.take(maxOf(0, LIMIT - head.length))).take(LIMIT)
    }

    /** The next turn: the task, what was done, and what the last step showed (cut to fit). */
    fun nextPrompt(task: String, project: String, done: List<String>, view: String, stepsLeft: Int, writesLeft: Int, base: String = RULES): String {
        val rules = when {
            stepsLeft <= 0 -> "Đã hết lượt: trả lời kết quả bằng tiếng Việt, không kèm hành động."
            writesLeft <= 0 -> "$base\nKhông được sửa thêm (đã dùng hết lượt sửa)."
            else -> base
        }
        val history = done.dropLast(1).takeLast(5).joinToString("\n") { "- " + it.take(75) }
        val head = "Dự án ${project.take(120)}. Nhiệm vụ: ${task.take(300)}\n$rules\n" +
            (if (history.isNotEmpty()) "Đã làm:\n$history\n" else "") +
            "Kết quả bước vừa rồi (${done.lastOrNull().orEmpty().take(90)}):\n```\n"
        val tail = "\n```\nCòn $stepsLeft lượt."
        return head + view.take(maxOf(0, LIMIT - head.length - tail.length)) + tail
    }

    fun listingView(listing: FsListing, root: String): String {
        val shown = listing.entries.filter { !it.name.startsWith(".") }
        val sb = StringBuilder("${relative(root, listing.path)}/ (${shown.size} mục)\n")
        var count = 0
        for (e in shown) {
            val line = if (e.isDir) e.name + "/" else e.name + " " + size(e.size)
            if (sb.length + line.length + 1 > VIEW_CHARS) break
            sb.append(line).append('\n'); count++
        }
        if (count < shown.size) sb.append("… còn ${shown.size - count} mục")
        return sb.toString().trimEnd()
    }

    /** Numbered lines from [from] (1-based) up to [to] or until the view is full; returns the view and the last line shown. */
    fun readView(text: String, from: Int?, to: Int?): Pair<String, Int> {
        val lines = CodeEdit.lines(text)
        val start = (from ?: 1).coerceAtLeast(1)
        if (start > lines.size) return "Tệp chỉ có ${lines.size} dòng." to lines.size
        val end = (to ?: lines.size).coerceIn(start, lines.size)
        val sb = StringBuilder()
        var last = start - 1
        for (i in start..end) {
            val l = lines[i - 1].let { if (it.length > 300) it.take(300) + "…" else it }
            val row = "$i| $l\n"
            if (sb.isNotEmpty() && sb.length + row.length > VIEW_CHARS) break
            sb.append(row); last = i
        }
        val more = if (last < lines.size) "… (tệp có ${lines.size} dòng; đọc tiếp: READ từ ${last + 1})" else "(hết tệp, ${lines.size} dòng)"
        return (sb.toString() + more) to last
    }

    fun findView(result: FsSearch, root: String): String {
        if (result.names.isEmpty() && result.hits.isEmpty()) return "Không thấy kết quả."
        val sb = StringBuilder()
        if (result.names.isNotEmpty()) sb.append("Tên tệp: ").append(result.names.take(8).joinToString(", ") { relative(root, it) }).append('\n')
        for (h in result.hits) {
            val row = "${relative(root, h.path)}:${h.line}: ${h.text.take(120)}\n"
            if (sb.length + row.length > VIEW_CHARS) { sb.append("… còn kết quả khác, tìm cụ thể hơn"); break }
            sb.append(row)
        }
        return sb.toString().trimEnd()
    }

    /** What the model sees after a write: the new lines with their numbers. */
    fun writtenView(newText: String, from: Int, count: Int): String {
        val total = CodeEdit.lines(newText).size
        val (view, _) = readView(newText, maxOf(1, from - 1), minOf(total, from + count))
        return "Đã ghi (có sao lưu). Tệp giờ có $total dòng. Quanh chỗ sửa:\n$view"
    }

    /** One line for the chat and for "Đã làm". */
    fun label(a: ProjectAction, root: String, home: String): String {
        fun rel(p: String) = resolve(root, home, p)?.let { relative(root, it) } ?: p
        return when (a) {
            is ProjectAction.Plan -> "Kế hoạch: ${a.description}"
            is ProjectAction.NewProject -> "Tạo dự án mới ${a.name}"
            is ProjectAction.Mkdir -> "Tạo thư mục ${rel(a.path)}"
            is ProjectAction.Test -> "Kiểm thử ${a.profile}"
            is ProjectAction.ListDir -> "Xem thư mục ${rel(a.path)}"
            is ProjectAction.Read -> "Đọc ${rel(a.path)}" + (a.from?.let { f -> " dòng $f" + (a.to?.let { "–$it" } ?: "") } ?: "")
            is ProjectAction.Find -> "Tìm \"${a.query}\""
            is ProjectAction.Edit -> "Sửa ${rel(a.path)} dòng ${a.from}–${a.to}"
            is ProjectAction.Create -> "Tạo ${rel(a.path)}"
            is ProjectAction.Invalid -> "Hành động không hợp lệ"
        }
    }

    /** A diff as a chat code block (at most 40 lines). */
    fun diffBlock(diff: List<CodeEdit.DiffLine>): String {
        val rows = diff.filter { it.kind != ' ' || diff.size <= 40 }.take(40).joinToString("\n") {
            (if (it.kind == ' ') "  " else "${it.kind} ") + it.text
        }
        val more = if (diff.count { it.kind != ' ' } > 40) "\n… (còn nữa)" else ""
        return "```diff\n$rows$more\n```"
    }

    private fun size(b: Long) = if (b < 1024) "$b B" else if (b < 1_048_576) "%.1f KB".format(b / 1024.0) else "%.1f MB".format(b / 1_048_576.0)
}

/**
 * Runs [ProjectAgent] turns: asks the model, carries out its action through the gateway, sends back what it saw.
 * Reads need no confirmation; each write goes through [confirm] (diff), is checked against the hash the AI read, and is backed up.
 */
internal class ProjectRunner(
    private val files: ProjectFiles,
    private val ask: suspend (prompt: String) -> AssistantReply,
    private val confirm: suspend (path: String, diff: List<CodeEdit.DiffLine>, isNew: Boolean) -> Boolean,
    private val say: (text: String, source: String) -> Unit,
    private val canRead: () -> Boolean = { true },
    private val runTest: suspend (command: String, root: String) -> RunResult? = { _, _ -> RunResult(error = "Chưa bật kiểm thử qua Terminal.") },
    private val onCheckpoint: (ProjectCheckpoint) -> Unit = {},
    private val autoVerify: Boolean = false,
    private val requireNewFolder: Boolean = false,
    private val observe: (String, List<FsEntry>) -> String = { _, _ -> "" }
) {
    private val io = kotlinx.coroutines.Dispatchers.IO
    private suspend fun <T> gw(block: () -> T): T = kotlinx.coroutines.withContext(io) { block() }

    /** The model's final answer, or null when the run stopped early (the reason was already said). */
    suspend fun run(task: String, startPath: String, resume: ProjectCheckpoint? = null, explore: Boolean = false): AssistantReply? {
        if (!canRead()) { say("Quyền đọc tệp đã tắt.", "Dự án"); return null }
        val setupHint = "\n\nTrong Termux chạy:\n```bash\nai-on --update --allow-run\n```"
        val start = try { gw { files.list(startPath) } } catch (e: FsException) {
            say(e.message.orEmpty() + if (e.setup) setupHint else "", "Dự án"); return null
        }
        if (resume != null && start.path != resume.root) {
            say("Thư mục dự án đã đổi đường dẫn. Mở dự án lại trong Kho mã.", "Dự án"); return null
        }
        var root = start.path; val home = start.home
        var project = LocalFiles.label(root, home)
        // Read the folder first (no model): what kind of code it is, main files, tests.
        val scan = ProjectScan.of(start.entries)
        val known = scan.summary(project)
        if (resume == null) {
            if (explore && !scan.hasCode) {
                say("$known\nMở đúng thư mục dự án trong **Kho mã → Bộ nhớ máy** rồi gõ lại.", "Dự án"); return null
            }
            say("Đã đọc thư mục: $known", "Dự án")
        }
        val steps = resume?.steps?.takeIf { it.isNotEmpty() } ?: Milestone.plan(task, requireNewFolder)
        val finished = resume?.done.orEmpty().toMutableSet().apply {
            add(Milestone.SCAN)
            remove(Milestone.CHECK) // prior tests do not validate this run
        }
        val index = start.entries.toMutableList()
        val memory = if (root == home || requireNewFolder) "" else observe(root, index)
        val plan = if (autoVerify) "Các bước: " + steps.joinToString(" → ") { it.label } + "\n" else ""
        val listing = "Nhận diện: $known\n" + plan + memory + ProjectAgent.listingView(start, root)
        var prompt = if (resume == null) ProjectAgent.firstPrompt(task, project, listing) else ProjectAgent.resumePrompt(resume, project, listing)
        val done = mutableListOf<String>()
        val seen = mutableMapOf<String, String>()   // file -> hash when the AI last read or wrote it
        var writes = 0
        var tests = 0
        var lastTest: String? = null
        var changedSinceTest = false
        var newProject = resume != null
        var profile = scan.testCommand
        var changedCode = false
        var repairHint = ""
        var reminderSent = false
        fun verification(): String = if (lastTest == null) "CHƯA KIỂM THỬ TRONG LƯỢT NÀY" else if (changedSinceTest) "ĐÃ SỬA SAU KIỂM THỬ — cần chạy lại" else lastTest!!
        fun checkpoint() {
            if (requireNewFolder && !newProject) return
            onCheckpoint(ProjectCheckpoint(root, task.take(300), (resume?.recent.orEmpty() + done).takeLast(8), verification(), steps, finished.toSet()))
        }
        checkpoint()
        var plans = 0
        var nudged = false
        var lastLabel = ""
        var repeats = 0
        while (true) {
            if (!canRead()) { say("Quyền đọc tệp đã tắt, AI dừng.", "Dự án"); return null }
            val reply = ask(prompt)
            val noModel = reply.source == "Bộ nhớ" || reply.source == "Cục bộ"
            val budget = !noModel && done.size < ProjectAgent.MAX_STEPS
            val proposed = if (budget) ProjectAgent.parse(reply.text) else null
            val verify = autoVerify && budget && tests < ProjectAgent.MAX_TESTS && root != home && changedCode
            val action = when {
                requireNewFolder && !newProject && proposed != null &&
                    proposed !is ProjectAction.Plan && proposed !is ProjectAction.NewProject ->
                    ProjectAction.Invalid("Phải tạo thư mục mới bằng NEW trước. Không làm việc ngay trong thư mục nhà.")
                proposed != null -> proposed
                verify && changedSinceTest && profile != null -> ProjectAction.Test(profile)
                verify && !reminderSent && lastTest == "FAIL" && !changedSinceTest -> {
                    reminderSent = true
                    prompt = ProjectAgent.nextPrompt(task, project, done,
                        "Chưa xong. Kiểm thử thất bại. READ tệp lỗi, EDIT rồi TEST lại.\n$repairHint",
                        ProjectAgent.MAX_STEPS - done.size, ProjectAgent.MAX_WRITES - writes)
                    continue
                }
                else -> null
            }
            if (action == null && budget && !nudged && plans > 0 && done.size == plans && writes == 0) {
                // A05.35: a small model writes a plan, then answers in prose ("Tiếp tục thực hiện.") and the turn ends with
                // nothing done. Ask once for a real step.
                nudged = true
                prompt = ProjectAgent.nextPrompt(task, project, done,
                    "Bạn mới lập kế hoạch, chưa làm bước nào. Trả lời bằng ĐÚNG MỘT hành động theo định dạng (ví dụ LIST . hoặc READ <tệp>), không viết lời giải thích.",
                    ProjectAgent.MAX_STEPS - done.size, ProjectAgent.MAX_WRITES - writes)
                continue
            }
            if (action == null) {
                if (requireNewFolder && !newProject) return reply.copy(text = "Chưa tạo được thư mục dự án. Không ghi tệp.")
                val state = verification()
                checkpoint()
                val end = if (done.size >= ProjectAgent.MAX_STEPS) "Đã hết giới hạn bước." else "Đã kết thúc lượt."
                val summary = if (autoVerify && changedCode && state != "PASS")
                    "Thay đổi chưa được xác minh. Gõ **tiếp tục** để kiểm tra lại." else reply.text
                return reply.copy(text = summary + "\n\nTiến độ: ${done.size} bước, $writes thay đổi, $tests lần kiểm thử. $end\nKết quả xác minh: $state.")
            }
            if (!canRead()) { say("Quyền đọc tệp đã tắt, AI dừng.", "Dự án"); return null }
            val label = ProjectAgent.label(action, root, home)
            // A small model can repeat one step forever ("Kế hoạch: …" x24): stop after the third identical step.
            // Tests have their own limit (MAX_TESTS), so only other steps count here.
            repeats = if (action !is ProjectAction.Test && label == lastLabel) repeats + 1 else 1
            lastLabel = label
            if (repeats >= ProjectAgent.MAX_REPEATS) {
                checkpoint()
                return reply.copy(text = "AI lặp lại cùng một bước ($label) ${ProjectAgent.MAX_REPEATS} lần nên mình dừng để không tốn thời gian.\n" +
                    "Mô hình hiện tại quá nhỏ cho việc này: nhập mô hình **Lập trình** (Qwen3.5 9B) ở Cài đặt, hoặc giao việc cụ thể hơn.\n\n" +
                    "Tiến độ: ${done.size} bước, $writes thay đổi, $tests lần kiểm thử.\nKết quả xác minh: ${verification()}.")
            }
            var stop = false
            var wrote = false
            fun inside(p: String) = ProjectAgent.resolve(root, home, p)
            val outside = "Chỉ làm việc trong thư mục dự án."
            val view: String = try {
                when (action) {
                    is ProjectAction.Plan -> if (++plans == 1) "Kế hoạch đã ghi trong cuộc trò chuyện. Tiếp tục thực hiện."
                        else "ĐÃ CÓ KẾ HOẠCH, KHÔNG viết PLAN nữa. Làm ngay bước tiếp theo: " +
                            (if (requireNewFolder && !newProject) "NEW <tên-ngắn>." else "LIST . hoặc READ <tệp> hoặc CREATE <tệp>.")
                    is ProjectAction.NewProject, is ProjectAction.Mkdir -> {
                        val isNew = action is ProjectAction.NewProject
                        val path = if (action is ProjectAction.NewProject) action.name else (action as ProjectAction.Mkdir).path
                        val abs = inside(path)
                        when {
                            writes >= ProjectAgent.MAX_WRITES -> "Hết lượt thay đổi."
                            isNew && (newProject || (!requireNewFolder && done.any { !it.startsWith("Kế hoạch:") })) -> "NEW chỉ dùng đầu nhiệm vụ, sau PLAN."
                            abs == null || abs == root -> outside
                            !confirm(ProjectAgent.relative(root, abs) + "/", CodeEdit.diff("", "Tạo thư mục mới"), true) -> {
                                stop = true; say("Bạn đã bỏ qua việc tạo thư mục.", "Dự án"); ""
                            }
                            else -> {
                                val created = gw { files.mkdir(root, ProjectAgent.relative(root, abs)) }
                                writes++; wrote = true; changedSinceTest = true
                                say("Đã tạo thư mục $created", "Dự án")
                                if (isNew) {
                                    root = created; project = LocalFiles.label(root, home); newProject = true
                                    seen.clear(); profile = null
                                    finished += Milestone.FOLDER
                                    index.clear()
                                }
                                "Đã tạo thư mục. Thư mục làm việc: $project."
                            }
                        }
                    }
                    is ProjectAction.Test -> {
                        if (autoVerify && root == home) "Hãy chọn thư mục dự án riêng để kiểm thử."
                        else if (tests >= ProjectAgent.MAX_TESTS) "Hết lượt kiểm thử."
                        else {
                            val command = ProjectAgent.testCommand(action.profile)!!
                            val result = runTest(command, root)
                            if (result == null) { stop = true; say("Bạn đã bỏ qua kiểm thử.", "Dự án"); "" }
                            else {
                                tests++
                                val status = ProjectAgent.testStatus(result, action.profile)
                                lastTest = status; changedSinceTest = false
                                if (status == "PASS") finished += Milestone.CHECK else finished -= Milestone.CHECK
                                profile = action.profile
                                repairHint = result.output.takeLast(650)
                                reminderSent = false
                                say("Kiểm thử ${action.profile}: $status (mã thoát: ${result.exit ?: "—"})", "Dự án")
                                "$status (mã thoát: ${result.exit ?: "—"})\n" +
                                    (if (status != "CHƯA CÓ KIỂM THỬ") "" else if (action.profile == "python")
                                        "Dự án chưa có bài kiểm thử: CREATE test_<tên>.py (unittest, không nhập bàn phím) rồi TEST python lại.\n"
                                    else "Dự án chưa có bài kiểm thử: CREATE <tên>.test.js (node:test) rồi TEST node lại.\n") +
                                    (result.error ?: result.output).takeLast(850)
                            }
                        }
                    }
                    is ProjectAction.Invalid -> action.problem
                    is ProjectAction.ListDir -> inside(action.path)?.let { abs -> ProjectAgent.listingView(gw { files.list(abs) }, root) } ?: outside
                    is ProjectAction.Read -> inside(action.path)?.let { abs ->
                        val f = gw { files.read(abs) }
                        if (f.text == null) (if (f.binary) "Tệp nhị phân, không đọc được." else "Tệp quá lớn (trên 1 MB).")
                        else { seen[abs] = f.sha; ProjectAgent.readView(f.text, action.from, action.to).first }
                    } ?: outside
                    is ProjectAction.Find -> ProjectAgent.findView(gw { files.search(root, action.query) }, root)
                    is ProjectAction.Edit -> inside(action.path)?.let { abs ->
                        val f = if (writes < ProjectAgent.MAX_WRITES && seen[abs] != null) gw { files.read(abs) } else null
                        val text = f?.text
                        val total = text?.let { CodeEdit.lines(it).size } ?: 0
                        when {
                            writes >= ProjectAgent.MAX_WRITES -> "Hết lượt sửa trong câu hỏi này."
                            seen[abs] == null -> "Hãy READ các dòng cần sửa trước khi EDIT."
                            f == null || text == null -> "Không sửa được tệp này."
                            seen[abs] != f.sha -> "Tệp vừa thay đổi sau lần đọc. READ lại rồi sửa."
                            action.from > total + 1 -> "Tệp chỉ có $total dòng."
                            else -> {
                                val updated = CodeEdit.apply(text, action.from..action.to, action.code)
                                val rel = ProjectAgent.relative(root, abs)
                                val diff = CodeEdit.diff(text, updated)
                                when {
                                    updated == text -> "Không có thay đổi."
                                    !confirm(rel, diff, false) -> { say("Bạn đã bỏ qua thay đổi ở $rel, AI dừng tại đây.", "Dự án"); stop = true; "" }
                                    else -> {
                                        val (sha, backup) = gw { files.write(abs, updated, f.sha) }
                                        seen[abs] = sha; writes++; wrote = true
                                        say("**Đã sửa** `$rel` dòng ${action.from}–${action.to}\n" + ProjectAgent.diffBlock(diff) +
                                            (if (backup.isNotEmpty()) "\nBản cũ: `" + LocalFiles.label(backup, home) + "`" else ""), reply.source + " • Dự án")
                                        ProjectAgent.writtenView(updated, action.from, CodeEdit.lines(action.code).size)
                                    }
                                }
                            }
                        }
                    } ?: outside
                    is ProjectAction.Create -> inside(action.path)?.let { abs ->
                        val rel = ProjectAgent.relative(root, abs)
                        val diff = CodeEdit.diff("", action.code)
                        when {
                            writes >= ProjectAgent.MAX_WRITES -> "Hết lượt sửa trong câu hỏi này."
                            !confirm(rel, diff, true) -> { say("Bạn đã bỏ qua việc tạo $rel, AI dừng tại đây.", "Dự án"); stop = true; "" }
                            else -> try {
                                val (sha, _) = gw { files.write(abs, action.code, "") }
                                seen[abs] = sha; writes++; wrote = true
                                say("**Đã tạo** `$rel`\n" + ProjectAgent.diffBlock(diff), reply.source + " • Dự án")
                                "Đã tạo $rel (${CodeEdit.lines(action.code).size} dòng)."
                            } catch (e: FsException) {
                                if (e.message.orEmpty().contains("nơi khác")) "Tệp $rel đã có: READ rồi EDIT thay vì CREATE." else throw e
                            }
                        }
                    } ?: outside
                }
            } catch (e: FsException) {
                if (e.setup) { say(e.message.orEmpty() + setupHint, "Dự án"); return null }
                "Lỗi: " + e.message
            }
            if (stop) return null
            if (wrote) {
                changedSinceTest = true
                finished -= Milestone.CHECK
                val path = when (action) {
                    is ProjectAction.Create -> action.path
                    is ProjectAction.Edit -> action.path
                    else -> null
                }
                if (path != null) {
                    val name = path.substringAfterLast('/')
                    val entry = FsEntry(name, path, false, 0)
                    finished += Milestone.written(name)
                    val relative = ProjectAgent.relative(root, inside(path) ?: root)
                    if (relative.isNotBlank() && root != home) {
                        val top = relative.substringBefore('/')
                        if (index.none { it.name == top }) index += FsEntry(top, top, '/' in relative, 0)
                        observe(root, index)
                    }
                    profile = ProjectScan.of(listOf(entry)).testCommand ?: profile
                    if (!name.endsWith(".md", ignoreCase = true)) changedCode = true
                }
            }
            val explain = action is ProjectAction.Edit || action is ProjectAction.Create || action is ProjectAction.Invalid || view.startsWith("Lỗi") || view == outside
            if (!wrote) say(label + if (explain) ": " + view.take(200) else "", reply.source + " • Dự án")
            val failedWrite = !wrote && (action is ProjectAction.Edit || action is ProjectAction.Create ||
                action is ProjectAction.NewProject || action is ProjectAction.Mkdir)
            done += (if (failedWrite) "Chưa ghi: " else "") + label + (if (action is ProjectAction.Find) " → " + view.lineSequence().count() + " dòng kết quả" else if (action is ProjectAction.Test) " → " + view.lineSequence().firstOrNull().orEmpty() else "")
            checkpoint()
            prompt = ProjectAgent.nextPrompt(task, project, done, view, ProjectAgent.MAX_STEPS - done.size, ProjectAgent.MAX_WRITES - writes)
        }
    }
}
