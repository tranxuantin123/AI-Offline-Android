package com.example.aioffline

import android.app.Application
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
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

    /** A05.43: the AI answers a drawing with SVG shapes (a 100×100 picture). */
    private val cat = "```svg\n<svg viewBox=\"0 0 100 100\" xmlns=\"http://www.w3.org/2000/svg\">" +
        "<polygon points=\"22,40 30,10 46,30\" fill=\"#f97316\" stroke=\"#0b1220\" stroke-width=\"3\"/>" +
        "<polygon points=\"78,40 70,10 54,30\" fill=\"#f97316\" stroke=\"#0b1220\" stroke-width=\"3\"/>" +
        "<circle cx=\"50\" cy=\"55\" r=\"34\" fill=\"#f97316\" stroke=\"#0b1220\" stroke-width=\"4\"/>" +
        "<circle cx=\"38\" cy=\"50\" r=\"5\" fill=\"#0b1220\"/><circle cx=\"62\" cy=\"50\" r=\"5\" fill=\"#0b1220\"/></svg>\n```"
    private val apple = "```svg\n<svg viewBox=\"0 0 100 100\"><circle cx=\"50\" cy=\"58\" r=\"34\" fill=\"#ef4444\" stroke=\"#0b1220\" stroke-width=\"4\"/>" +
        "<rect x=\"47\" y=\"12\" width=\"6\" height=\"16\" fill=\"#a16207\"/></svg>\n```"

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

    /**
     * Waits for [text], letting the app's timers run (the game check waits on the main looper). A05.50: up to 60 s;
     * aRequestBeyondTheTemplateHasTheAiChangeIt takes about 6 s alone and passed 20 s in a full run on 4 workers.
     */
    private fun waitFor(text: String, ms: Long = 60_000) = runCatching {
        compose.waitUntil(ms) {
            ShadowLooper.idleMainLooper(250, TimeUnit.MILLISECONDS)
            compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }.onFailure {
        // A05.50: printing waits for the UI to be idle, which it is not while the AI still works: keep the real failure.
        runCatching { println(compose.onRoot(useUnmergedTree = true).printToString()) }
        throw it
    }

    @Test fun drawingAskedInTheChatIsMadeInTheStudio() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        FakeGateway { body -> if ("bằng SVG" in body) cat else "Tra loi" }.use { gateway ->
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
                    // A05.45: a cat is in the template library: drawn at once in the colour asked, no AI asked.
                    send("vẽ con mèo cam")
                    waitFor("SPRITES.meo_cam · 100×100")
                    compose.onNodeWithText("từ mẫu có sẵn", substring = true).assertExists()
                    compose.onNodeWithTag("sprite-block").assertExists()
                    assertTrue(gateway.asked.isEmpty())
                    val store = SpriteStore(File(app.filesDir, "sprites"))
                    val saved = store.load("meo_cam")
                    assertNotNull(saved)
                    assertEquals(100, saved!!.size)
                    assertEquals(6, saved.frames[0][30 * 100 + 50])            // orange head
                    // The same again: the one in the Xưởng, not a copy.
                    send("vẽ con mèo cam")
                    waitFor("Xưởng đã có")
                    assertNull(store.load("meo_cam_2"))
                    // "AI tự vẽ …": the AI draws it alone.
                    send("AI tự vẽ con mèo cam")
                    waitFor("SPRITES.meo_cam_2 · 100×100")
                    assertEquals(1, gateway.asked.size)
                    assertTrue(gateway.asked[0].contains("bằng SVG 100x100") && gateway.asked[0].contains("con mèo cam"))
                    val drawn = store.load("meo_cam_2")!!
                    assertEquals(6, drawn.frames[0][55 * 100 + 50])            // orange
                    assertEquals(1, drawn.frames[0][50 * 100 + 38])            // an eye
                    // "Sửa trong Xưởng" opens it in the editor.
                    // The newest picture is the lowest on the screen (the order in the tree is not the order shown).
                    val tops = compose.onAllNodesWithText("Sửa trong Xưởng").fetchSemanticsNodes().map { it.boundsInRoot.top }
                    compose.onAllNodesWithText("Sửa trong Xưởng")[tops.indexOf(tops.max())].performClick()
                    compose.waitForIdle()
                    compose.onNodeWithText("Trong game: SPRITES.meo_cam_2 · 100×100").assertExists()
                }
            } finally { FakeAndroidKeyStore.uninstall() }
        }
    }

    @Test fun aPictureForAGameIsPutInThatGame() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val edit = "EDIT 2-2\n```html\nlet diem=0;var tao=SPRITES.tao;document.addEventListener('keydown',e=>diem++);\n```"
        FakeGateway { body -> if ("bằng SVG" in body) apple else edit }.use { gateway ->
            assumeTrue("port 18787 is taken (a real gateway runs here)", gateway.ok)
            val app = app()
            GameStore(File(app.filesDir, "games")).save("ran-san-moi", snake)
            try {
                ActivityScenario.launch(MainActivity::class.java).use {
                    // "táo" is "tạo" without accents: this must change the snake game, not make a new game.
                    send("vẽ quả táo cho game rắn săn mồi")
                    waitFor("Đã sửa game")
                    // A05.45: the apple is the starter SPRITES.tao (the template library), so only the game is asked of the AI.
                    assertTrue(gateway.asked.isNotEmpty())
                    val change = gateway.asked[0]
                    assertTrue(change, change.contains("Đây là trò chơi hiện tại") && change.contains("SPRITES.tao"))
                    assertTrue(GameStore(File(app.filesDir, "games")).load("ran-san-moi")!!.contains("SPRITES.tao"))
                    assertEquals(setOf("ran-san-moi"), GameStore(File(app.filesDir, "games")).list())
                    compose.onNodeWithText("Sửa game: ran-san-moi").assertExists()
                }
            } finally { FakeAndroidKeyStore.uninstall() }
        }
    }

    /**
     * A05.43, Tín's screenshot: "vẽ con mèo cam" in the Xưởng showed "Mô hình chưa sẵn sàng." although the AI had answered
     * (every ModelResult carries that text). Now: when no picture comes out, the app says so and shows what the AI wrote.
     */
    @Test fun noPictureSaysWhatTheAiWroteNotAWrongError() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        FakeGateway { "Xin lỗi, tôi chỉ là mô hình ngôn ngữ." }.use { gateway ->
            assumeTrue("port 18787 is taken (a real gateway runs here)", gateway.ok)
            val app = app()
            try {
                ActivityScenario.launch(MainActivity::class.java).use {
                    send("vẽ con kỳ lân")
                    waitFor("AI chưa vẽ ra ảnh")
                    compose.onNodeWithText("AI viết: «Xin lỗi, tôi chỉ là mô hình ngôn ngữ.»", substring = true).assertExists()
                    assertTrue(compose.onAllNodes(hasText("Mô hình chưa sẵn sàng", substring = true)).fetchSemanticsNodes().isEmpty())
                    assertNull(SpriteStore(File(app.filesDir, "sprites")).load("ky_lan"))
                    // The same in the Xưởng's "AI vẽ" panel.
                    compose.onNodeWithText("Xưởng").performClick()
                    compose.waitForIdle()
                    compose.onNodeWithText("AI vẽ").performClick()
                    compose.onNodeWithText("AI vẽ ảnh 100×100").assertExists()
                    compose.onNode(hasSetTextAction()).performTextInput("con kỳ lân")
                    compose.onNodeWithText("Vẽ").performClick()
                    waitFor("AI viết: «Xin lỗi")
                    assertTrue(compose.onAllNodes(hasText("Mô hình chưa sẵn sàng", substring = true)).fetchSemanticsNodes().isEmpty())
                    assertEquals(2, gateway.asked.size)
                }
            } finally { FakeAndroidKeyStore.uninstall() }
        }
    }

    /**
     * A05.44 (Tín: "thoát ra xưởng AI không vẽ nữa"): the Xưởng's drawing goes on while another tab is shown, and the picture is
     * there on return. "Vẽ lại" draws again in place of it (same name); "Sửa" opens it.
     */
    @Test fun theStudioDrawingGoesOnOutsideTheStudio() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val gate = java.util.concurrent.CountDownLatch(1)
        FakeGateway { body -> gate.await(20, TimeUnit.SECONDS); if ("bằng SVG" in body) cat else "Tra loi" }.use { gateway ->
            assumeTrue("port 18787 is taken (a real gateway runs here)", gateway.ok)
            val app = app()
            val store = SpriteStore(File(app.filesDir, "sprites"))
            try {
                ActivityScenario.launch(MainActivity::class.java).use {
                    compose.onNodeWithText("Xưởng").performClick()
                    compose.waitForIdle()
                    compose.onNodeWithText("AI vẽ").performClick()
                    compose.onNode(hasSetTextAction()).performTextInput("con kỳ lân")
                    compose.onNodeWithText("Vẽ").performClick()
                    waitFor("Có thể rời Xưởng")
                    // Leave the Xưởng while the AI draws; the answer comes while the chat is shown.
                    compose.onNodeWithText("Chat").performClick()
                    compose.waitForIdle()
                    gate.countDown()
                    compose.waitUntil(20_000) { ShadowLooper.idleMainLooper(250, TimeUnit.MILLISECONDS); store.load("ky_lan") != null }
                    compose.onNodeWithText("Xưởng").performClick()
                    waitFor("AI tự vẽ. Đã lưu: SPRITES.ky_lan.")
                    compose.onNodeWithTag("ai-draw-result").assertExists()
                    // Vẽ lại: in place of this picture (no meo_cam_2).
                    compose.onNodeWithText("Vẽ lại").performClick()
                    waitFor("AI tự vẽ. Đã lưu: SPRITES.ky_lan.")
                    assertEquals(2, gateway.asked.size)
                    assertNull(store.load("ky_lan_2"))
                    assertEquals(6, store.load("ky_lan")!!.frames[0][55 * 100 + 50])
                    // Sửa opens it in the editor.
                    compose.onNodeWithText("Sửa").performClick()
                    compose.waitForIdle()
                    compose.onNodeWithText("Trong game: SPRITES.ky_lan · 100×100").assertExists()
                }
            } finally { FakeAndroidKeyStore.uninstall() }
        }
    }

    /**
     * A05.45: more than the template has ("con chó đội mũ"): the AI gets the template and changes it; when what it sends back has
     * lost the picture, the template is kept and the message says what could not be added.
     */
    @Test fun aRequestBeyondTheTemplateHasTheAiChangeIt() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val dog = MauVe.svgs(MauVe.find("con chó")!!, 0).first()
        val hat = "<!-- mũ --><rect x=\"34\" y=\"4\" width=\"32\" height=\"14\" fill=\"#ef4444\" stroke=\"#0b1220\" stroke-width=\"3\"/>"
        FakeGateway { body ->
            when {
                "đội mũ" in body && "vẽ sẵn" in body -> "```svg\n" + dog.replace("</svg>", "$hat</svg>") + "\n```"
                "vẽ sẵn" in body -> "```svg\n<svg viewBox=\"0 0 100 100\"><circle cx=\"50\" cy=\"50\" r=\"20\" fill=\"#ef4444\"/></svg>\n```"
                else -> "Tra loi"
            }
        }.use { gateway ->
            assumeTrue("port 18787 is taken (a real gateway runs here)", gateway.ok)
            val app = app()
            val store = SpriteStore(File(app.filesDir, "sprites"))
            try {
                ActivityScenario.launch(MainActivity::class.java).use {
                    send("vẽ con chó đội mũ")
                    waitFor("SPRITES.cho_doi_mu · 100×100")
                    compose.onNodeWithText("AI sửa từ mẫu chú chó ngồi", substring = true).assertExists()
                    assertTrue(gateway.asked[0].contains("vẽ sẵn") && gateway.asked[0].contains("tai trái (cụp)"))
                    assertEquals(5, store.load("cho_doi_mu")!!.frames[0][10 * 100 + 50])          // the red hat
                    send("vẽ con mèo cầm kiếm")
                    waitFor("AI chưa thêm được «cầm kiếm»")
                    val kept = store.load("meo_cam_kiem")!!
                    assertEquals(MauVe.sprite(MauVe.find("con mèo")!!, 0, "x", "x").frames[0].toList(), kept.frames[0].toList())
                    assertEquals(2, gateway.asked.size)
                }
            } finally { FakeAndroidKeyStore.uninstall() }
        }
    }
}
