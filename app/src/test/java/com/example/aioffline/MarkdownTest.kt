package com.example.aioffline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownTest {
    @Test fun parsesHeadingsParagraphsAndRule() {
        val blocks = Markdown.parse("# Tiêu đề\n\nĐoạn một\ndòng hai\n\n---\n## C#")
        assertEquals(MdBlock.Heading(1, "Tiêu đề"), blocks[0])
        assertEquals(MdBlock.Paragraph("Đoạn một\ndòng hai"), blocks[1])
        assertEquals(MdBlock.Rule, blocks[2])
        assertEquals(MdBlock.Heading(2, "C#"), blocks[3])
    }

    @Test fun parsesFencedCodeVerbatimIncludingUnclosedStream() {
        val blocks = Markdown.parse("Ví dụ:\n```kotlin\nval a = 1\n\n# không phải tiêu đề\n```\nxong")
        assertEquals(MdBlock.Code("kotlin", "val a = 1\n\n# không phải tiêu đề"), blocks[1])
        assertEquals(MdBlock.Paragraph("xong"), blocks[2])
        val streaming = Markdown.parse("```py\nprint(1)")
        assertEquals(MdBlock.Code("py", "print(1)", closed = false), streaming[0])
    }

    @Test fun parsesTablesAndPadsShortRows() {
        val table = Markdown.parse("| Tên | Giá |\n|---|:---:|\n| Táo | 10 |\n| Cam |\nsau").first() as MdBlock.Table
        assertEquals(listOf("Tên", "Giá"), table.header)
        assertEquals(listOf(listOf("Táo", "10"), listOf("Cam", "")), table.rows)
    }

    @Test fun parsesListsAndQuotes() {
        val blocks = Markdown.parse("- một\n- hai\n  tiếp\n\n3. ba\n4. bốn\n\n> trích\n> dẫn")
        assertEquals(MdBlock.ListBlock(listOf("một", "hai tiếp"), false), blocks[0])
        assertEquals(MdBlock.ListBlock(listOf("ba", "bốn"), true, 3), blocks[1])
        assertEquals(MdBlock.Quote("trích\ndẫn"), blocks[2])
    }

    @Test fun parsesInlineStylesAndLeavesSnakeCaseAlone() {
        val s = Markdown.inline("**đậm** và *nghiêng* với `mã` [link](https://x.y) snake_case_name 2*3")
        assertTrue(s.any { it.text == "đậm" && it.bold })
        assertTrue(s.any { it.text == "nghiêng" && it.italic })
        assertTrue(s.any { it.text == "mã" && it.code })
        assertTrue(s.any { it.text == "link" && it.link == "https://x.y" })
        assertEquals("đậm và nghiêng với mã link snake_case_name 2*3", s.joinToString("") { it.text })
        assertFalse(s.any { it.italic && it.text.contains("case") })
    }

    @Test fun plainTextCopyKeepsCodeAndDropsMarkers() {
        assertEquals("Chào bạn\n\nval x = 1\n\nA\tB\n1\t2", Markdown.toPlainText("**Chào** bạn\n```\nval x = 1\n```\n|A|B|\n|-|-|\n|1|2|".replace("|-|-|", "|--|--|")))
    }
}
