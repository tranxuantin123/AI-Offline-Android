package com.example.aioffline

import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** A05.45 "Thư viện mẫu vẽ" (Tín: "vẽ con chó" came out as a red blob: "Nó vẽ cái gì vậy"). */
class MauVeTest {
    private val palette = Sprites.PALETTE.drop(1).map { Sprites.hex(it).lowercase() }.toSet()

    @Test fun everyTemplateIsAFullPictureInThePalette() {
        assertTrue(MauVe.all.size >= 60)
        assertEquals(MauVe.all.size, MauVe.all.map { it.key }.toSet().size)
        for (m in MauVe.all) for (i in m.looks.indices) {
            val pick = MauVe.Pick(m, null, null, "")
            val svgs = MauVe.svgs(pick, i)
            for (s in svgs) {
                assertFalse("${m.key} $i: a role left", Regex("\\{[A-Z]\\}").containsMatchIn(s))
                // Only palette colours: the picture keeps exactly the colours it was drawn with.
                Regex("#[0-9a-fA-F]{6}\\b").findAll(s).forEach { c -> assertTrue("${m.key} $i: ${c.value}", c.value.lowercase() in palette) }
                val f = SvgArt.frame(s, minPixels = 1)!!
                val drawn = f.count { it != 0 }
                assertTrue("${m.key} $i: $drawn pixels", drawn in 1500..10000)
                if (m.key != "gach") {                                                     // the wall tile fills its square
                    assertTrue("${m.key} $i: outline", f.count { it == 1 } > 150)
                    assertEquals("${m.key} $i: corner", 0, f[0])
                }
            }
        }
    }

    @Test fun findsTheTemplateAndTheColourAsked() {
        fun pick(text: String) = MauVe.find(text)
        assertEquals("cho", pick("vẽ con chó")!!.mau.key)
        assertEquals("", pick("vẽ con chó")!!.extra)
        assertNull(pick("vẽ con chó")!!.family)
        pick("vẽ giúp tôi một con mèo màu đen thật dễ thương nhé")!!.let { assertEquals("meo", it.mau.key); assertEquals("den", it.family); assertEquals("", it.extra) }
        pick("Vẽ con mèo lông trắng")!!.let { assertEquals("trang", it.family) }
        pick("vẽ con cá vàng")!!.let { assertEquals("ca", it.mau.key); assertNull(it.family) }           // a name, not a colour
        pick("vẽ con chó đội mũ đỏ")!!.let { assertEquals("cho", it.mau.key); assertNull(it.family); assertEquals("đội mũ đỏ", it.extra) }
        assertEquals("canh_cut", pick("vẽ chim cánh cụt")!!.mau.key)                                    // not the bird
        assertEquals("cu", pick("vẽ con cú mèo")!!.mau.key)                                             // not the cat
        assertEquals("gau_truc", pick("vẽ gấu trúc")!!.mau.key)
        assertEquals("kiem", pick("vẽ cây kiếm")!!.mau.key)
        assertEquals("cay", pick("vẽ cái cây")!!.mau.key)
        assertNull(pick("vẽ cây thông"))                                                                // not our tree: the AI draws it
        assertNull(pick("vẽ cây kem"))
        assertNull(pick("vẽ máy bay"))
        assertEquals("cho", pick("vẽ con chó cho game rắn săn mồi")!!.mau.key)
        pick("vẽ ngôi sao xanh")!!.let { assertEquals("sao", it.mau.key); assertNull(it.family); assertEquals("xanh", it.extra) }
        pick("vẽ con rồng xanh lá")!!.let { assertEquals("rong", it.mau.key); assertEquals("xanh_la", it.family) }
        // Typed without accents: one-word names only after "con" ("cho" is also "for").
        assertEquals("cho", pick("ve con cho")!!.mau.key)
        assertNull(pick("ve cho toi"))
        assertEquals("khung_long", pick("ve khung long")!!.mau.key)
    }

    @Test fun theColourAskedAndTheLooks() {
        val plain = MauVe.find("con mèo")!!
        val black = MauVe.find("con mèo đen")!!
        val a = MauVe.svgs(plain, 0).first()
        val b = MauVe.svgs(black, 0).first()
        assertNotEquals(a, b)
        assertTrue(b.contains("#1f2937"))
        assertTrue("eye rings light on a dark animal", b.contains("fill=\"#ffffff\"") && Regex("rx=\"6.6\" ry=\"8\"[^>]*fill=\"#ffffff\"").containsMatchIn(b))
        // Vẽ lại: the next look, round and round.
        assertNotEquals(MauVe.svgs(plain, 0), MauVe.svgs(plain, 1))
        assertEquals(MauVe.svgs(plain, 0), MauVe.svgs(plain, plain.looks))
        // The sprite: 100×100, or made small with its outline.
        val big = MauVe.sprite(plain, 0, "meo", "con mèo")
        assertEquals(100, big.size)
        val small = MauVe.sprite(plain, 0, "meo", "con mèo", 16)
        assertEquals(16, small.size)
        assertTrue(small.frames[0].count { it != 0 } in 80..220)
        assertTrue(small.frames[0].count { it == 1 } > 20)
        // The starters keep their frames.
        assertEquals(2, MauVe.sprite(MauVe.find("đồng xu")!!, 0, "xu", "đồng xu").frames.size)
    }

