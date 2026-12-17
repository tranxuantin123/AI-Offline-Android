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
