package com.example.aioffline

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A05.43 (Tín: "nâng lên 100x100"): a picture written as SVG shapes, turned into pixels here.
 * A 100×100 grid of colour characters is 10 000 tokens, more than Qwen on the phone can write; a picture made of
 * 20–30 shapes is a few hundred, and models know SVG well. Plain Kotlin (no Android drawing), so it is the same on every
 * phone and in the tests; no anti-aliasing, so the result is clean pixel art for the editor.
 *
 * Read: svg (viewBox, width, height), g, circle, ellipse, rect (rx, ry), line, polyline, polygon, path (every command),
 * fill, stroke, stroke-width, fill-rule, opacity, fill-opacity, stroke-opacity, style="…", transform, display/visibility,
 * #rgb/#rrggbb/rgb()/named colours, and a gradient as its middle colour. A half-written reply draws what is complete.
 */
internal object SvgArt {
    const val SIZE = 100

    private class Style(
        val fill: Int?, val stroke: Int?, val width: Double, val opacity: Double,
        val fillOpacity: Double, val strokeOpacity: Double, val evenOdd: Boolean, val hidden: Boolean
    )
    private val DEFAULT = Style(0xFF000000.toInt(), null, 1.0, 1.0, 1.0, 1.0, false, false)
    private class Pt(val x: Double, val y: Double)
    private class Sub(val points: MutableList<Pt>, var closed: Boolean)

    private val tag = Regex("""<\s*(/?)\s*([A-Za-z][\w:.-]*)([^<>]*?)(/?)\s*>""")
    private val attr = Regex("""([A-Za-z_:][\w:.-]*)\s*=\s*(?:"([^"]*)"|'([^']*)')""")
    private val number = Regex("""[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?""")
    private val pathToken = Regex("""[MmLlHhVvCcSsQqTtAaZz]|[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?""")
    private val transformPart = Regex("""(matrix|translate|scale|rotate|skewX|skewY)\s*\(([^)]*)\)""")
    /** Shapes inside these are definitions, not drawn. */
    private val defining = setOf("defs", "clippath", "mask", "symbol", "pattern", "marker", "lineargradient", "radialgradient", "filter", "style", "title", "desc", "metadata", "text")

    /** The svg in an AI reply, or null (no "<svg"). Text after "</svg>" is dropped; an unfinished one is kept as far as it goes. */
    fun source(text: String): String? {
        val start = text.indexOf("<svg", ignoreCase = true).takeIf { it >= 0 } ?: return null
        val end = text.indexOf("</svg>", start, ignoreCase = true)
        return if (end < 0) text.substring(start) else text.substring(start, end + 6)
    }

    private val comment = Regex("<!--[\\s\\S]*?(?:-->|$)")

    /** ARGB pixels [size]×[size] (0 = transparent), or null when there is no svg. Comments (A05.44: the part names) are skipped. */
    fun render(text: String, size: Int = SIZE): IntArray? {
        val svg = source(text)?.replace(comment, "") ?: return null
        val out = IntArray(size * size)
        val gradients = HashMap<String, Int>()
        // Gradients first (a shape may use one defined after it): each becomes its middle stop colour.
        Regex("""(?is)<(linearGradient|radialGradient)\b([^>]*)>(.*?)</\1\s*>""").findAll(svg).forEach { m ->
            val id = attrs(m.groupValues[2])["id"] ?: return@forEach
            val stops = tag.findAll(m.groupValues[3]).filter { it.groupValues[2].equals("stop", true) }.mapNotNull { s ->
                val a = attrs(s.groupValues[3])
                color(a["stop-color"] ?: styleMap(a["style"])["stop-color"] ?: return@mapNotNull null, null)
            }.toList()
            if (stops.isNotEmpty()) gradients[id] = stops[stops.size / 2]
        }
        val styles = ArrayList<Style>()
        val matrices = ArrayList<DoubleArray>()
        var hidden = 0
        var root = false
        for (m in tag.findAll(svg)) {
            val closing = m.groupValues[1] == "/"
            val name = m.groupValues[2].lowercase().substringAfter(':')
            val selfClosing = m.groupValues[4] == "/"
            if (name in defining) {
                if (closing) hidden = max(0, hidden - 1) else if (!selfClosing) hidden++
                continue
            }
            if (closing) {
                if ((name == "g" || name == "a" || name == "svg") && styles.size > 1) { styles.removeAt(styles.size - 1); matrices.removeAt(matrices.size - 1) }
                continue
            }
            val a = attrs(m.groupValues[3])
            if (!root) {
                if (name != "svg") continue
                root = true
                styles += style(a, DEFAULT, gradients)
                matrices += viewBox(a, size)
                continue
            }
            if (hidden > 0) continue
            val parent = styles.last()
            val own = style(a, parent, gradients)
            val matrix = multiply(matrices.last(), transform(a["transform"]))
            when (name) {
                "g", "a", "svg" -> if (!selfClosing) { styles += own; matrices += matrix }
                else -> if (!own.hidden) {
                    val subs = shape(name, a) ?: continue
                    paint(out, size, subs.map { s -> Sub(s.points.map { apply(matrix, it) }.toMutableList(), s.closed) }, own, scale(matrix))
                }
            }
        }
        return if (root) out else null
    }

