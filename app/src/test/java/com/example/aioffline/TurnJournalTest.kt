package com.example.aioffline

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit

/** A05.54 (Tín 06:41: "Bung ra mất đoạn chat"): what the AI wrote survives the app being closed during the turn. */
class TurnJournalTest {
    private fun dir(): File = Files.createTempDirectory("journal").toFile()

    @Test fun aTurnTheAppWasClosedInIsRecoveredOnceByTheNextProcess() {
        val dir = dir()
        val running = TurnJournal(dir, pid = 100)
        running.begin(7, "Làm game\nrắn săn mồi", "chat-1", now = 1_000)
        running.progress("```html\n<canvas>", now = 10_000)
        running.progress("```html\n<canvas></canvas>", now = 12_000)   // under 5 s later: not written yet
        // The same process (the screen rebuilt while the AI works): nothing to recover.
        assertNull(TurnJournal(dir, pid = 100).recover())
        val draft = TurnJournal(dir, pid = 200).recover()!!
        assertEquals(1_000L, draft.started)
        assertEquals("chat-1", draft.chatId)
        assertEquals("Làm game rắn săn mồi", draft.request)
        assertEquals("```html\n<canvas>", draft.text)
        assertNull(TurnJournal(dir, pid = 300).recover())
    }

    @Test fun theFreeMemoryAtTheStartAndAtTheLastSaveIsKept() {
        val dir = dir()
        var free = 6_800L
        val journal = TurnJournal(dir, pid = 1, freeMb = { free })
        journal.begin(1, "Làm game rắn săn mồi", "chat-9", now = 1_000)
        free = 900L
        journal.progress("```html", now = 7_000)
        val draft = TurnJournal(dir, pid = 2).recover()!!
        assertEquals(6_800L, draft.freeAtStart)
        assertEquals(900L, draft.freeAtLast)
        assertEquals("chat-9", draft.chatId)
        val text = TurnJournal.message(draft, null, null)
        assertTrue(text, "RAM trống: lúc bắt đầu 6800 MB, lần lưu cuối 900 MB." in text)
        // A failing memory reading does not stop the journal.
        val broken = TurnJournal(dir, pid = 3, freeMb = { error("no service") })
        broken.begin(2, "hỏi", null, now = 1_000)
        val unknown = TurnJournal(dir, pid = 4).recover()!!
        assertEquals(-1L, unknown.freeAtStart)
        assertFalse("RAM trống" in TurnJournal.message(unknown, null, null))
    }

    @Test fun aTurnThatEndsLeavesNothing() {
        val dir = dir()
        val journal = TurnJournal(dir, pid = 1)
        journal.progress("before any turn", now = 50_000)
        assertNull(TurnJournal(dir, pid = 2).recover())
        journal.begin(3, "hỏi", null, now = 1_000)
        journal.progress("trả lời", now = 9_000)
        journal.end(2)   // an older turn: this one goes on
        val kept = TurnJournal(dir, pid = 2).recover()!!
        assertNull(kept.chatId)
        assertEquals("trả lời", kept.text)
        journal.begin(4, "hỏi", null, now = 20_000)
        journal.end(4)
        journal.progress("late text from the model thread", now = 40_000)
        assertNull(TurnJournal(dir, pid = 2).recover())
        assertFalse(File(dir, "turn-draft.txt").exists())
    }

    @Test fun theMessageSaysWhyAndKeepsTheText() {
        val draft = TurnJournal.Draft(0, "c", "Làm game rắn săn mồi", "```html\n<canvas>\n")
        val why = TurnJournal.describe(ApplicationExitInfo.REASON_LOW_MEMORY, 0, ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND,
            6_000_000, 8_400_000, null)
        assertEquals("Android đóng app vì máy thiếu bộ nhớ, lúc đó app đang mở trên màn hình, app dùng 8203 MB bộ nhớ", why)
        val text = TurnJournal.message(draft, why, "IllegalStateException: x · luồng main · MainActivity.kt:737")
        assertTrue(text, text.startsWith("App bị đóng khi AI đang làm việc (lượt bắt đầu lúc "))
        assertTrue(text, "\"Làm game rắn săn mồi\"" in text && "Lý do: Android đóng app vì máy thiếu bộ nhớ" in text)
        assertTrue(text, "Chi tiết lỗi: IllegalStateException" in text && text.endsWith("```html\n<canvas>"))
        val empty = TurnJournal.message(draft.copy(text = " "), null, null)
        assertTrue(empty, "Lý do: Android không ghi lại." in empty && "AI chưa viết được gì" in empty)
        assertEquals("bộ máy AI trong app gặp lỗi (mã C++), lúc đó app chạy nền có thông báo",
            TurnJournal.describe(ApplicationExitInfo.REASON_CRASH_NATIVE, 6, 125, 0, 0, " "))
    }

