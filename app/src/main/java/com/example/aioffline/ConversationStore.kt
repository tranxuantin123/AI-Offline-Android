package com.example.aioffline

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

internal data class StoredMessage(val text: String, val fromUser: Boolean, val source: String = "")

internal data class Conversation(
    val id: String,
    val title: String,
    val updatedAt: Long,
    val messages: List<StoredMessage>
) {
    /** Recent user/assistant turns for model context (memory-only system notices excluded). */
    fun contextTurns(limit: Int = 12): List<Turn> = messages
        .map { Turn(if (it.fromUser) "user" else "assistant", it.text) }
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
                out += Conversation(id, o.optString("title").ifBlank { "Cuộc trò chuyện" }, o.optLong("updatedAt"), messages)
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
