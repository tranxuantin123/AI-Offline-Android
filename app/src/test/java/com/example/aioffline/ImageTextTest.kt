package com.example.aioffline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageTextTest {
    @Test
    fun promptCarriesTextAndQuestionWithinLimit() {
        val p = ImageText.prompt("Lỗi: IndentationError\n\n   dòng 3  \n", "sửa lỗi này thế nào?")
        assertTrue(p, p.contains("IndentationError\n   dòng 3\n```"))
        assertTrue(p.contains("Câu hỏi về ảnh: sửa lỗi này thế nào?"))
        val long = ImageText.prompt("chữ ".repeat(2000), "q".repeat(1000))
        assertTrue(long.length < 2000)
        assertTrue(long.contains("đã cắt bớt"))
    }

    @Test
    fun labelCountsCharacters() = assertEquals("Ảnh: 5 ký tự chữ", ImageText.label("Xin c"))
}
