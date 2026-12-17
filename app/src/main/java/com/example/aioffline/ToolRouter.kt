package com.example.aioffline

/** A05.33: which tool answers one message when several are on together ("Bật tất cả"). */
internal enum class ToolRoute { PROJECT, TERMINAL, AUTO, WEB, CHAT }

internal data class ToolSet(
    val auto: Boolean = false,
    val web: Boolean = false,
    val terminal: Boolean = false,
    val project: Boolean = false
) {
    val count: Int get() = listOf(auto, web, terminal, project).count { it }
}

internal object ToolRouter {
    // Folded words (ChatIntent.words: no marks, "dự án" -> "duan", "mà" never counts as "mã").
    private val PROJECT_WORDS = setOf(
        "ma", "code", "file", "tep", "duan", "project", "khoma", "ham", "script", "test", "build", "debug",
        "fix", "refactor", "readme", "sua", "xua", "edit", "bug", "class"
    )
    private val PROJECT_PHRASES = listOf(
        "kiem thu", "chay thu", "tinh nang", "giao dien", "tiep tuc", "lam tiep", "toi uu", "bien dich", "man hinh",
        "chinh sua", "bi loi", "co loi", "bao loi", "het loi", "loi nay", "loi khi", "loi o"
    )
    private val FILE = Regex("\\.(py|kt|kts|js|ts|html|css|java|json|md|gradle|xml|sh)\\b")
    private val TERMINAL_WORDS = setOf(
        "lenh", "terminal", "termux", "pkg", "apt", "pip", "pip3", "npm", "git", "ls", "cd", "curl", "wget",
        "chmod", "bash", "shell", "ping"
    )
    private val TERMINAL_PHRASES = listOf(
        "dung luong", "bo nho may", "thu muc nha", "kiem tra may", "thong tin may",
        "cai python", "cai node", "cai goi", "cai thu vien", "cai dat python", "cai dat node", "cai dat goi", "cai dat thu vien"
    )

    private fun joined(words: List<String>) = " " + words.joinToString(" ") + " "

    fun wantsProject(text: String): Boolean {
        val w = ChatIntent.words(text)
        val all = joined(w)
        return w.any { it in PROJECT_WORDS } || PROJECT_PHRASES.any { " $it " in all } ||
            FILE.containsMatchIn(text.lowercase()) || ProjectAgent.wantsResume(text)
    }

    fun wantsTerminal(text: String): Boolean {
        val w = ChatIntent.words(text)
        val all = joined(w)
        return w.any { it in TERMINAL_WORDS } || TERMINAL_PHRASES.any { " $it " in all }
    }

    /**
     * One tool on: it answers everything, as before. Several on: an explicit command goes to Terminal,
     * code and project work to the project AI, other questions to tự hành (Qwen + lookups), else the web, else chat.
     */
    fun route(text: String, tools: ToolSet): ToolRoute = when {
        tools.count <= 1 -> when {
            tools.project -> ToolRoute.PROJECT
            tools.terminal -> ToolRoute.TERMINAL
            tools.auto -> ToolRoute.AUTO
            tools.web -> ToolRoute.WEB
            else -> ToolRoute.CHAT
        }
        tools.terminal && wantsTerminal(text) -> ToolRoute.TERMINAL
        tools.project && wantsProject(text) -> ToolRoute.PROJECT
        tools.auto -> ToolRoute.AUTO
        tools.web -> ToolRoute.WEB
        else -> ToolRoute.CHAT
    }
}