    /** The picture as palette indices (nearest colour, half-transparent and lighter is see-through); null when almost empty. */
    fun frame(text: String, size: Int = SIZE, palette: List<Int> = Sprites.PALETTE, minPixels: Int = 30): IntArray? {
        val argb = render(text, size) ?: return null
        val out = quantize(argb, palette)
        return out.takeIf { f -> f.count { it != 0 } >= minPixels }
    }

    /**
     * A05.45: a picture drawn for 100×100 made small (16, 32, 64): drawn 4× bigger, then each pixel takes the colour most of
     * its area has (the outline on a tie, so the shape keeps its edge; thin inner lines go). Null when there is no svg.
     */
    fun frameSmall(text: String, size: Int, palette: List<Int> = Sprites.PALETTE): IntArray? {
        val k = 4
        val wide = size * k
        val big = quantize(render(text, wide) ?: return null, palette)
        val counts = IntArray(palette.size)
        return IntArray(size * size) { i ->
            counts.fill(0)
            val x = (i % size) * k
            val y = (i / size) * k
            var opaque = 0
            for (dy in 0 until k) for (dx in 0 until k) {
                val c = big[(y + dy) * wide + x + dx]
                if (c != 0) { opaque++; counts[c]++ }
            }
            if (opaque * 2 < k * k) 0 else {
                val most = counts.indices.maxByOrNull { counts[it] } ?: 0
                if (counts.size > 1 && counts[1] == counts[most]) 1 else most
            }
        }
    }

    fun quantize(argb: IntArray, palette: List<Int>): IntArray {
        val cache = HashMap<Int, Int>()
        return IntArray(argb.size) { i ->
            val c = argb[i]
            if ((c ushr 24) < 128) 0 else cache.getOrPut(c or 0xFF000000.toInt()) { nearest(c, palette) }
        }
    }

    private fun nearest(c: Int, palette: List<Int>): Int {
        val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
        var best = 1; var bestD = Long.MAX_VALUE
        for (i in 1 until palette.size) {
            val p = palette[i]
            if ((p ushr 24) == 0) continue
            val dr = r - ((p shr 16) and 0xFF); val dg = g - ((p shr 8) and 0xFF); val db = b - (p and 0xFF)
            val d = 2L * dr * dr + 4L * dg * dg + 3L * db * db
            if (d < bestD) { bestD = d; best = i }
        }
        return best
    }

    // ---- Reading ----

    private fun attrs(text: String): Map<String, String> =
        attr.findAll(text).associate { it.groupValues[1].lowercase() to (it.groups[2]?.value ?: it.groups[3]?.value ?: "").trim() }

    private fun styleMap(text: String?): Map<String, String> = text.orEmpty().split(';').mapNotNull { part ->
        val k = part.substringBefore(':', "").trim().lowercase()
        if (k.isEmpty()) null else k to part.substringAfter(':').trim()
    }.toMap()

