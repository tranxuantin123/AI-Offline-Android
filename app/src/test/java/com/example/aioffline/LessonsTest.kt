package com.example.aioffline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** A05.46 (Tín: "nân cấp ai tự huấn luyện và tìm hiểu trên internet để huấn luyện"): the Sổ kinh nghiệm. */
class LessonsTest {
    private var now = 1_800_000_000_000L
    private fun book(file: File = File(Files.createTempDirectory("lessons").toFile(), "lessons.json")) = LessonBook(file) { now++ }

    @Test fun keepsMergesAndRefusesSecrets() {
        val file = File(Files.createTempDirectory("lessons").toFile(), "lessons.json")
        val b = book(file)
        val a = b.add(LessonKind.GAME, LessonFrom.CHECK, "Lỗi JavaScript: Uncaught ReferenceError: snake is not defined (dòng 45)")
        assertNotNull(a)
        // The same mistake in another game (another line number) is the same lesson, seen once more.
        val again = b.add(LessonKind.GAME, LessonFrom.CHECK, "Lỗi JavaScript: Uncaught ReferenceError: snake is not defined (dòng 12)")
        assertEquals(1, b.size())
        assertEquals(2, again!!.seen)
        assertEquals(a!!.id, again.id)
        // The same words for another kind of work are another lesson.
        b.add(LessonKind.CHAT, LessonFrom.RULE, "Trả lời ngắn gọn, không dài dòng")
        assertEquals(2, b.size())
        // Never a password, a key or a token.
        assertNull(b.add(LessonKind.CHAT, LessonFrom.RULE, "Mật khẩu wifi là 12345678"))
        assertNull(b.add(LessonKind.CODE, LessonFrom.RULE, "Dùng token ghp_abcdefghijklmnopqrstuvwxyz0123 để đẩy mã"))
        assertNull(b.add(LessonKind.CODE, LessonFrom.RULE, "api key của tôi là sk-xxxxxxxxxxxx"))
        assertNull(b.add(LessonKind.GAME, LessonFrom.USER, "ok"))
        assertEquals(2, b.size())
        // Kept on the phone: another book on the same file reads the same lessons.
        val reread = LessonBook(file)
        assertEquals(2, reread.size())
        assertEquals(2, reread.all().first { it.kind == LessonKind.GAME }.seen)
        assertTrue(reread.remove(a.id))
        assertEquals(1, LessonBook(file).size())
        assertTrue(reread.clear())
        assertEquals(0, LessonBook(file).size())
        // A broken file is an empty book, not a crash.
        file.writeText("{not json")
        assertEquals(0, LessonBook(file).size())
    }

