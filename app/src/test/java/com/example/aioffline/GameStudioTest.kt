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
        assertTrue(GameStudio.controlProblems("\"w=392;h=700;b=11,11,11,11\"", snake).isEmpty())
        assertTrue(GameStudio.controlProblems("w=392;h=700;b=00,00,00,01", snake).single().contains("không hiện trên màn hình"))
        assertTrue(GameStudio.controlProblems("w=392;h=700;b=10,10,10,10", snake).single().contains("không có tác dụng"))
        assertEquals(listOf(GameStudio.NO_BUTTONS), GameStudio.controlProblems("w=392;h=700;b=", snake))
        // Not measured (page not laid out) or a tap-only game: nothing to say.
        assertTrue(GameStudio.controlProblems("w=0;h=0;b=", snake).isEmpty())
        assertTrue(GameStudio.controlProblems("", snake).isEmpty())
        assertTrue(GameStudio.controlProblems("w=392;h=700;b=", game).isEmpty())
        val page = com.example.aioffline.ui.GameSandbox.recorded("<!DOCTYPE html><html><head><title>x</title></head><body></body></html>")
        assertTrue(page.startsWith("<!DOCTYPE html><html><head><script>") && "window.__axt" in page)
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
