package com.example.aioffline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateTest {
    private val sha = "0f4afb873f25bb16736c2cc0f7483259662b60ef"
    private val url = "https://github.com/tranxuantin123/AI-Offline-Android/releases/download/apk-claude-ui-chatgpt-20261216/A-XT-AI-claude-ui-chatgpt-20261216.apk"

    private fun release(notes: String, apkUrl: String = url, size: Long = 27_882_895, digest: String = "sha256:" + "a".repeat(64)) = """
        {"tag_name":"apk-claude-ui-chatgpt-20261216","body":${org.json.JSONObject.quote(notes)},
         "assets":[{"name":"A-XT-AI-claude-ui-chatgpt-20261216.apk","size":$size,"digest":"$digest",
                    "updated_at":"2026-12-17T09:10:00Z","browser_download_url":"$apkUrl"}]}
    """.trimIndent()

    @Test fun tagFollowsWorkflowRule() {
        assertEquals("apk-claude-ui-chatgpt-20261216", AppUpdate.tagFor("claude/ui-chatgpt-20261216"))
        assertEquals("apk-ai-sua-loi", AppUpdate.tagFor("ai/sua-loi"))
        assertEquals("", AppUpdate.tagFor(""))
    }

    @Test fun readsMachineLineAndPlainNotes() {
        val machine = AppUpdate.parse(release("Tự build…\n<!-- axt:commit=$sha;time=1797500000;run=7 -->"))!!
        assertEquals(sha, machine.commit); assertEquals(1797500000L, machine.commitTime); assertEquals(7, machine.run)
        assertEquals("a".repeat(64), machine.sha256)
        val plain = AppUpdate.parse(release("Tự build từ nhánh x, commit $sha, lần chạy 3 (2026-12-17T08:51Z)."))!!
        assertEquals(sha, plain.commit); assertNull(plain.commitTime); assertEquals(3, plain.run)
    }

    @Test fun rejectsForeignOrBrokenAssets() {
        assertNull(AppUpdate.parse(release("commit $sha", apkUrl = "https://example.com/x.apk")))
        assertNull(AppUpdate.parse(release("commit $sha", size = 0)))
        assertNull(AppUpdate.parse(release("không có commit")))
        assertNull(AppUpdate.parse(release("commit $sha", digest = "md5:xyz"))!!.sha256)
    }

    @Test fun comparesWithInstalledBuild() {
        val info = AppUpdate.parse(release("<!-- axt:commit=$sha;time=2000;run=2 -->"))!!
        assertEquals(UpdateState.Latest(info), AppUpdate.compare(info, sha, 2000))
        assertEquals(UpdateState.Available(info), AppUpdate.compare(info, "b".repeat(40), 1000))
        assertEquals(UpdateState.Latest(info, newerHere = true), AppUpdate.compare(info, "b".repeat(40), 3000))
        assertTrue(AppUpdate.compare(info, "", 0) is UpdateState.Available)
        assertEquals("26,6 MB", AppUpdate.sizeLabel(27_882_895))
    }

    @Test fun followsOnlyPushesThatGetABuild() {
        assertFalse(AppUpdate.triggersBuild(listOf("README.md")))
        assertFalse(AppUpdate.triggersBuild(listOf("docs/PROGRESS.md", "docs/a/b.txt", "app/NOTES.md")))
        assertTrue(AppUpdate.triggersBuild(listOf("README.md", "app/src/main/java/A.kt")))
        assertFalse(AppUpdate.triggersBuild(emptyList()))
        assertTrue(AppUpdate.shouldFollow("tranxuantin123/ai-offline-android", listOf("app/build.gradle.kts")))
        assertFalse(AppUpdate.shouldFollow("someone/other", listOf("app/build.gradle.kts")))
        assertFalse(AppUpdate.shouldFollow(null, listOf("app/build.gradle.kts")))
        assertFalse(AppUpdate.shouldFollow(AppUpdate.REPO, listOf("README.md")))
    }
}
