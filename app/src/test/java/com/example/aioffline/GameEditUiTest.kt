package com.example.aioffline

import android.app.Application
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** A05.38–39, phones 23:57 and 00:22: after an app update the chat forgot the game, so "thiếu nút di chuyển" went to plain chat. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xhdpi")
class GameEditUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val html = "<!DOCTYPE html><html><body><canvas id=c></canvas><button id=up>▲</button><script>\nlet diem=0;document.addEventListener('keydown',e=>diem++);\n</script></body></html>"

    @Test fun reopenedChatKeepsEditingTheGameAndSendsItsCode() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = UiPrefs(app)
        prefs.toolsAuto = false
        prefs.lastChat = "g"
        GameStore(File(app.filesDir, "games")).save("ran-san-moi", html)
        ConversationStore(File(app.filesDir, "conversations.json")).save(listOf(
            Conversation("g", "làm game rắn săn mồi", 1, listOf(
                StoredMessage("làm game rắn săn mồi", true),
                StoredMessage("Đã tạo game **ran-san-moi** (5 dòng, lưu trong app).", false, "Xưởng game · ran-san-moi • 1 phút")))))
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            // Back in the chat: the "Sửa game" chip is there, so the next message changes the game.
            compose.onNodeWithText("Sửa game: ran-san-moi").assertExists()
            compose.onNode(hasSetTextAction()).performTextInput("gũi lại code mowia")
            compose.onNodeWithContentDescription("Gửi").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Mã game", substring = true).assertExists()
            compose.onNodeWithText("let diem=0;", substring = true).assertExists()
            // Leaving with ✕: a remark about the game still goes to the studio (here: no Qwen, so it says what it needs).
            // A05.47: CI run 31 once found the chip still there right after the click (not seen elsewhere, even on one CPU):
            // the click waits for an enabled chip, the check waits for it to go, and a failure says what was on screen.
            val chip = androidx.compose.ui.test.hasText("Sửa game: ran-san-moi")
            compose.waitUntil(10_000) { compose.onAllNodes(chip and androidx.compose.ui.test.isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(chip).performClick()
            compose.waitForIdle()
            val gone = runCatching { compose.waitUntil(10_000) { compose.onAllNodes(chip).fetchSemanticsNodes().isEmpty() } }.isSuccess
            assertTrue("the chip is still there: " + compose.onAllNodes(chip).fetchSemanticsNodes().joinToString {
                "${it.boundsInRoot} ${it.config}" }, gone)
            compose.onNode(hasSetTextAction()).performTextInput("ko có nút duy chuyển")
            compose.onNodeWithContentDescription("Gửi").performClick()
            // runTurn launches a coroutine. An idle frame may precede the reply in the chat list.
            val reply = androidx.compose.ui.test.hasText("Xưởng game cần Qwen", substring = true)
            compose.waitUntil(10_000) { compose.onAllNodes(reply).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(reply).assertExists()
            compose.onNodeWithText("Sửa game: ran-san-moi").assertExists()
        }
    }

    // A05.40 (Tín: "phần mã viết xong phải gói vô, ấn xem mới mở ra xem").
    @Test fun longCodeIsFoldedUntilXemMa() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val app = ApplicationProvider.getApplicationContext<Application>()
        UiPrefs(app).toolsAuto = false
        UiPrefs(app).lastChat = "c"
        val code = (1..30).joinToString("\n") { "let bien$it = $it;" }
        ConversationStore(File(app.filesDir, "conversations.json")).save(listOf(
            Conversation("c", "mã dài", 1, listOf(StoredMessage("viết mã", true), StoredMessage("Đây:\n```js\n$code\n```", false, "AI trong ứng dụng")))))
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onNodeWithText("js · 30 dòng").assertExists()
            assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("let bien20 = 20;", substring = true)).fetchSemanticsNodes().isEmpty())
            compose.onNodeWithText("Xem mã").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("let bien20 = 20;", substring = true).assertExists()
            compose.onNodeWithText("Đóng").performClick()
        }
    }
}
