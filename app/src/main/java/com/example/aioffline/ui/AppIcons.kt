package com.example.aioffline.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Minimal line icons (tinted by Icon), so no extra icon library is needed. */
internal object AppIcons {
    private fun line(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).path(
            stroke = SolidColor(Color.Black), strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round, pathBuilder = block
        ).build()

    val Menu = line("menu") { moveTo(4f, 8f); lineTo(20f, 8f); moveTo(4f, 16f); lineTo(14f, 16f) }
    val NewChat = line("new_chat") {
        moveTo(12f, 4f); lineTo(6f, 4f); arcTo(2f, 2f, 0f, false, false, 4f, 6f); lineTo(4f, 18f)
        arcTo(2f, 2f, 0f, false, false, 6f, 20f); lineTo(18f, 20f); arcTo(2f, 2f, 0f, false, false, 20f, 18f); lineTo(20f, 12f)
        moveTo(17.5f, 3.5f); lineTo(20.5f, 6.5f); lineTo(12f, 15f); lineTo(9f, 15f); lineTo(9f, 12f); close()
    }
    val Send = line("send") { moveTo(12f, 19f); lineTo(12f, 5f); moveTo(6f, 11f); lineTo(12f, 5f); lineTo(18f, 11f) }
    val Copy = line("copy") {
        moveTo(10f, 9f); lineTo(18f, 9f); arcTo(1f, 1f, 0f, false, true, 19f, 10f); lineTo(19f, 18f)
        arcTo(1f, 1f, 0f, false, true, 18f, 19f); lineTo(10f, 19f); arcTo(1f, 1f, 0f, false, true, 9f, 18f); lineTo(9f, 10f)
        arcTo(1f, 1f, 0f, false, true, 10f, 9f); close()
        moveTo(15f, 6f); lineTo(15f, 5f); arcTo(1f, 1f, 0f, false, false, 14f, 4f); lineTo(6f, 4f)
        arcTo(1f, 1f, 0f, false, false, 5f, 5f); lineTo(5f, 13f); arcTo(1f, 1f, 0f, false, false, 6f, 14f); lineTo(6.5f, 14f)
    }
    val Check = line("check") { moveTo(5f, 12.5f); lineTo(10f, 17f); lineTo(19f, 7f) }
    val Code = line("code") { moveTo(8f, 7f); lineTo(3f, 12f); lineTo(8f, 17f); moveTo(16f, 7f); lineTo(21f, 12f); lineTo(16f, 17f) }
    val Settings = line("settings") {
        moveTo(12f, 9f); arcTo(3f, 3f, 0f, true, true, 11.99f, 9f); close()
        moveTo(12f, 2.5f); lineTo(12f, 5f); moveTo(12f, 19f); lineTo(12f, 21.5f)
        moveTo(2.5f, 12f); lineTo(5f, 12f); moveTo(19f, 12f); lineTo(21.5f, 12f)
        moveTo(5.3f, 5.3f); lineTo(7f, 7f); moveTo(17f, 17f); lineTo(18.7f, 18.7f)
        moveTo(5.3f, 18.7f); lineTo(7f, 17f); moveTo(17f, 7f); lineTo(18.7f, 5.3f)
    }
    val Back = line("back") { moveTo(19f, 12f); lineTo(5f, 12f); moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f) }
    val ChevronDown = line("chevron_down") { moveTo(7f, 10f); lineTo(12f, 15f); lineTo(17f, 10f) }
    val ChevronRight = line("chevron_right") { moveTo(10f, 7f); lineTo(15f, 12f); lineTo(10f, 17f) }
    val Delete = line("delete") {
        moveTo(4f, 7f); lineTo(20f, 7f); moveTo(9f, 7f); lineTo(9f, 4f); lineTo(15f, 4f); lineTo(15f, 7f)
        moveTo(6f, 7f); lineTo(7f, 20f); lineTo(17f, 20f); lineTo(18f, 7f)
    }
    val Refresh = line("refresh") {
        moveTo(19f, 12f); arcTo(7f, 7f, 0f, true, true, 16.9f, 7f); moveTo(17f, 3f); lineTo(17f, 7f); lineTo(13f, 7f)
    }
}
