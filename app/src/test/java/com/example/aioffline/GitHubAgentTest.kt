package com.example.aioffline

import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.util.Base64

/** A05.20: the chat AI reads a GitHub branch, keeps its edits, and the user sends them as one commit on a new ai/ branch. */
class GitHubAgentTest {
    private lateinit var http: FakeHttp
    private val a = "package x\nval a = 1\nfun main() {}\n"
    private var blobA = "blobA"
    private var targetExists = false

    private fun treeJson() = JSONObject().put("sha", "t1").put("truncated", false).put("tree", JSONArray().apply {
        put(JSONObject().put("path", "README.md").put("mode", "100644").put("type", "blob").put("sha", "blobR").put("size", 10))
        put(JSONObject().put("path", "gradlew").put("mode", "100755").put("type", "blob").put("sha", "blobG").put("size", 5))
        put(JSONObject().put("path", "build.gradle.kts").put("mode", "100644").put("type", "blob").put("sha", "blobB").put("size", 5))
        put(JSONObject().put("path", "app").put("mode", "040000").put("type", "tree").put("sha", "tApp"))
        put(JSONObject().put("path", "app/A.kt").put("mode", "100644").put("type", "blob").put("sha", blobA).put("size", a.length))
    }).toString()

    private fun route(key: String): Pair<Int, String> = when (key) {
        "GET /repos/o/r/git/ref/heads/claude/ui" -> 200 to """{"object":{"sha":"c1"}}"""
        "GET /repos/o/r/git/ref/heads/ai/chat-thu" -> if (targetExists) 200 to """{"object":{"sha":"cx"}}""" else 404 to "{}"
        "GET /repos/o/r/git/commits/c1" -> 200 to """{"tree":{"sha":"t1"}}"""
        "GET /repos/o/r/git/trees/t1?recursive=1" -> 200 to treeJson()
        "GET /repos/o/r/contents/app/A.kt?ref=claude%2Fui" -> 200 to JSONObject().put("path", "app/A.kt").put("size", a.length)
            .put("encoding", "base64").put("sha", "blobA").put("content", Base64.getEncoder().encodeToString(a.toByteArray())).toString()
        "POST /repos/o/r/git/trees" -> 201 to """{"sha":"t2"}"""
        "POST /repos/o/r/git/commits" -> 201 to """{"sha":"c2"}"""
        "POST /repos/o/r/git/refs" -> 201 to "{}"
        else -> 404 to "{}"
    }

    @Before fun start() { http = FakeHttp { key, _ -> route(key) } }
    @After fun stop() = http.close()

    private fun client() = GitHubClient("ghp_" + "y".repeat(36), http.base)

    private fun runAgent(replies: List<String>, said: MutableList<String> = mutableListOf(), prompts: MutableList<String> = mutableListOf()): Pair<GitHubWorkspace, AssistantReply?> {
        val ws = GitHubWorkspace(client(), "o/r", "claude/ui")
        val queue = ArrayDeque(replies)
        val runner = GitHubProjectRunner(ws, ask = { p -> prompts += p; AssistantReply(queue.removeFirstOrNull() ?: "Xong.", "Qwen") }, say = { t, _ -> said += t })
        return ws to runBlocking { runner.run("Đổi a thành 2 và thêm hàm b") }
    }

    @Test fun branchMovementAfterReviewStopsBeforeAnyWrites() {
        try {
            client().commitChanges("o/r","claude/ui","ai/chat-thu",listOf(GhChange("new.py","x",null)), "test", "old")
            fail()
        } catch (e: GhException) { assertTrue(e.message!!.contains("Nhánh đã đổi")) }
        assertTrue(http.calls.all { it.startsWith("GET ") })
    }

    @Test fun changedHeadStopsRepairBeforeSendingCodeToQwen() = runBlocking {
        val ws = GitHubWorkspace(client(), "o/r", "claude/ui", pinFiles = true)
        val said = mutableListOf<String>()
        val runner = GitHubProjectRunner(ws, ask = { error("must not run") }, say = { t, _ -> said += t }, expectedCommit = "previous")
        assertNull(runner.run("Sửa lỗi"))
        assertTrue(said.single().contains("Nhánh đã đổi"))
        assertTrue(ws.changes().isEmpty())
        assertTrue(http.calls.all { it.startsWith("GET ") })
    }

    @Test fun reconnectBeforeReadKeepsStagedDiffAndNeverPublishes() = runBlocking {
        val ws = GitHubWorkspace(client(), "o/r", "claude/ui")
        var online = true
        var waits = 0
        val network = NetworkWindow({ online }, { true }, {}, { waits++; online = true })
        val steps = ArrayDeque(listOf("CREATE app/B.kt\n```kotlin\nval b = 2\n```", "READ app/A.kt", "Xong"))
        GitHubProjectRunner(ws, ask = {
            val step = steps.removeFirst()
            if (step.startsWith("READ")) online = false
            AssistantReply(step, "Qwen")
        }, say = { _, _ -> }, network = network).run("Tạo tệp")
        assertEquals(1, waits)
        assertEquals("app/B.kt", ws.changes().single().path)
        assertTrue(http.calls.any { it.contains("contents/app/A.kt") })
        assertTrue(http.calls.all { it.startsWith("GET ") })
    }

