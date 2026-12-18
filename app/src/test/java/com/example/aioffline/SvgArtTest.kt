package com.example.aioffline

import org.junit.Assert.*
import org.junit.Test

/** A05.43 (Tín: "nâng lên 100x100"): the AI writes SVG shapes; they become pixels in the palette's colours. */
class SvgArtTest {
    private val red = 0xFFEF4444.toInt()
    private val black = 0xFF000000.toInt()

    private fun svg(body: String, box: String = "0 0 10 10") = "<svg viewBox=\"$box\" xmlns=\"http://www.w3.org/2000/svg\">$body</svg>"
    private fun px(img: IntArray, x: Int, y: Int, n: Int = 10) = img[y * n + x]
    private fun drawn(img: IntArray) = img.count { (it ushr 24) != 0 }

    @Test fun shapesBecomePixels() {
        val rect = SvgArt.render(svg("<rect x=\"2\" y=\"2\" width=\"4\" height=\"4\" fill=\"#ef4444\"/>"), 10)!!
        assertEquals(16, drawn(rect))
        assertEquals(red, px(rect, 2, 2)); assertEquals(red, px(rect, 5, 5)); assertEquals(0, px(rect, 6, 6)); assertEquals(0, px(rect, 1, 2))

        val circle = SvgArt.render(svg("<circle cx=\"5\" cy=\"5\" r=\"3\" fill=\"#22c55e\"/>"), 10)!!
        assertNotEquals(0, px(circle, 5, 5)); assertNotEquals(0, px(circle, 2, 5)); assertEquals(0, px(circle, 1, 5)); assertEquals(0, px(circle, 0, 0))

        val ellipse = SvgArt.render(svg("<ellipse cx=\"5\" cy=\"5\" rx=\"4\" ry=\"1\" fill=\"red\"/>"), 10)!!
        assertNotEquals(0, px(ellipse, 2, 4)); assertEquals(0, px(ellipse, 1, 3)); assertEquals(0, px(ellipse, 5, 2))

        val triangle = SvgArt.render(svg("<polygon points=\"0,0 10,0 0,10\"/>"), 10)!!
        assertEquals(black, px(triangle, 0, 0)); assertEquals(black, px(triangle, 4, 4)); assertEquals(0, px(triangle, 6, 6))   // fill defaults to black

        val line = SvgArt.render(svg("<line x1=\"0\" y1=\"5\" x2=\"10\" y2=\"5\" stroke=\"#0b1220\" stroke-width=\"2\"/>"), 10)!!
        assertEquals(20, drawn(line))                                     // rows 4 and 5, nothing filled (a line has no inside)
        assertNotEquals(0, px(line, 3, 4)); assertNotEquals(0, px(line, 3, 5)); assertEquals(0, px(line, 3, 3))

        val rounded = SvgArt.render(svg("<rect x=\"0\" y=\"0\" width=\"10\" height=\"10\" rx=\"4\" fill=\"#fff\"/>"), 10)!!
        assertEquals(0, px(rounded, 0, 0)); assertNotEquals(0, px(rounded, 5, 0)); assertNotEquals(0, px(rounded, 5, 5))
    }

    @Test fun noneIsNotTakenFromTheGroup() {
        // An outline drawn with fill="none" inside a red group must stay hollow (before the fix it filled with the group's red).
        val img = SvgArt.render(svg("<g fill=\"#ef4444\"><rect x=\"1\" y=\"1\" width=\"8\" height=\"8\" fill=\"none\" stroke=\"#0b1220\" stroke-width=\"2\"/>" +
            "<circle cx=\"5\" cy=\"5\" r=\"1\"/></g>"), 10)!!
        assertEquals(0, px(img, 3, 3))                                    // inside the outline: empty
        assertNotEquals(0, px(img, 1, 4))                                 // the outline
        assertEquals(red, px(img, 5, 5))                                  // the circle takes the group's red
        val styled = SvgArt.render(svg("<g style=\"fill:#ef4444;stroke:#000\"><rect width=\"10\" height=\"10\" style=\"stroke:none\"/></g>"), 10)!!
        assertTrue(styled.all { it == red })                              // style="…" works, stroke:none too
        // Nothing hidden is drawn: defs, display none, text.
        val hidden = SvgArt.render(svg("<defs><rect width=\"10\" height=\"10\"/></defs><rect width=\"10\" height=\"10\" display=\"none\"/>" +
            "<text x=\"1\" y=\"5\">mèo</text><g visibility=\"hidden\"><circle cx=\"5\" cy=\"5\" r=\"4\"/></g>"), 10)!!
        assertEquals(0, drawn(hidden))
    }

