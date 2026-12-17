package com.example.aioffline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectScanTest {
    private fun f(name: String, size: Long = 100) = FsEntry(name, "/p/$name", false, size)
    private fun d(name: String) = FsEntry(name, "/p/$name", true, 0)

    @Test
    fun pythonProjectWithTests() {
        val s = ProjectScan.of(listOf(f("main.py"), f("util.py"), f("test_util.py"), f("README.md"), f("requirements.txt"), d("__pycache__")))
        assertEquals(listOf("Python"), s.kinds)
        assertEquals(3, s.sourceFiles)
        assertEquals("python", s.testCommand)
        assertEquals(listOf("README.md", "requirements.txt", "main.py"), s.keyFiles)
        val line = s.summary("~/app")
        assertTrue(line, line.contains("dự án Python") && line.contains("TEST python") && line.contains("main.py"))
    }

    @Test
    fun nodeAndAndroidAreNamed() {
        val node = ProjectScan.of(listOf(f("package.json"), f("index.js"), d("tests")))
        assertEquals("Node.js", node.kinds.first()); assertEquals("node", node.testCommand)
        val android = ProjectScan.of(listOf(f("build.gradle.kts"), f("settings.gradle.kts"), d("app")))
        assertTrue(android.hasCode); assertEquals("Android/Gradle", android.kinds.first())
    }

    @Test
    fun modelFolderHasNoCode() {
        val gb = 50L shl 30
        val s = ProjectScan.of((1..5).map { f("qwen-0000$it-of-00005.gguf", gb) })
        assertFalse(s.hasCode)
        assertEquals("Thư mục `~/A03_BF16` không có tệp mã nguồn (chỉ có 5 tệp .gguf (250.0 GB)).", s.summary("~/A03_BF16"))
        assertFalse(ProjectScan.of(emptyList()).hasCode)
    }
}