    private fun style(a: Map<String, String>, parent: Style, gradients: Map<String, Int>): Style {
        val s = styleMap(a["style"])
        fun v(key: String) = s[key] ?: a[key]
        fun paint(key: String, inherited: Int?): Int? { val t = v(key) ?: return inherited; return color(t, inherited, gradients) }
        fun fraction(key: String, inherited: Double) = v(key)?.let { t ->
            (if (t.endsWith("%")) t.dropLast(1).toDoubleOrNull()?.div(100) else t.toDoubleOrNull())?.coerceIn(0.0, 1.0)
        } ?: inherited
        val hidden = parent.hidden || v("display") == "none" || v("visibility") == "hidden"
        return Style(
            fill = paint("fill", parent.fill),
            stroke = paint("stroke", parent.stroke),
            width = v("stroke-width")?.let { number.find(it)?.value?.toDoubleOrNull() }?.coerceIn(0.0, 50.0) ?: parent.width,
            opacity = fraction("opacity", 1.0) * parent.opacity,
            fillOpacity = fraction("fill-opacity", parent.fillOpacity),
            strokeOpacity = fraction("stroke-opacity", parent.strokeOpacity),
            evenOdd = v("fill-rule")?.let { it == "evenodd" } ?: parent.evenOdd,
            hidden = hidden
        )
    }

    /** A colour; null for none. [inherited] for "inherit"/"currentColor". */
    private fun color(text: String, inherited: Int?, gradients: Map<String, Int> = emptyMap()): Int? {
        val t = text.trim().lowercase()
        when {
            t == "none" || t == "transparent" -> return null
            t == "inherit" -> return inherited
            t == "currentcolor" -> return inherited ?: 0xFF000000.toInt()
            t.startsWith("url(") -> return gradients[text.substringAfter('#').substringBefore(')').trim()] ?: inherited   // ids keep their case
            t.startsWith("#") -> {
                val h = t.drop(1)
                return when (h.length) {
                    3, 4 -> {
                        val r = h[0].digitToIntOrNull(16) ?: return inherited; val g = h[1].digitToIntOrNull(16) ?: return inherited
                        val b = h[2].digitToIntOrNull(16) ?: return inherited
                        val al = if (h.length == 4) (h[3].digitToIntOrNull(16) ?: 15) * 17 else 255
                        (al shl 24) or ((r * 17) shl 16) or ((g * 17) shl 8) or (b * 17)
                    }
                    6, 8 -> {
                        val rgb = h.substring(0, 6).toLongOrNull(16)?.toInt() ?: return inherited
                        val al = if (h.length == 8) h.substring(6).toIntOrNull(16) ?: 255 else 255
                        (al shl 24) or rgb
                    }
                    else -> inherited
                }
            }
            t.startsWith("rgb") -> {
                val parts = t.substringAfter('(').substringBefore(')').split(',', ' ', '/').filter { it.isNotBlank() }
                fun channel(p: String) = if (p.endsWith("%")) ((p.dropLast(1).toDoubleOrNull() ?: 0.0) * 2.55).toInt() else p.toDoubleOrNull()?.toInt() ?: 0
                if (parts.size < 3) return inherited
                val al = parts.getOrNull(3)?.let { p -> if (p.endsWith("%")) (p.dropLast(1).toDoubleOrNull() ?: 100.0) / 100 else p.toDoubleOrNull() ?: 1.0 } ?: 1.0
                return ((al.coerceIn(0.0, 1.0) * 255).toInt() shl 24) or (channel(parts[0]).coerceIn(0, 255) shl 16) or
                    (channel(parts[1]).coerceIn(0, 255) shl 8) or channel(parts[2]).coerceIn(0, 255)
            }
            else -> return NAMED[t]?.let { it or 0xFF000000.toInt() } ?: inherited
        }
    }

    private fun numbers(text: String?): List<Double> = number.findAll(text.orEmpty()).mapNotNull { it.value.toDoubleOrNull() }.toList()
    private fun num(a: Map<String, String>, key: String, default: Double = 0.0): Double =
        a[key]?.let { v -> number.find(v)?.value?.toDoubleOrNull() } ?: default

    /** The svg's own space (viewBox, else width/height, else 100×100) fitted in the square, centred. */
    private fun viewBox(a: Map<String, String>, size: Int): DoubleArray {
        val vb = numbers(a["viewbox"]).takeIf { it.size == 4 && it[2] > 0 && it[3] > 0 }
        val w = vb?.get(2) ?: num(a, "width", 100.0).takeIf { it > 0 } ?: 100.0
        val h = vb?.get(3) ?: num(a, "height", 100.0).takeIf { it > 0 } ?: 100.0
        val k = min(size / w, size / h)
        val x0 = vb?.get(0) ?: 0.0
        val y0 = vb?.get(1) ?: 0.0
        return doubleArrayOf(k, 0.0, 0.0, k, (size - w * k) / 2 - x0 * k, (size - h * k) / 2 - y0 * k)
    }

