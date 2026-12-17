package com.example.aioffline

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Reads the text in a picture on the phone (ML Kit, Latin script incl. Vietnamese, model inside the APK:
 * no network, no cost). The AI then answers about that text; it does not see the picture itself.
 */
internal object ImageText {
    const val MAX_CHARS = 1500

    suspend fun read(context: Context, uri: Uri): String {
        val image = InputImage.fromFilePath(context, uri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            return suspendCancellableCoroutine { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { cont.resume(it.text) }
                    .addOnFailureListener { cont.resumeWithException(it) }
            }
        } finally {
            recognizer.close()
        }
    }

    /** "Ảnh: 312 ký tự chữ" for the attachment chip and the chat message. */
    fun label(text: String): String = "Ảnh: ${text.length} ký tự chữ"

    /** The question plus the picture's text, within the gateway's 2000-character message limit. */
    fun prompt(text: String, question: String): String {
        val clean = text.lines().map { it.trimEnd() }.filter { it.isNotBlank() }.joinToString("\n")
        val shown = if (clean.length > MAX_CHARS) clean.take(MAX_CHARS) + "\n…(ảnh còn chữ, đã cắt bớt)" else clean
        return "Chữ đọc được từ một ảnh (máy đọc tự động, có thể sai dấu hoặc chính tả; bạn không xem được ảnh):\n" +
            "```\n$shown\n```\nCâu hỏi về ảnh: ${question.take(300)}\nTrả lời bằng tiếng Việt, dựa trên chữ trong ảnh."
    }
}
