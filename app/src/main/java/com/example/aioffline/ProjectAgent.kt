package com.example.aioffline

/** One step the model asks for while it works on a project by itself. Paths are as the model wrote them. */
internal sealed class ProjectAction {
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
    const val MAX_STEPS = 10
    const val MAX_WRITES = 3
    const val VIEW_CHARS = 900
    private const val LIMIT = 1990

    private val ACTION = Regex("(?m)^[ \\t>*`#-]*(LIST|READ|FIND|EDIT|CREATE)\\b[*`:]*[ \\t]*(.*)$")
    private val BLOCK = Regex("```[^\\n`]*\\n([\\s\\S]*?)```")
    private val RANGE = Regex("^(.*?)(?:[: \\t]+|#L?)(\\d+)(?:\\s*(?:-|–|—|\\.\\.|đến|to)\\s*L?(\\d+))?$")

    private const val RULES = "Mỗi lượt trả lời ĐÚNG MỘT hành động ở đầu dòng (viết hoa):\n" +
        "LIST <thư mục>\nREAD <tệp> <từ>-<đến>\nFIND <chữ cần tìm>\n" +
        "EDIT <tệp> <từ>-<đến> rồi khối ``` chứa các dòng mới thay cho các dòng đó\n" +
        "CREATE <tệp> rồi khối ``` chứa nội dung tệp mới\n" +
        "Đường dẫn tính từ thư mục dự án. Phải READ đúng các dòng trước khi EDIT; mỗi lần chỉ sửa ít dòng. " +
        "Khi xong hoặc đã đủ thông tin: trả lời bằng tiếng Việt, KHÔNG kèm hành động."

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
            "LIST" -> ProjectAction.ListDir(arg.ifEmpty { "." })
            "FIND" -> if (arg.isEmpty()) ProjectAction.Invalid("FIND cần chữ cần tìm.") else ProjectAction.Find(arg.take(100))
            "READ" -> {
                if (arg.isEmpty()) return ProjectAction.Invalid("READ cần tên tệp.")
                val r = RANGE.find(arg)
                if (r == null || r.groupValues[1].isBlank()) ProjectAction.Read(arg, null, null)
                else ProjectAction.Read(r.groupValues[1].trim(), r.groupValues[2].toInt(), r.groupValues[3].toIntOrNull())
            }
            "EDIT" -> {
                val r = RANGE.find(arg) ?: return ProjectAction.Invalid("EDIT cần dạng: EDIT <tệp> <từ>-<đến> rồi khối ```.")
                val from = r.groupValues[2].toInt(); val to = r.groupValues[3].toIntOrNull() ?: from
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
        val head = "Bạn là trợ lý lập trình, tự đọc và sửa dự án $project trên điện thoại (Termux).\nNhiệm vụ: ${task.take(300)}\n$RULES\nThư mục dự án gồm:\n"
        return head + view.take(maxOf(200, LIMIT - head.length))
    }

    /** The next turn: the task, what was done, and what the last step showed (cut to fit). */
    fun nextPrompt(task: String, project: String, done: List<String>, view: String, stepsLeft: Int, writesLeft: Int): String {
        val rules = when {
            stepsLeft <= 0 -> "Đã hết lượt: trả lời kết quả bằng tiếng Việt, không kèm hành động."
            writesLeft <= 0 -> "$RULES\nKhông được sửa thêm (đã dùng hết lượt sửa)."
            else -> RULES
        }
        val history = done.dropLast(1).takeLast(6).joinToString("\n") { "- " + it.take(90) }
        val head = "Dự án $project. Nhiệm vụ: ${task.take(300)}\n$rules\n" +
            (if (history.isNotEmpty()) "Đã làm:\n$history\n" else "") +
            "Kết quả bước vừa rồi (${done.lastOrNull().orEmpty().take(90)}):\n```\n"
        val tail = "\n```\nCòn $stepsLeft lượt."
        return head + view.take(maxOf(150, LIMIT - head.length - tail.length)) + tail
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
    private val files: LocalFiles,
    private val ask: suspend (prompt: String) -> AssistantReply,
    private val confirm: suspend (path: String, diff: List<CodeEdit.DiffLine>, isNew: Boolean) -> Boolean,
    private val say: (text: String, source: String) -> Unit,
    private val canRead: () -> Boolean = { true }
) {
    private val io = kotlinx.coroutines.Dispatchers.IO
    private suspend fun <T> gw(block: () -> T): T = kotlinx.coroutines.withContext(io) { block() }

    /** The model's final answer, or null when the run stopped early (the reason was already said). */
    suspend fun run(task: String, startPath: String): AssistantReply? {
        val setupHint = "\n\nTrong Termux chạy:\n```bash\nai-on --update --allow-run\n```"
        val start = try { gw { files.list(startPath) } } catch (e: FsException) {
            say(e.message.orEmpty() + if (e.setup) setupHint else "", "Dự án"); return null
        }
        val root = start.path; val home = start.home
        val project = LocalFiles.label(root, home)
        var prompt = ProjectAgent.firstPrompt(task, project, ProjectAgent.listingView(start, root))
        val done = mutableListOf<String>()
        val seen = mutableMapOf<String, String>()   // file -> hash when the AI last read or wrote it
        var writes = 0
        while (true) {
            val reply = ask(prompt)
            val noModel = reply.source == "Bộ nhớ" || reply.source == "Cục bộ"
            val action = if (noModel || done.size >= ProjectAgent.MAX_STEPS) null else ProjectAgent.parse(reply.text)
            if (action == null) return reply
            if (!canRead()) { say("Quyền đọc tệp đã tắt, AI dừng.", "Dự án"); return null }
            val label = ProjectAgent.label(action, root, home)
            var stop = false
            var wrote = false
            fun inside(p: String) = ProjectAgent.resolve(root, home, p)
            val outside = "Chỉ làm việc trong thư mục dự án."
            val view: String = try {
                when (action) {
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
            val explain = action is ProjectAction.Edit || action is ProjectAction.Create || action is ProjectAction.Invalid || view.startsWith("Lỗi") || view == outside
            if (!wrote) say(label + if (explain) ": " + view.take(200) else "", reply.source + " • Dự án")
            done += label + (if (action is ProjectAction.Find) " → " + view.lineSequence().count() + " dòng kết quả" else "")
            prompt = ProjectAgent.nextPrompt(task, project, done, view, ProjectAgent.MAX_STEPS - done.size, ProjectAgent.MAX_WRITES - writes)
        }
    }
}
