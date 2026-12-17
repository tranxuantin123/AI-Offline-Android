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

    @Test fun manualModeDoesNotScheduleExtraTests() = runBlocking {
        runScript(seed + "Xong", auto = false)
        assertTrue(tests.isEmpty())
    }
}
