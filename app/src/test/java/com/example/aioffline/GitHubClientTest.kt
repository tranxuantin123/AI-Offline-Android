package com.example.aioffline

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.Base64

class GitHubClientTest {
    private fun fileJson(path: String, text: ByteArray, size: Long = text.size.toLong()) = JSONObject()
        .put("path", path).put("size", size).put("encoding", "base64")
        .put("content", Base64.getMimeEncoder().encodeToString(text))

    @Test fun parsesReposAndSortsDirsFirst() {
        val repos = GitHubClient.parseRepos("""[{"full_name":"a/b","private":true,"default_branch":"dev"}]""")
        assertEquals(GhRepo("a/b", true, "dev"), repos.single())
        val dir = GitHubClient.parseDir("""[{"name":"z.kt","path":"z.kt","type":"file","size":5},
            {"name":"app","path":"app","type":"dir","size":0},{"name":"A.md","path":"A.md","type":"file","size":1}]""")
        assertEquals(listOf("app", "A.md", "z.kt"), dir.map { it.name })
        assertTrue(dir.first().isDir)
    }

    @Test fun decodesTextAndRejectsBinaryOrLarge() {
        val f = GitHubClient.decodeFile(fileJson("src/Main.kt", "fun main() = println(\"xin chào\")".toByteArray()))
        assertEquals("fun main() = println(\"xin chào\")", f.text)
        assertTrue(GitHubClient.decodeFile(fileJson("a.png", byteArrayOf(1, 0, 2))).binary)
        assertTrue(GitHubClient.decodeFile(fileJson("big.txt", "x".toByteArray(), 2_000_000)).tooLarge)
        assertEquals("x", GitHubClient.decodeFile(fileJson("mid.md", "x".toByteArray(), 350_000)).text)
    }

    @Test fun validatesInputsAndEncodesPath() {
        assertTrue(GitHubClient.isValidRepo("tranxuantin123/AI-Offline-Android"))
        assertFalse(GitHubClient.isValidRepo("../etc/passwd"))
        assertFalse(GitHubClient.isValidRepo("a/b/c"))
        assertTrue(GitHubClient.isValidToken("github_pat_" + "A".repeat(40)))
        assertFalse(GitHubClient.isValidToken("abc def"))
        assertEquals("docs/T%C3%A0i%20li%E1%BB%87u.md", GitHubClient.encodePath("/docs/Tài liệu.md"))
        assertEquals("kotlin", GitHubClient.languageOf("app/build.gradle.kts"))
    }

    @Test fun filePromptStaysWithinGatewayLimit() {
        val file = GhFile("app/Big.kt", 50_000, "x".repeat(50_000))
        val p = GitHubClient.filePrompt("a/b", file, "q".repeat(5000))
        assertTrue(p.length < 2000)
        assertTrue(p.contains("app/Big.kt") && p.contains("đã cắt"))
        assertTrue(GitHubClient.filePrompt("a/b", GhFile("s.kt", 3, "abc"), "Lỗi gì?").endsWith("Câu hỏi: Lỗi gì?"))
    }

    /** Real, unauthenticated requests to api.github.com; runs only with LIVE_WEB=1. */
    @Test fun liveReadsPublicRepo() {
        assumeTrue(System.getenv("LIVE_WEB") == "1")
        val gh = GitHubClient("")
        val root = gh.list("tranxuantin123/AI-Offline-Android", "")
        println("LIVE_GH_ROOT=" + root?.joinToString(",") { it.name })
        assertNotNull(root)
        val readme = root!!.firstOrNull { !it.isDir && it.name.endsWith(".md") } ?: root.first { !it.isDir }
        val f = gh.file("tranxuantin123/AI-Offline-Android", readme.path)
        println("LIVE_GH_FILE=${f.path} ${f.size}B text=${f.text?.length}")
        assertTrue(f.text != null || f.tooLarge)
        val err = runCatching { gh.list("tranxuantin123/khong-ton-tai-xyz", "") }.exceptionOrNull()
        println("LIVE_GH_MISSING=" + err?.message)
        assertTrue(err is GhException)
    }
}
