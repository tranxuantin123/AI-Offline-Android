package com.example.aioffline

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

internal data class StoredMessage(val text: String, val fromUser: Boolean, val source: String = "")

/** Local-only checkpoint; never stores tool credentials or raw test output. */
internal data class ProjectCheckpoint(val root: String, val task: String, val recent: List<String>, val verification: String,
    val steps: List<Milestone> = emptyList(), val done: Set<Milestone> = emptySet())

internal data class Conversation(
    val id: String,
    val title: String,
    val updatedAt: Long,
    val messages: List<StoredMessage>,
    val project: ProjectCheckpoint? = null,
    // Only a pending public chat lookup, never a project or an executable action.
    val lookupStarted: Long = 0L
) {
    fun recoverLookup(now: Long): String? {
        if (lookupStarted <= 0L || now - lookupStarted !in 0L..120_000L) return null
        val question = messages.lastOrNull()?.takeIf { it.fromUser }?.text ?: return null
        return question.takeIf { AutoPlan.plan(it, project = false) != null }
    }
    /** Recent user/assistant turns for model context (memory-only system notices excluded). */
    fun contextTurns(limit: Int = 12): List<Turn> = messages
        .map { Turn(if (it.fromUser) "user" else "assistant", Sprites.stripBlocks(it.text)) }
        .takeLast(limit)
}

/** Chat history kept only in the app's private files; written atomically via a temp file. */
internal class ConversationStore(private val file: File) {
    companion object {
        const val MAX_CONVERSATIONS = 200
        const val MAX_MESSAGE_CHARS = 20_000
        private const val MAX_TITLE = 48

        fun titleFrom(text: String): String {
            val oneLine = text.replace(Regex("\\s+"), " ").trim()
            if (oneLine.isEmpty()) return "Cuộc trò chuyện mới"
            return if (oneLine.length <= MAX_TITLE) oneLine else oneLine.take(MAX_TITLE - 1).trimEnd() + "…"
        }

        fun encode(list: List<Conversation>): String = JSONArray().apply {
            list.take(MAX_CONVERSATIONS).forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("title", c.title)
                    put("updatedAt", c.updatedAt)
                    if (c.lookupStarted > 0L) put("lookupStarted", c.lookupStarted)
                    c.project?.let { p ->
                        put("project", JSONObject().apply {
                            put("root", p.root.take(1024))
                            put("task", p.task.take(300))
                            put("recent", JSONArray(p.recent.takeLast(8).map { it.take(160) }))
                            put("verification", p.verification.take(100))
                            put("steps", JSONArray(p.steps.map { it.name }))
                            put("done", JSONArray(p.done.map { it.name }))
                        })
                    }
                    put("messages", JSONArray().apply {
                        c.messages.forEach { m ->
                            put(JSONObject().apply {
                                put("text", m.text.take(MAX_MESSAGE_CHARS))
                                put("user", m.fromUser)
                                if (m.source.isNotEmpty()) put("source", m.source)
                            })
                        }
                    })
                })
            }
        }.toString()

        fun decode(raw: String): List<Conversation> {
            val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
            val out = mutableListOf<Conversation>()
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
                val msgs = o.optJSONArray("messages") ?: JSONArray()
                val messages = (0 until msgs.length()).mapNotNull { k ->
                    msgs.optJSONObject(k)?.let { m ->
                        StoredMessage(m.optString("text"), m.optBoolean("user"), m.optString("source"))
                    }
                }
                val checkpoint = o.optJSONObject("project")?.let { p ->
                    val root = p.optString("root")
                    val task = p.optString("task")
                    if (!root.startsWith("/") || root.length > 1024 || task.isBlank()) null else {
                        val recent = p.optJSONArray("recent") ?: JSONArray()
                        fun readSteps(key: String): List<Milestone> {
                            val a = p.optJSONArray(key) ?: return emptyList()
                            return (0 until minOf(8, a.length())).mapNotNull { i ->
                                Milestone.entries.firstOrNull { it.name == a.optString(i) }
                            }.distinct()
                        }
                        ProjectCheckpoint(root, task.take(300),
                            (maxOf(0, recent.length() - 8) until recent.length()).map { recent.optString(it).take(160) },
                            p.optString("verification").take(100), readSteps("steps"), readSteps("done").toSet())
                    }
                }
                out += Conversation(id, o.optString("title").ifBlank { "Cuộc trò chuyện" }, o.optLong("updatedAt"), messages, checkpoint, o.optLong("lookupStarted"))
            }
            return out.sortedByDescending { it.updatedAt }
        }
    }

    @Synchronized
    fun load(): List<Conversation> = runCatching {
        if (file.exists()) decode(file.readText()) else emptyList()
    }.getOrDefault(emptyList())

    @Synchronized
    fun save(list: List<Conversation>): Boolean = runCatching {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(encode(list.sortedByDescending { it.updatedAt }))
        if (!tmp.renameTo(file)) {
            file.delete()
            check(tmp.renameTo(file))
        }
        true
    }.getOrDefault(false)
}
