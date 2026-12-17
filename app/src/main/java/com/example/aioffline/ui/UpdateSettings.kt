package com.example.aioffline.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.aioffline.AppUpdate
import com.example.aioffline.StatusLight
import com.example.aioffline.UpdateInfo
import com.example.aioffline.UpdateState

/** Settings → "Cập nhật ứng dụng": the APK GitHub Actions built from this app's branch. */
@Composable
internal fun UpdateSettings(
    installed: String,
    state: UpdateState,
    branch: String,
    onMainBranch: () -> Unit,
    onCheck: () -> Unit,
    onDownload: (UpdateInfo) -> Unit,
    onCancel: () -> Unit,
    onInstall: () -> Unit
) {
    val c = LocalChatColors.current
    Section("Cập nhật ứng dụng") {
        val (light, status) = when (state) {
            UpdateState.Idle -> StatusLight.YELLOW to "Chưa kiểm tra"
            UpdateState.Checking -> StatusLight.YELLOW to "Đang kiểm tra GitHub…"
            is UpdateState.Latest -> StatusLight.GREEN to (if (state.newerHere) "Bản đang dùng mới hơn bản trên GitHub" else "Đang dùng bản mới nhất")
            is UpdateState.Available -> StatusLight.YELLOW to "Có bản mới"
            is UpdateState.Downloading -> StatusLight.YELLOW to "Đang tải ${percent(state.done, state.info.size)}%"
            is UpdateState.Ready -> StatusLight.GREEN to "Đã tải và kiểm tra chữ ký. Bấm Cài đặt (lần đầu Android hỏi quyền cài từ nguồn này: bật lên rồi quay lại bấm Cài đặt)."
            is UpdateState.Failed -> StatusLight.RED to state.message
            is UpdateState.NoBuild -> StatusLight.YELLOW to "Nhánh này chưa có bản build. Nếu vừa gửi mã, đợi khoảng 7 phút rồi Kiểm tra lại; nếu nhánh chỉ đổi tài liệu (.md) thì GitHub không build, bấm Về nhánh chính."
        }
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row {
                Text("Trạng thái", style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
                StatusDot(light.color(), 10)
            }
            Text(status, style = MaterialTheme.typography.bodyMedium, color = c.text)
            Text("Đang dùng: $installed", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            Text("Nhánh theo dõi: " + branch.ifEmpty { "?" }, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            val info = when (state) {
                is UpdateState.Latest -> state.info
                is UpdateState.Available -> state.info
                is UpdateState.Downloading -> state.info
                is UpdateState.Ready -> state.info
                is UpdateState.Failed -> state.info
                else -> null
            }
            if (info != null) Text(describe(info), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (state) {
                    is UpdateState.Available -> PillButton("Tải bản mới (${AppUpdate.sizeLabel(state.info.size)})", primary = true) { onDownload(state.info) }
                    is UpdateState.Latest -> if (state.newerHere && state.info != null) PillButton("Tải bản này") { onDownload(state.info) }
                    is UpdateState.Downloading -> PillButton("Dừng tải", onClick = onCancel)
                    is UpdateState.Ready -> PillButton("Cài đặt", primary = true, onClick = onInstall)
                    is UpdateState.Failed -> if (state.info != null) PillButton("Tải lại", primary = true) { onDownload(state.info) }
                    else -> {}
                }
                if (state !is UpdateState.Downloading) PillButton(
                    if (state == UpdateState.Checking) "Đang kiểm tra…" else "Kiểm tra lại",
                    enabled = state != UpdateState.Checking, onClick = onCheck
                )
            }
            if (branch != AppUpdate.MAIN_BRANCH && state !is UpdateState.Downloading)
                PillButton("Về nhánh chính", primary = state is UpdateState.NoBuild, onClick = onMainBranch)
            Text(
                "APK do GitHub tự build từ mã mới nhất, ký cùng khóa nên cài đè giữ nguyên dữ liệu. Android sẽ hỏi lại trước khi cài.",
                style = MaterialTheme.typography.bodySmall, color = c.textSecondary
            )
        }
    }
}

private fun percent(done: Long, total: Long) = if (total <= 0) 0 else (done * 100 / total).toInt().coerceIn(0, 100)

private fun describe(info: UpdateInfo) = buildString {
    append("Trên GitHub: commit ").append(info.shortCommit)
    info.run?.let { append(" · lần build ").append(it) }
    append(" · ").append(AppUpdate.sizeLabel(info.size))
}
