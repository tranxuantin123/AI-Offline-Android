package com.example.aioffline

import com.example.aioffline.ui.CodeHighlight
import com.example.aioffline.ui.CodeToken
import org.junit.Assert.*
import org.junit.Test

/** A05.34: code colours in chat and "Chơi thử" for HTML; any web-game request goes to Xưởng game. */
class CodeHighlightTest {
    private fun tokens(language: String, code: String) =
        CodeHighlight.spans(language, code).associate { code.substring(it.start, it.end) to it.token }

    @Test fun pythonGetsColoursAndFloorDivisionIsNotAComment() {
        val code = "import pygame\n# Khởi tạo\nWIDTH = 600\nx = WIDTH // 2\ndef draw(self):\n    pygame.display.set_caption(\"Rắn Săn Mồi\")\n    return None"
        val t = tokens("python", code)
        assertEquals(CodeToken.KEYWORD, t["import"])
        assertEquals(CodeToken.COMMENT, t["# Khởi tạo"])
        assertEquals(CodeToken.NUMBER, t["600"])
        assertEquals(CodeToken.STRING, t["\"Rắn Săn Mồi\""])
        assertEquals(CodeToken.FUNCTION, t["set_caption"])
        assertEquals(CodeToken.NUMBER, t["None"])
        assertNull(t.keys.firstOrNull { it.startsWith("//") })
        assertEquals("python", CodeHighlight.lang("", code))
    }

    @Test fun cLikeAndHtmlComments() {
        val kt = tokens("kotlin", "val url = \"https://x.vn\" // ghi chú\nfun main() {}")
        assertEquals(CodeToken.COMMENT, kt["// ghi chú"])
        assertEquals(CodeToken.STRING, kt["\"https://x.vn\""])
        assertEquals(CodeToken.KEYWORD, kt["fun"])
        val html = "<!doctype html><canvas id=\"c\"></canvas><script>/* game */ let s = 0;</script>"
        val h = tokens("html", html)
        assertEquals(CodeToken.TAG, h["<canvas"])
        assertEquals(CodeToken.COMMENT, h["/* game */"])
        assertTrue(CodeHighlight.playable("html", html))
        assertTrue(CodeHighlight.playable("", html))
        assertFalse(CodeHighlight.playable("python", "print('<script>')"))
        assertFalse(CodeHighlight.playable("html", "<p>chỉ là trang chữ</p>"))
    }

    @Test fun webGameRequestsGoToTheStudio() {
        assertTrue(GameStudio.wantsNewGame("làm game rắn săn mồi"))
        assertTrue(GameStudio.wantsNewGame("tạo trò chơi bắn gà cho tôi"))
        assertTrue(GameStudio.wantsNewGame("viết code game xếp hình"))
        assertFalse(GameStudio.wantsNewGame("làm game rắn bằng python"))
        assertFalse(GameStudio.wantsNewGame("game hay lắm"))
        assertFalse(GameStudio.wantsNewGame("làm game như thế nào"))
        assertFalse(GameStudio.wantsNewGame("làm game rắn được không?"))
        assertFalse(GameStudio.wantsNewGame("làm game chạy nhanh hơn", editing = true))
        assertTrue(GameStudio.wantsNewGame("làm game mới: bắn máy bay", editing = true))
    }
}
