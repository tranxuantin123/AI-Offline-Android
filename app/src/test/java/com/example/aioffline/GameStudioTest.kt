package com.example.aioffline

import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

class GameStudioTest {
    private val game = "<!DOCTYPE html><html><body><canvas id=c></canvas><script>\nlet s=0;\n</script></body></html>"

    @Test fun recognisesGameRequestsForTheInAppStudio() {
        assertTrue(GameStudio.isWebGame("làm một game"))
        assertTrue(GameStudio.isWebGame("tạo trò chơi rắn săn mồi"))
        assertFalse(GameStudio.isWebGame("làm game bằng python"))
        assertFalse(GameStudio.isWebGame("tạo app ghi chú"))
        assertEquals("ran-san-moi", GameStudio.slug("làm game rắn săn mồi", emptySet()))
        assertEquals("game", GameStudio.slug("làm một game", emptySet()))
        assertEquals("game-2", GameStudio.slug("làm một game", setOf("game")))
    }

    /** A05.50, phone 23:25: a request to study GitHub and then write a game is the studio's whole job. */
    @Test fun aGitHubStudyThatAsksForAGameGoesToTheStudio() {
        val tin = "Tự tìm và phân tích ít nhất 2 kho mã nguồn mở trên GitHub liên quan đến game nhập vai 2D. So sánh kỹ thuật, " +
            "chọn phương án phù hợp rồi tự viết game, chạy thử, phát hiện lỗi và sửa lỗi. Lưu lại kinh nghiệm để sử dụng cho dự án sau. " +
            "Báo cáo kết quả và nguồn tham khảo."
        val rpg = GameStudio.describe(CodeTopic.RPG)!!
        assertEquals("game nhập vai 2D" to rpg, GameStudio.researchedGame(tin))
        // Before A05.50 the GitHub search took it (CodeTopic.asks comes first), although it asks for a game too.
        assertTrue(CodeTopic.asks(tin) && GameStudio.wantsNewGame(tin))
        // Pasted over several lines.
        assertEquals("game nhập vai 2D" to rpg, GameStudio.researchedGame(tin.replace(". ", ".\n")))
        // GPT's suggestion (ảnh 23:41).
        assertEquals("game nhập vai 2D" to rpg, GameStudio.researchedGame("Làm game nhập vai 2D, áp dụng những kỹ thuật vừa nghiên cứu trên GitHub"))
        assertEquals("game rắn săn mồi" to GameStudio.IDEAS[0].second, GameStudio.researchedGame("Tìm github rồi làm game rắn săn mồi cho tôi"))
        // More than the kind's name: the user's own words are what to build.
        assertEquals("game rắn săn mồi có 3 mạng" to null,
            GameStudio.researchedGame("Tìm GitHub game rắn săn mồi, rồi viết game rắn săn mồi có 3 mạng"))
        assertEquals("game đua xe" to null, GameStudio.researchedGame("Tham khảo mã nguồn mở rồi viết game đua xe"))
        // No game named: the studio picks a kind not made yet.
        assertEquals("game" to null, GameStudio.researchedGame("Tìm trên GitHub rồi tạo game"))
        assertEquals("ran-san-moi", GameStudio.plan("game", emptySet()).first)
        assertEquals("nhap-vai-2d", GameStudio.plan("game nhập vai 2D", emptySet()).first)
        // A search only, also for a game (GPT's A05.48 feature), stays a search.
        for (search in listOf("Tìm kho GitHub game rắn săn mồi", "Tìm kho GitHub để làm game rắn săn mồi",
                "Tự tìm và phân tích kho GitHub game rắn săn mồi", "Phân tích mã nguồn mở để học cách làm game")) {
            assertNull(search, GameStudio.researchedGame(search))
        }
        // Not a web game, a question, or no GitHub at all: not this route.
        assertNull(GameStudio.researchedGame("Tìm GitHub rồi viết game pygame"))
        assertNull(GameStudio.researchedGame("Tìm GitHub rồi viết game rắn bằng Python"))
        assertNull(GameStudio.researchedGame("Hướng dẫn làm game rắn trên GitHub như thế nào"))
        assertNull(GameStudio.researchedGame("Làm game nhập vai 2D"))
        // The description a small model gets fits the prompt.
        assertTrue(GameStudio.createPrompt(rpg).contains(rpg))
    }

