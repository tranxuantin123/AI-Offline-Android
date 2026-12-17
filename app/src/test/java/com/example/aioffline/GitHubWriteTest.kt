package com.example.aioffline

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.util.Base64

/** A05.19: sending an edit to an `ai/…` branch, against a fake GitHub API on localhost. */
class GitHubWriteTest {
    private lateinit var http: FakeHttp
    private val calls get() = http.calls
    private val bodies get() = http.bodies
    private val auth get() = http.auth
    private var aiBranchExists = false
    private var fileOnTarget = "fun a() = 1\n"
    private var writeStatus = 201

    private val original = "fun a() = 1\n"
    private val edited = "// Sửa: trả về 2\nfun a() = 2\n"

    private fun route(key: String): Pair<Int, String> = when (key) {
        "GET /repos/o/r/git/ref/heads/ai/sua-thu" -> if (aiBranchExists) 200 to """{"object":{"sha":"aihead"}}""" else 404 to "{}"
        "GET /repos/o/r/git/ref/heads/claude/ui" -> 200 to """{"object":{"sha":"base1"}}"""
        "POST /repos/o/r/git/refs" -> { aiBranchExists = true; 201 to "{}" }
        "GET /repos/o/r/contents/app/A.kt?ref=ai%2Fsua-thu" -> 200 to JSONObject()
            .put("path", "app/A.kt").put("size", fileOnTarget.length).put("encoding", "base64").put("sha", "blob1")
            .put("content", Base64.getEncoder().encodeToString(fileOnTarget.toByteArray())).toString()
        "PUT /repos/o/r/contents/app/A.kt" -> writeStatus to """{"commit":{"sha":"c0ffee1234567"}}"""
        else -> 404 to "{}"
    }

    @Before fun start() { http = FakeHttp { key, _ -> route(key) } }

    @After fun stop() = http.close()

    private fun client() = GitHubClient("ghp_" + "x".repeat(36), http.base)

    @Test fun createsAiBranchFromBaseThenCommits() {
        val commit = client().sendEdit("o/r", "claude/ui", "ai/sua-thu", "app/A.kt", original, edited, "AI: trả về 2")
        assertEquals("c0ffee1234567", commit)
        val ref = JSONObject(bodies.getValue("POST /repos/o/r/git/refs"))
        assertEquals("refs/heads/ai/sua-thu", ref.getString("ref")); assertEquals("base1", ref.getString("sha"))
        val put = JSONObject(bodies.getValue("PUT /repos/o/r/contents/app/A.kt"))
        assertEquals("ai/sua-thu", put.getString("branch")); assertEquals("blob1", put.getString("sha"))
        assertEquals(edited, String(Base64.getDecoder().decode(put.getString("content")), Charsets.UTF_8))
        assertTrue(auth.all { it == "Bearer ghp_" + "x".repeat(36) })
        assertFalse(calls.any { it.contains("claude/ui") && !it.startsWith("GET") })
    }

    @Test fun reusesExistingAiBranch() {
        aiBranchExists = true
        client().sendEdit("o/r", "ai/sua-thu", "ai/sua-thu", "app/A.kt", original, edited, "AI")
        assertFalse(calls.any { it.startsWith("POST") })
        assertTrue("PUT /repos/o/r/contents/app/A.kt" in calls)
    }

    @Test fun refusesOtherBranchesAndWorkflowFiles() {
        for ((target, path) in listOf("main" to "app/A.kt", "claude/ui" to "app/A.kt", "ai/sua-thu" to ".github/workflows/a05-apk.yml")) {
            try { client().sendEdit("o/r", "claude/ui", target, path, original, edited, "x"); fail("$target $path") } catch (_: GhException) {}
        }
        assertTrue(calls.isEmpty())
    }

    @Test fun stopsWhenFileChangedOnTarget() {
        aiBranchExists = true
        fileOnTarget = "fun a() = 3\n"
        try { client().sendEdit("o/r", "ai/sua-thu", "ai/sua-thu", "app/A.kt", original, edited, "x"); fail() }
        catch (e: GhException) { assertTrue(e.message!!.contains("đã khác")) }
        assertFalse(calls.any { it.startsWith("PUT") })
    }

    @Test fun explainsMissingWritePermission() {
        aiBranchExists = true
        writeStatus = 403
        try { client().sendEdit("o/r", "ai/sua-thu", "ai/sua-thu", "app/A.kt", original, edited, "x"); fail() }
        catch (e: GhException) { assertTrue(e.message!!.contains("Read and write")) }
    }

    @Test fun branchRules() {
        assertTrue(GitHubClient.isAiBranch("ai/sua-1712-0930"))
        assertFalse(GitHubClient.isAiBranch("ai/"))
        assertFalse(GitHubClient.isAiBranch("ai/Sua"))
        assertFalse(GitHubClient.isAiBranch("ai/a..b"))
        assertFalse(GitHubClient.isAiBranch("main"))
        assertFalse(GitHubClient.isAiBranch("claude/ai/x"))
        val cal = java.util.Calendar.getInstance().apply { set(2026, 11, 17, 9, 5) }
        assertEquals("ai/sua-1712-0905", GitHubClient.defaultAiBranch(cal))
        assertTrue(GitHubClient.isProtectedPath(".github/workflows/x.yml"))
        assertFalse(GitHubClient.isProtectedPath("app/.github.kt"))
        assertEquals(listOf("main", "ai/x"), GitHubClient.parseBranches("""[{"name":"main"},{"name":"ai/x"}]"""))
    }
}
