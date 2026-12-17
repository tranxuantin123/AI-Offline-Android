package com.example.aioffline

import org.junit.Assert.*
import org.junit.Test

/** A05.33: several tools on together; each message goes to the tool it needs. */
class ToolRouterTest {
    private val all = ToolSet(auto = true, web = true, terminal = true, project = true)

    @Test fun oneToolOnKeepsTheOldBehaviour() {
        assertEquals(ToolRoute.PROJECT, ToolRouter.route("việt nam có mấy tỉnh thành", ToolSet(project = true)))
        assertEquals(ToolRoute.TERMINAL, ToolRouter.route("việt nam có mấy tỉnh thành", ToolSet(terminal = true)))
        assertEquals(ToolRoute.AUTO, ToolRouter.route("sửa lỗi", ToolSet(auto = true)))
        assertEquals(ToolRoute.WEB, ToolRouter.route("chạy lệnh ls", ToolSet(web = true)))
        assertEquals(ToolRoute.CHAT, ToolRouter.route("sửa lỗi", ToolSet()))
    }

    @Test fun allOnRoutesEachMessage() {
        assertEquals(ToolRoute.AUTO, ToolRouter.route("việt nam có mấy tỉnh thành", all))
        assertEquals(ToolRoute.WEB, ToolRouter.route("việt nam có mấy tỉnh thành", all.copy(auto = false)))
        assertEquals(ToolRoute.CHAT, ToolRouter.route("việt nam có mấy tỉnh thành", ToolSet(terminal = true, project = true)))
        assertEquals(ToolRoute.PROJECT, ToolRouter.route("sửa lỗi trong snake.py", all))
        assertEquals(ToolRoute.PROJECT, ToolRouter.route("kiểm thử dự án", all))
        assertEquals(ToolRoute.PROJECT, ToolRouter.route("tiếp tục", all))
        assertEquals(ToolRoute.PROJECT, ToolRouter.route("thêm tính năng tạm dừng", all))
        assertEquals(ToolRoute.PROJECT, ToolRouter.route("sua ma", all))
        assertEquals(ToolRoute.TERMINAL, ToolRouter.route("chạy lệnh ls trong thư mục nhà", all))
        assertEquals(ToolRoute.TERMINAL, ToolRouter.route("cài thư viện pygame", all))
        assertEquals(ToolRoute.TERMINAL, ToolRouter.route("pip install requests", all))
        assertEquals(ToolRoute.TERMINAL, ToolRouter.route("xem dung lượng máy", all))
        // A command word wins over project words when Terminal is on; without Terminal the project AI takes it.
        assertEquals(ToolRoute.PROJECT, ToolRouter.route("chạy lệnh test", all.copy(terminal = false)))
    }

    @Test fun everydayWordsAreNotMistakenForCode() {
        assertFalse(ToolRouter.wantsProject("trả lời câu hỏi này"))
        assertFalse(ToolRouter.wantsProject("chính phủ việt nam"))
        assertFalse(ToolRouter.wantsProject("mà sao vậy"))
        assertFalse(ToolRouter.wantsTerminal("việt nam có mấy tỉnh thành"))
        assertFalse(ToolRouter.wantsTerminal("mở cài đặt"))
        assertTrue(ToolRouter.wantsProject("chạy bị lỗi"))
    }

    @Test fun pythonWithoutTestsIsNotAFailure() {
        assertEquals("CHƯA CÓ KIỂM THỬ", ProjectAgent.testStatus(RunResult(output = "NO TESTS RAN", exit = 5), "python"))
        assertEquals("FAIL", ProjectAgent.testStatus(RunResult(exit = 5), "node"))
        assertEquals("FAIL", ProjectAgent.testStatus(RunResult(exit = 1), "python"))
    }
}
