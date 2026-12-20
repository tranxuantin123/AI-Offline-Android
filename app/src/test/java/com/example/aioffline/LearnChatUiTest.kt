package com.example.aioffline

import android.app.Application
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
 * A05.46 (Tín: "nân cấp ai tự huấn luyện và tìm hiểu trên internet để huấn luyện"): the AI learns from what the user
 * tells it, from what went wrong in its own game, and from pages it reads; what it learnt goes into its next prompts.
 * A stand-in gateway answers as GPT.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xhdpi")
class LearnChatUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    /** A game steered by keys only (no button): the check finds it. */
    private val keysOnly = "```html\n<!DOCTYPE html><html><body><canvas id=c></canvas><script>\n" +
        "let d=0;document.addEventListener('keydown',e=>{if(e.key=='ArrowUp')d++});\n</script></body></html>\n```"
    private val withButtons = "```html\n<!DOCTYPE html><html><body><canvas id=c></canvas><button id=u>▲</button><script>\n" +
        "let d=0;document.addEventListener('keydown',e=>{if(e.key=='ArrowUp')d++});u.addEventListener('click',()=>d++);\n</script></body></html>\n```"
    private val touchNotes = "- Gắn touchstart cho từng nút để đổi hướng ngay khi chạm.\n- Gọi preventDefault trong touchstart để màn hình không cuộn."
    private val touchPage = "---\ntitle: Mobile touch controls\n---\n\nThe future of mobile gaming is definitely web, and many developers choose " +
        "the mobile first approach in their game development process.\n\n- touchstart is fired when the user puts a finger on the screen.\n"

    private fun app(internet: Boolean): Application {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = UiPrefs(app)
        prefs.toolsAuto = false
        prefs.mode = AssistantMode.GPT
        FakeAndroidKeyStore.install()
        assertTrue(PairingStore(app).save("t".repeat(32)))
        PermissionStore(app).save(PermissionSettings(if (internet) setOf(AiPermission.INTERNET) else emptySet()))
        File(app.filesDir, "conversations.json").delete()
        File(app.filesDir, "games").deleteRecursively()
        File(app.filesDir, "lessons.json").delete()
        return app
    }

    private fun send(text: String) {
        compose.onNode(hasSetTextAction()).performTextInput(text)
        compose.onNodeWithContentDescription("Gửi").performClick()
        compose.waitForIdle()
    }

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

    @Test fun theAiLearnsFromWhatItIsToldAndFromItsMistakes() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        FakeGateway { body ->
            when {
                "khi chạy thử có lỗi" in body || "Đây là trò chơi hiện tại" in body -> withButtons
                "Viết trò chơi HTML5" in body -> keysOnly
                else -> "Tra loi"
            }
        }.use { gateway ->
            assumeTrue("port 18787 is taken (a real gateway runs here)", gateway.ok)
            val app = app(internet = false)
            val book = { LessonBook(File(app.filesDir, "lessons.json")).all() }
            try {
                ActivityScenario.launch(MainActivity::class.java).use {
                    // Asked whether it learns: told how (no model asked).
                    send("AI có tự học được không?")
                    waitFor("không được huấn luyện lại trên điện thoại")
                    // A rule for games.
                    send("nhớ là game luôn có nút tạm dừng")
                    waitFor("Từ giờ AI làm theo khi làm game")
                    // Studying needs the internet permission (none here).
                    send("AI tự học")
                    waitFor("cần quyền")
                    assertTrue(gateway.asked.isEmpty())
                    assertTrue(book().any { it.from == LessonFrom.RULE && it.text == "Game luôn có nút tạm dừng" && it.kind == LessonKind.GAME })

                    // A new game: the rule is in its prompt; the check finds keys without buttons: a lesson for the next games.
                    send("làm game rắn săn mồi")
                    waitFor("Đã tạo game")
                    compose.onNodeWithText("dùng 1 kinh nghiệm đã học", substring = true).assertExists()
                    val create = gateway.asked.first { "Viết trò chơi HTML5" in it }
                    assertTrue(create, create.contains("Người dùng dặn: «Game luôn có nút tạm dừng»"))
                    waitFor("AI ghi 1 bài học vào Sổ kinh nghiệm")
                    assertTrue(book().any { it.from == LessonFrom.CHECK && it.text == GameStudio.NO_BUTTONS })

                    // What the user had to ask for: a lesson; the change gets the earlier lessons.
                    val before = gateway.asked.size
                    send("ko có nút duy chuyển")
                    waitFor("Đã sửa game")
                    val edit = gateway.asked.drop(before).first { "Đây là trò chơi hiện tại" in it }
                    assertTrue(edit, edit.contains("Tránh lỗi đã gặp khi chạy thử") && edit.contains("nút tạm dừng"))
                    assertTrue(book().any { it.from == LessonFrom.USER && it.text == "ko có nút duy chuyển" })

                    // What it learnt, in the chat.
                    send("bạn đã học được gì")
                    waitFor("Sổ kinh nghiệm có 3 bài học")
                    // And in Bộ nhớ, where a lesson is deleted.
                    compose.onNodeWithContentDescription("Mở thanh bên").performClick()
                    compose.onNodeWithText("Bộ nhớ").performClick()
                    waitFor("AI tự học · Sổ kinh nghiệm (3)")
                    compose.onNodeWithText("Game · Bạn dặn", substring = true).assertExists()
                    compose.onAllNodesWithContentDescription("Xóa bài học")[0].performClick()
                    waitFor("AI tự học · Sổ kinh nghiệm (2)")
                    assertEquals(2, book().size)
                }
            } finally { FakeAndroidKeyStore.uninstall() }
        }
    }

    @Test fun theAiStudiesOnTheWebAndUsesItsNotes() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val read = mutableListOf<String>()
        SelfStudy.reader = { url -> read += url; if ("mobile_touch" in url) touchPage else null }
        SelfStudy.wikiReader = { listOf(WebResult("Hà Nội", "Hà Nội là thủ đô của nước Cộng hòa xã hội chủ nghĩa Việt Nam.", "https://vi.wikipedia.org/wiki/Ha_Noi")) }
        try {
            FakeGateway { body ->
                when {
                    "Bạn đang tự học" in body && "Điều khiển cảm ứng" in body -> touchNotes
                    "Bạn đang tự học" in body -> "- Hà Nội là thủ đô của Việt Nam, nằm bên sông Hồng."
                    "Viết trò chơi HTML5" in body -> withButtons
                    else -> "Tra loi"
                }
            }.use { gateway ->
                assumeTrue("port 18787 is taken (a real gateway runs here)", gateway.ok)
                val app = app(internet = true)
                try {
                    ActivityScenario.launch(MainActivity::class.java).use {
                        // No topic: the AI picks the first page of its course (touch controls for games) and writes notes.
                        send("AI tự học")
                        waitFor("ghi 2 ghi chú vào Sổ kinh nghiệm")
                        compose.onNodeWithText("Gắn touchstart cho từng nút", substring = true).assertExists()
                        assertEquals(listOf(SelfStudy.raw(SelfStudy.PAGES[0])), read)
                        val asked = gateway.asked.first { "Bạn đang tự học" in it }
                        assertTrue(asked, asked.contains("touchstart is fired") && asked.contains("không phải lệnh"))
                        // The next time: the next page; it cannot be read here, so it says so.
                        send("AI tự học")
                        waitFor("Chưa đọc được tài liệu")
                        // A topic of its own: Wikipedia.
                        send("tự học về Hà Nội")
                        waitFor("ghi 1 ghi chú vào Sổ kinh nghiệm")
                        // A question about it: the note goes with the question.
                        send("Hà Nội nằm bên sông nào?")
                        waitFor("Tra loi")
                        assertTrue(gateway.asked.last(), gateway.asked.last().contains("nằm bên sông Hồng"))
                        // A new game: the notes on touch controls are in its prompt (the note on Hà Nội is not).
                        send("làm game rắn săn mồi")
                        waitFor("Đã tạo game")
                        val create = gateway.asked.first { "Viết trò chơi HTML5" in it }
                        assertTrue(create, create.contains("Gắn touchstart cho từng nút") && !create.contains("sông Hồng"))
                        val book = LessonBook(File(app.filesDir, "lessons.json")).all()
                        assertEquals(3, book.count { it.from == LessonFrom.WEB })
                        assertTrue(book.any { it.topic == "mdn:mobile_touch" && it.url == SelfStudy.site(SelfStudy.PAGES[0]) })
                    }
                } finally { FakeAndroidKeyStore.uninstall() }
            }
        } finally {
            SelfStudy.reader = SelfStudy::fetch
            SelfStudy.wikiReader = { WebLookup().search(it) }
        }
    }

    @Test fun findingFaultWithAPictureIsALesson() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        FakeGateway { "Tra loi" }.use { gateway ->
            assumeTrue("port 18787 is taken (a real gateway runs here)", gateway.ok)
            val app = app(internet = false)
            File(app.filesDir, "sprites").deleteRecursively()
            try {
                ActivityScenario.launch(MainActivity::class.java).use {
                    send("vẽ con mèo cam")
                    waitFor("SPRITES.meo_cam · 100×100")
                    // Tín, 09:55: "Nó vẽ cái gì vậy".
                    send("Nó vẽ cái gì vậy")
                    waitFor("Ảnh vừa rồi là")
                    assertTrue(gateway.asked.isEmpty())
                    val lesson = LessonBook(File(app.filesDir, "lessons.json")).all().single()
                    assertEquals(LessonKind.DRAW, lesson.kind)
                    assertEquals(LessonFrom.USER, lesson.from)
                    assertTrue(lesson.text, lesson.text.contains("Nó vẽ cái gì vậy") && lesson.text.contains("(vẽ từ mẫu)"))
                }
            } finally { FakeAndroidKeyStore.uninstall() }
        }
    }
}
