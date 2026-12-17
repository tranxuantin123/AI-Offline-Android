package com.example.aioffline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatIntentTest {
    @Test
    fun misspelledFixCodeIsEditIntent() {
        for (t in listOf("sữa mã", "sua ma", "sửa mã", "Xửa lỗi", "sửa lỗi giúp tôi", "fix bug", "sữa code đi", "làm sao sửa lỗi", "sửa dự án này")) {
            assertEquals(t, ChatIntentKind.EDIT_CODE, ChatIntent.detect(t))
        }
    }

    @Test
    fun readAndNewProjectIntents() {
        assertEquals(ChatIntentKind.READ_PROJECT, ChatIntent.detect("đọc dự án"))
        assertEquals(ChatIntentKind.READ_PROJECT, ChatIntent.detect("xem mã nguồn"))
        assertEquals(ChatIntentKind.NEW_PROJECT, ChatIntent.detect("tạo app"))
        assertEquals(ChatIntentKind.NEW_PROJECT, ChatIntent.detect("làm dự án mới"))
        assertEquals(ChatIntentKind.NEW_PROJECT, ChatIntent.detect("viết code"))
    }

    @Test
    fun ordinaryQuestionsAreNotCommands() {
        for (t in listOf(
            "sữa mẹ có tốt không", "sửa lỗi chính tả", "sửa lỗi: toi di hoc", "sửa mà không được",
            "xin chào", "mã", "sửa", "giá sữa hôm nay", "sửa mã\nfun main() {}", "tạo bảng tính chi tiêu tháng này"
        )) {
            assertNull(t, ChatIntent.detect(t))
        }
    }

    @Test
    fun fixTyposOnlyTouchesCodeContext() {
        assertEquals("sửa mã", ChatIntent.fixTypos("sữa mã"))
        assertEquals("sửa mã giúp tôi", ChatIntent.fixTypos("sua ma giúp tôi"))
        assertEquals("Sửa lỗi trong main.py", ChatIntent.fixTypos("Sữa lỗi trong main.py"))
        assertEquals("sửa dự án", ChatIntent.fixTypos("xửa dự án"))
        assertEquals("sửa mã", ChatIntent.fixTypos("sửa ma"))
        for (t in listOf("sữa mẹ", "sữa mà ngon", "giá sữa", "sửa mã", "sữa dừa", "")) {
            assertEquals(t, ChatIntent.fixTypos(t))
        }
    }

    @Test
    fun decomposedInputIsHandled() {
        val nfd = java.text.Normalizer.normalize("sữa mã", java.text.Normalizer.Form.NFD)
        assertEquals(ChatIntentKind.EDIT_CODE, ChatIntent.detect(nfd))
        assertEquals("sửa mã", ChatIntent.fixTypos(nfd))
    }

    @Test
    fun vagueEditAsksWhatToChange() {
        for (t in listOf("sữa", "sửa", "sửa mã", "sua ma di", "sửa dự án này", "fix code")) assertTrue(t, ChatIntent.vagueEdit(t))
        for (t in listOf("sửa lỗi", "fix bug", "sửa lỗi nút Gửi trong main.py", "đọc dự án", "tiếp tục", "", "thêm nút xóa")) {
            assertTrue(t, !ChatIntent.vagueEdit(t))
        }
        assertTrue(ChatIntent.EXPLORE_TASK.length <= 300)
    }

    @Test
    fun guideNamesFolderAndSwitch() {
        for (k in ChatIntentKind.values()) {
            val g = ChatIntent.guide(k, "~/app")
            assertTrue(g.contains("`~/app`"))
            assertTrue(g.contains("Bật AI đọc & sửa dự án"))
        }
    }
}
