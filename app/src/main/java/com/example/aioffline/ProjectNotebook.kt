package com.example.aioffline

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Steps are derived from confirmed operations, never from text claiming success. */
internal enum class Milestone(val label: String) {
    SCAN("Đọc cấu trúc"), FOLDER("Tạo thư mục"), SOURCE("Viết mã"), TEST_FILE("Viết kiểm thử"),
    CHECK("Kiểm thử đạt"), DOC("Viết hướng dẫn");

    companion object {
        fun plan(task: String, newFolder: Boolean): List<Milestone> {
            val text = ChatIntent.fold(task)
            val testable = Regex("""\b(python|node|javascript|unittest)\b""").containsMatchIn(text)
            return buildList {
                add(SCAN)
                if (newFolder) add(FOLDER)
                add(SOURCE)
                if (testable && (newFolder || "test_" in text || "viet kiem thu" in text)) add(TEST_FILE)
                add(CHECK)
                if (newFolder || "readme" in text) add(DOC)
            }
        }

        fun written(name: String): Milestone = when {
            name.startsWith("README", true) -> DOC
            ProjectScan.of(listOf(FsEntry(name, name, false, 0))).hasTests -> TEST_FILE
            else -> SOURCE
        }
    }
}

internal fun ProjectCheckpoint.progress(): String =
    steps.joinToString(" → ") { (if (it in done) "✓ " else "") + it.label }

/** One local index per exact directory or (repository, branch). No contents, commands, questions or logs. */
internal class ProjectNotebook(context: Context) {
    private val prefs = context.getSharedPreferences("a05_project_index", Context.MODE_PRIVATE)
    companion object {
        fun local(root: String) = "Máy · $root"
        fun remote(repo: String, branch: String) = "GitHub · $repo @ $branch"
        private val safeName = Regex("""[a-zA-Z0-9_][a-zA-Z0-9_.-]{0,47}""")
        private val sensitive = Regex("(?i)token|secret|password|credential|key(store)?|\\.env|[a-z0-9]{24}")
        fun outline(entries: List<FsEntry>): String {
            val scan = ProjectScan.of(entries)
            val names = (scan.keyFiles + entries.filter { it.isDir }.map { it.name } +
                entries.filter { !it.isDir && it.name.substringAfterLast('.') in setOf("kt","py","js","ts","java","cpp","html") }.map { it.name })
                .distinct().filter { safeName.matches(it) && !sensitive.containsMatchIn(it) && it !in setOf("build","node_modules","__pycache__") }
                .take(8)
            return (scan.kinds.take(4) + names + if (scan.hasTests) listOf("Có kiểm thử") else emptyList()).joinToString(" · ").take(280)
        }
    }

    fun list(): List<Pair<String, String>> = runCatching {
        val array = JSONArray(prefs.getString("index", "[]"))
        (0 until minOf(array.length(), 24)).mapNotNull { i ->
            array.optJSONObject(i)?.let { it.getString("key") to it.getString("value") }
        }
    }.getOrDefault(emptyList())

    private fun save(rows: List<Pair<String, String>>) {
        val data = JSONArray()
        rows.take(24).forEach { (key, value) -> data.put(JSONObject().put("key", key).put("value", value)) }
        prefs.edit().putString("index", data.toString()).apply()
    }
    fun forget(key: String) = save(list().filterNot { it.first == key })
    fun clear() = prefs.edit().clear().apply()
    fun observe(key: String, entries: List<FsEntry>): String {
        val rows = list()
        val previous = rows.find { it.first == key }?.second
        val value = outline(entries)
        val others = rows.filterNot { it.first == key }
        save(if (value.isBlank()) others else listOf(key to value) + others)
        return previous?.let { "Lần trước (cần đọc lại): ${it.take(160)}\n" }.orEmpty()
    }
}