    private fun transform(text: String?): DoubleArray {
        var m = IDENTITY
        if (text.isNullOrBlank()) return m
        for (part in transformPart.findAll(text)) {
            val v = numbers(part.groupValues[2])
            val t = when (part.groupValues[1]) {
                "matrix" -> if (v.size >= 6) doubleArrayOf(v[0], v[1], v[2], v[3], v[4], v[5]) else IDENTITY
                "translate" -> doubleArrayOf(1.0, 0.0, 0.0, 1.0, v.getOrElse(0) { 0.0 }, v.getOrElse(1) { 0.0 })
                "scale" -> { val sx = v.getOrElse(0) { 1.0 }; doubleArrayOf(sx, 0.0, 0.0, v.getOrElse(1) { sx }, 0.0, 0.0) }
                "rotate" -> {
                    val r = v.getOrElse(0) { 0.0 } * PI / 180; val cx = v.getOrElse(1) { 0.0 }; val cy = v.getOrElse(2) { 0.0 }
                    val c = cos(r); val s = sin(r)
                    doubleArrayOf(c, s, -s, c, cx - c * cx + s * cy, cy - s * cx - c * cy)
                }
                "skewX" -> doubleArrayOf(1.0, 0.0, kotlin.math.tan(v.getOrElse(0) { 0.0 } * PI / 180), 1.0, 0.0, 0.0)
                else -> doubleArrayOf(1.0, kotlin.math.tan(v.getOrElse(0) { 0.0 } * PI / 180), 0.0, 1.0, 0.0, 0.0)
            }
            m = multiply(m, t)
        }
        return m
    }

    private val IDENTITY = doubleArrayOf(1.0, 0.0, 0.0, 1.0, 0.0, 0.0)
    /** [m] after [n]: a point goes through [n] first. */
    private fun multiply(m: DoubleArray, n: DoubleArray) = doubleArrayOf(
        m[0] * n[0] + m[2] * n[1], m[1] * n[0] + m[3] * n[1],
        m[0] * n[2] + m[2] * n[3], m[1] * n[2] + m[3] * n[3],
        m[0] * n[4] + m[2] * n[5] + m[4], m[1] * n[4] + m[3] * n[5] + m[5]
    )
    private fun apply(m: DoubleArray, p: Pt) = Pt(
        (m[0] * p.x + m[2] * p.y + m[4]).coerceIn(-2000.0, 2000.0), (m[1] * p.x + m[3] * p.y + m[5]).coerceIn(-2000.0, 2000.0)
    )
    private fun scale(m: DoubleArray) = sqrt(abs(m[0] * m[3] - m[1] * m[2]))

    // ---- Shapes to outlines ----

    private fun ellipse(cx: Double, cy: Double, rx: Double, ry: Double): Sub {
        val n = (ceil(max(rx, ry) * 1.2).toInt()).coerceIn(16, 96)
        return Sub(MutableList(n) { i -> val t = 2 * PI * i / n; Pt(cx + rx * cos(t), cy + ry * sin(t)) }, true)
    }

    private fun shape(name: String, a: Map<String, String>): List<Sub>? = when (name) {
        "circle" -> num(a, "r").takeIf { it > 0 }?.let { r -> listOf(ellipse(num(a, "cx"), num(a, "cy"), r, r)) }
        "ellipse" -> {
            val rx = num(a, "rx"); val ry = num(a, "ry", rx)
            if (rx > 0 && ry > 0) listOf(ellipse(num(a, "cx"), num(a, "cy"), rx, ry)) else null
        }
        "rect" -> {
            val x = num(a, "x"); val y = num(a, "y"); val w = num(a, "width"); val h = num(a, "height")
            if (w <= 0 || h <= 0) null else {
                var rx = a["rx"]?.let { num(a, "rx") } ?: a["ry"]?.let { num(a, "ry") } ?: 0.0
                var ry = a["ry"]?.let { num(a, "ry") } ?: rx
                rx = rx.coerceIn(0.0, w / 2); ry = ry.coerceIn(0.0, h / 2)
                if (rx <= 0 || ry <= 0) listOf(Sub(mutableListOf(Pt(x, y), Pt(x + w, y), Pt(x + w, y + h), Pt(x, y + h)), true))
                else {
                    val pts = mutableListOf<Pt>()
                    fun corner(cx: Double, cy: Double, from: Double) {
                        for (i in 0..6) { val t = from + PI / 2 * i / 6; pts += Pt(cx + rx * cos(t), cy + ry * sin(t)) }
                    }
                    corner(x + w - rx, y + ry, -PI / 2); corner(x + w - rx, y + h - ry, 0.0)
                    corner(x + rx, y + h - ry, PI / 2); corner(x + rx, y + ry, PI)
                    listOf(Sub(pts, true))
                }
            }
        }
        "line" -> listOf(Sub(mutableListOf(Pt(num(a, "x1"), num(a, "y1")), Pt(num(a, "x2"), num(a, "y2"))), false))
        "polyline", "polygon" -> numbers(a["points"]).chunked(2).filter { it.size == 2 }.map { Pt(it[0], it[1]) }
            .takeIf { it.size >= 2 }?.let { listOf(Sub(it.toMutableList(), name == "polygon")) }
        "path" -> path(a["d"].orEmpty()).takeIf { it.isNotEmpty() }
        else -> null
    }