    @Test fun picksWhatFitsTheWork() {
        val b = book()
        b.add(LessonKind.GAME, LessonFrom.RULE, "Game luôn có nút tạm dừng")
        b.add(LessonKind.GAME, LessonFrom.CHECK, GameStudio.NO_BUTTONS)
        b.add(LessonKind.GAME, LessonFrom.USER, "ko có nút duy chuyển")
        b.add(LessonKind.GAME, LessonFrom.WEB, "Gắn touchstart cho từng nút, gọi preventDefault để màn hình không cuộn", "mdn:mobile_touch", "MDN · Điều khiển cảm ứng cho game")
        b.add(LessonKind.DRAW, LessonFrom.USER, "Ảnh «mèo»: này đâu phải con mèo")
        b.add(LessonKind.CHAT, LessonFrom.WEB, "Hà Nội là thủ đô của Việt Nam, có 30 đơn vị hành chính cấp huyện", "web:ha noi", "Wikipedia · Hà Nội")
        b.add(LessonKind.CHAT, LessonFrom.RULE, "Trả lời ngắn gọn")

        val game = b.prompt(setOf(LessonKind.GAME), "làm game rắn săn mồi", 520)
        assertTrue(game, game.startsWith("Kinh nghiệm AI đã tự học"))
        assertTrue(game, game.contains("Người dùng dặn: «Game luôn có nút tạm dừng»"))
        assertTrue(game, game.contains("Người dùng từng phải nhắc: «ko có nút duy chuyển»"))
        assertTrue(game, game.contains("Tránh lỗi đã gặp khi chạy thử"))
        assertTrue(game, game.contains("touchstart"))                       // notes from the web fit games always
        assertFalse(game, game.contains("Hà Nội") || game.contains("con mèo") || game.contains("ngắn gọn"))
        // The rule comes first.
        assertTrue(game.indexOf("tạm dừng") < game.indexOf("Tránh lỗi"))
        // The lessons given count as used.
        assertEquals(1, b.all().first { it.text == "Game luôn có nút tạm dừng" }.used)

        // In the chat: the rules always, a note only when it is about the question.
        val about = b.prompt(setOf(LessonKind.CHAT), "Hà Nội có bao nhiêu quận huyện?", 600)
        assertTrue(about, about.contains("Hà Nội là thủ đô") && about.contains("Trả lời ngắn gọn"))
        val other = b.prompt(setOf(LessonKind.CHAT), "thời tiết hôm nay thế nào", 600)
        assertTrue(other, other.contains("Trả lời ngắn gọn") && !other.contains("Hà Nội"))
        assertEquals("", book().prompt(setOf(LessonKind.GAME), "làm game", 500))

        // Within the budget.
        val small = b.prompt(setOf(LessonKind.GAME), "làm game", 120)
        assertTrue(small, small.substringAfter('\n').length <= 120)
        assertTrue(small, small.contains("tạm dừng"))
    }

    @Test fun aFullBookKeepsTheUsersRules() {
        val b = book()
        b.add(LessonKind.GAME, LessonFrom.RULE, "Game luôn có nút tạm dừng")
        // Mistakes told apart by a word, not a number (numbers do not make another lesson).
        fun word(i: Int) = buildString { var n = i; do { append('a' + n % 26); n /= 26 } while (n > 0) }
        fun text(i: Int) = "Lỗi: biến ${word(i)}vx chưa khai báo"
        repeat(LessonBook.MAX + 20) { b.add(LessonKind.GAME, LessonFrom.CHECK, text(it)) }
        assertEquals(LessonBook.MAX, b.size())
        assertTrue(b.all().any { it.from == LessonFrom.RULE })
        // The newest mistakes stay, the oldest went.
        assertTrue(b.all().any { it.text == text(LessonBook.MAX + 19) })
        assertFalse(b.all().any { it.text == text(0) })
    }

    private fun study(text: String) = LearnIntent.detect(text) as? LearnAsk.Study

