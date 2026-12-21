package com.example.aioffline

import android.app.ActivityManager
import android.app.Application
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
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit

/**
 * Opt-in, A05.50 test campaign: the whole app on this computer with a real model, as on the phone with "Trực tiếp" on.
 * The app's engine built for this computer (see NativeModelLiveTest) goes in app/src/testUiTest/jniLibs/libaxt_qwen.so
 * (the unit tests' library path; git ignores that folder), AXT_GGUF names the model (it becomes the app's chat model
 * through a link, nothing is copied) and AXT_OUT a folder for what the AI made (chats, games, pictures), to be checked
 * outside (the games in a real browser). Minutes per test on 4 cores:
 *
 *   ln -s /tmp/libaxt_qwen.so app/src/testUiTest/jniLibs/libaxt_qwen.so
 *   AXT_GGUF=/path/gemma-4-E4B-it-Q4_K_M.gguf AXT_OUT=/tmp/out gradle :app:testUiTestUnitTest --tests '*RealModelUiTest*'
 *
 * Take the link away before running the whole suite: with the engine there, every uiTest sees "Trực tiếp" available,
 * unlike CI.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xhdpi")
class RealModelUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val out = File(System.getenv("AXT_OUT") ?: "build/real-model").apply { mkdirs() }
    private lateinit var app: Application

    private fun ready() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val gguf = System.getenv("AXT_GGUF")
        if (gguf != null && !QwenNative.available)
            println("libaxt_qwen.so not loaded: java.library.path=${System.getProperty("java.library.path")}; " +
                runCatching { System.loadLibrary("axt_qwen") }.exceptionOrNull())
        assumeTrue("set AXT_GGUF and add the host libaxt_qwen.so", gguf != null && QwenNative.available)
        app = ApplicationProvider.getApplicationContext()
        UiPrefs(app).apply { toolsAuto = false; mode = AssistantMode.OFFLINE }
        File(app.filesDir, "conversations.json").delete()
        File(app.filesDir, "games").deleteRecursively()
        File(app.filesDir, "lessons.json").delete()
        val link = File(app.filesDir, "a06-gguf/chat.gguf")
        link.parentFile!!.mkdirs()
        link.delete()
        Files.createSymbolicLink(link.toPath(), File(gguf!!).toPath())
        EmbeddedModels.get(app).enabled = true
        // A phone with room for the model (Robolectric reports no free memory).
        shadowOf(app.getSystemService(ActivityManager::class.java)).setMemoryInfo(ActivityManager.MemoryInfo().apply {
            availMem = 10L shl 30; totalMem = 15L shl 30; lowMemory = false })
    }

    private fun send(text: String) {
        compose.onNode(hasSetTextAction()).performTextInput(text)
        compose.onNodeWithContentDescription("Gửi").performClick()
        compose.waitForIdle()
    }

    private fun count(text: String) = compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().size

    private fun screen(): String = runCatching { compose.onRoot(useUnmergedTree = true).printToString(Int.MAX_VALUE) }.getOrDefault("")

    /**
     * Waits for [done]; meanwhile the saved chat is written to AXT_OUT/live.txt every 20 s, to follow a long run. A05.51: the
     * screen is read at most every 5 s, and a read that races Compose's layout while the AI streams ("Detected multithreaded
     * access to SnapshotStateObserver", once after 32 s) is tried again later.
     */
    private fun waitFor(minutes: Long, done: () -> Boolean) {
        val started = System.nanoTime()
        var shown = 0L
        var read = 0L
        runCatching {
            compose.waitUntil(minutes * 60_000) {
                ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)
                val now = System.nanoTime()
                if (now - shown > 20_000_000_000L) {
                    shown = now
                    File(out, "live.txt").writeText(File(app.filesDir, "conversations.json").takeIf { it.isFile }?.readText().orEmpty())
                }
                if (now - read < 5_000_000_000L) false else { read = now; runCatching(done).getOrDefault(false) }
            }
        }.onFailure { println(screen()); throw it }
        println("waited ${(System.nanoTime() - started) / 1_000_000_000} s")
    }

    /** Everything the chat shows, saved for reading. */
    private fun save(name: String) {
        File(out, "$name.screen.txt").writeText(screen())
        File(app.filesDir, "conversations.json").takeIf { it.isFile }?.copyTo(File(out, "$name.chats.json"), overwrite = true)
        File(app.filesDir, "games").listFiles()?.forEach { it.copyRecursively(File(out, "$name.games/${it.name}"), overwrite = true) }
    }

    private val replies = "AI trong ứng dụng •"

    @Test fun chatGreetingAndCode() {
        ready()
        ActivityScenario.launch(MainActivity::class.java).use {
            send("Xin chào, bạn là ai?")
            waitFor(10) { count(replies) >= 1 }
            send("Code game rắn săn mồi bằng Python")
            waitFor(20) { count(replies) >= 2 }
            save("chat")
            // A05.56: the model's tensor table was read (Gemma 4 E4B reads ~2.9 GB per token), the turn left no model record.
            val weights = EmbeddedModels.get(app).status().chatWeights
            assertTrue("weights $weights", weights in 2_600L * 1024 * 1024..3_000L * 1024 * 1024)
            assertFalse(File(app.filesDir, ModelWatch.NAME).exists())
            val shown = screen()
            for (mark in listOf("<|channel>", "<channel|>", "<turn|>")) assertFalse(mark, shown.contains(mark))
        }
    }

    /** Phone 23:37: a pygame answer, then "chạy thử": the studio rebuilds it as a game that runs in the app. */
    @Test fun pythonGameThenPlay() {
        ready()
        ActivityScenario.launch(MainActivity::class.java).use {
            send("Code game rắn săn mồi bằng Python")
            waitFor(20) { count(replies) >= 1 }
            send("chạy thử")
            waitFor(40) { count("Đã tạo game") >= 1 || count("AI chưa viết ra mã game") >= 1 }
            save("python-play")
            assertTrue(screen(), count("Đã tạo game") == 1)
        }
    }

    @Test fun makeAndEditASnakeGame() {
        ready()
        ActivityScenario.launch(MainActivity::class.java).use {
            send("Làm game rắn săn mồi")
            waitFor(40) { count("Đã tạo game") >= 1 || count("AI chưa viết ra mã game") >= 1 }
            save("snake")
            assertTrue(screen(), count("Đã tạo game") == 1)
            send("cho rắn chạy chậm hơn")
            waitFor(40) { count("Đã sửa game") >= 1 || count("AI chưa viết ra mã game") >= 1 }
            save("snake-edit")
            assertTrue(screen(), count("Đã sửa game") == 1)
        }
    }

    /** Phone 23:25: study GitHub (no network here: the report says so), write the game, check, keep lessons, report. */
    @Test fun studyThenBuildARolePlayingGame() {
        ready()
        PermissionStore(app).save(PermissionSettings(setOf(AiPermission.INTERNET, AiPermission.GITHUB)))
        ActivityScenario.launch(MainActivity::class.java).use {
            send("Tự tìm và phân tích ít nhất 2 kho mã nguồn mở trên GitHub liên quan đến game nhập vai 2D. So sánh kỹ thuật, " +
                "chọn phương án phù hợp rồi tự viết game, chạy thử, phát hiện lỗi và sửa lỗi. Lưu lại kinh nghiệm để sử dụng cho dự án sau. " +
                "Báo cáo kết quả và nguồn tham khảo.")
            waitFor(60) { count("Báo cáo · game") >= 1 || count("AI chưa viết ra mã game") >= 1 }
            save("rpg")
            assertNotNull(GameStore(File(app.filesDir, "games")).load("nhap-vai-2d"))
        }
    }

    /** No template for it: the AI draws (SVG, 100×100) and the picture is saved for games. */
    @Test fun drawAUnicorn() {
        ready()
        ActivityScenario.launch(MainActivity::class.java).use {
            send("vẽ con kỳ lân")
            waitFor(30) { count("SPRITES.ky_lan · 100×100") >= 1 || count("AI chưa vẽ ra ảnh") >= 1 || count("chưa vẽ được") >= 1 }
            save("draw")
            File(app.filesDir, "sprites").takeIf { it.isDirectory }?.copyRecursively(File(out, "draw.sprites"), overwrite = true)
            assertNotNull(screen(), SpriteStore(File(app.filesDir, "sprites")).load("ky_lan"))
        }
    }
}