    /** Path data to outlines (curves and arcs as short lines). Stops at the first thing it cannot read. */
    fun pathPoints(d: String): List<List<Pair<Double, Double>>> = path(d).map { s -> s.points.map { it.x to it.y } }

    private fun path(d: String): List<Sub> {
        val tokens = ArrayDeque(pathToken.findAll(d).map { it.value }.toList())
        val subs = ArrayList<Sub>()
        var cur: Sub? = null
        var x = 0.0; var y = 0.0; var sx = 0.0; var sy = 0.0
        var lastCx = 0.0; var lastCy = 0.0; var lastCmd = ' '
        var cmd = ' '
        fun isCmd(t: String) = t.length == 1 && t[0].isLetter()
        fun next(): Double? = tokens.firstOrNull()?.takeIf { !isCmd(it) }?.let { tokens.removeFirst(); it.toDoubleOrNull() }
        fun flag(): Double? {
            val t = tokens.firstOrNull()?.takeIf { !isCmd(it) } ?: return null
            tokens.removeFirst()
            // "a10 10 0 01 20 0": flags written together.
            if (t.length > 1 && t.all { it == '0' || it == '1' }) { t.drop(1).reversed().forEach { tokens.addFirst(it.toString()) }; return (t[0] - '0').toDouble() }
            return t.toDoubleOrNull()
        }
        fun start(px: Double, py: Double) { cur = Sub(mutableListOf(Pt(px, py)), false).also { subs += it }; sx = px; sy = py }
        fun lineTo(px: Double, py: Double) { if (cur == null) start(x, y); cur!!.points += Pt(px, py) }
        loop@ while (tokens.isNotEmpty()) {
            if (isCmd(tokens.first())) cmd = tokens.removeFirst()[0]
            else if (cmd == ' ') break
            val rel = cmd.isLowerCase()
            val ox = if (rel) x else 0.0
            val oy = if (rel) y else 0.0
            when (cmd.uppercaseChar()) {
                'M' -> {
                    val px = next() ?: break@loop; val py = next() ?: break@loop
                    x = ox + px; y = oy + py; start(x, y)
                    cmd = if (rel) 'l' else 'L'   // later pairs are lines
                }
                'L' -> { val px = next() ?: break@loop; val py = next() ?: break@loop; x = ox + px; y = oy + py; lineTo(x, y) }
                'H' -> { val px = next() ?: break@loop; x = ox + px; lineTo(x, y) }
                'V' -> { val py = next() ?: break@loop; y = oy + py; lineTo(x, y) }
                'C', 'S' -> {
                    val (x1, y1) = if (cmd.uppercaseChar() == 'C') {
                        val a1 = next() ?: break@loop; val b1 = next() ?: break@loop; (ox + a1) to (oy + b1)
                    } else if (lastCmd.uppercaseChar() in "CS") (2 * x - lastCx) to (2 * y - lastCy) else x to y
                    val a2 = next() ?: break@loop; val b2 = next() ?: break@loop
                    val a3 = next() ?: break@loop; val b3 = next() ?: break@loop
                    val x2 = ox + a2; val y2 = oy + b2; val x3 = ox + a3; val y3 = oy + b3
                    for (i in 1..12) {
                        val t = i / 12.0; val u = 1 - t
                        lineTo(u * u * u * x + 3 * u * u * t * x1 + 3 * u * t * t * x2 + t * t * t * x3,
                            u * u * u * y + 3 * u * u * t * y1 + 3 * u * t * t * y2 + t * t * t * y3)
                    }
                    lastCx = x2; lastCy = y2; x = x3; y = y3
                }
                'Q', 'T' -> {
                    val (x1, y1) = if (cmd.uppercaseChar() == 'Q') {
                        val a1 = next() ?: break@loop; val b1 = next() ?: break@loop; (ox + a1) to (oy + b1)
                    } else if (lastCmd.uppercaseChar() in "QT") (2 * x - lastCx) to (2 * y - lastCy) else x to y
                    val a2 = next() ?: break@loop; val b2 = next() ?: break@loop
                    val x2 = ox + a2; val y2 = oy + b2
                    for (i in 1..10) {
                        val t = i / 10.0; val u = 1 - t
                        lineTo(u * u * x + 2 * u * t * x1 + t * t * x2, u * u * y + 2 * u * t * y1 + t * t * y2)
                    }
                    lastCx = x1; lastCy = y1; x = x2; y = y2
                }
                'A' -> {
                    val rx = next() ?: break@loop; val ry = next() ?: break@loop; val rot = next() ?: break@loop
                    val large = flag() ?: break@loop; val sweep = flag() ?: break@loop
                    val px = next() ?: break@loop; val py = next() ?: break@loop
                    arc(x, y, rx, ry, rot, large != 0.0, sweep != 0.0, ox + px, oy + py) { ax, ay -> lineTo(ax, ay) }
                    x = ox + px; y = oy + py
                }
                'Z' -> { cur?.closed = true; x = sx; y = sy; cur = null }
                else -> break@loop
            }
            lastCmd = cmd
            if (cmd.uppercaseChar() == 'Z') { lastCmd = 'Z'; if (tokens.isNotEmpty() && !isCmd(tokens.first())) break }
        }
        return subs.filter { it.points.size >= 2 }
    }