    @Test fun readsEditsCreatesAndKeepsChangesInTheApp() {
        val said = mutableListOf<String>(); val prompts = mutableListOf<String>()
        val (ws, final) = runAgent(listOf(
            "EDIT app/A.kt 2-2\n```kotlin\nval a = 2\n```",            // refused: not read yet
            "READ app/A.kt 1-3",
            "EDIT app/A.kt 2-2\n```kotlin\nval a = 2\n```",
            "CREATE app/B.kt\n```kotlin\nfun b() = 1\n```",
            "EDIT .github/workflows/x.yml 1-1\n```\nx\n```",           // refused: protected
            "TEST python",                                             // refused on GitHub
            "Đã đổi a thành 2 và thêm B.kt."
        ), said, prompts)
        assertTrue(prompts.first().contains("kho GitHub o/r (nhánh claude/ui)"))
        assertTrue(prompts.first().contains("app/"))
        assertTrue(said.any { it.contains("READ các dòng cần sửa trước") })
        assertTrue(said.any { it.contains("Không sửa thư mục .github/") })
        assertTrue(said.any { it.contains("Không dùng được với kho GitHub") })
        assertTrue(said.any { it.startsWith("**Đã sửa (chưa gửi)** `app/A.kt`") })
        assertTrue(final!!.text.contains("2 tệp thay đổi (chưa gửi)"))
        val changes = ws.changes().associateBy { it.path }
        assertEquals("package x\nval a = 2\nfun main() {}\n", changes.getValue("app/A.kt").text)
        assertEquals("blobA", changes.getValue("app/A.kt").readSha)
        assertNull(changes.getValue("app/B.kt").readSha)
        // Nothing was written to GitHub by the AI itself.
        assertFalse(http.calls.any { !it.startsWith("GET") })
        val review = GitHubProjectRunner.review(ws)
        assertTrue(review.contains("Thay đổi chờ gửi (2 tệp)") && review.contains("`app/B.kt` (tệp mới)") && review.contains("+ val a = 2"))
    }

    @Test fun sendsAllChangesAsOneCommitOnANewAiBranch() {
        val changes = listOf(GhChange("app/A.kt", "val a = 2\n", "blobA"), GhChange("gradlew", "#!/bin/sh\n", "blobG"), GhChange("app/B.kt", "fun b() = 1\n", null))
        assertEquals("c2", client().commitChanges("o/r", "claude/ui", "ai/chat-thu", changes, "AI: đổi a"))
        val tree = JSONObject(http.bodies.getValue("POST /repos/o/r/git/trees"))
        assertEquals("t1", tree.getString("base_tree"))
        val items = tree.getJSONArray("tree").let { arr -> (0 until arr.length()).map { arr.getJSONObject(it) }.associateBy { it.getString("path") } }
        assertEquals("100755", items.getValue("gradlew").getString("mode"))        // executable stays executable
        assertEquals("100644", items.getValue("app/B.kt").getString("mode"))
        assertEquals("val a = 2\n", items.getValue("app/A.kt").getString("content"))
        val commit = JSONObject(http.bodies.getValue("POST /repos/o/r/git/commits"))
        assertEquals("t2", commit.getString("tree")); assertEquals("c1", commit.getJSONArray("parents").getString(0))
        assertEquals("AI: đổi a", commit.getString("message"))
        val ref = JSONObject(http.bodies.getValue("POST /repos/o/r/git/refs"))
        assertEquals("refs/heads/ai/chat-thu", ref.getString("ref")); assertEquals("c2", ref.getString("sha"))
        assertFalse(http.calls.any { it.contains("claude/ui") && !it.startsWith("GET") })
    }

    @Test fun stopsBeforeWritingWhenSomethingChanged() {
        fun expectRefused(changes: List<GhChange>, target: String = "ai/chat-thu") {
            http.calls.clear()
            try { client().commitChanges("o/r", "claude/ui", target, changes, "x"); fail() } catch (_: GhException) {}
            assertFalse(http.calls.any { it.startsWith("POST") })
        }
        blobA = "blobA-new"                                              // the file moved on claude/ui after the AI read it
        expectRefused(listOf(GhChange("app/A.kt", "x", "blobA")))
        blobA = "blobA"
        expectRefused(listOf(GhChange("README.md", "x", null)))           // "new" file that already exists
        expectRefused(listOf(GhChange(".github/workflows/a05-apk.yml", "x", "s")))
        expectRefused(listOf(GhChange("app/A.kt", "x", "blobA")), target = "claude/ui")
        targetExists = true
        expectRefused(listOf(GhChange("app/A.kt", "x", "blobA")))         // branch name already used
    }
}
