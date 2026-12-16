package com.example.aioffline

import org.junit.Assert.*
import org.junit.Test

class FileContextTest {
    private val big = (1..4000).joinToString("\n") { i ->
        when (i) {
            2500 -> "## Nhiệm vụ A05: kết nối Google Drive bằng rclone"
            2501 -> "Trạng thái: đang làm, người phụ trách Claude"
            else -> "Dòng $i: nội dung thường không liên quan"
        }
    }

    @Test fun foldIgnoresMarksAndCase() {
        assertEquals("nhiem vu dang lam", FileContext.fold("NHIỆM VỤ đang làm"))
        assertTrue(FileContext.keywords("nhiệm vụ Drive là gì?").containsAll(listOf("nhiem vu", "nhiem", "drive")))
    }

    @Test fun picksThePartMatchingTheQuestion() {
        val s = FileContext.pick(big, "nhiem vu google drive dang lam gi", 0)
        assertTrue(s.matched)
        assertTrue(s.text.contains("Google Drive bằng rclone"))
        assertTrue(s.from in 2490..2500 && s.total == 4000)
        assertTrue(s.text.length <= 1500)
    }

    @Test fun fallsBackToThePageBeingRead() {
        val s = FileContext.pick(big, "xyzzy", focusLine = 1200)
        assertFalse(s.matched)
        assertEquals(1201, s.from)
        assertTrue(s.text.startsWith("Dòng 1201:"))
    }

    @Test fun promptStaysWithinGatewayLimit() {
        val p = FileContext.prompt("Tệp PROJECT_TASKS.md trong kho a/b", big, "Google Drive làm tới đâu rồi? ".repeat(20))
        assertTrue(p.length < 2000)
        assertTrue(p.contains("đoạn khớp câu hỏi nhất") && p.contains("đã cắt"))
        val small = FileContext.prompt("Tệp a.kt", "fun a() = 1", "Lỗi gì?")
        assertEquals("Tệp a.kt:\n```\nfun a() = 1\n```\n\nCâu hỏi: Lỗi gì?", small)
    }

    @Test fun pagesSplitOnLinesWithoutBreakingCodeBlocks() {
        val lines = FileContext.lines(big)
        val starts = FileContext.pages(lines)
        assertEquals(0, starts.first())
        assertTrue(starts.size >= 14)
        assertTrue(starts.zipWithNext().all { (a, b) -> b - a <= FileContext.PAGE_LINES })
        val withFence = List(290) { "a" } + "```" + List(30) { "code" } + "```" + List(10) { "b" }
        val p = FileContext.pages(withFence)
        assertEquals(listOf(0, 322), p)
        assertEquals(1, FileContext.pageOf(p, 330))
    }

    @Test fun findsNextMatchAndWraps() {
        val lines = FileContext.lines(big)
        assertEquals(2499, FileContext.find(lines, "google drive", -1))
        assertEquals(2499, FileContext.find(lines, "NHIEM VU", 3000))
        assertNull(FileContext.find(lines, "không có đâu", 0))
    }
}