    /** SVG arc (endpoint form) as points, the end point included (SVG 1.1, appendix F.6.5). */
    private fun arc(x1: Double, y1: Double, rx0: Double, ry0: Double, angle: Double, large: Boolean, sweep: Boolean,
                    x2: Double, y2: Double, line: (Double, Double) -> Unit) {
        var rx = abs(rx0); var ry = abs(ry0)
        if (rx < 1e-9 || ry < 1e-9 || (x1 == x2 && y1 == y2)) { line(x2, y2); return }
        val phi = angle * PI / 180; val c = cos(phi); val s = sin(phi)
        val dx = (x1 - x2) / 2; val dy = (y1 - y2) / 2
        val xp = c * dx + s * dy; val yp = -s * dx + c * dy
        val lambda = xp * xp / (rx * rx) + yp * yp / (ry * ry)
        if (lambda > 1) { rx *= sqrt(lambda); ry *= sqrt(lambda) }
        val num = rx * rx * ry * ry - rx * rx * yp * yp - ry * ry * xp * xp
        val den = rx * rx * yp * yp + ry * ry * xp * xp
        val k = (if (large == sweep) -1 else 1) * sqrt(max(0.0, num / den))
        val cxp = k * rx * yp / ry; val cyp = -k * ry * xp / rx
        val cx = c * cxp - s * cyp + (x1 + x2) / 2; val cy = s * cxp + c * cyp + (y1 + y2) / 2
        fun ang(ux: Double, uy: Double, vx: Double, vy: Double): Double {
            val dot = (ux * vx + uy * vy) / (sqrt(ux * ux + uy * uy) * sqrt(vx * vx + vy * vy))
            val a = acos(dot.coerceIn(-1.0, 1.0))
            return if (ux * vy - uy * vx < 0) -a else a
        }
        val t1 = ang(1.0, 0.0, (xp - cxp) / rx, (yp - cyp) / ry)
        var dt = ang((xp - cxp) / rx, (yp - cyp) / ry, (-xp - cxp) / rx, (-yp - cyp) / ry)
        if (!sweep && dt > 0) dt -= 2 * PI else if (sweep && dt < 0) dt += 2 * PI
        val n = max(6, ceil(abs(dt) / (PI / 16)).toInt())
        for (i in 1..n) {
            val t = t1 + dt * i / n
            if (i == n) line(x2, y2) else line(cx + rx * cos(t) * c - ry * sin(t) * s, cy + rx * cos(t) * s + ry * sin(t) * c)
        }
    }

