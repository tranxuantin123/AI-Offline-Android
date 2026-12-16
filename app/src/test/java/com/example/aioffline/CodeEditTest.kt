package com.example.aioffline

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class CodeEditTest {
    private val src = (1..10).joinToString("\n") { "val x$it = $it" } + "\n"

    @Test fun rangeSegmentApply() {
        assertEquals(1..11, CodeEdit.defaultRange(src))
        val big = (1..200).joinToString("\n") { "line number $it padding padding" }
        val r = CodeEdit.defaultRange(big)
        assertTrue(CodeEdit.segment(big, r).length <= 1100 && r.last in 20..40)
        assertEquals("val x2 = 2\nval x3 = 3", CodeEdit.segment(src, 2..3))
        val out = CodeEdit.apply(src, 2..3, "val y = 23")
        assertEquals("val x1 = 1\nval y = 23\nval x4 = 4", out.lines().take(3).joinToString("\n"))
        assertTrue(out.endsWith("val x10 = 10\n"))
        assertTrue(CodeEdit.prompt("app/A.kt", big, r, "q".repeat(900)).length < 2000)
    }

    @Test fun extractsBlockAndNote() {
        val reply = "Đã đổi tên biến.\n```kotlin\nval y = 23\n```"
        assertEquals("val y = 23", CodeEdit.extract(reply))
        assertEquals("Đã đổi tên biến.", CodeEdit.note(reply))
        assertEquals("a\nb", CodeEdit.extract("```\na\nb"))   // cut off before the closing fence
        assertNull(CodeEdit.extract("Không có mã"))
        assertTrue(CodeEdit.looksTruncated((1..10).joinToString("\n"), "1\n2"))
        assertFalse(CodeEdit.looksTruncated("a\nb", "a"))
    }

    @Test fun diffMarksChangedLinesOnly() {
        val d = CodeEdit.diff(src, CodeEdit.apply(src, 5..5, "val x5 = 50\nval x55 = 55"))
        assertEquals(listOf("-val x5 = 5", "+val x5 = 50", "+val x55 = 55"), d.filter { it.kind != ' ' }.map { "${it.kind}${it.text}" })
        assertEquals(2, d.takeWhile { it.kind == ' ' }.size)
        assertTrue(CodeEdit.diff(src, src).none { it.kind != ' ' })
    }

    @Test fun contextPrompts() {
        assertTrue(CodeEdit.filePrompt("~/p/a.kt", "x".repeat(5000), "q").length < 2000)
        val entries = (1..300).map { FsEntry("tep-$it.kt", "/h/p/tep-$it.kt", it % 5 == 0, 10) }
        val p = CodeEdit.folderPrompt("~/p", entries, "R".repeat(2000), "Dự án này làm gì?")
        assertTrue(p.length < 2000); assertTrue(p.endsWith("Câu hỏi: Dự án này làm gì?"))
    }

    @Test fun parsesGatewayReplies() {
        val l = LocalFiles.parseListing(JSONObject("""{"path":"/h/p","home":"/h","truncated":false,"entries":[{"name":"src","dir":true,"size":0},{"name":"a.kt","dir":false,"size":12}]}"""))
        assertEquals(listOf("/h/p/src", "/h/p/a.kt"), l.entries.map { it.path }); assertTrue(l.entries[0].isDir)
        val f = LocalFiles.parseFile(JSONObject("""{"path":"/h/a.bin","size":3,"sha":"","text":null,"binary":true,"too_large":false}"""))
        assertNull(f.text); assertTrue(f.binary)
        assertEquals(Terminal.NOT_ENABLED, LocalFiles.error(403, "run_disabled"))
        assertTrue(LocalFiles.error(409, "changed").contains("sửa ở nơi khác"))
        assertEquals(LocalFiles.OLD_GATEWAY, LocalFiles.error(404, "not_found"))
        assertEquals("Không tìm thấy tệp/thư mục.", LocalFiles.error(404, "no_such_path"))
    }

    /** App client against a real gateway started with --allow-run; runs only with LIVE_GATEWAY=<token>. */
    @Test fun liveReadWriteWithBackup() {
        val token = System.getenv("LIVE_GATEWAY"); assumeTrue(token != null)
        val fs = LocalFiles(token!!)
        val home = fs.list(null)
        val path = home.path + "/a05-edit-test.kt"
        runCatching { fs.read(path) }.getOrNull()?.let { fs.write(path, "", it.sha) }
        val first = runCatching { fs.read(path) }.getOrNull()
        val (sha1, _) = fs.write(path, "fun a() = 1\n", first?.sha ?: "")
        val read = fs.read(path)
        assertEquals("fun a() = 1\n", read.text); assertEquals(sha1, read.sha)
        val (_, backup) = fs.write(path, CodeEdit.apply(read.text!!, 1..1, "fun a() = 2"), read.sha)
        println("LIVE_FS_BACKUP=" + backup)
        assertTrue(backup.contains("/.a03/backups/"))
        assertEquals("fun a() = 2\n", fs.read(path).text)
        val conflict = runCatching { fs.write(path, "x", read.sha) }.exceptionOrNull()
        assertTrue(conflict?.message.orEmpty().contains("nơi khác"))
        assertTrue(runCatching { fs.read("/etc/passwd") }.exceptionOrNull()?.message.orEmpty().contains("Chỉ mở được"))
        val missing = runCatching { fs.list("~/khong-co-thu-muc-nay") }.exceptionOrNull() as FsException
        assertEquals("Không tìm thấy tệp/thư mục.", missing.message)
        assertFalse(missing.setup)
        val big = "x".repeat(150_000)
        fs.write(path, big, fs.read(path).sha)
        assertEquals(150_000, fs.read(path).text!!.length)
    }
}