    @Test fun theReportNamesSourcesTechniquesTheCheckAndLessons() {
        val frame = CodeFinding("Đồng bộ khung hình", Regex("""\brequestAnimationFrame\s*\("""), "Cập nhật theo thời gian.")
        val touch = CodeFinding("Điều khiển cảm ứng", Regex("""\b(pointerdown|touchstart)\b"""), "Xử lý cả khi nhả.")
        val report = CodeReport(CodeTopic.RPG, listOf(
            CodeSample("b/two", "Unlicense", 1, listOf(CodeEvidence(frame, "https://github.com/b/two/blob/x/a.js#L7", 7))),
            CodeSample("a/one", "MIT", 2, listOf(CodeEvidence(frame, "https://github.com/a/one/blob/x/g.js#L3", 3),
                CodeEvidence(touch, "https://github.com/a/one/blob/x/g.js#L9", 9)))))
        // The comment on line 3 does not count; the call on line 4 does.
        val code = "<!DOCTYPE html>\n<script>\n// requestAnimationFrame(loop) later\nfunction loop(){ requestAnimationFrame(loop); }\n</script>"
        val text = GameStudio.researchReport(GameStudio.Outcome("nhap-vai-2d", 5, emptyList(), 1, 2), report, code, 2)
        assertTrue(text, text.startsWith("**Báo cáo** · game **nhap-vai-2d**"))
        assertTrue(text, "Nguồn tham khảo: [a/one](https://github.com/a/one) (MIT), [b/two](https://github.com/b/two) (Unlicense)." in text)
        assertTrue(text, "So sánh: a/one có nhiều kỹ thuật nhận diện được hơn (2 so với 1), chọn làm mẫu chính." in text)
        assertTrue(text, "Kỹ thuật đã áp dụng: Đồng bộ khung hình (dòng 4)." in text)
        assertTrue(text, "Chưa có trong mã game: Điều khiển cảm ứng." in text)
        assertTrue(text, "Chạy thử trong app: không thấy lỗi, AI tự sửa 1 lần." in text)
        assertTrue(text, "đã ghi 4 bài học vào Sổ kinh nghiệm" in text)
        assertEquals(listOf(frame to 4, touch to null), report.applied(code))
        // GitHub not read: why, and the game is still reported.
        val none = GameStudio.researchReport(GameStudio.Outcome("g", 9, listOf("dòng 3: x is not defined"), 2, 0), null, code, 0,
            "Chưa có mạng để tra GitHub.")
        assertTrue(none, "chưa đọc được kho GitHub nào (Chưa có mạng để tra GitHub.)" in none)
        assertTrue(none, "còn lỗi: dòng 3: x is not defined, AI tự sửa 2 lần." in none)
        assertTrue(none, "không có bài học mới" in none)
        // Read, but nothing found (GitHub's limit): its warning.
        val limited = GameStudio.researchReport(GameStudio.Outcome("g", 9, emptyList(), 0, 0),
            CodeReport(CodeTopic.RPG, emptyList(), "GitHub đang giới hạn lượt tra cứu, hãy thử lại sau."), code, 0)
        assertTrue(limited, "chưa đọc được kho GitHub nào (GitHub đang giới hạn lượt tra cứu, hãy thử lại sau.)" in limited)
        assertTrue(limited, "Chạy thử trong app: không thấy lỗi." in limited)
    }

    @Test fun extractsTheFileFromFencedOrBareOrCutReplies() {
        assertEquals(game, GameStudio.extract("Đây là game:\n```html\n$game\n```\nChúc vui!"))
        assertEquals(game, GameStudio.extract("Mã:\n$game\nHết."))
        val cut = GameStudio.extract("```html\n<html><canvas></canvas><script>let x=")!!
        assertTrue(GameStudio.problems(cut).any { "cắt" in it })
        assertNull(GameStudio.extract("Mình không viết được game này."))
    }

    @Test fun findsProblemsBeforeRunning() {
        assertTrue(GameStudio.problems(game).isEmpty())
        assertTrue(GameStudio.problems(game.replace("<script>", "<script src=\"https://cdn.example/p5.js\"></script><script>")).any { "mạng" in it })
        assertTrue(GameStudio.problems("<html><canvas></canvas></html>").any { "JavaScript" in it })
        assertTrue(GameStudio.problems(game + "x".repeat(GameStudio.MAX_HTML)).any { "quá dài" in it })
    }

    // A05.38, phone 23:57: the snake game had arrow keys only ("thiếu nút di chuyển"); the AI must write the buttons itself.
    @Test fun arrowKeysWithoutButtonsAreAProblemOnThePhone() {
        val keysOnly = game.replace("let s=0;", "document.onkeydown=e=>{if(e.key==='ArrowUp')d=0};")
        assertTrue(GameStudio.NO_BUTTONS in GameStudio.problems(keysOnly))
        assertTrue(GameStudio.problems(keysOnly.replace("<canvas", "<button id=u>▲</button><canvas")).isEmpty())
        assertTrue(GameStudio.NO_BUTTONS in GameStudio.problems(game.replace("let s=0;", "switch(e.keyCode){case 37:d=3}")))
        val prompt = GameStudio.createPrompt("làm game rắn săn mồi")
        assertTrue("<button>" in prompt && "touchstart" in prompt)
    }

