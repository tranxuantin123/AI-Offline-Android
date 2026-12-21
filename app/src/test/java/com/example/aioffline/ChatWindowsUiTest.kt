package com.example.aioffline

import android.app.Application
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onRoot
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
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * A05.40 (Tín: "đang chạy ko chạy thêm cửa sổ khác được"): a stand-in Termux gateway holds the first answer back,
 * so the AI is busy while another chat is opened and written in; that message is answered next, in its own chat.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xhdpi")
class ChatWindowsUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun anotherChatOpensWhileTheAiWorksAndItsMessageIsAnsweredNext() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val release = CountDownLatch(1)
        val asked = Collections.synchronizedList(mutableListOf<String>())
        val server = runCatching { ServerSocket(18787, 16, InetAddress.getByName("127.0.0.1")) }.getOrNull()
        assumeTrue("port 18787 is taken (a real gateway runs here)", server != null)
        val pool = Executors.newFixedThreadPool(4)
        fun answer(socket: Socket) = socket.use { s ->
            val input = s.getInputStream().buffered()
            fun line(): String {
                val b = StringBuilder()
                while (true) { val c = input.read(); if (c < 0 || c == '\n'.code) break; if (c != '\r'.code) b.append(c.toChar()) }
                return b.toString()
            }
            val path = line().split(' ').getOrElse(1) { "/" }
            var length = 0
            while (true) {
                val h = line()
                if (h.isEmpty()) break
                if (h.startsWith("Content-Length:", ignoreCase = true)) length = h.substringAfter(':').trim().toInt()
            }
            val body = ByteArray(length).also { var n = 0; while (n < length) { val r = input.read(it, n, length - n); if (r < 0) break; n += r } }
                .toString(Charsets.UTF_8)
            val out = when (path) {
                "/status" -> """{"ok":true,"local_ready":true,"gpt_configured":false,"run_enabled":false}"""
                "/chat-stream", "/chat" -> {
                    asked += body
                    val n = asked.size
                    if (n == 1) release.await(20, TimeUnit.SECONDS)
                    """{"ok":true,"text":"Tra loi so $n"}"""
                }
                else -> """{"ok":false}"""
            }
            val bytes = (out + "\n").toByteArray()
            s.getOutputStream().apply {
                write("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
                write(bytes); flush()
            }
        }
        val acceptor = Thread {
            while (!server!!.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                pool.execute { runCatching { answer(socket) } }
            }
        }.apply { isDaemon = true; start() }
        try {
            val app = ApplicationProvider.getApplicationContext<Application>()
            UiPrefs(app).toolsAuto = false
            FakeAndroidKeyStore.install()
            assertTrue(PairingStore(app).save("t".repeat(32)))
            File(app.filesDir, "conversations.json").delete()
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.onNode(hasSetTextAction()).performTextInput("ke chuyen vui ve con meo")
                compose.onNodeWithContentDescription("Gửi").performClick()
                // A05.57: the turn starts on the main thread, as on the phone: let it run while waiting.
                runCatching { compose.waitUntil(5000) { ShadowLooper.idleMainLooper(); asked.size == 1 } }.onFailure {
                    println(compose.onRoot(useUnmergedTree = true).printToString())
                    throw it
                }
                compose.onNodeWithContentDescription("Dừng").assertExists()
                // Another chat while the AI works: it opens, says where the AI is busy, and a message there waits.
                compose.onNodeWithContentDescription("Cuộc trò chuyện mới").performClick()
                compose.waitForIdle()
                compose.onNodeWithText("Mình có thể giúp gì cho bạn?").assertExists()
                compose.onNodeWithText("Đang chạy:", substring = true).assertExists()
                compose.onNode(hasSetTextAction()).performTextInput("viet cau chao buoi sang")
                compose.onNodeWithContentDescription("Gửi").performClick()
                compose.waitForIdle()
                compose.onNodeWithText("Đang chờ · AI trả lời", substring = true).assertExists()
                assertEquals(1, asked.size)
                release.countDown()
                // The busy chat gets its answer; then the waiting message is answered in its own chat, the one on screen.
                compose.waitUntil(15000) { compose.onAllNodesWithText("Tra loi so 2").fetchSemanticsNodes().isNotEmpty() }
                assertEquals(2, asked.size)
                assertTrue(asked[1].contains("viet cau chao buoi sang"))
                assertFalse(asked[1].contains("con meo"))
                assertTrue(compose.onAllNodesWithText("Đang chờ · AI trả lời", substring = true).fetchSemanticsNodes().isEmpty())
                // The first chat kept its own answer.
                val stored = ConversationStore(File(app.filesDir, "conversations.json")).load()
                assertTrue(stored.any { c -> c.messages.any { it.text == "Tra loi so 1" } && c.messages.none { it.text.contains("chao buoi sang") } })
            }
        } finally {
            release.countDown()
            FakeAndroidKeyStore.uninstall()
            server!!.close()
            acceptor.join(2000)
            pool.shutdownNow()
        }
    }
}
