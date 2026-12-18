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
        assertTrue("SPRITES.tim = trái tim" in list && "drawImage" in list && "SPRITES.dong_xu = đồng xu vàng đang xoay (100×100, 2 khung)" in list)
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
        // A05.43: 100×100, the same names as before (games keep working), 17 frames in all.
        assertEquals(Sprites.legacyStarters.map { it.name }, starters.map { it.name })
        assertEquals(mapOf("dong_xu" to 2, "bom" to 2, "tau" to 2, "chim" to 2, "nhan_vat" to 2),
            starters.filter { it.frames.size > 1 }.associate { it.name to it.frames.size })
        starters.forEach { s ->
            assertTrue(s.name, Sprites.NAME.matches(s.name))
            assertTrue(s.name, s.note.isNotBlank())
            assertEquals(s.name, 100, s.size)
            assertEquals(s.name, Sprites.PALETTE, s.palette)
            s.frames.forEach { f ->
                assertEquals(10_000, f.size)
                assertTrue(s.name, f.count { it != 0 } >= 1_500)                // big, not a speck
                if (s.name != "gach") assertTrue(s.name, f.count { it == 1 } >= 200)   // a dark outline (a wall tile has none)
                assertTrue(s.name, f.all { it in Sprites.PALETTE.indices })
            }
            if (s.frames.size > 1) assertFalse(s.name, s.frames[0].contentEquals(s.frames[1]))
        }
        val heart = heart().frames[0]
        assertEquals(5, heart[50 * 100 + 40])                                  // red inside the heart
        assertEquals(0, heart[2 * 100 + 50])                                   // see-through around it
        assertEquals(2, heart[24 * 100 + 24])                                  // the white shine
        assertEquals(0, Sprites.starters.first { it.name == "gach" }.frames[0].count { it == 0 })   // a wall tile fills its square
    }

    /** A05.43: the 16×16 starters nobody changed become the 100×100 ones; changed and deleted ones stay as they are. */
    @Test fun oldStartersBecomeTheNewOnesUnlessChanged() {
        val dir = Files.createTempDirectory("sprites").toFile()
        val store = SpriteStore(dir)
        val old = Sprites.legacyStarters
        // As A05.41 left it: its 16-colour palette, the marker written.
        old.forEach { s -> File(dir, "${s.name}.sprite").writeText(Sprites.write(Sprite(s.name, 16, s.frames, s.note, Sprites.PALETTE.take(16)))) }
        File(dir, ".seeded").writeText("1")
        val star = old.first { it.name == "sao" }
        store.save(Sprite("sao", 16, listOf(star.frames[0].copyOf().also { it[0] = 3 }), star.note))   // changed by hand
        store.delete("tao")                                                                             // deleted
        File(dir, "tim.sprite").setLastModified(1_600_000_000_000L)
        store.seed()
        assertEquals(100, store.load("tim")!!.size)
        assertEquals(Sprites.starters.first { it.name == "tim" }, store.load("tim"))
        assertEquals(1_600_000_000_000L, File(dir, "tim.sprite").lastModified())                       // keeps its place in the list
        assertEquals(16, store.load("sao")!!.size)
        assertNull(store.load("tao"))
        assertEquals("2", File(dir, ".seeded").readText())
        store.save(Sprite("tim", 16, listOf(Sprites.blank(16).also { it[5] = 5 })))
        store.seed()                                                                                    // once only
        assertEquals(16, store.load("tim")!!.size)
        dir.deleteRecursively()
    }

    /** A05.43: pictures saved with the 16 colours of A05.41 get the 32 (same first 16, so they look the same). */
    @Test fun oldPicturesGetTheNewColours() {
        val s = Sprite("meo", 16, listOf(IntArray(256) { it % 16 }))
        val text = Sprites.write(Sprite(s.name, 16, s.frames, "", Sprites.PALETTE.take(16)))
        assertEquals(Sprites.PALETTE, Sprites.read(text)!!.palette)
        assertEquals(s, Sprites.read(text))
        val own = listOf(0, 0xFF123456.toInt(), 0xFF654321.toInt())
        assertEquals(own, Sprites.read(Sprites.write(Sprite("rieng", 16, listOf(Sprites.blank(16)), "", own)))!!.palette)
        val big = Sprite("lon", 100, listOf(IntArray(10_000) { it % 32 }))
        assertEquals(big, Sprites.read(Sprites.write(big)))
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

    /** A05.43: a bigger picture: a quick finger paints the whole line, the pen can be wider, two fingers zoom without painting. */
    @Test fun theBigEditorPaintsLinesBrushesAndZooms() {
        assertEquals(listOf(0 to 0, 1 to 0, 2 to 1, 3 to 1), Sprites.line(0, 0, 3, 1))
        assertEquals(listOf(5 to 5), Sprites.line(5, 5, 5, 5))
        assertEquals(11, Sprites.line(10, 20, 0, 20).size)
        val d = SpriteDraft(Sprite("anh", 100, listOf(Sprites.blank(100))), isNew = true)
        d.color = 5
        d.touch(10, 10, newStroke = true); d.touch(20, 10, newStroke = false)
        assertEquals(11, d.frames[0].count { it == 5 })                       // no gap between the two touches
        d.brush = 3
        d.touch(50, 50, newStroke = true)
        assertEquals(11 + 9, d.frames[0].count { it == 5 })                   // 3×3
        d.brush = 6
        d.touch(98, 98, newStroke = true)                                   // at the edge: what is outside is left out
        assertEquals(11 + 9 + 16, d.frames[0].count { it == 5 })
        d.undo(); d.undo()
        assertEquals(11, d.frames[0].count { it == 5 })
        // Two fingers: what the first one painted in this gesture is taken back, and no undo step is left.
        d.brush = 1
        d.touch(30, 30, newStroke = true); d.touch(31, 30, newStroke = false)
        d.cancelStroke()
        assertEquals(11, d.frames[0].count { it == 5 })
        d.undo()
        assertEquals(0, d.frames[0].count { it == 5 })
        d.redo()
        assertEquals(11, d.frames[0].count { it == 5 })
        // Kéo moves the board, never paints; zoom stays 1–16× and keeps the picture on the board.
        d.tool = PixelTool.MOVE
        d.touch(60, 60, newStroke = true)
        assertEquals(11, d.frames[0].count { it == 5 })
        d.transform(2f, androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Offset(500f, 500f), 1000f)
        assertEquals(2f, d.zoom); assertEquals(-500f, d.pan.x)
        d.transform(100f, androidx.compose.ui.geometry.Offset(50_000f, 0f), androidx.compose.ui.geometry.Offset(500f, 500f), 1000f)
        assertEquals(16f, d.zoom); assertEquals(0f, d.pan.x); assertEquals(-7_500f, d.pan.y)
        d.transform(0.001f, androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Offset.Zero, 1000f)
        assertEquals(1f, d.zoom); assertEquals(androidx.compose.ui.geometry.Offset.Zero, d.pan)
        // Undo keeps the arrays it had (frames are never changed in place).
        val before = d.frames[0]
        d.tool = PixelTool.PEN; d.touch(0, 0, newStroke = true)
        assertNotSame(before, d.frames[0]); assertEquals(0, before[0])
        d.undo()
        assertSame(before, d.frames[0])
    }

    // ---- A05.43: the AI draws 100×100 as SVG ----

    @Test fun aiRepliesBecomePictures() {
        val cat = "Đây là con mèo:\n```svg\n<svg viewBox=\"0 0 100 100\" xmlns=\"http://www.w3.org/2000/svg\">" +
            "<polygon points=\"22,40 30,10 46,30\" fill=\"#f97316\" stroke=\"#0b1220\" stroke-width=\"3\"/>" +
            "<circle cx=\"50\" cy=\"55\" r=\"34\" fill=\"#f97316\" stroke=\"#0b1220\" stroke-width=\"4\"/>" +
            "<circle cx=\"38\" cy=\"50\" r=\"5\" fill=\"#0b1220\"/></svg>\n```"
        val s = Sprites.fromReply(cat, "meo_cam", "con mèo cam")!!
        assertEquals(100, s.size); assertEquals("meo_cam", s.name); assertEquals("con mèo cam", s.note)
        assertEquals(6, s.frames[0][55 * 100 + 50])                          // orange
        assertEquals(1, s.frames[0][50 * 100 + 38])                          // the eye
        assertEquals(0, s.frames[0][0])
        assertEquals(3, Sprites.shapeCount(cat))
        // A model that answered with the old grid still gives a picture (16×16); nothing drawn gives none.
        val grid = "```\n" + List(16) { y -> if (y in 4..11) "....1555555551.." else "................" }.joinToString("\n") + "\n```"
        assertEquals(16, Sprites.fromReply(grid, "tao", "")!!.size)
        assertNull(Sprites.fromReply("Xin lỗi, tôi không vẽ được.", "x", ""))
        assertNull(Sprites.fromReply("<svg viewBox=\"0 0 100 100\"></svg>", "x", ""))
        // What the AI wrote is shown when no picture came out (not "Mô hình chưa sẵn sàng.").
        assertEquals(" AI viết: «Xin lỗi, tôi không vẽ được.»", Sprites.replyHint("Xin lỗi,\n tôi không vẽ được."))
        assertEquals("", Sprites.replyHint(null)); assertEquals("", Sprites.replyHint("  "))
        assertTrue(Sprites.replyHint("a".repeat(300)).endsWith("…»"))
        val prompt = Sprites.svgPrompt("con mèo cam")
        assertTrue(prompt.contains("con mèo cam") && prompt.contains("100x100") && prompt.contains("```svg"))
        // A05.44 (Tín: "này đâu phải con mèo"): Qwen copied the example's red circle. No picture to copy any more; the AI names
        // the parts (ears, eyes, tail…) and draws each one under its name.
        listOf("<circle", "<ellipse", "<rect", "<path", "<polygon", "<line").forEach { assertFalse(it, prompt.contains(it)) }
        assertTrue(prompt.contains("bộ phận") && prompt.contains("<!-- tai trái -->") && prompt.contains("y từ trên xuống dưới"))
        assertTrue(Sprites.svgTokens() in 600..2048)
        // Every colour the prompt names is a palette colour (the picture keeps it exactly).
        Regex("#[0-9a-f]{6}").findAll(prompt).forEach { m -> assertTrue(m.value, Sprites.parseColor(m.value) in Sprites.PALETTE) }
    }

    /** Writes the starters as a picture (build/sprite-check/starters.png) to look at next to the browser's drawing of the same SVG. */
    @Test fun writesTheStartersSheet() {
        val frames = Sprites.starters.flatMap { s -> s.frames.map { s to it } }
        val k = 3; val cell = 100 * k + 12; val cols = 6
        val w = cols * cell; val h = ((frames.size + cols - 1) / cols) * cell
        val img = IntArray(w * h) { i -> if (((i % w) / 24 + (i / w) / 24) % 2 == 0) 0xFF4B5563.toInt() else 0xFF374151.toInt() }
        frames.forEachIndexed { i, (s, f) ->
            val ox = (i % cols) * cell + 6; val oy = (i / cols) * cell + 6
            for (p in f.indices) if (f[p] != 0) for (dy in 0 until k) for (dx in 0 until k) img[(oy + (p / 100) * k + dy) * w + ox + (p % 100) * k + dx] = s.palette[f[p]]
        }
        val out = File("build/sprite-check/starters.png")
        out.parentFile.mkdirs()
        out.writeBytes(png(w, h, img))
        assertTrue(out.length() > 1000)
    }

    /** A plain PNG (the JDK's image classes are not on the Android test classpath). */
    private fun png(w: Int, h: Int, argb: IntArray): ByteArray {
        val raw = java.io.ByteArrayOutputStream()
        for (y in 0 until h) {
            raw.write(0)
            for (x in 0 until w) { val c = argb[y * w + x]; raw.write(c shr 16 and 0xFF); raw.write(c shr 8 and 0xFF); raw.write(c and 0xFF); raw.write(c ushr 24) }
        }
        val packed = java.io.ByteArrayOutputStream().also { b -> java.util.zip.DeflaterOutputStream(b).use { it.write(raw.toByteArray()) } }.toByteArray()
        val out = java.io.ByteArrayOutputStream()
        val d = java.io.DataOutputStream(out)
        d.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        fun chunk(type: String, data: ByteArray) {
            val body = type.toByteArray(Charsets.US_ASCII) + data
            d.writeInt(data.size); d.write(body)
            d.writeInt(java.util.zip.CRC32().also { it.update(body) }.value.toInt())
        }
        chunk("IHDR", java.nio.ByteBuffer.allocate(13).putInt(w).putInt(h).put(8).put(6).put(0).put(0).put(0).array())
        chunk("IDAT", packed)
        chunk("IEND", ByteArray(0))
        return out.toByteArray()
    }

    /** Writes a page for the real-browser check of the SPRITES script (scripts/check: Chromium draws the pictures). */
    @Test fun writesThePageForTheBrowserCheck() {
        val page = "<!DOCTYPE html><html><head><title>t</title></head><body><canvas id=c width=64 height=64></canvas><script>\n" +
            "var r={};try{var t=SPRITES.tim;r.w=t.width;r.frames=SPRITES.dong_xu.frames.length;var x=t.getContext('2d').getImageData(40,50,1,1).data;" +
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
