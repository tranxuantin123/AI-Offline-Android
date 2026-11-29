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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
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

private data class ChatMessage(val text: String, val fromUser: Boolean, val source: String = "")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val engine = OfflineEngine(LocalAnswerMemory(applicationContext))
        val pairingStore = PairingStore(applicationContext)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    OfflineChat(engine, pairingStore)
                }
            }
        }
    }
}

@Composable
private fun OfflineChat(engine: OfflineEngine, pairingStore: PairingStore) {
    val messages = remember {
        mutableStateListOf(ChatMessage("Xin chào! Mình tự ghi nhớ thông tin của bạn. Kết nối cổng AI để trò chuyện với mô hình ngôn ngữ ngoại tuyến; GPT chỉ dùng khi bạn chọn.", false))
    }
    var input by rememberSaveable { mutableStateOf("") }
    var teaching by rememberSaveable { mutableStateOf(false) }
    var lastQuestion by rememberSaveable { mutableStateOf("") }
    var responding by remember { mutableStateOf(false) }
    var pairing by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(AssistantMode.OFFLINE) }
    var connectionDialog by remember { mutableStateOf(false) }
    var consentMode by remember { mutableStateOf<AssistantMode?>(null) }
    var status by remember { mutableStateOf("Chưa kiểm tra kết nối") }
    val contextHistory = remember { mutableStateListOf<Turn>() }
    val liveText = remember { MutableStateFlow("") }
    val preview by liveText.collectAsState()
    LaunchedEffect(Unit) { pairing = withContext(Dispatchers.IO) { pairingStore.load() } }

    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, responding, preview.length / 80) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex + if (responding) 1 else 0)
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("AI Ngoại Tuyến", style = MaterialTheme.typography.headlineSmall)
                Text("Trợ lý A03 • Phản hồi trực tiếp", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary)
            }
            OutlinedButton(enabled = !responding, onClick = { connectionDialog = true }) { Text("Kết nối") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            AssistChip(onClick = { mode = AssistantMode.OFFLINE }, enabled = !responding,
                label = { Text(if (mode == AssistantMode.OFFLINE) "✓ Offline" else "Offline") })
            AssistChip(onClick = { if (mode != AssistantMode.AUTO_GPT) consentMode = AssistantMode.AUTO_GPT }, enabled = !responding,
                label = { Text(if (mode == AssistantMode.AUTO_GPT) "✓ Tự động + GPT" else "Tự động + GPT") })
            AssistChip(onClick = { if (mode != AssistantMode.GPT) consentMode = AssistantMode.GPT }, enabled = !responding,
                label = { Text(if (mode == AssistantMode.GPT) "✓ GPT" else "GPT") })
        }
        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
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
                            Text(if (message.fromUser) "Bạn" else if (message.source.isBlank()) "AI" else message.source, style = MaterialTheme.typography.labelSmall)
                            Text(message.text, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
            if (responding) item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    Surface(modifier = Modifier.fillMaxWidth(0.88f), shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (preview.isBlank()) "Đang xử lý…" else "AI ngoại tuyến • Đang trả lời", style = MaterialTheme.typography.labelSmall)
                            if (preview.isNotBlank()) Text(preview, style = MaterialTheme.typography.bodyLarge)
                            else LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = input,
                onValueChange = { if (it.length <= 2000) input = it },
                label = { Text("Nhập câu hỏi") },
                maxLines = 3,
                modifier = Modifier.weight(1f)
            )
            Button(enabled = input.isNotBlank() && !responding, onClick = {
                val question = input.trim()
                lastQuestion = question
                messages.add(ChatMessage(question, true))
                input = ""
                liveText.value = ""
                responding = true
                scope.launch {
                    val history = contextHistory.toList()
                    val selectedMode = mode
                    val client = GatewayClient(pairing)
                    val reply = withContext(Dispatchers.IO) {
                        runCatching { HybridAssistant(engine, client).reply(question, history, selectedMode) { liveText.value = it } }
                            .getOrElse { AssistantReply("Mình gặp lỗi đọc, lưu hoặc kết nối. Hãy thử lại.", "Cục bộ") }
                    }
                    messages.add(ChatMessage(reply.text, false, reply.source))
                    contextHistory.add(Turn("user", question))
                    contextHistory.add(Turn("assistant", reply.text))
                    while (contextHistory.size > 12) contextHistory.removeAt(0)
                    responding = false
                    liveText.value = ""
                }
            }) { Text(if (responding) "…" else "Gửi") }
        }
        Text("Offline mặc định. GPT chỉ được dùng nếu bạn chọn; có thể tính phí.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    if (consentMode != null) {
        AlertDialog(onDismissRequest = { consentMode = null }, title = { Text("Cho phép GPT trực tuyến?") },
            text = { Text("GPT sẽ nhận riêng tin nhắn bạn gửi trong chế độ này. Không tự gửi bộ nhớ hoặc lịch sử cục bộ. API có thể tính phí. Tùy chọn có hiệu lực trong phiên mở ứng dụng này.") },
            confirmButton = { Button(onClick = { mode = consentMode ?: AssistantMode.OFFLINE; consentMode = null }) { Text("Đồng ý") } },
            dismissButton = { TextButton(onClick = { consentMode = null }) { Text("Hủy") } })
    }
    if (connectionDialog) {
        var draft by remember { mutableStateOf(pairing) }
        var checking by remember { mutableStateOf(false) }
        var details by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { if (!checking) connectionDialog = false }, title = { Text("Kết nối cổng AI") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Chạy cổng AI A03 riêng trong Termux. Nhập mã ghép nối hiện trên Termux; không nhập API key GPT vào APK.")
                OutlinedTextField(value = draft, onValueChange = { if (it.length <= 100) draft = it }, enabled = !checking,
                    singleLine = true, visualTransformation = PasswordVisualTransformation(), label = { Text("Mã ghép nối") })
                if (details.isNotBlank()) Text(details)
                TextButton(enabled = !checking, onClick = { connectionDialog = false; teaching = true }) { Text("Dạy thêm thủ công (tùy chọn)") }
            } },
            confirmButton = { Button(enabled = !checking, onClick = {
                checking = true
                scope.launch {
                    val code = draft.trim()
                    val result = withContext(Dispatchers.IO) {
                        val saved = pairingStore.save(code)
                        Triple(saved, GatewayClient(code).status(), GatewayClient.bridgeHealth())
                    }
                    if (result.first) pairing = code
                    val g = result.second
                    details = (if (!result.first) "Không lưu được mã; kiểm tra mã ghép nối.\n" else "") +
                        "Cổng AI: ${if (g.reachable) "đã ghép nối" else "chưa kết nối"}\n" +
                        "Mô hình GGUF: ${if (g.localReady) "sẵn sàng" else "chưa sẵn sàng"}\n" +
                        "GPT: ${if (g.gptConfigured) "đã cấu hình (chưa gọi API)" else "chưa cấu hình"}\n" +
                        "Termux Bridge /health: ${if (result.third) "HTTP 200" else "chưa phản hồi"} (chỉ đọc)"
                    status = if (g.reachable) "AI: ${if (g.localReady) "Offline ✓" else "Offline chưa chạy"} • GPT ${if (g.gptConfigured) "đã cấu hình" else "chưa cấu hình"} • Bridge ${if (result.third) "✓" else "?"}" else "Cổng AI chưa kết nối • Bridge ${if (result.third) "✓" else "?"}"
                    checking = false
                }
            }) { Text(if (checking) "Đang kiểm tra…" else "Lưu & kiểm tra") } },
            dismissButton = { TextButton(enabled = !checking, onClick = { connectionDialog = false }) { Text("Đóng") } })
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