    // ---- Pixels ----

    private fun paint(out: IntArray, size: Int, subs: List<Sub>, st: Style, scale: Double) {
        val fill = st.fill
        if (fill != null) {
            val alpha = ((fill ushr 24) / 255.0) * st.fillOpacity * st.opacity
            val closed = subs.filter { it.points.size >= 3 }
            if (alpha > 0 && closed.isNotEmpty()) {
                val mask = BooleanArray(size * size)
                fillPolygons(closed.map { it.points }, st.evenOdd, size, mask)
                blend(out, mask, fill, alpha)
            }
        }
        val stroke = st.stroke
        if (stroke != null && st.width > 0) {
            val alpha = ((stroke ushr 24) / 255.0) * st.strokeOpacity * st.opacity
            if (alpha > 0) {
                val w = max(1.0, st.width * scale)
                val mask = BooleanArray(size * size)
                val r = w / 2
                for (s in subs) {
                    val pts = if (s.closed && s.points.size > 2) s.points + s.points[0] else s.points
                    for (i in 0 until pts.size - 1) {
                        val p = pts[i]; val q = pts[i + 1]
                        val dx = q.x - p.x; val dy = q.y - p.y
                        val len = sqrt(dx * dx + dy * dy)
                        if (len > 1e-9) {
                            val nx = -dy / len * r; val ny = dx / len * r
                            fillPolygons(listOf(listOf(Pt(p.x + nx, p.y + ny), Pt(q.x + nx, q.y + ny), Pt(q.x - nx, q.y - ny), Pt(p.x - nx, p.y - ny))), false, size, mask)
                        }
                    }
                    // Round joins and ends.
                    if (r >= 1.0) for (p in pts) fillPolygons(listOf(ellipse(p.x, p.y, r, r).points), false, size, mask)
                }
                blend(out, mask, stroke, alpha)
            }
        }
    }

    /** Pixels whose centres are inside the polygons (non-zero, or even-odd) are set in [mask]. */
    private fun fillPolygons(polys: List<List<Pt>>, evenOdd: Boolean, size: Int, mask: BooleanArray) {
        var minY = Double.MAX_VALUE; var maxY = -Double.MAX_VALUE
        polys.forEach { p -> p.forEach { minY = min(minY, it.y); maxY = max(maxY, it.y) } }
        val y0 = max(0, kotlin.math.floor(minY - 0.5).toInt())
        val y1 = min(size - 1, ceil(maxY - 0.5).toInt())
        val xs = ArrayList<Double>(); val dirs = ArrayList<Int>()
        for (row in y0..y1) {
            val sy = row + 0.5
            xs.clear(); dirs.clear()
            for (p in polys) {
                for (i in p.indices) {
                    val a = p[i]; val b = p[(i + 1) % p.size]
                    if (a.y == b.y) continue
                    val up = b.y > a.y
                    val lo = if (up) a.y else b.y; val hi = if (up) b.y else a.y
                    if (sy < lo || sy >= hi) continue
                    xs += a.x + (sy - a.y) * (b.x - a.x) / (b.y - a.y)
                    dirs += if (up) 1 else -1
                }
            }
            if (xs.size < 2) continue
            val order = xs.indices.sortedBy { xs[it] }
            var wind = 0
            for (k in 0 until order.size - 1) {
                wind += if (evenOdd) 1 else dirs[order[k]]
                val inside = if (evenOdd) wind % 2 != 0 else wind != 0
                if (!inside) continue
                val from = max(0, ceil(xs[order[k]] - 0.5).toInt())
                val to = min(size - 1, ceil(xs[order[k + 1]] - 0.5).toInt() - 1)
                for (x in from..to) mask[row * size + x] = true
            }
        }
    }

