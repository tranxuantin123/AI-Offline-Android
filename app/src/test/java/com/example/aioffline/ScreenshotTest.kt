package com.example.aioffline

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the real screens to PNG for visual review. Run with -Pscreenshots (skipped otherwise). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xhdpi")
class ScreenshotTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val sample = """
        Đây là ví dụ **Markdown** với `mã nội dòng` và *chữ nghiêng*.

        ## Bảng so sánh
        | Chế độ | Mạng | Chi phí |
        |---|---|---|
        | Offline | Không | 0đ |
        | GPT | Có | Theo API |

        ```kotlin
        fun xinChao(ten: String) = "Xin chào, ${'$'}ten!"
        ```

        - Hiểu tiếng Việt có dấu và không dấu
        - Ghi nhớ trên thiết bị
    """.trimIndent()

    private fun seed(theme: ThemeMode) {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        UiPrefs(ctx).themeMode = theme
        UiPrefs(ctx).toolsAuto = false
        // A05.46: a few lessons for the Sổ kinh nghiệm.
        File(ctx.filesDir, "lessons.json").delete()
        LessonBook(File(ctx.filesDir, "lessons.json")).apply {
            add(LessonKind.GAME, LessonFrom.WEB, "Gắn touchstart cho từng nút để đổi hướng ngay khi chạm.", "mdn:mobile_touch",
                "MDN · Điều khiển cảm ứng cho game", SelfStudy.site(SelfStudy.PAGES[0]))
            add(LessonKind.GAME, LessonFrom.CHECK, GameStudio.NO_BUTTONS)
            add(LessonKind.DRAW, LessonFrom.USER, "Ảnh «chú mèo ngồi màu cam» (vẽ từ mẫu): Này đâu phải con mèo")
            add(LessonKind.GAME, LessonFrom.RULE, "Game luôn có nút tạm dừng")
        }
        ConversationStore(File(ctx.filesDir, "conversations.json")).save(listOf(
            Conversation("1", "Giải thích Markdown và bảng", 3, listOf(
                StoredMessage("Cho mình ví dụ Markdown có bảng và code nhé", true),
                StoredMessage(sample, false, "AI ngoại tuyến"))),
            Conversation("2", "Tôi tên Tín", 2, emptyList()),
            Conversation("3", "Kế hoạch dự án AI Online", 1, emptyList()),
            // A05.42: a picture drawn from the chat.
            Conversation("4", "Vẽ chú chim vàng", 0, listOf(
                StoredMessage("vẽ chú chim vàng cho game", true),
                StoredMessage("Đã vẽ **chú chim vàng**, lưu vào Xưởng: `SPRITES.chim`.\n\n```sprite\n" +
                    Sprites.write(Sprites.starters.first { it.name == "chim" }).trimEnd() + "\n```", false, "Xưởng đồ họa • 1 phút 05 giây")))
        ))
    }

    private lateinit var scenario: ActivityScenario<MainActivity>

    private fun shot(name: String) {
        compose.waitForIdle()
        lateinit var bmp: Bitmap
        scenario.onActivity { a ->
            val v = a.window.decorView
            bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(bmp))
        }
        val dir = File(System.getProperty("screenshot.dir") ?: "build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun run(theme: ThemeMode, suffix: String) {
        assumeTrue(System.getProperty("screenshot.dir") != null)
        seed(theme)
        ActivityScenario.launch(MainActivity::class.java).also { scenario = it }.use {
            shot("1-chat-trong-$suffix")
            compose.onNodeWithContentDescription("Mở thanh bên").performClick()
            shot("2-thanh-ben-$suffix")
            compose.onNodeWithText("Giải thích Markdown và bảng").performClick()
            shot("3-hoi-thoai-$suffix")
            compose.onNodeWithText("Cài đặt").performClick()
            shot("4-cai-dat-$suffix")
            compose.onNodeWithText("APK do GitHub tự build", substring = true).performScrollTo()
            shot("4b-cap-nhat-$suffix")
            compose.onNodeWithText("Quyền của AI").performScrollTo().performClick()
            shot("5-quyen-$suffix")
            compose.onNodeWithText("Kho mã").performClick()
            shot("6-kho-ma-xin-quyen-$suffix")
            compose.onNodeWithText("Cho phép đọc tệp").performClick()
            shot("6b-kho-ma-tren-may-$suffix")
            compose.onNodeWithText("GitHub").performClick()
            compose.onNodeWithText("Cho phép GitHub").performClick()
            shot("7-kho-ma-$suffix")
            compose.onNodeWithText("Terminal").performClick()
            shot("8-terminal-xin-quyen-$suffix")
            compose.onNodeWithText("Cho phép Terminal").performClick()
            compose.onNode(hasSetTextAction()).performTextInput("ls -la ~/storage")
            shot("9-terminal-$suffix")
            compose.onNodeWithText("Chat").performClick()
            compose.onNodeWithContentDescription("Mở thanh bên").performClick()
            compose.onNodeWithText("Bộ nhớ").performClick()
            shot("11-bo-nho-$suffix")
            compose.onNodeWithText("Gắn touchstart cho từng nút", substring = true).performScrollTo()
            shot("11b-so-kinh-nghiem-$suffix")
            // A05.41 Xưởng: pictures, the editor, the AI panel, the games.
            compose.onNodeWithText("Xưởng").performClick()
            compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasText("chim")).fetchSemanticsNodes().isNotEmpty() }
            shot("13-xuong-do-hoa-$suffix")
            compose.onNodeWithText("chim").performClick()
            shot("14-xuong-ve-$suffix")
            compose.onNodeWithText("Phóng to").performClick()
            compose.onNodeWithText("Phóng to").performClick()
            shot("14b-xuong-phong-to-$suffix")
            compose.onNodeWithContentDescription("Thư viện ảnh").performClick()
            compose.onNodeWithText("AI vẽ").performClick()
            shot("15-xuong-ai-ve-$suffix")
            // A05.45: the template library draws at once.
            compose.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("vẽ con chó màu đen")
            compose.onNodeWithText("Vẽ").performClick()
            compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasText("Vẽ từ mẫu có sẵn", substring = true)).fetchSemanticsNodes().isNotEmpty() }
            shot("15b-xuong-mau-$suffix")
            compose.onNodeWithText("Game").performClick()
            shot("16-xuong-game-$suffix")
            compose.onNodeWithText("Chat").performClick()
            compose.onNodeWithContentDescription("Mở thanh bên").performClick()
            compose.onNodeWithText("Vẽ chú chim vàng").performClick()
            shot("17-chat-ve-$suffix")
            compose.onNodeWithContentDescription("Công cụ").performClick()
            shot("12-cong-cu-$suffix")
        }
    }

    @Test fun dark() = run(ThemeMode.DARK, "toi")
    @Test fun light() = run(ThemeMode.LIGHT, "sang")
}
