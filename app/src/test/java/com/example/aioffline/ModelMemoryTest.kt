package com.example.aioffline

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowActivityManager
import org.robolectric.shadows.ShadowLooper
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit

/** A GGUF file for the tests: a few keys (an array of strings among them, like a tokenizer), then the tensors. */
internal object TestGguf {
    private class Out {
        val bytes = ByteArrayOutputStream()
        fun u32(v: Int) = apply { for (i in 0 until 4) bytes.write((v ushr (8 * i)) and 0xff) }
        fun u64(v: Long) = apply { for (i in 0 until 8) bytes.write(((v ushr (8 * i)) and 0xff).toInt()) }
        fun str(s: String) = apply { val b = s.toByteArray(); u64(b.size.toLong()); bytes.write(b) }
        fun pad(to: Int) = apply { while (bytes.size() % to != 0) bytes.write(0) }
    }

    fun bytes(vararg tensors: Pair<String, Int>, alignment: Int = 32, arch: String = "qwen35"): ByteArray {
        val o = Out()
        o.u32(0x46554747).u32(3).u64(tensors.size.toLong()).u64(if (alignment != 32) 4 else 3)
        o.str("general.architecture").u32(8).str(arch)
        o.str("tokenizer.ggml.tokens").u32(9).u32(8).u64(3).str("<s>").str("xin").str("chào")
        o.str("tokenizer.ggml.scores").u32(9).u32(6).u64(3).u32(0).u32(0).u32(0)
        if (alignment != 32) o.str("general.alignment").u32(4).u32(alignment)
        var offset = 0L
        for ((name, size) in tensors) {
            o.str(name).u32(2).u64(size.toLong()).u64(1).u32(0).u64(offset)
            offset += (size + alignment - 1) / alignment * alignment
        }
        o.pad(alignment)
        for ((_, size) in tensors) { o.bytes.write(ByteArray(size) { 1 }); o.pad(alignment) }
        return o.bytes.toByteArray()
    }
}

/** A05.56 (Tín 07:48: "python" → Android closed the app with 8.4 GB "free"): what each model needs, and which one runs. */
class ModelMemoryTest {
    private val mb = 1024L * 1024
    private fun dir(): File = Files.createTempDirectory("models").toFile()
    private fun file(bytes: ByteArray) = File(dir(), "m.gguf").apply { writeBytes(bytes) }

    @Test fun theWeightsReadForEveryTokenComeFromTheTensorTable() {
        // Qwen: a separate output matrix, so a token reads one row of the input embeddings.
        val qwen = GgufInfo.weights(file(TestGguf.bytes("token_embd.weight" to 1000, "blk.0.attn_q.weight" to 3000, "output.weight" to 1000)))!!
        assertEquals(1024L + 3008 + 1024, qwen.total)
        assertEquals(1024L, qwen.rowOnly)
        assertEquals(4032L, qwen.touched)
        // Gemma 4: the input embeddings are also the output (read whole); the per-layer table is read a row at a time.
        val gemma = GgufInfo.weights(file(TestGguf.bytes("token_embd.weight" to 1000, "per_layer_token_embd.weight" to 4000,
            "blk.0.ffn_up.weight" to 2000, arch = "gemma4")))!!
        assertEquals(1024L + 4000 + 2016, gemma.total)
        assertEquals(4000L, gemma.rowOnly)
        // Another alignment, written in the file.
        val wide = GgufInfo.weights(file(TestGguf.bytes("a.weight" to 100, "b.weight" to 10, alignment = 64)))!!
        assertEquals(128L + 64, wide.total)
        assertEquals(0L, wide.rowOnly)
        // Not GGUF, or cut short: unknown (the file size counts then).
        assertNull(GgufInfo.weights(file("not a model".toByteArray())))
        val whole = TestGguf.bytes("token_embd.weight" to 1000, "output.weight" to 1000)
        assertNull(GgufInfo.weights(file(whole.copyOf(60))))
        assertNull(GgufInfo.weights(File(dir(), "missing.gguf")))
    }