    @Test fun pathsReadEveryCommand() {
        val square = SvgArt.pathPoints("M10 10 H20 V20 H10 Z")
        assertEquals(1, square.size)
        assertEquals(listOf(10.0 to 10.0, 20.0 to 10.0, 20.0 to 20.0, 10.0 to 20.0), square[0])
        assertEquals(square, SvgArt.pathPoints("m10,10 h10 v10 h-10 z"))
        assertEquals(square, SvgArt.pathPoints("M10 10 L20 10 20 20 10 20Z"))           // more pairs after L are lines
        assertEquals(square, SvgArt.pathPoints("M10,10l10,0,0,10-10,0z"))
        // Curves end where they should; arcs too, the top of a half circle on the way (flags written together: "01").
        val curve = SvgArt.pathPoints("M0 0 C0 10 10 10 10 0 S20 -10 20 0 Q25 5 30 0 T40 0")[0]
        assertEquals(40.0 to 0.0, curve.last().let { (x, y) -> Math.round(x).toDouble() to Math.round(y).toDouble() })
        for (d in listOf("M10 50 A40 40 0 0 1 90 50", "M10 50 a40 40 0 01 80 0")) {
            val arc = SvgArt.pathPoints(d)[0]
            assertEquals(d, 90.0, arc.last().first, 1e-6)
            assertEquals(d, 10.0, arc.minOf { it.second }, 0.5)
        }
        assertEquals(50.0, SvgArt.pathPoints("M10 50 A40 40 0 0 0 90 50")[0].maxOf { it.second } - 40, 0.5)   // the other way: the bottom
        // Something it cannot read: what came before is kept.
        assertEquals(listOf(0.0 to 0.0, 5.0 to 0.0), SvgArt.pathPoints("M0 0 L5 0 L")[0])
        assertTrue(SvgArt.pathPoints("không phải đường").isEmpty())
    }

    @Test fun holesAndTransparency() {
        val ring = "M0 0 H10 V10 H0 Z M3 3 H7 V7 H3 Z"
        val evenOdd = SvgArt.render(svg("<path d=\"$ring\" fill-rule=\"evenodd\"/>"), 10)!!
        assertEquals(0, px(evenOdd, 5, 5)); assertEquals(black, px(evenOdd, 1, 1))
        val nonZero = SvgArt.render(svg("<path d=\"$ring\"/>"), 10)!!
        assertEquals(black, px(nonZero, 5, 5))                            // same direction: no hole
        val reversed = SvgArt.render(svg("<path d=\"M0 0 H10 V10 H0 Z M3 3 V7 H7 V3 Z\"/>"), 10)!!
        assertEquals(0, px(reversed, 5, 5))                               // drawn the other way: a hole
        // Half see-through over red: mixed; almost see-through: left out of the picture.
        val mixed = SvgArt.render(svg("<rect width=\"10\" height=\"10\" fill=\"#ff0000\"/><rect width=\"10\" height=\"10\" fill=\"#0000ff\" opacity=\"0.5\"/>"), 10)!!
        val c = mixed[0]
        assertEquals(255, c ushr 24); assertTrue((c shr 16 and 0xFF) in 120..135); assertTrue((c and 0xFF) in 120..135)
        val faint = SvgArt.frame(svg("<rect width=\"10\" height=\"10\" fill=\"#ef4444\" fill-opacity=\"0.3\"/>"), 10, minPixels = 1)
        assertNull(faint)
    }

