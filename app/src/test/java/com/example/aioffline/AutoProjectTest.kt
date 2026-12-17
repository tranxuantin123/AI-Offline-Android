package com.example.aioffline

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class AutoProjectTest {
    private class Folder : ProjectFiles {
        val files = mutableMapOf<String, String>()
        var created: String? = null
        override fun list(path: String?): FsListing = FsListing("/home/u", "/home/u", emptyList(), false)
        override fun mkdir(root: String, relative: String): String = "$root/$relative".also { created = it }
        override fun read(path: String): FsFile {
            val text = files.getValue(path)
            return FsFile(path, text.length.toLong(), text.hashCode().toString(), text, false, false)
        }
        override fun search(path: String, query: String): FsSearch = error("Unexpected search")
        override fun write(path: String, text: String, sha: String): Pair<String, String> {
            check(created != null && path.startsWith("$created/"))
            check((files[path]?.hashCode()?.toString() ?: "") == sha)
            files[path] = text
            return text.hashCode().toString() to ""
        }
    }

    private val folder = Folder()
    private val turns = mutableListOf<String>()
    private val tests = mutableListOf<String>()
    private var saved: ProjectCheckpoint? = null
    private val seed = listOf("PLAN build", "NEW demo", "CREATE main.py\n```\nwrong\n```", "CREATE test_main.py\n```\ntest\n```")
    private suspend fun runScript(answers: List<String>, auto: Boolean = true, deny: Boolean = false): AssistantReply? {
        val queue = ArrayDeque(answers)
        val result = ProjectRunner(folder,
            ask = { turns += it; AssistantReply(queue.removeFirst(), "Qwen") },
            confirm = { _, _, _ -> true },
            say = { _, _ -> },
            runTest = { command, root ->
                assertEquals("/home/u/demo", root)
                tests += command
                when {
                    deny -> null
                    folder.files["$root/main.py"] == "fixed" -> RunResult(output = "Ran 1 test\nOK", exit = 0)
                    else -> RunResult(output = "AssertionError: wrong", exit = 1)
                }
            },
            onCheckpoint = { saved = it }, autoVerify = auto, requireNewFolder = auto
        ).run("Tạo app", "~")
        assertTrue(queue.isEmpty())
        return result
    }

    @Test fun missedTestsAndFalseFinishAreRepairedThenVerified() = runBlocking {
        val result = runScript(seed + listOf("Xong", "Xong rồi", "READ main.py", "EDIT main.py 1-1\n```\nfixed\n```", "Xong", "Đã kiểm tra"))
        assertEquals(List(2) { "python -B -m unittest discover -v" }, tests)
        assertTrue(turns.any { "Chưa xong" in it && "AssertionError" in it })
        assertTrue(result!!.text.endsWith("xác minh: PASS."))
        assertEquals("PASS", saved!!.verification)
        assertEquals("/home/u/demo", saved!!.root)
        assertTrue(saved!!.done.containsAll(listOf(Milestone.SCAN, Milestone.FOLDER, Milestone.SOURCE, Milestone.TEST_FILE, Milestone.CHECK)))
    }

    @Test fun noRepeatedFailedTestWithoutAChangeAndNoFakePass() = runBlocking {
        val result = runScript(seed + listOf("PASS", "PASS", "PASS"))
        assertEquals(1, tests.size)
        assertFalse(result!!.text.contains("PASS"))
        assertEquals("FAIL", saved!!.verification)
        assertTrue(saved!!.recent.none { it.contains("AssertionError") })
    }

    @Test fun cancelledTestEndsRun() = runBlocking {
        assertNull(runScript(seed + "Xong", deny = true))
        assertEquals(1, tests.size)
        assertEquals(5, turns.size)
    }

    @Test fun boundedEvenWhenModelKeepsRequestingTests() = runBlocking {
        runScript(seed + List(6) { "TEST python" } + "Xong")
        assertEquals(ProjectAgent.MAX_TESTS, tests.size)
    }

    @Test fun startingNewCannotWriteOrTestInHomeOrSaveItAsProject() = runBlocking {
        val result = runScript(listOf("CREATE main.py\n```\noops\n```", "TEST node", "Xong"))
        assertTrue(folder.files.isEmpty() && tests.isEmpty())
        assertNull(saved)
        assertTrue(result!!.text.contains("Không ghi tệp"))
    }

    @Test fun restoreAlwaysReReadsTreeAndDoesNotReplayEarlierWritesOrTests() = runBlocking {
        val old = ProjectCheckpoint("/home/u", "Viết Python", listOf("Đã sửa main.py","TEST python"),"PASS",
            Milestone.plan("Viết Python",false), setOf(Milestone.CHECK, Milestone.SOURCE))
        var current: ProjectCheckpoint? = null
        val runner = ProjectRunner(folder,
            ask = { prompt ->
                assertTrue("Không dùng NEW" in prompt)
                assertTrue("Đã sửa main.py" in prompt)
                AssistantReply("Đọc xong.", "Qwen")
            },
            confirm = { _, _, _ -> error("unexpected write") },
            say = { _, _ -> },
            runTest = { _, _ -> error("unexpected command") },
            onCheckpoint = { current = it }, autoVerify = true)
        runner.run(old.task, old.root, old)
        assertTrue(Milestone.CHECK !in current!!.done)
        assertTrue(Milestone.SOURCE in current!!.done)
        assertTrue(folder.files.isEmpty())
    }

    @Test fun manualModeDoesNotScheduleExtraTests() = runBlocking {
        runScript(seed + "Xong", auto = false)
        assertTrue(tests.isEmpty())
    }

    @Test fun repeatedPlanIsNudgedThenTheRunStops() = runBlocking {
        val result = runScript(List(3) { "PLAN Đọc cấu trúc thư mục và xác định dự án cần làm việc." }, auto = false)
        assertTrue(turns[2].contains("ĐÃ CÓ KẾ HOẠCH"))
        assertTrue(result!!.text.contains("lặp lại cùng một bước"))
        assertTrue(tests.isEmpty() && folder.files.isEmpty())
    }

    // A05.35 (phone 23:27): Qwen wrote PLAN, then "Tiếp tục thực hiện." and the turn ended after 1 step.
    @Test fun proseAfterAPlanGetsOneNudgeForARealStep() = runBlocking {
        val result = runScript(listOf("PLAN Đọc cấu trúc", "Kế hoạch đã ghi trong cuộc trò chuyện. Tiếp tục thực hiện.", "LIST .", "Xong."), auto = false)
        assertTrue(turns[2].contains("Bạn mới lập kế hoạch"))
        assertTrue(result!!.text.contains("Tiến độ: 2 bước"))
    }
}