    /** The real Gemma 4 E4B file, when the machine has it (AXT_GGUF): 1.8 GB of its 4.7 GB are read a row at a time. */
    @Test fun theRealGemmaFileReadsLessThanItsSize() {
        val path = System.getenv("AXT_GGUF")
        assumeTrue(path != null && File(path).isFile)
        val started = System.nanoTime()
        val w = GgufInfo.weights(File(path!!))!!
        val ms = (System.nanoTime() - started) / 1_000_000
        println("GGUF weights: total=${w.total / mb} MB rowOnly=${w.rowOnly / mb} MB touched=${w.touched / mb} MB in $ms ms")
        assertTrue(w.total in 4_400 * mb..4_800 * mb)
        assertTrue(w.rowOnly in 1_700 * mb..1_900 * mb)
        assertTrue(w.touched in 2_600 * mb..3_000 * mb)
    }

    // Tín's phone as the docs say: Gemma 4 E4B for chat (file 4.98 GB, reads ~2.9 GB per token), Qwen3.5-9B for coding.
    private val phone = EmbeddedStatus(true, true, 4_977_171_584, 7_400_000_000, chatModel = "Gemma 4", coderModel = "Qwen3.5",
        chatWeights = 2_883 * mb, coderWeights = 6_600 * mb)
    private val at0748 = DeviceBudget(8_383 * mb, false, 80, true, 330, 0, false)

    @Test fun theCodingModelRunsOnlyWithRoomToSpare() {
        val budget = at0748.choose(phone, true)
        assertEquals(ModelSlot.CHAT, budget.slot)
        assertEquals("Trò chuyện · đổi mô hình vì thiếu RAM (mô hình Lập trình cần 10272 MB RAM trống, đang có 8383 MB)", budget.reason)
        assertEquals(ModelSlot.CODER, at0748.copy(free = 10_300 * mb).choose(phone, true).slot)
        assertEquals("Trò chuyện · bình thường", at0748.choose(phone, false).reason)
        // Little free: the smallest model still runs (1 GB reserve, as before) and says so.
        val low = at0748.copy(free = 5_000 * mb).choose(phone, false)
        assertEquals(ModelSlot.CHAT, low.slot)
        assertEquals("Trò chuyện · RAM trống thấp (5000 MB)", low.reason)
        // Not measured yet: the file size counts (7 057 MB + 600 + 3 072 > 10 300).
        assertEquals(ModelSlot.CHAT, at0748.copy(free = 10_300 * mb).choose(phone.copy(coderWeights = 0), true).slot)
        // A model already loaded keeps running.
        assertEquals(ModelSlot.CODER, at0748.choose(phone.copy(loaded = ModelSlot.CODER), true).slot)
        // A smaller coding model runs at 8.4 GB: 9B Q4_K_M reads ~5.1 GB, 5 100 + 600 + 3 072 = 8 772 > 8 383; a 4B fits.
        assertEquals(ModelSlot.CHAT, at0748.choose(phone.copy(coderWeights = 5_100 * mb), true).slot)
        assertEquals(ModelSlot.CODER, at0748.choose(phone.copy(coderWeights = 2_500 * mb), true).slot)
        assertEquals(10_272 * mb, phone.need(ModelSlot.CODER) + DeviceBudget.SAFE)
    }

    @Test fun aModelAndroidClosedTheAppWithWaitsForMoreFreeMemory() {
        val closed = phone.copy(coderClosedAt = 8_383 * mb)
        // Enough for the rule (10 272 MB) but not 2 GB more than when it was closed (10 431 MB).
        val budget = at0748.copy(free = 10_400 * mb).choose(closed, true)
        assertEquals(ModelSlot.CHAT, budget.slot)
        assertEquals("Trò chuyện · mô hình Lập trình từng làm app bị đóng khi RAM trống 8383 MB, dùng lại khi trống từ 10431 MB", budget.reason)
        assertEquals(ModelSlot.CODER, at0748.copy(free = 10_500 * mb).choose(closed, true).slot)
        // The only model is never refused for it, and a loaded one keeps running.
        assertEquals(ModelSlot.CODER, at0748.choose(closed.copy(chatBytes = 0), true).slot)
        assertEquals(ModelSlot.CODER, at0748.choose(closed.copy(loaded = ModelSlot.CODER), true).slot)
        // A smaller model that got the app closed is still the smaller one: the bigger model is no way out.
        val chatClosed = phone.copy(chatClosedAt = 8_000 * mb)
        assertEquals(ModelSlot.CHAT, at0748.choose(chatClosed, false).slot)
        assertTrue(ModelWatch.avoided(ModelSlot.CHAT, chatClosed).startsWith(
            "Hãy đóng bớt ứng dụng khác trước khi dùng mô hình Trò chuyện (nên có RAM trống từ 10048 MB)"))
        assertEquals("Từ giờ, khi RAM trống dưới 10431 MB, app dùng mô hình Trò chuyện (cần ít RAM hơn) thay cho mô hình Lập trình, " +
            "để app không bị đóng nữa. Muốn dùng lại ngay: Cài đặt → Qwen trong ứng dụng → Dùng lại.", ModelWatch.avoided(ModelSlot.CODER, closed))
    }

