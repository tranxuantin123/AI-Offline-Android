package com.example.aioffline

import com.example.aioffline.ui.PixelTool
import com.example.aioffline.ui.SpriteDraft
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** A05.41 Xưởng đồ họa: pictures drawn by hand or by the AI, used by the games as SPRITES.<name>. */
class SpritesTest {
    private fun heart() = Sprites.starters.first { it.name == "tim" }

    @Test fun picturesSurviveSavingAndReading() {
        val s = Sprite("meo", 16, listOf(IntArray(256) { it % 16 }, Sprites.blank(16)), "con mèo")
        val back = Sprites.read(Sprites.write(s))
        assertEquals(s, back)
        assertEquals("con mèo", back!!.label())
        assertEquals("meo", Sprite("meo", 16, listOf(Sprites.blank(16))).name)
        assertNull(Sprites.read("not a sprite"))
        assertNull(Sprites.read(Sprites.write(s).replace("name meo", "name Mèo!")))
        assertNull(Sprites.read(Sprites.write(s).replace("size 16", "size 20")))
        assertEquals("#ef4444", Sprites.hex(Sprites.PALETTE[5]))
        assertEquals("#00000000", Sprites.hex(0))
        assertEquals(Sprites.PALETTE[5], Sprites.parseColor("#EF4444"))
        assertNull(Sprites.parseColor("red"))
    }

    @Test fun namesAreWhatAGameCanWrite() {
        assertEquals("meo_den", Sprites.nameFrom("Vẽ con mèo đen!"))
        assertEquals("meo_den_2", Sprites.nameFrom("con mèo đen", setOf("meo_den")))
        assertEquals("anh_123", Sprites.nameFrom("123"))
        assertEquals("anh", Sprites.nameFrom("ảnh"))
        assertTrue(Sprites.NAME.matches(Sprites.nameFrom("Tàu vũ trụ siêu tốc độ cực nhanh của tôi")))
    }

    @Test fun fillMirrorAndScale() {
        val n = 16
        val wall = Sprites.blank(n).also { f -> for (y in 0 until n) f[y * n + 8] = 1 }
        val filled = Sprites.fill(wall, n, 0, 0, 5)
        assertEquals(8 * n, filled.count { it == 5 })              // stops at the wall
        assertEquals(n, filled.count { it == 1 })
        assertSame(filled, Sprites.fill(filled, n, 0, 0, 5))       // same colour: nothing to do
        val dot = Sprites.blank(n).also { it[0] = 7 }
        assertEquals(7, Sprites.mirror(dot, n)[n - 1])
        assertArrayEquals(dot, Sprites.mirror(Sprites.mirror(dot, n), n))
        val big = Sprites.scale2(dot, n)
        assertEquals(4, big.count { it == 7 })
        assertEquals(7, big[2 * n + 1])
    }

    @Test fun theAisDrawingIsReadEvenWhenUntidy() {
        val rows = List(16) { y -> if (y in 4..11) "....1555555551.." else "................" }
        val tidy = Sprites.parseDrawing("Đây là hình:\n```\n${rows.joinToString("\n")}\n```\nXong.")!!
        assertEquals(256, tidy.size)
        assertEquals(1, tidy[4 * 16 + 4])
        assertEquals(5, tidy[4 * 16 + 5])
        assertEquals(0, tidy[0])
        // Spaces between characters, numbered rows, capitals.
        val spaced = Sprites.parseDrawing(rows.mapIndexed { i, r -> "${i + 1}| " + r.uppercase().toCharArray().joinToString(" ") }.joinToString("\n"))!!
        assertArrayEquals(tidy, spaced)
        // Half size: drawn twice as big.
        val small = Sprites.parseDrawing("```\n..1111..\n.155551.\n15522551\n15555551\n.155551.\n..1551..\n...11...\n........\n```")!!
        assertEquals(1, small[0 * 16 + 4]); assertEquals(1, small[1 * 16 + 5]); assertEquals(5, small[2 * 16 + 4])
        // Cut off after 10 rows: still a picture (the rest transparent).
        assertNotNull(Sprites.parseDrawing("```\n" + rows.take(10).joinToString("\n")))
        assertNull(Sprites.parseDrawing("Xin lỗi, mình không vẽ được."))
        assertNull(Sprites.parseDrawing("```\n" + List(16) { "................" }.joinToString("\n") + "\n```"))
        assertTrue(Sprites.drawPrompt("con mèo").contains("16 dòng"))
    }

