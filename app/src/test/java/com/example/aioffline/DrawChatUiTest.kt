package com.example.aioffline

import android.app.Application
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * A05.42 (Tín: "dùng tính năng vẽ bị bung thêm 100 tính năng … chat tự động sử dụng xưởng"): drawing asked in the chat goes to
 * the Xưởng (a stand-in gateway answers as GPT), never to the project AI.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xhdpi")
class DrawChatUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val apple = listOf(
        "................", ".......1........", "......199.......", "....11111111....", "...1555555551...", "..152555555551..",
        "..155555555551..", "..155555555551..", "..155555555551..", "..15555555555f1.", "..155555555551..", "...1555555551...",
        "...155555ff51...", "....11111111....", "................", "................"
    ).joinToString("\n", "```\n", "\n```")

    private val snake = "<!DOCTYPE html><html><body><canvas id=c></canvas><button id=up>▲</button><script>\n" +
        "let diem=0;document.addEventListener('keydown',e=>diem++);\n</script></body></html>"

    private fun app(): Application {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = UiPrefs(app)
        prefs.toolsAuto = false
        prefs.mode = AssistantMode.GPT
        FakeAndroidKeyStore.install()
        assertTrue(PairingStore(app).save("t".repeat(32)))
        File(app.filesDir, "conversations.json").delete()
        File(app.filesDir, "sprites").deleteRecursively()
        File(app.filesDir, "games").deleteRecursively()
        return app
    }

    private fun send(text: String) {
        compose.onNode(hasSetTextAction()).performTextInput(text)
        compose.onNodeWithContentDescription("Gửi").performClick()
        compose.waitForIdle()
    }

    /** Waits for [text], letting the app's timers run (the game check waits on the main looper). */
    private fun waitFor(text: String, ms: Long = 20_000) = runCatching {
        compose.waitUntil(ms) {
            ShadowLooper.idleMainLooper(250, TimeUnit.MILLISECONDS)
            compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }.onFailure { println(compose.onRoot(useUnmergedTree = true).printToString()); throw it }

    @Test fun drawingAskedInTheChatIsMadeInTheStudio() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        FakeGateway { body -> if ("Vẽ ảnh pixel" in body) apple else "Tra loi" }.use { gateway ->
            assumeTrue("port 18787 is taken (a real gateway runs here)", gateway.ok)
            val app = app()
            try {
                ActivityScenario.launch(MainActivity::class.java).use {
                    // Nothing named to draw: the Xưởng opens, no AI is asked (before: the project AI added features for 10 minutes).
                    send("dùng tính năng vẽ")
                    compose.onNodeWithText("Ảnh pixel cho game · 12").assertExists()
                    assertTrue(gateway.asked.isEmpty())
                    compose.onNodeWithText("Chat").performClick()
                    compose.waitForIdle()
                    compose.onNodeWithText("chạm AI vẽ", substring = true).assertExists()
                    // "vẽ con mèo cam": drawn in the chat, kept in the Xưởng under a name games can use.
                    send("vẽ con mèo cam")
                    waitFor("SPRITES.meo_cam · 16×16")
                    compose.onNodeWithText("lưu vào Xưởng", substring = true).assertExists()
                    compose.onNodeWithTag("sprite-block").assertExists()
                    assertEquals(1, gateway.asked.size)
                    assertTrue(gateway.asked[0].contains("Vẽ ảnh pixel 16x16") && gateway.asked[0].contains("con mèo cam"))
                    val saved = SpriteStore(File(app.filesDir, "sprites")).load("meo_cam")
                    assertNotNull(saved)
                    assertEquals(5, saved!!.frames[0][4 * 16 + 4])
                    // "Sửa trong Xưởng" opens it in the editor.
                    compose.onNodeWithText("Sửa trong Xưởng").performClick()
                    compose.waitForIdle()
                    compose.onNodeWithText("Trong game: SPRITES.meo_cam · 16×16").assertExists()
                }
            } finally { FakeAndroidKeyStore.uninstall() }
        }
    }

    @Test fun aPictureForAGameIsPutInThatGame() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val edit = "EDIT 2-2\n```html\nlet diem=0;var tao=SPRITES.qua_tao;document.addEventListener('keydown',e=>diem++);\n```"
        FakeGateway { body -> if ("Vẽ ảnh pixel" in body) apple else edit }.use { gateway ->
            assumeTrue("port 18787 is taken (a real gateway runs here)", gateway.ok)
            val app = app()
            GameStore(File(app.filesDir, "games")).save("ran-san-moi", snake)
            try {
                ActivityScenario.launch(MainActivity::class.java).use {
                    // "táo" is "tạo" without accents: this must change the snake game, not make a new game.
                    send("vẽ quả táo cho game rắn săn mồi")
                    waitFor("Đã sửa game")
                    assertTrue(gateway.asked.size >= 2)
                    val change = gateway.asked[1]
                    assertTrue(change, change.contains("Đây là trò chơi hiện tại") && change.contains("SPRITES.qua_tao"))
                    assertTrue(GameStore(File(app.filesDir, "games")).load("ran-san-moi")!!.contains("SPRITES.qua_tao"))
                    assertEquals(setOf("ran-san-moi"), GameStore(File(app.filesDir, "games")).list())
                    compose.onNodeWithText("Sửa game: ran-san-moi").assertExists()
                }
            } finally { FakeAndroidKeyStore.uninstall() }
        }
    }
}