    @Test fun theRunningModelIsKeptOnDiskUntilItStops() {
        val dir = dir()
        var free = 8_383L
        var rss = 300L
        val watch = ModelWatch(dir, pid = 10, freeMb = { free }, rssMb = { rss }, every = 0)
        watch.start(ModelSlot.CODER, 12_345L, 7_400_000_000, "Qwen3.5", ModelWatch.LOAD, now = 1_000)
        assertNull(ModelWatch(dir, pid = 10).recover())   // this same process: still running
        free = 2_100
        rss = 5_230
        watch.phase(ModelWatch.READ)
        val r = ModelWatch(dir, pid = 11).recover()!!
        assertEquals(ModelWatch.Record(ModelSlot.CODER, 12_345L, 7_400_000_000, ModelWatch.READ, 8_383, 2_100, 5_230, 1_000, "Qwen3.5"), r)
        assertNull(ModelWatch(dir, pid = 12).recover())   // once
        assertEquals("đang đọc yêu cầu bằng mô hình Lập trình (Qwen3.5, tệp 7.4 GB), app dùng 5230 MB, RAM trống 2100 MB",
            ModelWatch.describe(r))
        assertEquals("đang nạp mô hình Trò chuyện (Gemma 4, tệp 5.0 GB)",
            ModelWatch.describe(r.copy(slot = ModelSlot.CHAT, phase = ModelWatch.LOAD, model = "Gemma 4", bytes = 4_977_171_584, rss = -1, freeNow = -1)))
        // A model that answered leaves nothing; a failing memory reading does not stop the watch.
        watch.start(ModelSlot.CHAT, 1L, 5L, "Gemma 4", ModelWatch.READ)
        watch.phase(ModelWatch.WRITE)
        watch.end()
        assertNull(ModelWatch(dir, pid = 13).recover())
        assertFalse(File(dir, ModelWatch.NAME).exists())
        ModelWatch(dir, pid = 14, freeMb = { error("no service") }, rssMb = { error("no proc") }, every = 0)
            .start(ModelSlot.CHAT, 1L, 5L, "", ModelWatch.LOAD, now = 7)
        assertEquals(ModelWatch.Record(ModelSlot.CHAT, 1L, 5L, ModelWatch.LOAD, -1, -1, -1, 7, ""), ModelWatch(dir, pid = 15).recover())
        File(dir, ModelWatch.NAME).writeText("16 SOMETHING 1 2 load 3 4 5 6 x")
        assertNull(ModelWatch(dir, pid = 17).recover())
        assertFalse(File(dir, ModelWatch.NAME).exists())
    }

    @Test fun theWatchKeepsWritingWhileTheModelWorksAndStopsAfter() {
        val dir = dir()
        val reads = java.util.concurrent.atomic.AtomicLong(0)
        val watch = ModelWatch(dir, pid = 20, freeMb = { 1_000 - reads.incrementAndGet() }, rssMb = { 42 }, every = 20)
        watch.start(ModelSlot.CHAT, 1, 2, "Gemma 4", ModelWatch.LOAD)
        val file = File(dir, ModelWatch.NAME)
        val deadline = System.currentTimeMillis() + 10_000
        fun freeNow() = runCatching { file.readText().split(' ')[6].toLong() }.getOrDefault(1_000L)
        while (freeNow() > 997 && System.currentTimeMillis() < deadline) Thread.sleep(10)
        assertTrue("the watch did not write again", freeNow() <= 997)
        watch.end()
        Thread.sleep(100)
        assertFalse(file.exists())
        // The real reading of the app's memory works on this machine (Linux, like Android).
        assertTrue(ModelWatch.ownRssMb() > 0)
    }

