package com.example.aioffline

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.example.aioffline.ui.ChatMessage

/**
 * A05.40 (Tín: "đang chạy ko chạy thêm cửa sổ khác được"): while the AI works in one chat, another chat can be on screen.
 * The busy chat keeps the app's working list and id; the one on screen is a [ChatView].
 */
internal class ChatView(id: String?, val messages: SnapshotStateList<ChatMessage>, val project: ProjectCheckpoint?) {
    var id by mutableStateOf(id)
}

/** A message written while the AI was busy elsewhere: answered as soon as the AI is free (one Qwen runs one thing at a time). */
internal data class WaitingMessage(val chatId: String, val question: String, val attachment: ChatAttachment?)

internal object ChatQueue {
    /** Adds a message for [chatId]; a second one for the same chat joins the first (asked together). True when it joined. */
    fun add(waiting: List<WaitingMessage>, chatId: String, question: String, attachment: ChatAttachment?): Pair<List<WaitingMessage>, Boolean> {
        val i = waiting.indexOfFirst { it.chatId == chatId }
        if (i < 0) return (waiting + WaitingMessage(chatId, question, attachment)) to false
        val joined = waiting[i].copy(question = waiting[i].question + "\n" + question, attachment = waiting[i].attachment ?: attachment)
        return waiting.toMutableList().also { it[i] = joined } to true
    }
}