    @Test fun transformsAndTheViewBox() {
        val moved = SvgArt.render(svg("<rect width=\"2\" height=\"2\" transform=\"translate(5 5)\"/>"), 10)!!
        assertEquals(black, px(moved, 5, 5)); assertEquals(black, px(moved, 6, 6)); assertEquals(0, px(moved, 0, 0)); assertEquals(4, drawn(moved))
        val scaled = SvgArt.render(svg("<g transform=\"scale(2)\"><rect width=\"2\" height=\"2\"/></g><rect x=\"9\" y=\"9\" width=\"1\" height=\"1\"/>"), 10)!!
        assertEquals(17, drawn(scaled))                                   // the group's scale ends with the group
        val turned = SvgArt.render(svg("<rect x=\"4\" y=\"0\" width=\"2\" height=\"5\" transform=\"rotate(90 5 5)\"/>"), 10)!!
        assertEquals(black, px(turned, 7, 5)); assertEquals(0, px(turned, 5, 1))   // the bar now points right
        val matrix = SvgArt.render(svg("<rect width=\"1\" height=\"1\" transform=\"matrix(1 0 0 1 3 4)\"/>"), 10)!!
        assertEquals(black, px(matrix, 3, 4)); assertEquals(1, drawn(matrix))
        // A bigger viewBox is scaled to fit; a wide one is centred.
        val big = SvgArt.render(svg("<rect width=\"100\" height=\"100\"/>", "0 0 200 200"), 100)!!
        assertEquals(2500, drawn(big)); assertEquals(black, px(big, 49, 49, 100)); assertEquals(0, px(big, 50, 50, 100))
        val wide = SvgArt.render(svg("<rect width=\"20\" height=\"10\"/>", "0 0 20 10"), 10)!!
        assertEquals(50, drawn(wide)); assertEquals(0, px(wide, 5, 1)); assertEquals(black, px(wide, 5, 2)); assertEquals(black, px(wide, 5, 6)); assertEquals(0, px(wide, 5, 7))
        val sized = SvgArt.render("<svg width=\"20\" height=\"20\"><rect width=\"10\" height=\"10\"/></svg>", 10)!!
        assertEquals(25, drawn(sized))
    }

    @Test fun coloursGradientsAndHalfWrittenReplies() {
        val c = { fill: String -> SvgArt.render(svg("<rect width=\"10\" height=\"10\" fill=\"$fill\"/>"), 10)!![0] }
        assertEquals(red, c("#EF4444")); assertEquals(0xFFFF0000.toInt(), c("#f00")); assertEquals(0xFFFFA500.toInt(), c("orange"))
        assertEquals(0xFF102030.toInt(), c("rgb(16, 32, 48)")); assertEquals(0, c("none")); assertEquals(0, c("transparent"))
        val gradient = SvgArt.render(svg("<defs><linearGradient id=\"Than\"><stop offset=\"0\" stop-color=\"#000\"/><stop offset=\".5\" stop-color=\"#ef4444\"/>" +
            "<stop offset=\"1\" style=\"stop-color:#fff\"/></linearGradient></defs><rect width=\"10\" height=\"10\" fill=\"url(#Than)\"/>"), 10)!!
        assertTrue(gradient.all { it == red })                            // a gradient is its middle colour
        // The reply around the svg does not matter; a half-written one draws its finished shapes.
        val reply = "Đây là ảnh:\n```svg\n" + svg("<rect width=\"5\" height=\"5\" fill=\"#ef4444\"/>") + "\n```\nXong."
        assertEquals(25, drawn(SvgArt.render(reply, 10)!!))
        val half = "```svg\n<svg viewBox=\"0 0 10 10\"><rect width=\"5\" height=\"5\" fill=\"#ef4444\"/><circle cx=\"5\" cy=\"5\" r=\"3\" fi"
        assertEquals(25, drawn(SvgArt.render(half, 10)!!))
        assertEquals(half.substringAfter("```svg\n"), SvgArt.source(half))
        assertNull(SvgArt.render("không có ảnh", 10)); assertNull(SvgArt.source("không"))
        assertNull(SvgArt.frame(svg(""), 10))                                // nothing drawn
        // A05.44: the AI names each part in a comment; a comment is never drawn, even one with a shape in it or one not closed yet.
        val named = svg("<!-- đầu --><rect width=\"5\" height=\"5\" fill=\"#ef4444\"/><!-- <rect width=\"10\" height=\"10\"/> --><!-- tai <circle cx")
        assertEquals(25, drawn(SvgArt.render(named, 10)!!))
        assertEquals(1, Sprites.shapeCount(named.replace(Regex("<!--[\\s\\S]*?(-->|$)"), "")))
    }

    @Test fun pixelsTakeTheNearestPaletteColour() {
        val pal = Sprites.PALETTE
        assertEquals(32, pal.size)
        for (i in 1 until pal.size) assertEquals("#" + Integer.toHexString(pal[i]), i, SvgArt.quantize(intArrayOf(pal[i]), pal)[0])
        assertEquals(0, SvgArt.quantize(intArrayOf(0x40FFFFFF), pal)[0])     // mostly see-through
        assertEquals(2, SvgArt.quantize(intArrayOf(0xFFFEFEFE.toInt()), pal)[0])
        val f = SvgArt.frame(svg("<rect width=\"100\" height=\"100\" fill=\"#f97316\"/>", "0 0 100 100"))!!
        assertEquals(10_000, f.size); assertTrue(f.all { it == 6 })
        assertNull(SvgArt.frame(svg("<rect width=\"2\" height=\"2\"/>", "0 0 100 100")))   // under 30 pixels: not a picture
    }
}