    @Test fun theMessageSaysWhichModelAndWhatHappensNext() {
        val draft = TurnJournal.Draft(0, "c", "python", "", freeAtStart = 8_383)
        val text = TurnJournal.message(draft, "Android dừng app (tín hiệu 9)", null,
            "đang đọc yêu cầu bằng mô hình Lập trình (Qwen3.5, tệp 7.4 GB)", "Từ giờ, khi RAM trống dưới 10431 MB, …")
        assertTrue(text, "RAM trống: lúc bắt đầu 8383 MB.\nLúc đó AI trong máy đang đọc yêu cầu bằng mô hình Lập trình (Qwen3.5, tệp 7.4 GB)." +
            "\nTừ giờ, khi RAM trống dưới 10431 MB, …\nAI chưa viết được gì" in text)
        assertTrue(TurnJournal.memoryKill(ApplicationExitInfo.REASON_SIGNALED, 9))
        assertTrue(TurnJournal.memoryKill(ApplicationExitInfo.REASON_LOW_MEMORY, 0))
        assertFalse(TurnJournal.memoryKill(ApplicationExitInfo.REASON_SIGNALED, 6))
        assertFalse(TurnJournal.memoryKill(ApplicationExitInfo.REASON_CRASH_NATIVE, 9))
        assertFalse(TurnJournal.memoryKill(ApplicationExitInfo.REASON_USER_REQUESTED, 0))
        assertEquals("Lần trước app bị đóng khi AI trong máy đang viết bằng mô hình Trò chuyện. Lý do: Android dừng app (tín hiệu 9).",
            TurnJournal.Lost(null, "Android dừng app (tín hiệu 9)", null, "đang viết bằng mô hình Trò chuyện", null).text())
        assertEquals("Lần trước app bị đóng vì gặp lỗi.\nChi tiết lỗi: IllegalStateException: x",
            TurnJournal.Lost(null, null, "IllegalStateException: x", null, null).text())
        // A turn with nothing saved yet says only the free memory at its start (A05.55 repeated it as "lần lưu cuối").
        val dir = dir()
        TurnJournal(dir, pid = 1, freeMb = { 8_383 }).begin(1, "python", null)
        val saved = TurnJournal(dir, pid = 2).recover()!!
        assertEquals(-1L, saved.freeAtLast)
        assertTrue("RAM trống: lúc bắt đầu 8383 MB." in TurnJournal.message(saved, null, null))
    }
}

