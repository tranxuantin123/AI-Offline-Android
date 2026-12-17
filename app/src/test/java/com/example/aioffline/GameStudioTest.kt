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
