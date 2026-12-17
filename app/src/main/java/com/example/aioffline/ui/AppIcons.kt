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
    val Folder = line("folder") {
        moveTo(3f, 7f); lineTo(3f, 18f); lineTo(21f, 18f); lineTo(21f, 9f); lineTo(12f, 9f); lineTo(10f, 6f); lineTo(3f, 6f); close()
    }
    val Pencil = line("pencil") { moveTo(4f, 20f); lineTo(5f, 15.5f); lineTo(16f, 4.5f); lineTo(19.5f, 8f); lineTo(8.5f, 19f); close(); moveTo(14f, 6.5f); lineTo(17.5f, 10f) }
    val Terminal = line("terminal") {
        moveTo(3f, 5f); lineTo(21f, 5f); lineTo(21f, 19f); lineTo(3f, 19f); close()
        moveTo(7f, 9f); lineTo(10f, 12f); lineTo(7f, 15f); moveTo(12f, 15f); lineTo(16f, 15f)
    }
    val Globe = line("globe") {
        moveTo(12f, 3f); arcTo(9f, 9f, 0f, true, true, 11.99f, 3f); close()
        moveTo(3f, 12f); lineTo(21f, 12f)
        moveTo(12f, 3f); arcTo(4.5f, 9f, 0f, false, true, 12f, 21f); arcTo(4.5f, 9f, 0f, false, true, 12f, 3f)
    }
    val Branch = line("branch") {
        moveTo(6f, 4f); lineTo(6f, 20f)
        moveTo(6f, 15f); arcTo(6f, 6f, 0f, false, false, 12f, 9f); lineTo(16f, 9f)
        moveTo(18f, 7f); arcTo(2f, 2f, 0f, true, true, 17.99f, 7f)
    }
    val Drive = line("drive") { moveTo(8.5f, 4f); lineTo(15.5f, 4f); lineTo(22f, 15f); lineTo(18.5f, 20f); lineTo(5.5f, 20f); lineTo(2f, 15f); close(); moveTo(8.5f, 4f); lineTo(15f, 15f); lineTo(22f, 15f) }
    val Shield = line("shield") { moveTo(12f, 3f); lineTo(20f, 6f); lineTo(20f, 12f); arcTo(9f, 9f, 0f, false, true, 12f, 21f); arcTo(9f, 9f, 0f, false, true, 4f, 12f); lineTo(4f, 6f); close(); moveTo(8.5f, 12f); lineTo(11f, 14.5f); lineTo(15.5f, 9.5f) }
    /** A05.41 Xưởng: pixel tiles and a plus (pictures and games made in the app). */
    val Studio = line("studio") {
        moveTo(4f, 4f); lineTo(10f, 4f); lineTo(10f, 10f); lineTo(4f, 10f); close()
        moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f); lineTo(14f, 10f); close()
        moveTo(4f, 14f); lineTo(10f, 14f); lineTo(10f, 20f); lineTo(4f, 20f); close()
        moveTo(17f, 14f); lineTo(17f, 20f); moveTo(14f, 17f); lineTo(20f, 17f)
    }
    val Plus = line("plus") { moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f) }
    val Pause = line("pause") { moveTo(9f, 6f); lineTo(9f, 18f); moveTo(15f, 6f); lineTo(15f, 18f) }
    val Chat = line("chat") {
        moveTo(5f, 5f); lineTo(19f, 5f); arcTo(2f, 2f, 0f, false, true, 21f, 7f); lineTo(21f, 15f)
        arcTo(2f, 2f, 0f, false, true, 19f, 17f); lineTo(10f, 17f); lineTo(6f, 20.5f); lineTo(6f, 17f); lineTo(5f, 17f)
        arcTo(2f, 2f, 0f, false, true, 3f, 15f); lineTo(3f, 7f); arcTo(2f, 2f, 0f, false, true, 5f, 5f); close()
    }
    val Memory = line("memory") {
        moveTo(4f, 6f); arcTo(8f, 2.6f, 0f, true, true, 20f, 6f); arcTo(8f, 2.6f, 0f, true, true, 4f, 6f)
        moveTo(4f, 6f); lineTo(4f, 18f); arcTo(8f, 2.6f, 0f, false, false, 20f, 18f); lineTo(20f, 6f)
        moveTo(4f, 12f); arcTo(8f, 2.6f, 0f, false, false, 20f, 12f)
    }
    val Commands = line("commands") {
        moveTo(9f, 6f); lineTo(20f, 6f); moveTo(9f, 12f); lineTo(20f, 12f); moveTo(9f, 18f); lineTo(20f, 18f)
        moveTo(4.5f, 6f); lineTo(4.6f, 6f); moveTo(4.5f, 12f); lineTo(4.6f, 12f); moveTo(4.5f, 18f); lineTo(4.6f, 18f)
    }
    val Stop = line("stop") { moveTo(7f, 7f); lineTo(17f, 7f); lineTo(17f, 17f); lineTo(7f, 17f); close() }
    val Image = line("image") {
        moveTo(5f, 4f); lineTo(19f, 4f); arcTo(2f, 2f, 0f, false, true, 21f, 6f); lineTo(21f, 18f)
        arcTo(2f, 2f, 0f, false, true, 19f, 20f); lineTo(5f, 20f); arcTo(2f, 2f, 0f, false, true, 3f, 18f); lineTo(3f, 6f)
        arcTo(2f, 2f, 0f, false, true, 5f, 4f); close()
        moveTo(3.5f, 16.5f); lineTo(8.5f, 11.5f); lineTo(13f, 16f); lineTo(16f, 13f); lineTo(20.5f, 17.5f)
        moveTo(15.5f, 8.5f); lineTo(15.6f, 8.5f)
    }
    val Mic = line("mic") {
        moveTo(9f, 6f); arcTo(3f, 3f, 0f, false, true, 15f, 6f); lineTo(15f, 11f); arcTo(3f, 3f, 0f, false, true, 9f, 11f); close()
        moveTo(5.5f, 11f); arcTo(6.5f, 6.5f, 0f, false, false, 18.5f, 11f)
        moveTo(12f, 17.5f); lineTo(12f, 21f)
    }
    val Speaker = line("speaker") {
        moveTo(4f, 9.5f); lineTo(8f, 9.5f); lineTo(12.5f, 5.5f); lineTo(12.5f, 18.5f); lineTo(8f, 14.5f); lineTo(4f, 14.5f); close()
        moveTo(16f, 9f); arcTo(4f, 4f, 0f, false, true, 16f, 15f)
        moveTo(18.5f, 6.5f); arcTo(7.5f, 7.5f, 0f, false, true, 18.5f, 17.5f)
    }
}