    @Test fun theChatTeachesAndAsksToStudy() {
        assertEquals(LearnAsk.Study(null), LearnIntent.detect("AI tự học"))
        assertEquals(LearnAsk.Study(null), LearnIntent.detect("AI tự học đi"))
        assertEquals(LearnAsk.Study("canvas"), LearnIntent.detect("tự học về canvas"))
        assertEquals(LearnAsk.Study("canvas"), LearnIntent.detect("tu hoc ve canvas"))
        assertEquals(LearnAsk.Study("Hà Nội"), LearnIntent.detect("Tự học về Hà Nội trên mạng nhé"))
        assertEquals(LearnAsk.Study("cách vẽ con mèo"), LearnIntent.detect("tự học cách vẽ con mèo"))
        assertEquals(LearnAsk.Study("lịch sử Huế"), LearnIntent.detect("tìm hiểu về lịch sử Huế trên mạng"))
        // Tín's own words: the AI picks what to study.
        assertEquals(LearnAsk.Study(null), LearnIntent.detect("H nân cấp ai tự huấn luyện và tìm hiểu trên internet để huấn luyện"))
        assertEquals(LearnAsk.Study(null), LearnIntent.detect("tôi muốn AI tự học"))
        // Not asking the AI.
        assertNull(study("con tôi đang tự học tiếng anh"))
        assertNull(LearnIntent.detect("tìm hiểu về lịch sử Huế"))           // no web named: the chat answers as before
        assertNull(LearnIntent.detect("vẽ con mèo cam"))
        assertNull(LearnIntent.detect("làm game rắn săn mồi"))
        // Questions about learning are answered.
        assertEquals(LearnAsk.Explain, LearnIntent.detect("AI có tự học được không?"))
        assertEquals(LearnAsk.Explain, LearnIntent.detect("ai tu huan luyen duoc khong"))
        assertEquals(LearnAsk.Show, LearnIntent.detect("bạn đã học được gì"))
        assertEquals(LearnAsk.Show, LearnIntent.detect("xem sổ kinh nghiệm"))
        // Rules.
        assertEquals(LearnAsk.Remember("Game luôn có nút tạm dừng", LessonKind.GAME), LearnIntent.detect("nhớ là game luôn có nút tạm dừng"))
        assertEquals(LearnAsk.Remember("Lần sau vẽ mèo thì có ria", LessonKind.DRAW), LearnIntent.detect("lần sau vẽ mèo thì có ria"))
        assertEquals(LearnAsk.Remember("Từ giờ trả lời ngắn gọn thôi", LessonKind.CHAT), LearnIntent.detect("từ giờ trả lời ngắn gọn thôi"))
        assertEquals(LearnAsk.Remember("Game phai co nut", LessonKind.GAME), LearnIntent.detect("nho la game phai co nut"))
        assertEquals(LearnAsk.Remember("Viết mã Python có kiểm thử", LessonKind.CODE), LearnIntent.detect("Ghi nhớ: viết mã Python có kiểm thử"))
        assertNull(LearnIntent.detect("lần sau mình sẽ thử lại"))           // the user speaking of themself
        assertNull(LearnIntent.detect("nhớ là tôi tên Tín"))                // a fact about the user: Bộ nhớ, not a lesson
        assertNull(LearnIntent.detect("lần sau bạn có nhớ không"))
    }

    @Test fun complaintsAreTold() {
        for (t in listOf("ko có nút duy chuyển", "game quá nhanh", "Này đâu phải con mèo", "Nó vẽ cái gì vậy", "vẫn lỗi", "rắn bị chết khi chạm tường",
            "khong hien diem", "thiếu nhạc", "loi roi")) assertTrue(t, LearnIntent.complaint(t))
        for (t in listOf("cho rắn chạy chậm hơn", "thêm lời chào", "thêm nhạc nền", "đổi màu rắn thành xanh", "làm game rắn săn mồi"))
            assertFalse(t, LearnIntent.complaint(t))
    }

    @Test fun theLessonOfAnErrorHasNoLineNumber() {
        assertEquals("Lỗi JavaScript: Uncaught TypeError: ctx.roundRect is not a function",
            GameStudio.lesson("dòng 37: Uncaught TypeError: ctx.roundRect is not a function"))
        assertEquals(GameStudio.NO_BUTTONS, GameStudio.lesson(GameStudio.NO_BUTTONS))
        // The prompts carry the lessons; without lessons they are as before.
        val lessons = "Kinh nghiệm AI đã tự học (…), làm theo:\n- Người dùng dặn: «Game luôn có nút tạm dừng»"
        assertTrue(GameStudio.createPrompt("rắn săn mồi", "", lessons).contains("nút tạm dừng"))
        assertEquals(GameStudio.createPrompt("rắn săn mồi"), GameStudio.createPrompt("rắn săn mồi", "", ""))
        assertTrue(GameStudio.editPrompt("thêm điểm", "<html></html>", "", lessons).contains("nút tạm dừng"))
        assertTrue(Sprites.svgPrompt("con mèo", "Kinh nghiệm…\n- Người dùng từng phải nhắc: «tai nhọn»").contains("tai nhọn"))
    }
}