    // A05.39, phone 00:22: the rewrite had buttons nobody could see; the sandbox measures them and tells the AI.
    @Test fun buttonsMustShowOnScreenAndReactToTaps() {
        val snake = game.replace("let s=0;", "document.onkeydown=e=>{if(e.key==='ArrowUp')d=0};")
        assertTrue(GameStudio.pageProblems("\"w=392;h=700;b=11,11,11,11\"", snake).isEmpty())
        assertTrue(GameStudio.pageProblems("w=392;h=700;b=00,00,00,01", snake).single().contains("không hiện trên màn hình"))
        assertTrue(GameStudio.pageProblems("w=392;h=700;b=10,10,10,10", snake).single().contains("không có tác dụng"))
        assertEquals(listOf(GameStudio.NO_BUTTONS), GameStudio.pageProblems("w=392;h=700;b=", snake))
        // Not measured (page not laid out) or a tap-only game: nothing to say.
        assertTrue(GameStudio.pageProblems("w=0;h=0;b=", snake).isEmpty())
        assertTrue(GameStudio.pageProblems("", snake).isEmpty())
        assertTrue(GameStudio.pageProblems("w=392;h=700;b=", game).isEmpty())
        val page = com.example.aioffline.ui.GameSandbox.recorded("<!DOCTYPE html><html><head><title>x</title></head><body></body></html>")
        assertTrue(page.startsWith("<!DOCTYPE html><html><head><script>") && "window.__axt" in page)
    }

    // A05.40 (Tín: "game làm ra còn quá xấu"): the look is measured too and sent back to the AI.
    @Test fun plainLookingPagesAreReported() {
        val snake = game.replace("let s=0;", "document.onkeydown=e=>{if(e.key==='ArrowUp')d=0};")
        val ugly = GameStudio.pageProblems("w=392;h=700;b=11,11;bg=0;cw=51;d=2", snake)
        assertEquals(3, ugly.size)
        assertTrue(ugly.all { it.startsWith("Giao diện") })
        assertTrue(GameStudio.pageProblems("w=392;h=700;b=11,11,11,11;bg=1;cw=92;d=0", snake).isEmpty())
        // A tap-only game is judged on its look alone.
        assertEquals(1, GameStudio.pageProblems("w=392;h=700;b=;bg=0;cw=92;d=0", game).size)
        assertTrue("gradient" in GameStudio.createPrompt("làm game bắn gà"))
    }

    // A05.40 (Tín: "khi chạy thêm một dự án khác thì vẫn giống rắn săn mồi").
    @Test fun anotherGameIsNotTheSnakeAgain() {
        assertTrue(GameStudio.unnamed("làm game khác"))
        assertTrue(GameStudio.unnamed("tạo một trò chơi mới"))
        assertFalse(GameStudio.unnamed("làm game bắn gà"))
        assertEquals("ran-san-moi", GameStudio.plan("làm một game", emptySet()).first)
        val (slug, what) = GameStudio.plan("làm game khác", setOf("ran-san-moi"))
        assertEquals("ban-gach", slug)
        assertTrue(what.startsWith("bắn gạch"))
        assertEquals("hung-trai-cay", GameStudio.plan("game mới đi", setOf("ran-san-moi", "ban-gach-2", "ban-gach")).first)
        assertEquals("ban-ga" to "làm game bắn gà", GameStudio.plan("làm game bắn gà", setOf("ran-san-moi")))
        // While ran-san-moi is being edited: naming another game makes it; a change keeps editing.
        assertTrue(GameStudio.wantsNewGame("làm game bắn gà", editing = true, current = "ran-san-moi"))
        assertTrue(GameStudio.wantsNewGame("tạo trò chơi cờ caro", editing = true, current = "ran-san-moi"))
        assertTrue(GameStudio.wantsNewGame("làm game khác", editing = true, current = "ran-san-moi"))
        assertFalse(GameStudio.wantsNewGame("làm game chạy nhanh hơn", editing = true, current = "ran-san-moi"))
        assertFalse(GameStudio.wantsNewGame("làm game có nút di chuyển", editing = true, current = "ran-san-moi"))
        assertFalse(GameStudio.wantsNewGame("làm game rắn săn mồi", editing = true, current = "ran-san-moi"))
        assertTrue(ChatIntent.wantsAnother("tạo dự án khác"))
        assertEquals("tạo dự án khác", ChatIntent.newProjectRequest("tạo dự án khác", listOf("làm game rắn săn mồi")))
    }

