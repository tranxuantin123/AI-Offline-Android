package com.example.aioffline

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

import java.util.Locale

/** Voice without extra permissions or network of our own: Android's speech input screen and text-to-speech. */
internal object Voice {
    /** The system "nói để nhập" screen, Vietnamese, offline when the phone has the language pack. */
    fun listenIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
        .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        .putExtra(RecognizerIntent.EXTRA_PROMPT, "Nói câu hỏi của bạn")

    /** What to read aloud: plain text, code blocks replaced by a short note, links and symbols left out. */
    fun speakable(markdown: String): String {
        val noCode = Regex("```[\\s\\S]*?(```|$)").replace(markdown, "\n(đoạn mã, xem trên màn hình)\n")
        return Markdown.toPlainText(noCode)
            .replace(Regex("https?://\\S+"), "")
            .replace(Regex("[*_`#>|]+"), " ")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{2,}"), "\n")
            .trim()
    }

    /** Splits long text at sentence/line ends into pieces the speech engine accepts. */
    fun chunks(text: String, max: Int): List<String> {
        val out = mutableListOf<String>()
        var rest = text.trim()
        while (rest.length > max) {
            val window = rest.substring(0, max)
            val cut = listOf(window.lastIndexOf('\n'), window.lastIndexOf(". "), window.lastIndexOf("? "), window.lastIndexOf("! "), window.lastIndexOf(", "), window.lastIndexOf(' '))
                .filter { it > max / 3 }.maxOrNull()?.plus(1) ?: max
            out += rest.substring(0, cut).trim()
            rest = rest.substring(cut).trim()
        }
        if (rest.isNotEmpty()) out += rest
        return out.filter { it.isNotBlank() }
    }
}

/** Reads answers aloud (one at a time). [speakingId] is the message being read, for the button state. */
internal class Speaker(private val context: Context) {
    var speakingId by mutableStateOf<Long?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: Pair<Long, String>? = null

    fun toggle(id: Long, markdown: String) {
        if (speakingId == id) { stop(); return }
        stop()
        error = null
        speakingId = id
        val text = Voice.speakable(markdown)
        if (text.isBlank()) { speakingId = null; return }
        if (ready) speak(id, text) else { pending = id to text; start() }
    }

    fun stop() {
        pending = null
        tts?.stop()
        speakingId = null
    }

    fun shutdown() {
        stop()
        tts?.shutdown()
        tts = null
        ready = false
    }

    private fun start() {
        if (tts != null) return
        tts = TextToSpeech(context) { status ->
            main.post {
                val engine = tts ?: return@post
                if (status != TextToSpeech.SUCCESS) { fail("Máy chưa có bộ đọc văn bản (Text-to-speech)."); return@post }
                val lang = engine.setLanguage(Locale("vi", "VN"))
                if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED) {
                    fail("Bộ đọc chưa có tiếng Việt: Cài đặt Android → Đọc văn bản → tải giọng Tiếng Việt.")
                    return@post
                }
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) { if (utteranceId?.endsWith(":end") == true) main.post { speakingId = null } }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { main.post { speakingId = null } }
                })
                ready = true
                pending?.let { (id, text) -> pending = null; speak(id, text) }
            }
        }
    }

    private fun fail(message: String) {
        error = message
        speakingId = null
        pending = null
        tts?.shutdown(); tts = null; ready = false
    }

    private fun speak(id: Long, text: String) {
        val engine = tts ?: return
        val pieces = Voice.chunks(text, (TextToSpeech.getMaxSpeechInputLength() - 100).coerceIn(200, 3900))
        pieces.forEachIndexed { i, piece ->
            val uid = "$id:$i" + if (i == pieces.lastIndex) ":end" else ""
            engine.speak(piece, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, uid)
        }
    }
}