/** EmbeddedModels remembers what each file needs and a model Android closed the app with, per file. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ModelMemoryAppTest {
    @Test fun eachFileIsMeasuredOnceAndAClosedModelIsRememberedUntilItChanges() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val folder = File(app.filesDir, "a06-gguf").apply { mkdirs() }
        val chat = File(folder, "chat.gguf").apply { writeBytes(TestGguf.bytes("token_embd.weight" to 2000, "per_layer_token_embd.weight" to 8000, arch = "gemma4")) }
        val coder = File(folder, "coder.gguf").apply { writeBytes(TestGguf.bytes("token_embd.weight" to 1000, "blk.0.w" to 30000, "output.weight" to 1000)) }
        EmbeddedModels::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
        val models = EmbeddedModels.get(app)
        assertEquals(0L, models.status().coderWeights)   // not read on the main thread
        models.measure()
        assertEquals(2016L, models.status().chatWeights)
        assertEquals(30016L + 1024, models.status().coderWeights)
        val stamp = coder.length() * 31 + coder.lastModified()
        assertTrue(models.closedWhileRunning(ModelSlot.CODER, stamp, 8_383))
        assertEquals(8_383L * 1024 * 1024, models.status().coderClosedAt)
        // A later closing at less free memory keeps the higher mark; another file in the slot is not marked.
        assertTrue(models.closedWhileRunning(ModelSlot.CODER, stamp, 7_000))
        assertEquals(8_383L * 1024 * 1024, models.status().coderClosedAt)
        assertFalse(models.closedWhileRunning(ModelSlot.CODER, stamp + 1, 9_000))
        assertFalse(models.closedWhileRunning(ModelSlot.CHAT, stamp, 9_000))
        assertEquals(0L, models.status().chatClosedAt)
        models.forgetClosed(ModelSlot.CODER)
        assertEquals(0L, models.status().coderClosedAt)
        assertTrue(models.closedWhileRunning(ModelSlot.CODER, stamp, 8_383))
        // A new copy of the model (another size and time) is measured again and is not marked.
        coder.writeBytes(TestGguf.bytes("token_embd.weight" to 1000, "blk.0.w" to 20000, "output.weight" to 1000))
        coder.setLastModified(coder.lastModified() + 5_000)
        assertEquals(0L, models.status().coderClosedAt)
        assertEquals(0L, models.status().coderWeights)
        models.measure()
        assertEquals(20000L + 1024, models.status().coderWeights)
        assertEquals(chat.length() + 0, models.status().chatBytes)
    }
}

/** The next start after Android closed the app while the coding model ran: the message names it, and coding uses the chat model. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xhdpi")
class ModelClosedUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun theNextStartNamesTheModelAndAvoidsIt() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val app = ApplicationProvider.getApplicationContext<Application>()
        UiPrefs(app).toolsAuto = false
        FakeAndroidKeyStore.install()
        val folder = File(app.filesDir, "a06-gguf").apply { mkdirs() }
        File(folder, "chat.gguf").writeBytes(TestGguf.bytes("token_embd.weight" to 2000, "per_layer_token_embd.weight" to 8000, arch = "gemma4"))
        val coder = File(folder, "coder.gguf").apply { writeBytes(TestGguf.bytes("token_embd.weight" to 1000, "blk.0.w" to 30000, "output.weight" to 1000)) }
        EmbeddedModels::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
        EmbeddedModels.get(app).enabled = true
        // The process Android closed: a turn "python", the coding model reading it.
        val started = System.currentTimeMillis() - 60_000
        TurnJournal(app.filesDir, pid = -42, freeMb = { 8_383 }).begin(1, "python", null, now = started)
        ModelWatch(app.filesDir, pid = -42, freeMb = { 8_383 }, rssMb = { 3_253 }, every = 0)
            .start(ModelSlot.CODER, coder.length() * 31 + coder.lastModified(), coder.length(), "Qwen3.5", ModelWatch.READ, now = started + 1_000)
        val manager = app.getSystemService(ActivityManager::class.java)
        shadowOf(manager).addApplicationExitInfo(ShadowActivityManager.ApplicationExitInfoBuilder.newBuilder()
            .setProcessName(app.packageName).setReason(ApplicationExitInfo.REASON_SIGNALED).setStatus(9)
            .setImportance(ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND).setRss(3_331_072)
            .setTimestamp(started + 30_000).build())
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(20_000) {
                ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS)
                compose.onAllNodes(hasText("App bị đóng khi AI đang làm việc", substring = true)).fetchSemanticsNodes().isNotEmpty()
            }
            for (text in listOf("Lý do: Android dừng app (tín hiệu 9), lúc đó app đang mở trên màn hình, app dùng 3253 MB bộ nhớ",
                    "Lúc đó AI trong máy đang đọc yêu cầu bằng mô hình Lập trình (Qwen3.5", "app dùng mô hình Trò chuyện (cần ít RAM hơn) thay cho mô hình Lập trình"))
                assertTrue(text, compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty())
            assertFalse(File(app.filesDir, ModelWatch.NAME).exists())
            val status = EmbeddedModels.get(app).status()
            assertEquals(8_383L * 1024 * 1024, status.coderClosedAt)
            // Coding now uses the chat model at the same free memory, and Cài đặt says why, with "Dùng lại".
            assertEquals(ModelSlot.CHAT, DeviceBudget(9_000L * 1024 * 1024, false, 80, true, 300, 0, false).choose(status, true).slot)
            compose.onNodeWithText("Cài đặt").performClick()
            compose.onNodeWithText("Mô hình này từng làm app bị Android đóng khi RAM trống 8383 MB", substring = true).performScrollTo()
            // What each model needs (here the test files: the coding one is heavier, so it gives way to the chat one).
            compose.onNodeWithText("nếu không thì dùng mô hình trò chuyện (nhẹ hơn) để app không bị đóng.", substring = true).performScrollTo()
            compose.onNodeWithText("Dùng lại").performScrollTo().performClick()
            compose.waitUntil(5_000) { EmbeddedModels.get(app).status().coderClosedAt == 0L }
            assertNotNull(compose.onAllNodes(hasText("Đã bỏ khóa", substring = true)).fetchSemanticsNodes().firstOrNull())
        }
    }
}