    // A05.40 (Tín: "khi yêu cầu sửa thì AI viết lại toàn bộ có vẻ tốn thời gian").
    @Test fun changesComeBackAsLineEdits() {
        val base = (1..6).joinToString("\n") { "dòng $it" }
        assertEquals("1| dòng 1\n2| dòng 2", GameStudio.numbered("dòng 1\ndòng 2"))
        val reply = "Sửa như sau:\nEDIT 2-3\n```html\nmới 2\n```\nEDIT 5\n```js\n5| dòng 5\nthêm sau 5\n```"
        val edits = GameStudio.lineEdits(reply)
        assertEquals(listOf(GameStudio.LineEdit(2, 3, listOf("mới 2")), GameStudio.LineEdit(5, 5, listOf("dòng 5", "thêm sau 5"))), edits)
        assertEquals("dòng 1\nmới 2\ndòng 4\ndòng 5\nthêm sau 5\ndòng 6", GameStudio.applyEdits(base, edits))
        val revised = GameStudio.revise(reply, base)!!
        assertEquals(2, revised.edits)
        // Out of the file or overlapping: not applied; a snippet is never taken for the whole game.
        assertNull(GameStudio.applyEdits(base, listOf(GameStudio.LineEdit(6, 9, emptyList()))))
        assertNull(GameStudio.applyEdits(base, listOf(GameStudio.LineEdit(2, 4, emptyList()), GameStudio.LineEdit(3, 3, emptyList()))))
        assertNull(GameStudio.revise("```html\n<script>x()</script>\n```", base))
        assertEquals(0, GameStudio.revise("```html\n$game\n```", base)!!.edits)
        val prompt = GameStudio.editPrompt("cho rắn chậm hơn", game)
        assertTrue("EDIT" in prompt && "1| <!DOCTYPE html>" in prompt && "TOÀN BỘ" !in prompt)
        assertTrue(GameStudio.editTokens(prompt) <= 1200)
        assertTrue("EDIT" in GameStudio.fixPrompt("game", game, listOf("dòng 2: lỗi")))
    }

    @Test fun messagesForABusyAiWaitInLineOnePerChat() {
        val (one, joined1) = ChatQueue.add(emptyList(), "a", "câu 1", null)
        assertFalse(joined1)
        val (two, _) = ChatQueue.add(one, "b", "câu 2", null)
        val (three, joined3) = ChatQueue.add(two, "a", "câu 3", null)
        assertTrue(joined3)
        assertEquals(listOf("a", "b"), three.map { it.chatId })
        assertEquals("câu 1\ncâu 3", three[0].question)
    }

    @Test fun remarksAboutTheGameJustMadeChangeIt() {
        for (t in listOf("ko có nút duy chuyển", "game rắn săn mồi ko có nút di chuyển", "rắn săn mồi chạy chậm lại", "cho rắn đi chậm hơn khi bấm"))
            assertTrue(t, GameStudio.aboutGame(t, "ran-san-moi"))
        for (t in listOf("hôm nay thời tiết thế nào", "game là gì?", "viết hàm sắp xếp mảng", "kể chuyện cười"))
            assertFalse(t, GameStudio.aboutGame(t, "ran-san-moi"))
    }

    @Test fun askingForTheCodeShowsTheGameFile() {
        for (t in listOf("gũi lại code mowia", "gửi lại code mới", "xem code", "cho tôi xem mã nguồn game", "hiện mã game vừa sửa", "Gửi code đi"))
            assertTrue(t, GameStudio.wantsCode(t))
        for (t in listOf("sửa code cho rắn chạy chậm", "code game rắn săn mồi", "xem code python của dự án AI", "gửi code lên git", "thêm nút di chuyển"))
            assertFalse(t, GameStudio.wantsCode(t))
    }

    @Test fun promptsFitTheOnDeviceContext() {
        val create = GameStudio.createPrompt("làm một game")
        assertTrue("```html" in create && "Chơi lại" in create)
        assertEquals(2048, GameStudio.tokensFor(create))
        val big = GameStudio.improvePrompt("chậm hơn", "x".repeat(6000))
        assertTrue(GameStudio.tokensFor(big) in 600..1800)
        assertTrue(GameStudio.fixPrompt("game", game, listOf("dòng 3: Uncaught ReferenceError: x is not defined")).contains("ReferenceError"))
    }

    @Test fun storeKeepsThePreviousVersionAndRejectsBadNames() {
        val root = Files.createTempDirectory("games").toFile()
        val store = GameStore(root)
        store.save("ran", "v1")
        store.save("ran", "v2")
        assertEquals("v2", store.load("ran"))
        assertEquals("v1", root.resolve("ran/index.prev.html").readText())
        assertEquals(setOf("ran"), store.list())
        assertNull(store.load("../x"))
        assertThrows(IllegalArgumentException::class.java) { store.save("../x", "bad") }
        root.deleteRecursively()
    }
}