    @Test fun theAiChangesTheTemplateOrTheTemplateStays() {
        val pick = MauVe.find("con chó đội mũ")!!
        val prompt = MauVe.adaptPrompt(pick, "con chó đội mũ", 0)
        assertTrue(prompt.contains("chú chó ngồi") && prompt.contains("đội mũ") && prompt.contains("```svg\n<svg") && prompt.contains("<!-- tai trái (cụp) -->"))
        val template = MauVe.svgs(pick, 0).first()
        val hat = "<!-- mũ --><rect x=\"34\" y=\"4\" width=\"32\" height=\"14\" fill=\"#ef4444\" stroke=\"#0b1220\" stroke-width=\"3\"/>"
        val reply = "```svg\n" + template.replace("</svg>", "$hat</svg>") + "\n```"
        val made = MauVe.adapted(reply, pick, 0, "cho_doi_mu", "con chó đội mũ")!!
        assertEquals(5, made.frames[0][10 * 100 + 50])                                  // the red hat
        // A picture that lost the dog is not taken.
        assertNull(MauVe.adapted("```svg\n<svg viewBox=\"0 0 100 100\"><circle cx=\"50\" cy=\"50\" r=\"30\" fill=\"#ef4444\"/></svg>\n```", pick, 0, "x", "x"))
        assertNull(MauVe.adapted("Xin lỗi, tôi không vẽ được.", pick, 0, "x", "x"))
        // Cut off half way: too few shapes.
        assertNull(MauVe.adapted(template.substring(0, template.length / 3), pick, 0, "x", "x"))
    }

    @Test fun namesKeepTheAccentedWords() {
        assertEquals("cho", Sprites.nameFrom("vẽ con chó"))                              // was "anh": "chó" is "cho" ("for") without accents
        assertEquals("meo_den", Sprites.nameFrom("vẽ con mèo màu đen"))
        assertEquals("meo_den", Sprites.nameFrom("Con mèo đen!"))
        assertEquals("cho", Sprites.nameFrom("AI tự vẽ con chó"))
        assertEquals("tao", Sprites.nameFrom("vẽ quả táo"))
        assertEquals("anh", Sprites.nameFrom("vẽ cho tôi"))
        assertEquals("cho_2", Sprites.nameFrom("vẽ con chó", setOf("cho")))
    }

    /** All templates, as the app draws them (app/build/sprite-check/mau.png), to look at. */
    @Test fun writesTheLibrarySheet() {
        val frames = MauVe.all.flatMap { m -> m.looks.indices.map { i -> MauVe.sprite(MauVe.Pick(m, null, null, ""), i, m.key, m.note) } }
        val k = 2; val cell = 100 * k + 8; val cols = 10
        val w = cols * cell; val h = ((frames.size + cols - 1) / cols) * cell
        val img = IntArray(w * h) { i -> if (((i % w) / 16 + (i / w) / 16) % 2 == 0) 0xFF4B5563.toInt() else 0xFF374151.toInt() }
        frames.forEachIndexed { i, s ->
            val f = s.frames[0]
            val ox = (i % cols) * cell + 4; val oy = (i / cols) * cell + 4
            for (p in f.indices) if (f[p] != 0) for (dy in 0 until k) for (dx in 0 until k) img[(oy + (p / 100) * k + dy) * w + ox + (p % 100) * k + dx] = s.palette[f[p]]
        }
        val out = File("build/sprite-check/mau.png")
        out.parentFile.mkdirs()
        out.writeBytes(png(w, h, img))
        // And small (16×16, as the 16×16 choice draws them), 6× bigger.
        val small = MauVe.all.map { m -> MauVe.sprite(MauVe.Pick(m, null, null, ""), 0, m.key, m.note, 16) }
        val z = 6; val c2 = 16 * z + 6; val w2 = cols * c2; val h2 = ((small.size + cols - 1) / cols) * c2
        val img2 = IntArray(w2 * h2) { 0xFF374151.toInt() }
        small.forEachIndexed { i, s ->
            val f = s.frames[0]
            val ox = (i % cols) * c2 + 3; val oy = (i / cols) * c2 + 3
            for (p in f.indices) if (f[p] != 0) for (dy in 0 until z) for (dx in 0 until z) img2[(oy + (p / 16) * z + dy) * w2 + ox + (p % 16) * z + dx] = s.palette[f[p]]
        }
        File("build/sprite-check/mau16.png").writeBytes(png(w2, h2, img2))
        assertTrue(out.length() > 1000)
    }
}
