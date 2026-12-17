package com.example.aioffline

/**
 * Reads a project folder listing without any model: which language/kind of code it is,
 * its main files and whether it has tests. The app says this first ("Đã đọc thư mục: …")
 * and gives it to the AI, so even a small offline model starts from the right files.
 */
internal data class ProjectScan(
    val kinds: List<String>,
    val sourceFiles: Int,
    val keyFiles: List<String>,
    val hasTests: Boolean,
    val testCommand: String?,
    val other: String
) {
    val hasCode: Boolean get() = sourceFiles > 0 || keyFiles.any { it in MANIFESTS }

    /** One line for the chat and the AI prompt (≤ ~300 chars). */
    fun summary(project: String): String {
        if (!hasCode) return "Thư mục `$project` không có tệp mã nguồn" + (if (other.isNotBlank()) " (chỉ có $other)" else "") + "."
        val kind = kinds.joinToString(", ").ifEmpty { "mã" }
        val keys = keyFiles.take(5).joinToString(", ").ifEmpty { "—" }
        val tests = when {
            testCommand != null -> "có kiểm thử (TEST ${testCommand})"
            hasTests -> "có thư mục kiểm thử"
            else -> "chưa thấy kiểm thử"
        }
        return "`$project` là dự án $kind, $sourceFiles tệp mã; tệp chính: $keys; $tests."
    }

    companion object {
        private val MANIFESTS = setOf(
            "package.json", "requirements.txt", "pyproject.toml", "setup.py", "build.gradle", "build.gradle.kts",
            "settings.gradle", "settings.gradle.kts", "go.mod", "Cargo.toml", "CMakeLists.txt", "Makefile", "pom.xml"
        )
        private val LANG = linkedMapOf(
            "py" to "Python", "kt" to "Kotlin", "kts" to "Kotlin", "java" to "Java", "js" to "JavaScript", "mjs" to "JavaScript",
            "ts" to "TypeScript", "html" to "Web (HTML)", "css" to "Web (HTML)", "sh" to "Shell", "c" to "C", "h" to "C",
            "cpp" to "C++", "go" to "Go", "rs" to "Rust", "php" to "PHP", "rb" to "Ruby", "dart" to "Dart", "lua" to "Lua"
        )
        private val MAIN = Regex("^(main|app|index|server|cli|run|__main__|manage|game)\\.[a-z0-9]+$")
        private val TEST = Regex("^(test_.*\\.py|.*_test\\.(py|go)|.*\\.test\\.(js|ts|mjs)|.*Test\\.(kt|java))$")
        private val TEST_DIRS = setOf("test", "tests", "__tests__", "spec")
        private val SKIP_DIRS = setOf(".git", "node_modules", "__pycache__", "build", ".gradle", "venv", ".venv", "dist")

        fun of(entries: List<FsEntry>): ProjectScan {
            val files = entries.filter { !it.isDir }
            val dirs = entries.filter { it.isDir }.map { it.name }.filter { it !in SKIP_DIRS }
            fun ext(n: String) = n.substringAfterLast('.', "").lowercase()
            val counts = files.mapNotNull { LANG[ext(it.name)] }.groupingBy { it }.eachCount()
            val kinds = mutableListOf<String>()
            val names = files.map { it.name }.toSet()
            if ("build.gradle" in names || "build.gradle.kts" in names || "settings.gradle.kts" in names) kinds += "Android/Gradle"
            if ("package.json" in names) kinds += "Node.js"
            kinds += counts.entries.sortedByDescending { it.value }.map { it.key }.filter { k -> kinds.none { it.contains(k) } }
            val src = counts.values.sum()
            val keys = files.map { it.name }.filter {
                it in MANIFESTS || it.lowercase().startsWith("readme") || MAIN.matches(it.lowercase())
            }.sortedBy { n -> if (n.lowercase().startsWith("readme")) 0 else if (n in MANIFESTS) 1 else 2 }
            val pyTests = files.any { TEST.matches(it.name) && it.name.endsWith(".py") }
            val jsTests = files.any { TEST.matches(it.name) && (it.name.endsWith(".js") || it.name.endsWith(".mjs")) }
            val testDir = dirs.any { it.lowercase() in TEST_DIRS }
            val tests = pyTests || jsTests || testDir || files.any { TEST.matches(it.name) }
            val cmd = when {
                pyTests || (testDir && counts.containsKey("Python")) -> "python"
                jsTests || (testDir && "package.json" in names) -> "node"
                else -> null
            }
            val nonCode = files.filter { LANG[ext(it.name)] == null && it.name !in MANIFESTS }
            val other = if (nonCode.isEmpty()) (if (dirs.isEmpty()) "" else "${dirs.size} thư mục con")
            else nonCode.groupBy { ext(it.name).ifEmpty { "khác" } }.entries.sortedByDescending { it.value.size }.take(3)
                .joinToString(", ") { (e, l) -> "${l.size} tệp .$e (${size(l.sumOf { it.size })})" }
            return ProjectScan(kinds, src, keys, tests, cmd, other)
        }

        private fun size(b: Long): String = when {
            b >= 1L shl 30 -> String.format(java.util.Locale.ROOT, "%.1f GB", b / (1L shl 30).toDouble())
            b >= 1L shl 20 -> String.format(java.util.Locale.ROOT, "%.1f MB", b / (1L shl 20).toDouble())
            else -> "${b / 1024} KB"
        }
    }
}