    @Test fun gamesGetThePicturesTheyName() {
        val sprites = Sprites.starters
        val names = sprites.map { it.name }.toSet()
        val html = "<!DOCTYPE html><html><head><title>x</title></head><body><canvas></canvas><script>\n" +
            "ctx.drawImage(SPRITES.tau,0,0,48,48);var k='dong_xu';ctx.drawImage(SPRITES[k].frames[1],0,0);\n</script></body></html>"
        assertEquals(setOf("tau"), Sprites.referenced(html))
        assertEquals(listOf("dong_xu", "tau"), Sprites.used(html, sprites).map { it.name }.sorted())
        val run = Sprites.inject(html, sprites)
        assertEquals(html.lines().size, run.lines().size)                 // one line: error line numbers stay right
        assertTrue(run.startsWith("<!DOCTYPE html><html><head><script>/*axt-sprites*/"))
        assertTrue("\"tau\":" in run && "\"dong_xu\":" in run && "\"tim\":" !in run)
        assertEquals("<html><body>ok</body></html>", Sprites.inject("<html><body>ok</body></html>", sprites))
        assertEquals(listOf("rong"), Sprites.missing(html.replace("SPRITES.tau", "SPRITES.rong"), names))
        assertTrue(GameStudio.problems(html.replace("SPRITES.tau", "SPRITES.rong"), names).any { "SPRITES.rong" in it && "tau" in it })
        assertTrue(GameStudio.problems(html, names).none { "SPRITES" in it })
        assertTrue(GameStudio.problems(html.replace("SPRITES.tau", "SPRITES.rong")).none { "SPRITES" in it })  // no list: not checked
        val list = Sprites.promptList(sprites)
        assertTrue("SPRITES.tim = trái tim" in list && "drawImage" in list && "SPRITES.dong_xu = đồng xu vàng đang xoay (2 khung)" in list)
        assertTrue(GameStudio.createPrompt("làm game bắn thiên thạch", list).contains("SPRITES.tau"))
        assertFalse(GameStudio.createPrompt("làm game bắn thiên thạch").contains("SPRITES"))
        assertTrue(Sprites.promptNames(sprites).startsWith("Ảnh có sẵn"))
        assertEquals("", Sprites.promptList(emptyList()))
        assertTrue(Sprites.wantsArt("dùng ảnh cho đẹp hơn"))
        assertTrue(GameStudio.aboutGame("dùng hình ảnh trong xưởng đồ họa cho đẹp hơn", "ban-thien-thach"))
        assertFalse(GameStudio.aboutGame("anh ơi đọc giúp tài liệu này", "ban-thien-thach"))
        assertFalse(Sprites.wantsArt("cho rắn chạy chậm hơn"))
        assertTrue(GameStudio.editPrompt("dùng ảnh", html, Sprites.promptNames(sprites)).contains("SPRITES.tim"))
    }

    @Test fun theStarterPicturesAreWholeAndNamedForGames() {
        val starters = Sprites.starters
        assertEquals(12, starters.size)
        assertEquals(starters.size, starters.map { it.name }.toSet().size)
        starters.forEach { s ->
            assertTrue(s.name, Sprites.NAME.matches(s.name))
            assertTrue(s.name, s.note.isNotBlank())
            s.frames.forEach { f ->
                assertEquals(256, f.size)
                assertTrue(s.name, f.count { it != 0 } >= 40)
                assertTrue(s.name, f.all { it in Sprites.PALETTE.indices })
            }
        }
        assertEquals(5, heart().frames[0][5 * 16 + 5])   // red inside the heart
    }

    @Test fun theStoreSeedsOnceAndKeepsChanges() {
        val dir = Files.createTempDirectory("sprites").toFile()
        val store = SpriteStore(dir)
        store.seed()
        assertEquals(Sprites.starters.map { it.name }, store.list().map { it.name })   // in their own order
        store.delete("tim")
        store.seed()
        assertNull(store.load("tim"))                     // deleted stays deleted
        val mine = Sprite("meo", 32, listOf(Sprites.blank(32).also { it[0] = 3 }))
        store.save(mine)
        assertEquals(mine, store.load("meo"))
        assertEquals(12, store.list().size)
        assertEquals("meo", store.list().first().name)                                // newest first
        assertFalse(File(dir, "meo.sprite.tmp").exists())
        dir.deleteRecursively()
    }