    private fun blend(out: IntArray, mask: BooleanArray, color: Int, alpha: Double) {
        val a = alpha.coerceIn(0.0, 1.0)
        val sr = (color shr 16) and 0xFF; val sg = (color shr 8) and 0xFF; val sb = color and 0xFF
        for (i in mask.indices) {
            if (!mask[i]) continue
            val d = out[i]
            val da = ((d ushr 24) and 0xFF) / 255.0
            val oa = a + da * (1 - a)
            if (oa <= 0) continue
            fun mix(s: Int, dc: Int) = ((s * a + dc * da * (1 - a)) / oa).toInt().coerceIn(0, 255)
            out[i] = ((oa * 255).toInt().coerceIn(0, 255) shl 24) or (mix(sr, (d shr 16) and 0xFF) shl 16) or
                (mix(sg, (d shr 8) and 0xFF) shl 8) or mix(sb, d and 0xFF)
        }
    }

    /** CSS colour names a model may write. */
    private val NAMED: Map<String, Int> = mapOf(
        "black" to 0x000000, "white" to 0xFFFFFF, "red" to 0xFF0000, "green" to 0x008000, "lime" to 0x00FF00, "blue" to 0x0000FF,
        "yellow" to 0xFFFF00, "orange" to 0xFFA500, "purple" to 0x800080, "pink" to 0xFFC0CB, "brown" to 0xA52A2A,
        "gray" to 0x808080, "grey" to 0x808080, "silver" to 0xC0C0C0, "gold" to 0xFFD700, "navy" to 0x000080, "teal" to 0x008080,
        "cyan" to 0x00FFFF, "aqua" to 0x00FFFF, "magenta" to 0xFF00FF, "fuchsia" to 0xFF00FF, "maroon" to 0x800000,
        "olive" to 0x808000, "beige" to 0xF5F5DC, "tan" to 0xD2B48C, "khaki" to 0xF0E68C, "coral" to 0xFF7F50,
        "salmon" to 0xFA8072, "crimson" to 0xDC143C, "darkgreen" to 0x006400, "darkblue" to 0x00008B, "darkred" to 0x8B0000,
        "lightblue" to 0xADD8E6, "lightgreen" to 0x90EE90, "lightgray" to 0xD3D3D3, "lightgrey" to 0xD3D3D3,
        "darkgray" to 0xA9A9A9, "darkgrey" to 0xA9A9A9, "skyblue" to 0x87CEEB, "orangered" to 0xFF4500, "tomato" to 0xFF6347,
        "chocolate" to 0xD2691E, "sienna" to 0xA0522D, "peru" to 0xCD853F, "wheat" to 0xF5DEB3, "ivory" to 0xFFFFF0,
        "violet" to 0xEE82EE, "indigo" to 0x4B0082, "turquoise" to 0x40E0D0, "forestgreen" to 0x228B22,
        "saddlebrown" to 0x8B4513, "goldenrod" to 0xDAA520, "darkorange" to 0xFF8C00, "hotpink" to 0xFF69B4,
        "deeppink" to 0xFF1493, "lightpink" to 0xFFB6C1, "steelblue" to 0x4682B4, "royalblue" to 0x4169E1,
        "dodgerblue" to 0x1E90FF, "lightyellow" to 0xFFFFE0, "lawngreen" to 0x7CFC00, "limegreen" to 0x32CD32,
        "seagreen" to 0x2E8B57, "darkslategray" to 0x2F4F4F, "dimgray" to 0x696969, "slategray" to 0x708090,
        "whitesmoke" to 0xF5F5F5, "snow" to 0xFFFAFA, "cornflowerblue" to 0x6495ED, "firebrick" to 0xB22222,
        "peachpuff" to 0xFFDAB9, "darkviolet" to 0x9400D3, "plum" to 0xDDA0DD, "orchid" to 0xDA70D6, "navajowhite" to 0xFFDEAD,
        "burlywood" to 0xDEB887, "rosybrown" to 0xBC8F8F, "darkkhaki" to 0xBDB76B, "yellowgreen" to 0x9ACD32,
        "olivedrab" to 0x6B8E23, "mediumseagreen" to 0x3CB371, "lightskyblue" to 0x87CEFA, "deepskyblue" to 0x00BFFF,
        "midnightblue" to 0x191970, "lightcoral" to 0xF08080, "indianred" to 0xCD5C5C, "mistyrose" to 0xFFE4E1,
        "lavender" to 0xE6E6FA, "linen" to 0xFAF0E6, "moccasin" to 0xFFE4B5, "bisque" to 0xFFE4C4, "cornsilk" to 0xFFF8DC,
        "lemonchiffon" to 0xFFFACD, "palegreen" to 0x98FB98, "darkcyan" to 0x008B8B, "cadetblue" to 0x5F9EA0
    )
}
