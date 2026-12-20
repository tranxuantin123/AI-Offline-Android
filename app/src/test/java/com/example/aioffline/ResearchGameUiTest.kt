package com.example.aioffline

import android.app.Application
import android.net.ConnectivityManager
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * A05.50, phone 23:25: Tín asked the AI to study GitHub, then write a 2D role-playing game, run it, fix it, keep what it
 * learnt and report its sources; the app only showed the GitHub report. Now the studio does the whole job and ends with a
 * report. A stand-in gateway answers as GPT; GitHub cannot be reached here (no validated network), which the report says.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xhdpi")
class ResearchGameUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val tin = "Tự tìm và phân tích ít nhất 2 kho mã nguồn mở trên GitHub liên quan đến game nhập vai 2D. So sánh kỹ thuật, " +
        "chọn phương án phù hợp rồi tự viết game, chạy thử, phát hiện lỗi và sửa lỗi. Lưu lại kinh nghiệm để sử dụng cho dự án sau. " +
        "Báo cáo kết quả và nguồn tham khảo."
    private val game = "```html\n<!DOCTYPE html><html><body><canvas id=c></canvas><button id=u>▲</button><script>\n" +
        "let d=0;u.addEventListener('pointerdown',()=>d++);\nfunction loop(){requestAnimationFrame(loop);}\nloop();\n</script></body></html>\n```"

    private fun send(text: String) {
        compose.onNode(hasSetTextAction()).performTextInput(text)
        compose.onNodeWithContentDescription("Gửi").performClick()
        compose.waitForIdle()
    }

    private fun count(text: String) = compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().size

    private fun waitFor(text: String, times: Int = 1, ms: Long = 60_000) = runCatching {
        compose.waitUntil(ms) {
            ShadowLooper.idleMainLooper(250, TimeUnit.MILLISECONDS)
            count(text) >= times
        }
    }.onFailure {
        // A05.50: printing waits for the UI to be idle, which it is not while the AI still works: keep the real failure.
        runCatching { println(compose.onRoot(useUnmergedTree = true).printToString()) }
        throw it
    }

    @Test fun aStudyAndBuildRequestIsDoneWholeAndReported() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        FakeGateway { body -> if ("Viết trò chơi HTML5" in body) game else "Tra loi" }.use { gateway ->
            assumeTrue("port 18787 is taken (a real gateway runs here)", gateway.ok)
            val app = ApplicationProvider.getApplicationContext<Application>()
            val prefs = UiPrefs(app)
            prefs.toolsAuto = false
            prefs.mode = AssistantMode.GPT
            FakeAndroidKeyStore.install()
            assertTrue(PairingStore(app).save("t".repeat(32)))
            PermissionStore(app).save(PermissionSettings(setOf(AiPermission.INTERNET, AiPermission.GITHUB)))
            File(app.filesDir, "conversations.json").delete()
            File(app.filesDir, "games").deleteRecursively()
            File(app.filesDir, "lessons.json").delete()
            // No validated network: the lookup says so instead of reaching the real GitHub.
            val cm = app.getSystemService(ConnectivityManager::class.java)
            cm.activeNetwork?.let { shadowOf(cm).setNetworkCapabilities(it, ShadowNetworkCapabilities.newInstance()) }
            assertFalse(AutoTaskService.connected(app))
            try {
                ActivityScenario.launch(MainActivity::class.java).use {
                    send(tin)
                    waitFor("Báo cáo · game nhap-vai-2d")
                    // Said once by the lookup, once in the report.
                    assertEquals(2, count("Chưa có mạng để tra GitHub."))
                    assertEquals(1, count("Xưởng game: AI viết game nhập vai 2D chạy ngay trong app"))
                    // The kind's description is what the model was asked to build.
                    val create = gateway.asked.first { "Viết trò chơi HTML5" in it }
                    assertTrue(create, create.contains("bản đồ ô vuông nhìn từ trên xuống"))
                    assertTrue(count("Đã tạo game nhap-vai-2d") == 1)
                    assertNotNull(GameStore(File(app.filesDir, "games")).load("nhap-vai-2d"))
                    // The report: no source (and why), the check, the lessons; how to play.
                    assertEquals(1, count("Nguồn tham khảo: chưa đọc được kho GitHub nào (Chưa có mạng để tra GitHub.)"))
                    assertEquals(1, count("Chạy thử trong app:"))
                    assertEquals(1, count("Kinh nghiệm:"))
                    assertEquals(1, count("Nhắn chạy thử để chơi."))

                    // A search only (GPT's A05.48 feature) stays a search: no second game.
                    val asked = gateway.asked.size
                    send("Tìm kho GitHub để làm game rắn săn mồi")
                    waitFor("Chưa có mạng để tra GitHub.", times = 3)
                    assertEquals(1, count("Xưởng game: AI viết game"))
                    assertEquals(asked, gateway.asked.size)
                }
            } finally { FakeAndroidKeyStore.uninstall() }
        }
    }
}
