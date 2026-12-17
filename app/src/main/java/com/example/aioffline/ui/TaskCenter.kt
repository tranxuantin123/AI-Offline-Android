package com.example.aioffline.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.aioffline.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

@Composable
internal fun TaskCenter(
    checkpoint: ProjectCheckpoint?, notebook: ProjectNotebook, queue: NightQueue, embedded: EmbeddedModels,
    auto: Boolean, canRead: Boolean, repo: String?, branch: String?, onEnable: () -> Unit,
    onResume: () -> Unit, onBuild: (Boolean) -> Unit, onDismiss: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val colors = LocalChatColors.current
    var page by remember { mutableIntStateOf(0) }
    var saved by remember { mutableStateOf(notebook.list()) }
    var tasks by remember { mutableStateOf(queue.rows()) }
    var device by remember { mutableStateOf(DeviceBudget.read(context)) }
    var model by remember { mutableStateOf(embedded.status()) }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    val hasBranch = !repo.isNullOrBlank() && !branch.isNullOrBlank()
    val date = remember { DateTimeFormatter.ofPattern("dd/MM HH:mm").withZone(ZoneId.systemDefault()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3000)
            tasks = queue.rows()
            device = DeviceBudget.read(context)
            model = embedded.status()
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = colors.drawer, contentColor = colors.text) {
            Column(Modifier.safeDrawingPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Nhiệm vụ", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Đóng", color = colors.text) }
                }
                Row(Modifier.fillMaxWidth()) {
                    listOf("Tiến độ", "Hẹn giờ", "GitHub", "Bộ nhớ").forEachIndexed { index, title ->
                        androidx.compose.material3.Tab(selected = page == index, onClick = { page = index }, modifier = Modifier.weight(1f),
                            selectedContentColor = colors.text, unselectedContentColor = colors.textSecondary,
                            text = { Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1) })
                    }
                }
                HorizontalDivider(color = colors.border)
                key(page) {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!auto && page != 3) {
                            Text("Bật AI tự hành để thực hiện nhiệm vụ bằng Qwen trên máy.")
                            PillButton("Bật AI tự hành", primary = true, onClick = onEnable)
                        }
                        when (page) {
                            0 -> {
                                Text("Dự án trong cuộc trò chuyện", style = MaterialTheme.typography.titleMedium)
                                if (checkpoint == null) Text("Chưa có mốc lưu. Trong Chat, hãy thử “Tạo dự án Python quản lý chi tiêu”.", color = colors.textSecondary)
                                else {
                                    Text(checkpoint.root)
                                    Text(checkpoint.task, color = colors.textSecondary)
                                    if (checkpoint.steps.isNotEmpty()) Text(checkpoint.progress())
                                    Text("Kiểm thử gần nhất · ${checkpoint.verification}")
                                    checkpoint.recent.takeLast(3).forEach { Text(it, color = colors.textSecondary) }
                                    if (!canRead) Text("Cần bật Đọc tệp dự án trong Quyền của AI.")
                                    PillButton("Tiếp tục từ mốc đã lưu", primary = true, enabled = auto && canRead, onClick = onResume)
                                }
                                HorizontalDivider(color = colors.border)
                                Text("Qwen trực tiếp", style = MaterialTheme.typography.titleMedium)
                                Text(device.display(), color = colors.textSecondary)
                                if (model.enabled) {
                                    Text("Lượt lập trình tới · " + device.choose(model, true).reason)
                                    if (embedded.lastBudget.isNotBlank()) Text("Lượt trước · " + embedded.lastBudget)
                                } else Text("Đang chọn Termux. Quản lý tải tự động áp dụng khi chọn Qwen trực tiếp.")
                                Text("Tra cứu nhiều nguồn", style = MaterialTheme.typography.titleMedium)
                                Text("Thử “Đối chiếu Hà Nội” hoặc “Đọc web” kèm một hay hai liên kết HTTPS. Tắt đọc dự án khi tra cứu trong Chat.", color = colors.textSecondary)
                                Text(PublicPages.sources.keys.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                            1 -> {
                                if (tasks.isNotEmpty()) {
                                    Text("Lịch và kết quả", style = MaterialTheme.typography.titleMedium)
                                    tasks.forEach { row ->
                                        key(row.id) {
                                            var expanded by remember { mutableStateOf(false) }
                                            Text("${date.format(Instant.ofEpochMilli(row.at))} · ${row.kind.title}", style = MaterialTheme.typography.titleSmall)
                                            Text(row.label, color = colors.textSecondary, maxLines = 3)
                                            if (row.pending) Text(if (row.attempts == 0) "Đang chờ" else "Đang xử lý hoặc chờ thử lại")
                                            else if (expanded) SelectionContainer { Text(row.result) }
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                if (!row.pending) PillButton(if (expanded) "Thu gọn" else "Kết quả") { expanded = !expanded }
                                                val title = if (row.pending) "Hủy lịch" else "Xóa kết quả"
                                                PillButton(title) {
                                                    confirm = "$title?" to { queue.cancel(row.id); tasks = queue.rows() }
                                                }
                                            }
                                            HorizontalDivider(color = colors.border)
                                        }
                                    }
                                }
                                NightForm(auto, repo, branch, model.enabled && model.configured) { task ->
                                    queue.add(task).also { tasks = queue.rows() }
                                }
                            }
                            2 -> {
                                Text("Kiểm tra bản dựng", style = MaterialTheme.typography.titleMedium)
                                if (!hasBranch) Text("Vào Kho mã → GitHub, chọn kho và nhánh. Bật quyền GitHub rồi trở lại đây.")
                                else {
                                    Text("$repo · $branch")
                                    Text("Đọc kết quả GitHub Actions cho đúng phiên bản trên nhánh này. AI chỉ đề xuất sửa khi có chú thích chỉ ra tệp và dòng lỗi.", color = colors.textSecondary)
                                    PillButton("Chỉ kiểm tra", enabled = auto) { onBuild(false) }
                                    PillButton("Kiểm tra và đề xuất sửa", primary = true, enabled = auto) { onBuild(true) }
                                    Text("Sau khi bạn duyệt và gửi lên nhánh mới, kho có quy trình tương ứng sẽ tự dựng lại. Ứng dụng không tự cài APK.", color = colors.textSecondary)
                                }
                            }
                            else -> {
                                Text("Cấu trúc dự án", style = MaterialTheme.typography.titleMedium)
                                Text("Lưu tên tệp chính, thư mục và ngôn ngữ của tối đa 24 dự án trên máy, tách theo nhánh. Quên mục này vẫn giữ lịch sử Chat.", color = colors.textSecondary)
                                if (saved.isEmpty()) Text("Chưa có dự án đã đọc bằng AI tự hành.")
                                saved.forEach { (key, value) ->
                                    HorizontalDivider(color = colors.border)
                                    Text(key)
                                    Text(value, color = colors.textSecondary)
                                    PillButton("Quên dự án") {
                                        confirm = "Quên cấu trúc dự án?" to { notebook.forget(key); saved = notebook.list() }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    confirm?.let { (label, action) ->
        MonoDialog(label, "Thao tác này chỉ áp dụng cho mục đã chọn trên máy.", "Đồng ý", destructive = true,
            onConfirm = { confirm = null; action() }, onDismiss = { confirm = null })
    }
}

@Composable
private fun NightForm(auto: Boolean, repo: String?, branch: String?, native: Boolean, submit: (NightTask) -> String?) {
    val colors = LocalChatColors.current
    var kind by remember { mutableStateOf(NightKind.PLAN) }
    var time by remember { mutableStateOf("02:00") }
    var input by remember(kind) { mutableStateOf("") }
    var charging by remember { mutableStateOf(true) }
    var unmetered by remember { mutableStateOf(true) }
    var notice by remember { mutableStateOf("") }
    Text("Hẹn một lần", style = MaterialTheme.typography.titleMedium)
    NightKind.entries.forEach { option ->
        Row(Modifier.fillMaxWidth().clickable { kind = option; notice = "" }, verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = kind == option, onClick = null)
            Text(option.title, modifier = Modifier.padding(10.dp))
        }
    }
    when (kind) {
        NightKind.CI -> Text(if (repo == null || branch == null) "Chọn nhánh ở Kho mã và bật quyền GitHub." else "$repo · $branch")
        NightKind.WEB -> Text("Ví dụ “Đối chiếu Hà Nội”. Chủ đề công khai được gửi đến Wikipedia và Wikidata. Có thể dùng “Đọc web” kèm liên kết tài liệu.")
        NightKind.PLAN -> if (!native) Text("Cần nhập GGUF và chọn Qwen trực tiếp để lập kế hoạch.")
    }
    if (kind != NightKind.CI) MonoField(input, { input = it.take(600) }, "Nội dung", Modifier.fillMaxWidth())
    MonoField(time, { time = it.take(5) }, "Giờ trên máy (HH:mm)", Modifier.fillMaxWidth(), singleLine = true)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(charging, { charging = it })
        Text("Chỉ khi cắm sạc")
    }
    if (kind != NightKind.PLAN) Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(unmetered, { unmetered = it })
        Text("Chỉ mạng không tính dung lượng")
    }
    Text("Android có thể chạy trễ. Giữ AI tự hành bật. Lịch chỉ đọc và trả kết quả tại đây, không chạy lệnh hay gửi mã.", color = colors.textSecondary)
    if (notice.isNotBlank()) Text(notice)
    PillButton("Đặt lịch", primary = true, enabled = auto && (kind != NightKind.PLAN || native)) {
        val at = NightTask.nextTime(time)
        notice = if (at == null) "Giờ chưa đúng. Ví dụ 02:30." else {
            val ci = kind == NightKind.CI
            val row = NightTask(kind, at, input.trim(), if (ci) repo.orEmpty() else "", if (ci) branch.orEmpty() else "",
                charging = charging, unmetered = unmetered)
            if (!row.valid()) "Kiểm tra nội dung, liên kết hoặc nhánh GitHub."
            else submit(row) ?: "Đã hẹn lúc $time. Xem ở đầu mục Hẹn giờ."
        }
    }
}