    @Test fun theEditorPaintsUndoesAndKeepsFrames() {
        val d = SpriteDraft(Sprite("anh", 16, listOf(Sprites.blank(16))), isNew = true)
        d.color = 5
        d.touch(1, 1, newStroke = true); d.touch(2, 1, newStroke = false); d.touch(3, 1, newStroke = false)
        assertEquals(3, d.frames[0].count { it == 5 })
        d.undo()                                          // one stroke = one step
        assertEquals(0, d.frames[0].count { it != 0 })
        d.redo()
        assertEquals(3, d.frames[0].count { it == 5 })
        d.tool = PixelTool.FILL; d.color = 7
        d.touch(0, 0, newStroke = true)
        assertEquals(253, d.frames[0].count { it == 7 })
        d.tool = PixelTool.PICK
        d.touch(2, 1, newStroke = true)
        assertEquals(5, d.color); assertEquals(PixelTool.PEN, d.tool)
        d.tool = PixelTool.ERASER
        d.touch(2, 1, newStroke = true)
        assertEquals(0, d.frames[0][1 * 16 + 2])
        d.addFrame()
        assertEquals(2, d.frames.size); assertEquals(1, d.frame)
        assertArrayEquals(d.frames[0], d.frames[1])
        d.mirror()
        assertEquals(7, d.frames[1][15])
        d.deleteFrame()
        assertEquals(1, d.frames.size)
        d.name = "Mèo Cam"
        assertEquals("meo_cam", d.toSprite(emptySet()).name)
        d.name = "meo_cam"
        assertEquals("meo_cam", d.cleanName(setOf("meo_cam")))
    }

    /** Writes a page for the real-browser check of the SPRITES script (scripts/check: Chromium draws the pictures). */
    @Test fun writesThePageForTheBrowserCheck() {
        val page = "<!DOCTYPE html><html><head><title>t</title></head><body><canvas id=c width=64 height=64></canvas><script>\n" +
            "var r={};try{var t=SPRITES.tim;r.w=t.width;r.frames=SPRITES.dong_xu.frames.length;var x=t.getContext('2d').getImageData(5,5,1,1).data;" +
            "r.px=[x[0],x[1],x[2],x[3]];r.tr=t.getContext('2d').getImageData(0,0,1,1).data[3];var c=document.getElementById('c').getContext('2d');" +
            "c.imageSmoothingEnabled=false;c.drawImage(SPRITES.tau.frames[1],0,0,64,64);r.ok=true}catch(e){r.err=String(e)}document.title=JSON.stringify(r);\n" +
            "</script></body></html>"
        val out = File("build/sprite-check/index.html")
        out.parentFile.mkdirs()
        out.writeText(Sprites.inject(page, Sprites.starters))
        assertTrue(out.readText().contains("axt-sprites"))
    }

    // ---- A05.42: drawing from the chat ----

    @Test fun theChatShowsTheDrawingAsItComesAndKeepsItOutOfTheAisMemory() {
        val half = "```\n....1111....\n...177771...\n..17722771.."
        assertEquals("....1111....\n...177771...\n..17722771..", Sprites.liveRows(half))
        val live = Sprites.blockPicture(Sprites.liveRows(half))!!
        assertEquals(16, live.size)
        assertEquals("3/16", live.note)
        assertEquals(1, live.frames[0][4])
        // A saved picture in a ```sprite block is read back whole (name, palette, frames).
        val heart = heart()
        assertEquals(heart, Sprites.blockPicture(Sprites.write(heart)))
        assertNull(Sprites.blockPicture("không có ảnh"))
        val text = "Đã vẽ **tim**.\n\n```sprite\n${Sprites.write(heart)}```\nXong."
        assertEquals("Đã vẽ **tim**.\n\n[ảnh pixel]\nXong.", Sprites.stripBlocks(text))
        assertEquals("không đổi", Sprites.stripBlocks("không đổi"))
    }

    @Test fun newGamesAreToldWhichPicturesFit() {
        val all = Sprites.starters
        assertEquals("tao", Sprites.relevant("làm game rắn săn mồi", all).first().name)
        assertEquals("thien_thach", Sprites.relevant("làm game bắn thiên thạch", all).first().name)
        assertEquals("chim", Sprites.relevant("tạo game flappy bird", all).first().name)
        assertTrue(Sprites.relevant("làm game cờ caro", all).isEmpty())
        val prompt = Sprites.promptList(all, Sprites.relevant("làm game rắn săn mồi", all))
        assertTrue(prompt, prompt.contains("Nên dùng: SPRITES.tao cho"))
        assertTrue(prompt.indexOf("SPRITES.tao =") < prompt.indexOf("SPRITES.tim ="))
        assertFalse(Sprites.promptList(all).contains("Nên dùng"))
        assertEquals(10, Regex("SPRITES\\.\\w+ =").findAll(Sprites.promptList(all, limit = 10)).count())
    }

    @Test fun theStoreListsEachNameOnce() {
        val dir = Files.createTempDirectory("sprites").toFile()
        val store = SpriteStore(dir)
        store.save(heart())
        File(dir, "tim.sprite").copyTo(File(dir, "ban_sao.sprite"))
        assertEquals(listOf("tim"), store.list().map { it.name })
        dir.deleteRecursively()
    }
}
