package com.example.aioffline

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class LocalAnswerMemory(context: Context) : AnswerMemory {
    private val prefs = context.getSharedPreferences("offline_answers", Context.MODE_PRIVATE)
    override fun get(key: String): String? = prefs.getString(key, null)
    override fun put(key: String, answer: String): Boolean =
        prefs.edit().putString(key, answer).commit()
    override fun remove(key: String): Boolean = prefs.edit().remove(key).commit()
}

private data class ChatMessage(val text: String, val fromUser: Boolean)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val engine = OfflineEngine(LocalAnswerMemory(applicationContext))
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    OfflineChat(engine)
                }
            }
        }
    }
}

@Composable
private fun OfflineChat(engine: OfflineEngine) {
    val messages = remember {
        mutableStateListOf(ChatMessage("Xin chào! Bạn cứ trò chuyện bình thường. Mình có thể tự ghi nhớ những thông tin bạn nói về tên, quê quán, nơi ở, nghề nghiệp và sở thích.", false))
    }
    var input by rememberSaveable { mutableStateOf("") }
    var teaching by rememberSaveable { mutableStateOf(false) }
    var lastQuestion by rememberSaveable { mutableStateOf("") }
    var responding by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("AI Ngoại Tuyến", style = MaterialTheme.typography.headlineSmall)
                Text("Tự ghi nhớ • Không dùng mạng", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary)
            }
            OutlinedButton(enabled = !responding, onClick = { teaching = true }) { Text("Dạy thêm") }
        }
        HorizontalDivider()
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages) { message ->
                Box(Modifier.fillMaxWidth(), contentAlignment = if (message.fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(0.88f),
                        shape = RoundedCornerShape(18.dp),
                        color = if (message.fromUser) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (message.fromUser) "Bạn" else "AI", style = MaterialTheme.typography.labelSmall)
                            Text(message.text, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = input,
                onValueChange = { if (it.length <= 200) input = it },
                label = { Text("Nhập câu hỏi") },
                maxLines = 3,
                modifier = Modifier.weight(1f)
            )
            Button(enabled = input.isNotBlank() && !responding, onClick = {
                val question = input.trim()
                lastQuestion = question
                messages.add(ChatMessage(question, true))
                input = ""
                responding = true
                scope.launch {
                    val reply = withContext(Dispatchers.IO) {
                        runCatching { engine.respond(question) }
                            .getOrElse { "Mình gặp lỗi đọc hoặc lưu bộ nhớ. Bạn có thể thử lại." }
                    }
                    messages.add(ChatMessage(reply, false))
                    responding = false
                }
            }) { Text(if (responding) "…" else "Gửi") }
        }
        Text("Tự nhớ thông tin đã nhận diện. Gõ “Bạn nhớ gì về tôi?” để xem hoặc “Quên thông tin đã ghi nhớ” để xóa. Chưa tích hợp LLM.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    if (teaching) {
        TeachDialog(engine, lastQuestion, onDismiss = { teaching = false }, onSaved = {
            teaching = false
            messages.add(ChatMessage("Đã lưu câu trả lời mới trên thiết bị.", false))
        })
    }
}

@Composable
private fun TeachDialog(engine: OfflineEngine, initialQuestion: String, onDismiss: () -> Unit, onSaved: () -> Unit) {
    var question by rememberSaveable { mutableStateOf(initialQuestion) }
    var answer by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Dạy AI một câu trả lời") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = question, onValueChange = { if (it.length <= 200) question = it },
                    enabled = !saving, label = { Text("Câu hỏi") }, maxLines = 3)
                OutlinedTextField(value = answer, onValueChange = { if (it.length <= 1000) answer = it },
                    enabled = !saving, label = { Text("Câu trả lời") }, minLines = 2, maxLines = 5)
                if (error) Text("Không lưu được. Hãy thử lại.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(enabled = !saving && question.isNotBlank() && answer.isNotBlank(), onClick = {
                saving = true
                error = false
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        runCatching { engine.teach(question, answer) }.getOrDefault(false)
                    }
                    saving = false
                    if (ok) onSaved() else error = true
                }
            }) { Text(if (saving) "Đang lưu…" else "Lưu") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Hủy") } }
    )
}