    @Test fun aNativeCrashOrAnAnrSaysWhere() {
        // Strings in a tombstone (protobuf: lengths and numbers between them).
        val tombstone = byteArrayOf(8, 6, 18) + "ggml.c:1234: GGML_ASSERT(ne0 % 32 == 0) failed".toByteArray() + byteArrayOf(0, 26, 40) +
            "/data/app/com.example.aioffline/lib/arm64/libaxt_qwen.so".toByteArray() + byteArrayOf(1, 2) +
            "ggml_compute_forward_mul_mat".toByteArray() + byteArrayOf(3) + "llama_decode".toByteArray() + byteArrayOf(4) +
            "Java_com_example_aioffline_QwenNative_generate".toByteArray() + byteArrayOf(5) + "abc".toByteArray()
        assertEquals("ggml.c:1234: GGML_ASSERT(ne0 % 32 == 0) failed | ggml_compute_forward_mul_mat | llama_decode | " +
            "Java_com_example_aioffline_QwenNative_generate", TurnJournal.nativeDetail(tombstone))
        assertNull(TurnJournal.nativeDetail(byteArrayOf(1, 2, 3) + "hello world".toByteArray()))
        val anr = "----- pid 123 -----\n\"Signal Catcher\" daemon\n  at a.b(C.java:1)\n\n\"main\" prio=5 tid=1 Runnable\n" +
            "  | group=\"main\"\n  at androidx.compose.ui.text.MultiParagraph.<init>(MultiParagraph.kt:120)\n" +
            "  at com.example.aioffline.ui.ChatScreenKt.Bubble(ChatScreen.kt:400)\n  - locked <0x1>\n  at x.y(Z.kt:1)\n\n\"other\"\n  at q.r(S.kt:2)\n"
        assertEquals("androidx.compose.ui.text.MultiParagraph.<init>(MultiParagraph.kt:120) ← com.example.aioffline.ui.ChatScreenKt.Bubble(ChatScreen.kt:400) ← x.y(Z.kt:1)",
            TurnJournal.anrDetail(anr))
        assertNull(TurnJournal.anrDetail("no threads"))
    }

    @Test fun aCrashReportNamesTheErrorAndWhereOnce() {
        val error = IllegalStateException("Reading a state that was created after the snapshot was taken")
        error.stackTrace = arrayOf(StackTraceElement("androidx.compose.runtime.Snapshot", "readError", "Snapshot.kt", 1929),
            StackTraceElement("com.example.aioffline.MainActivityKt", "runTurn", "MainActivity.kt", 737))
        val summary = CrashLog.summary("main", error)
        assertEquals("IllegalStateException: Reading a state that was created after the snapshot was taken · luồng main · MainActivity.kt:737", summary)
        val dir = dir()
        File(dir, "crash.txt").writeText(summary)
        assertEquals(summary, CrashLog.take(dir))
        assertNull(CrashLog.take(dir))
    }
}

/** The next start puts the lost turn back in the chat. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xhdpi")
class TurnJournalUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun theNextStartShowsWhatTheAiHadWritten() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val app = ApplicationProvider.getApplicationContext<Application>()
        UiPrefs(app).toolsAuto = false
        FakeAndroidKeyStore.install()
        // Another process (the one Android closed) was writing a game.
        TurnJournal(app.filesDir, pid = -42).apply {
            begin(1, "Làm game rắn săn mồi", null)
            progress("Đang viết game\n\n```html\n<!DOCTYPE html><canvas id=c></canvas>\n")
        }
        File(app.filesDir, "crash.txt").writeText("IllegalStateException: x · luồng main · MainActivity.kt:737")
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(20_000) {
                ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS)
                compose.onAllNodes(hasText("App bị đóng khi AI đang làm việc", substring = true)).fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(compose.onAllNodes(hasText("Làm game rắn săn mồi", substring = true)).fetchSemanticsNodes().isNotEmpty())
            assertTrue(compose.onAllNodes(hasText("Chi tiết lỗi: IllegalStateException", substring = true)).fetchSemanticsNodes().isNotEmpty())
            assertTrue(compose.onAllNodes(hasText("<!DOCTYPE html><canvas id=c></canvas>", substring = true)).fetchSemanticsNodes().isNotEmpty())
            assertFalse(File(app.filesDir, "turn-draft.txt").exists())
            assertFalse(File(app.filesDir, "crash.txt").exists())
            // Kept in the chat history, not only on the screen.
            val saved = ConversationStore(File(app.filesDir, "conversations.json")).load()
            assertTrue(saved.any { c -> c.messages.any { "App bị đóng khi AI đang làm việc" in it.text } })
        }
    }
}
