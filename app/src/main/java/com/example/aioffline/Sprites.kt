package com.example.aioffline

import java.io.File

/**
 * A05.41 "Xưởng đồ họa" (Tín: "làm studio như Godot để có thể làm đồ họa cho game", "game làm ra còn quá xấu"):
 * a pixel picture (16×16 or 32×32, one or more frames) drawn by hand or by the AI. Games draw it as SPRITES.<name>.
 * [frames] hold palette indices (0 = transparent), row by row.
 */
internal class Sprite(val name: String, val size: Int, val frames: List<IntArray>, val note: String = "", val palette: List<Int> = Sprites.PALETTE) {
    override fun equals(other: Any?): Boolean = other is Sprite && name == other.name && size == other.size && note == other.note &&
        palette == other.palette && frames.size == other.frames.size && frames.indices.all { frames[it].contentEquals(other.frames[it]) }
    override fun hashCode(): Int = name.hashCode() * 31 + size

    /** How the games and the AI know it: the note, else the name in words. */
    fun label(): String = note.ifBlank { name.replace('_', ' ') }
}

internal object Sprites {
    /** Frame text: one character per pixel, its palette index. */
    const val ALPHABET = "0123456789abcdefghijklmnopqrstuv"
    val NAME = Regex("[a-z][a-z0-9_]{0,23}")
    /** A05.43: up to 100×100 (Tín: "nâng lên 100x100"); the editor zooms for the big ones. */
    val SIZES = listOf(16, 32, 64, 100)
    const val MAX_FRAMES = 8

    /**
     * Our palette: 0 transparent, then 15 colours that match the games' look (bright on a dark page).
     * A05.43: 16 more (light and dark of each, for 100×100 pictures); the first 16 are unchanged, so old pictures keep theirs.
     */
    val PALETTE: List<Int> = listOf(
        0x00000000, 0xFF0B1220.toInt(), 0xFFFFFFFF.toInt(), 0xFF94A3B8.toInt(), 0xFF475569.toInt(), 0xFFEF4444.toInt(),
        0xFFF97316.toInt(), 0xFFFACC15.toInt(), 0xFF22C55E.toInt(), 0xFF15803D.toInt(), 0xFF38BDF8.toInt(), 0xFF1D4ED8.toInt(),
        0xFFF9A8D4.toInt(), 0xFFA16207.toInt(), 0xFFFDE68A.toInt(), 0xFF7F1D1D.toInt(),
        0xFF1F2937.toInt(), 0xFFE5E7EB.toInt(), 0xFFFCA5A5.toInt(), 0xFFB91C1C.toInt(), 0xFFFDBA74.toInt(), 0xFFC2410C.toInt(),
        0xFFFEF08A.toInt(), 0xFF86EFAC.toInt(), 0xFF14532D.toInt(), 0xFFA5F3FC.toInt(), 0xFF0E7490.toInt(), 0xFF1E3A8A.toInt(),
        0xFF8B5CF6.toInt(), 0xFFF472B6.toInt(), 0xFFD6A77A.toInt(), 0xFF78350F.toInt()
    )
    /** The 16 colours of the A05.41 palette (the AI's 16×16 grid uses these). */
    private const val BASE_COLORS = 16
    /** The palette in words, for the AI (same order as [PALETTE], index 0 written as "."). */
    private val COLOR_NAMES = listOf("trong suốt", "đen (viền)", "trắng", "xám nhạt", "xám đậm", "đỏ", "cam", "vàng", "xanh lá",
        "xanh lá đậm", "xanh da trời", "xanh dương", "hồng", "nâu", "vàng kem (da)", "đỏ sẫm")

    fun blank(size: Int) = IntArray(size * size)

    fun encode(frame: IntArray): String = buildString(frame.size) { frame.forEach { append(ALPHABET[it.coerceIn(0, ALPHABET.length - 1)]) } }

    /** A frame from its text; missing pixels are transparent, unknown characters too. */
    fun decode(text: String, size: Int): IntArray = IntArray(size * size) { i -> text.getOrNull(i)?.let { ALPHABET.indexOf(it).coerceAtLeast(0) } ?: 0 }

    fun hex(color: Int): String {
        val rgb = String.format("#%06x", color and 0xFFFFFF)
        val a = (color ushr 24) and 0xFF
        return if (a == 0xFF) rgb else rgb + String.format("%02x", a)
    }

    fun parseColor(text: String): Int? {
        val h = text.trim().removePrefix("#")
        if (!Regex("[0-9a-fA-F]{6}([0-9a-fA-F]{2})?").matches(h)) return null
        val rgb = h.substring(0, 6).toLong(16).toInt()
        val a = if (h.length == 8) h.substring(6, 8).toInt(16) else 0xFF
        return (a shl 24) or rgb
    }

    /** A name games can use as SPRITES.<name>: "Con mèo đen!" → "con_meo_den", unique among [existing]. */
    fun nameFrom(text: String, existing: Set<String> = emptySet()): String {
        // A05.45: the words are skipped with their accents ("vẽ con chó" was named "anh": "chó" without accents is "cho", "for").
        val words = java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFC).split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.isNotEmpty() && it !in NAME_SKIP }.map { ChatIntent.fold(it).replace(Regex("[^a-z0-9]"), "") }.filter { it.isNotEmpty() }
        var base = words.joinToString("_").take(20).trim('_').ifEmpty { "anh" }
        if (!base[0].isLetter()) base = "anh_$base"
        if (base !in existing) return base
        var i = 2
        while ("${base}_$i" in existing) i++
        return "${base}_$i"
    }
    private val NAME_SKIP = setOf("vẽ", "ve", "cho", "tôi", "toi", "mình", "minh", "một", "mot", "con", "cái", "cai", "chiếc", "chiec",
        "chú", "hình", "hinh", "ảnh", "anh", "pixel", "sprite", "giúp", "giup", "hãy", "hay", "nhé", "nhe", "đi", "di", "màu", "mau",
        "quả", "trái", "thật", "rất", "dễ", "thương", "đáng", "yêu", "xinh", "đẹp", "nha", "với", "ạ", "giùm", "hộ", "tự", "ai")

    // ---- Editing (pure, so the editor and the tests share them) ----

    /** Fills the area of the same colour around (x, y) (4 directions). */
    fun fill(frame: IntArray, size: Int, x: Int, y: Int, color: Int): IntArray {
        if (x !in 0 until size || y !in 0 until size) return frame
        val target = frame[y * size + x]
        if (target == color) return frame
        val out = frame.copyOf()
        val stack = ArrayDeque<Int>()
        stack.addLast(y * size + x)
        while (stack.isNotEmpty()) {
            val i = stack.removeLast()
            if (out[i] != target) continue
            out[i] = color
            val px = i % size
            val py = i / size
            if (px > 0) stack.addLast(i - 1)
            if (px < size - 1) stack.addLast(i + 1)
            if (py > 0) stack.addLast(i - size)
            if (py < size - 1) stack.addLast(i + size)
        }
        return out
    }

    /** A05.43: the pixels on the straight line from (x0, y0) to (x1, y1) (a quick finger skips pixels between two touches). */
    fun line(x0: Int, y0: Int, x1: Int, y1: Int): List<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>()
        var x = x0; var y = y0
        val dx = kotlin.math.abs(x1 - x0); val dy = -kotlin.math.abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1; val sy = if (y0 < y1) 1 else -1
        var err = dx + dy
        while (out.size < 4000) {
            out += x to y
            if (x == x1 && y == y1) break
            val e2 = 2 * err
            if (e2 >= dy) { err += dy; x += sx }
            if (e2 <= dx) { err += dx; y += sy }
        }
        return out
    }

    /** Left ↔ right. */
    fun mirror(frame: IntArray, size: Int): IntArray = IntArray(frame.size) { i -> frame[(i / size) * size + (size - 1 - i % size)] }

    /** Twice as big (16 → 32), each pixel becomes 2×2. */
    fun scale2(frame: IntArray, size: Int): IntArray = IntArray(size * size * 4) { i ->
        val big = size * 2
        frame[((i / big) / 2) * size + (i % big) / 2]
    }

    // ---- Storage text ----

    fun write(s: Sprite): String = buildString {
        append("axt-sprite 1\n")
        append("name ").append(s.name).append('\n')
        append("size ").append(s.size).append('\n')
        if (s.note.isNotBlank()) append("note ").append(s.note.replace('\n', ' ').take(80)).append('\n')
        append("palette ").append(s.palette.joinToString(" ") { hex(it) }).append('\n')
        s.frames.forEach { append("frame ").append(encode(it)).append('\n') }
    }

    fun read(text: String): Sprite? {
        val lines = text.lines()
        if (lines.firstOrNull()?.trim() != "axt-sprite 1") return null
        fun value(key: String) = lines.firstOrNull { it.startsWith("$key ") }?.substring(key.length + 1)?.trim()
        val name = value("name")?.takeIf { NAME.matches(it) } ?: return null
        val size = value("size")?.toIntOrNull()?.takeIf { it in SIZES } ?: return null
        val palette = value("palette")?.split(' ')?.mapNotNull(::parseColor)?.takeIf { it.size in 2..ALPHABET.length }
            ?.let { if (it == PALETTE.take(BASE_COLORS)) PALETTE else it } ?: PALETTE   // A05.41 pictures get the 32 colours too
        val frames = lines.filter { it.startsWith("frame ") }.map { decode(it.substring(6).trim(), size) }
            .map { f -> IntArray(f.size) { if (f[it] < palette.size) f[it] else 0 } }.take(MAX_FRAMES)
        if (frames.isEmpty()) return null
        return Sprite(name, size, frames, value("note").orEmpty(), palette)
    }

    // ---- The AI draws ----

    /** The request for the AI: a 16×16 grid of palette characters (small models manage this; they cannot make PNGs). */
    fun drawPrompt(request: String, size: Int = 16): String {
        val colors = (0 until BASE_COLORS).joinToString("\n") { i -> (if (i == 0) "." else ALPHABET[i].toString()) + " = " + COLOR_NAMES[i] }
        return "Vẽ ảnh pixel ${size}x$size kiểu game 8-bit: \"${request.take(120)}\".\n" +
            "Bảng màu, mỗi ký tự là một ô:\n$colors\n" +
            "Trả lời đúng MỘT khối ``` gồm $size dòng, mỗi dòng đúng $size ký tự lấy trong bảng trên, không giải thích.\n" +
            "Hình to, nằm giữa, chiếm gần hết khung, nhìn là nhận ra; viền 1 bao quanh; tô màu chính; điểm sáng 2 ở phía trên bên trái, " +
            "màu đậm hơn ở phía dưới bên phải; nền là dấu chấm.\n" +
            "Ví dụ cách viết (chỉ là mẫu cách viết, không chép):\n```\n....1111....\n...177771...\n..17722771..\n...177771...\n....1111....\n```"
    }

    /** Output tokens for a drawing: rows of [size] characters and a little room. */
    fun drawTokens(size: Int = 16): Int = (size * size / 2 + 200).coerceAtMost(900)

    /**
     * A05.43: a 100×100 picture as SVG shapes (20–30 shapes are a few hundred tokens; a grid of 10 000 characters would not fit).
     * The colours are the palette's, so the picture keeps them.
     * A05.44 (Tín: "này đâu phải con mèo"): no example picture any more (Qwen copied the example's red circle instead of
     * drawing a cat). The AI first names the parts that make the thing what it is, then draws each part under its name.
     */
    fun svgPrompt(request: String, lessons: String = ""): String {
        val what = request.trim().take(120)
        return "Vẽ \"$what\" bằng SVG 100x100 làm ảnh cho game 2D, kiểu hoạt hình dễ thương, nhìn là biết ngay đó là $what.\n" +
            "Cách vẽ:\n" +
            "- Trước hết nghĩ xem $what có những bộ phận nào làm nó khác vật khác (con vật: đầu, tai, mắt, mũi, miệng, ria, thân, chân, đuôi; " +
            "đồ vật, cây cối, xe cộ: các phần chính và chi tiết riêng), rồi vẽ đủ các bộ phận đó với màu thật của chúng.\n" +
            "- Mỗi bộ phận là một hay vài hình, có ghi chú tên ngay trước nó, ví dụ <!-- tai trái -->.\n" +
            "- Vẽ phần ở sau trước, phần ở trước sau; mắt, mũi, miệng vẽ cuối cùng.\n" +
            "- Khung viewBox=\"0 0 100 100\": x tính từ trái sang phải, y từ trên xuống dưới. Hình ở giữa, chiếm gần hết khung; " +
            "con vật thì đầu to, mắt to cho dễ thương. Nền trong suốt, không vẽ nền.\n" +
            "- Màu phẳng tươi, viền #0b1220 (stroke-width từ 2 đến 4), mảng sáng phía trên bên trái, mảng tối phía dưới bên phải.\n" +
            "- Chỉ dùng circle, ellipse, rect, polygon, path, line; không chữ, không gradient, không ảnh ngoài; khoảng 12 đến 40 hình.\n" +
            "Màu nên dùng: #ef4444 đỏ, #b91c1c đỏ sẫm, #fca5a5 hồng nhạt, #f97316 cam, #c2410c cam đậm, #fdba74 cam nhạt, #facc15 vàng, " +
            "#fef08a vàng nhạt, #22c55e xanh lá, #15803d lá đậm, #38bdf8 xanh trời, #1d4ed8 xanh dương, #94a3b8 xám, #475569 xám đậm, " +
            "#a16207 nâu, #78350f nâu đậm, #fde68a da, #f9a8d4 hồng, #ffffff trắng, #0b1220 đen.\n" +
            (if (lessons.isBlank()) "" else lessons.trim() + "\n") +
            "Trả lời đúng MỘT khối ```svg, bắt đầu bằng <svg viewBox=\"0 0 100 100\" xmlns=\"http://www.w3.org/2000/svg\"> " +
            "và kết thúc bằng </svg>, không giải thích."
    }

    private val svgShape = Regex("<(circle|ellipse|rect|polygon|polyline|path|line)\\b", RegexOption.IGNORE_CASE)

    /** A05.43: how many shapes of the picture are written so far (shown while the AI draws). */
    fun shapeCount(svg: String): Int = svgShape.findAll(svg).count()

    /** Output tokens for an SVG picture (A05.44: 1500, the part names take some). */
    fun svgTokens(): Int = 1500

    /**
     * A05.43: the picture in an AI reply: SVG shapes become 100×100 pixels; a 16×16 grid of colour characters (a model that
     * answered the old way) is read too. Null when there is no picture.
     */
    fun fromReply(reply: String, name: String, note: String): Sprite? {
        SvgArt.frame(reply)?.let { return Sprite(name, SvgArt.SIZE, listOf(it), note) }
        parseDrawing(reply)?.let { return Sprite(name, 16, listOf(it), note) }
        return null
    }

    /** When the AI wrote no picture: what it wrote, short, so the user sees why. */
    fun replyHint(reply: String?): String {
        val t = reply.orEmpty().replace(Regex("\\s+"), " ").trim()
        return if (t.isEmpty()) "" else " AI viết: «" + t.take(140) + (if (t.length > 140) "…" else "") + "»"
    }

    private val fenceBody = Regex("```[\\w+-]*[ \\t]*\\r?\\n([\\s\\S]*?)(```|$)")
    private val rowNumber = Regex("""^\s*\d{1,2}\s*[|:]\s*""")

    /**
     * The drawing in an AI reply, as palette indices [size]×[size]; null when there is none (too few rows, nothing drawn).
     * Tolerates spaces between characters, numbered rows, short or long rows, and a half-size drawing (scaled up).
     */
    fun parseDrawing(reply: String, size: Int = 16): IntArray? {
        val rows = rows(reply, size)
        if (rows.size < 4) return null
        val wide = rows.maxOf { it.length }
        val half = size / 2
        val grid: IntArray
        if (rows.size <= half && wide <= half) {
            grid = scale2(toGrid(rows, half), half)
        } else {
            if (rows.size < half) return null
            grid = toGrid(rows, size)
        }
        val drawn = grid.count { it != 0 }
        return grid.takeIf { drawn >= 6 }
    }

    private const val ROW_CHARS = ".0123456789abcdef-_"

    /** The rows of colour characters in a reply (the fence body, or the whole reply while it is still being written). */
    private fun rows(reply: String, size: Int): List<String> {
        val body = fenceBody.find(reply)?.groupValues?.get(1) ?: reply
        return body.lines().map { raw ->
            val line = raw.trimEnd()
            val unnumbered = if (rowNumber.containsMatchIn(line) && line.replace(" ", "").length > size) line.replace(rowNumber, "") else line
            unnumbered.replace(" ", "").replace("\t", "").lowercase()
        }.filter { row -> row.length >= 4 && row.count { it in ROW_CHARS } >= row.length * 0.9 }
    }

    /** A05.42: the drawing so far, for the chat (a ```sprite block of rows; the picture fills in as the AI writes). */
    fun liveRows(reply: String, size: Int = 16): String = rows(reply, size).take(size).joinToString("\n") { it.take(size) }

    /** A ```sprite block's picture: a saved sprite (axt-sprite text) or rows of colour characters (also a half-written drawing). */
    fun blockPicture(code: String, size: Int = 16): Sprite? {
        if (code.trimStart().startsWith("axt-sprite")) return read(code)
        val rows = rows(code, size)
        if (rows.isEmpty()) return null
        return Sprite("ve", size, listOf(toGrid(rows, size)), "${rows.size.coerceAtMost(size)}/$size")
    }

    private val spriteBlock = Regex("```sprite[ \\t]*\\r?\\n[\\s\\S]*?(```|$)")

    /** The chat history for the AI: a picture block is just "[ảnh pixel]" (it would fill a small model's context). */
    fun stripBlocks(text: String): String = if ("```sprite" !in text) text else text.replace(spriteBlock, "[ảnh pixel]")

    private fun toGrid(rows: List<String>, size: Int): IntArray {
        val out = IntArray(size * size)
        rows.take(size).forEachIndexed { y, row ->
            row.take(size).forEachIndexed { x, ch -> out[y * size + x] = if (ch in "123456789abcdef") ALPHABET.indexOf(ch) else 0 }
        }
        return out
    }

    // ---- Games use them ----

    private val reference = Regex("""\bSPRITES\s*(?:\.\s*([A-Za-z_]\w*)|\[\s*['"]([A-Za-z_]\w*)['"]\s*])""")

    /** Names a game asks for as SPRITES.x or SPRITES['x']. */
    fun referenced(html: String): Set<String> = reference.findAll(html).map { it.groupValues[1].ifEmpty { it.groupValues[2] } }.toSet()

    /** The pictures a game needs: those it names (also inside strings, for SPRITES[name]). */
    fun used(html: String, sprites: List<Sprite>): List<Sprite> =
        if ("SPRITES" !in html) emptyList() else sprites.filter { Regex("\\b${it.name}\\b").containsMatchIn(html) }

    /**
     * One line of JavaScript, run before the game: SPRITES.<name> is a canvas of the first frame (drawImage takes it at once,
     * no loading), SPRITES.<name>.frames all frames. One line, so the game's line numbers in errors do not move.
     */
    fun script(sprites: List<Sprite>): String {
        val data = sprites.joinToString(",", "{", "}") { s ->
            val pal = s.palette.joinToString(",", "[", "]") { c -> "[${(c shr 16) and 0xFF},${(c shr 8) and 0xFF},${c and 0xFF},${(c ushr 24) and 0xFF}]" }
            "\"${s.name}\":{\"s\":${s.size},\"p\":$pal,\"f\":${s.frames.joinToString(",", "[", "]") { "\"${encode(it)}\"" }}}"
        }
        return "<script>/*axt-sprites*/(function(){var D=$data,A=\"$ALPHABET\",S={};for(var k in D){var d=D[k],n=d.s,p=d.p,fr=[];" +
            "for(var f=0;f<d.f.length;f++){var c=document.createElement('canvas');c.width=c.height=n;var x=c.getContext('2d')," +
            "im=x.createImageData(n,n),q=im.data,t=d.f[f];for(var i=0;i<n*n;i++){var v=A.indexOf(t.charAt(i));if(v<=0||v>=p.length)continue;" +
            "var o=p[v];q[i*4]=o[0];q[i*4+1]=o[1];q[i*4+2]=o[2];q[i*4+3]=o[3]}x.putImageData(im,0,0);fr.push(c)}" +
            "fr[0].frames=fr;S[k]=fr[0]}window.SPRITES=S})();</script>"
    }

    /** The game with the pictures it uses (put in when it is played or checked; the saved file stays short). */
    fun inject(html: String, sprites: List<Sprite>): String {
        val use = used(html, sprites)
        if (use.isEmpty()) return html
        val at = (Regex("(?i)<head[^>]*>").find(html) ?: Regex("(?i)<html[^>]*>").find(html))?.range?.last?.plus(1) ?: 0
        return html.substring(0, at) + script(use) + html.substring(at)
    }

    /**
     * For the game prompt: which pictures exist and how to draw them (full list for a new game).
     * A05.42: [prefer] (pictures that fit the request, or the one just drawn) come first and are named as the ones to use.
     */
    fun promptList(sprites: List<Sprite>, prefer: List<Sprite> = emptyList(), limit: Int = 16): String {
        if (sprites.isEmpty() && prefer.isEmpty()) return ""
        val first = prefer.distinctBy { it.name }
        val all = (first + sprites.filter { s -> first.none { it.name == s.name } }).take(limit)
        val items = all.joinToString("; ") { s ->
            "SPRITES.${s.name} = ${s.label()}" + listOfNotNull("${s.size}×${s.size}", if (s.frames.size > 1) "${s.frames.size} khung" else null)
                .joinToString(", ", " (", ")")
        }
        val use = if (first.isEmpty()) "" else " Nên dùng: " + first.take(6).joinToString(", ") { "SPRITES.${it.name} cho ${it.label()}" } + "."
        return "Ảnh pixel có sẵn trong app (đã nạp sẵn, không cần tải, không phải ảnh ngoài): $items." + use + " " +
            "Dùng ảnh hợp với game thay cho hình vẽ tay: ctx.drawImage(SPRITES.ten, x, y, rộng, cao), rộng và cao 40–100px; " +
            "ảnh 16×16 hay 32×32 thì đặt ctx.imageSmoothingEnabled=false trước khi vẽ; " +
            "ảnh nhiều khung: SPRITES.ten.frames[số khung]. Ảnh không hợp thì vẽ bằng hình."
    }

    /** Words a game request uses for a starter picture ("rắn săn mồi" eats apples, "flappy" is a bird…). */
    private val HINTS = listOf(
        "ran" to "tao", "san moi" to "tao", "trai cay" to "tao", "hoa qua" to "tao", "flappy" to "chim", "vu tru" to "tau",
        "phi thuyen" to "tau", "may bay" to "tau", "space" to "tau", "ban sung" to "tau", "pha gach" to "gach", "breakout" to "gach",
        "xep gach" to "gach", "tien" to "dong_xu", "coin" to "dong_xu", "nhat xu" to "dong_xu", "mang" to "tim", "mario" to "nhan_vat",
        "nhay" to "nhan_vat", "platform" to "nhan_vat", "meo" to "chuot", "do min" to "bom", "thien thach" to "thien_thach",
        "sao bang" to "sao", "ngoi sao" to "sao")
    private val REQUEST_SKIP = setOf("game", "games", "tro", "choi", "lam", "tao", "viet", "cho", "mot", "con", "cai", "va", "co",
        "de", "dung", "anh", "hinh", "ve", "voi", "nhe", "di", "moi", "khac", "html", "web", "dep", "hon", "the", "nay", "trong", "la")

    /** A05.42: the pictures that fit a game request (its words in their names or notes, or a known game kind), best first. */
    fun relevant(request: String, sprites: List<Sprite>): List<Sprite> {
        val folded = ChatIntent.fold(request)
        val words = folded.split(Regex("[^a-z0-9]+")).filter { it.length >= 2 && it !in REQUEST_SKIP }.toSet()
        val hinted = HINTS.filter { (k, _) -> Regex("\\b$k\\b").containsMatchIn(folded) }.map { it.second }.toSet()
        return sprites.map { s ->
            val own = (s.name.split('_') + ChatIntent.fold(s.note).split(Regex("[^a-z0-9]+"))).filter { it.length >= 2 && it !in REQUEST_SKIP }.toSet()
            s to (own.count { it in words } * 2 + (if (s.name in hinted) 3 else 0))
        }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    }

    /** For changes and fixes (the file is long, the context small): only the names. */
    fun promptNames(sprites: List<Sprite>): String =
        if (sprites.isEmpty()) "" else "Ảnh có sẵn (ctx.drawImage(SPRITES.ten, x, y, rộng, cao)): " +
            sprites.take(16).joinToString(", ") { "SPRITES.${it.name}" + if (it.frames.size > 1) " (${it.frames.size} khung)" else "" } + "."

    /** A request that is about pictures ("dùng ảnh", "đẹp hơn", "nhân vật"…): the change prompt then lists them. */
    fun wantsArt(text: String): Boolean =
        Regex("""\b(anh|hinh anh|sprite|sprites|do hoa|dep|xau|nhan vat|pixel|hinh ve)\b""").containsMatchIn(ChatIntent.fold(text))

    /** Static check: pictures the game asks for that are not in the studio. */
    fun missing(html: String, names: Set<String>): List<String> = (referenced(html) - names).sorted()

    // ---- Starter pictures (drawn for this app) ----

    private class Starter(val name: String, val note: String, val frames: List<String>)

    /** A05.41's 16×16 starters: kept only to recognise unchanged ones, which A05.43 replaces with the 100×100 ones. */
    private val LEGACY = listOf(
        Starter("tim", "trái tim (mạng sống)", listOf("00000000000000000000000000000000001111000011110001555510015555101552255115555551152555555555555115555555555555f11555555555555ff10155555555555f10001555555555f10000015555555f10000000155555f10000000001555f10000000000015f100000000000001100000000000000000000000")),
        Starter("dong_xu", "đồng xu vàng đang xoay", listOf("0000000000000000000001111110000000001777776100000001726666661000001722777766610001722776677666100176777667776610017677766777661001767776677766100176777667776610017667766776661000176677776661000001766666661000000016666661000000000111111000000000000000000000", "0000000000000000000000011000000000000017610000000000017776100000000001277610000000000127661000000000172767610000000017776761000000001777676100000000177766610000000001776610000000000177761000000000017766100000000000166100000000000001100000000000000000000000")),
        Starter("sao", "ngôi sao vàng (điểm thưởng)", listOf("0000000000000000000000000000000000000001100000000000000210000000000000126100000000000022610000001111117776111111016777777776661000117777776611000000177777610000000017777761000000001766776100000000166116610000000011100111000000011000000110000000000000000000")),
        Starter("tao", "quả táo đỏ (trái cây)", listOf("000000000000000000000000d888900000000000d88900000000000d0000000000000111111000000001155555f11000001552555555f100001522555555f100001525555555f1000155555555555f10015555555555ff10001555555555f10000155555555ff1000001ff55ffff10000000111ff11100000000000110000000")),
        Starter("bom", "quả bom ngòi đang cháy", listOf("00000000000072600000000000dd770000000001310006000000000333000000000001111110000000001344444100000001234444441000001434444444410000144444444441000014444444444100001444444444410000144444444441000014444444444100000144444444100000001444444100000000011111100000", "00000000000067000000000000dd600000000001310000000000000333000000000001111110000000001344444100000001234444441000001434444444410000144444444441000014444444444100001444444444410000144444444441000014444444444100000144444444100000001444444100000000011111100000")),
        Starter("tau", "tàu vũ trụ hướng lên, lửa phụt", listOf("0000000000000000000000011000000000000001100000000000002341000000000000234100000000000122a4100000000001aaaa1000000000013ab410000000001333b341000000015333333f10000015f4444435f10001fff111111fff101f11100000011110110000666600001000000007700000000000000660000000", "0000000000000000000000011000000000000001100000000000002341000000000000234100000000000122a4100000000001aaaa1000000000013ab410000000001333b341000000015333333f10000015f4444435f10001fff111111fff101f11100000011110110000677600001000000006600000000000000000000000")),
        Starter("thien_thach", "thiên thạch xám", listOf("0000000000000000000000000000000000000011110000000000114441110000000133444433110000143334444111000144441444444110011444444444411000014444444441100114444443341110001444444414110000114444441111000001111141111000000101111110000000000000010000000000000000000000")),
        Starter("chim", "chú chim vàng bay sang phải, vỗ cánh", listOf("00000000000000000000000000000000000000000000000000000110000000000000016100000000000116661110000000176666722100000016666672161000017666666776100001777eee77766110001eeeeeee661000001eeeeeee610000000111ee11100000000000110000000000000000000000000000000000000000", "000000000000000000000000000000000000000000000000000000000000000000000011000000000001117611100000001777777221000000177777721610000177777777761000017666666776611000166666ee661000001e666eee6100000001666e11100000000011110000000000000010000000000000000000000000")),
        Starter("chuot", "mặt chú chuột xám (đập chuột)", listOf("00000000000000000011100000011100013341000013341001ccc410013ccc1001ccc341133ccc10013cc333333cc410011333333334411000013333333410000013423334234100001341333413410000133333333341000014433cc33441000001433444441000000011444411000000000011110000000000000000000000")),
        Starter("gio", "cái giỏ hứng đồ", listOf("00000000000000000000000dd000000000000dd00dd000000000d000000d0000000d00000000d00000d0000000000d0000d0000000000d00166666666666666101ddeddeddedde1001deddeddedded1001eddeddeddedd10001deddeddedd100001eddeddedde100001ddeddedded10000111111111111000000000000000000")),
        Starter("gach", "viên gạch đỏ (tường, ô gạch)", listOf("3333333333333333555536555555365555553555555535555555355555553555ffff3fffffff3fff33333333333333333655555536555555355555553555555535555555355555553fffffff3fffffff3333333333333333555536555555365555553555555535555555355555553555ffff3fffffff3fff3333333333333333")),
        Starter("nhan_vat", "nhân vật nhỏ đang đi", listOf("000000000000000000001111111100000001dddddddd10000001eeeeeeee10000001eeeeeeee10000001ee1ee1ee100000001eeeeee1000000001ee55ee100000011aaaaaaaa1100001aaaaaaaaaa1000011aaaaaaaa110000101aaaaaa1010000001bb11bb10000000014100141000000001410011110000001111000000000", "000000000000000000001111111100000001dddddddd10000001eeeeeeee10000001eeeeeeee10000001ee1ee1ee100000001eeeeee1000000001ee55ee100000011aaaaaaaa1100001aaaaaaaaaa1000011aaaaaaaa110000101aaaaaa1010000001bb11bb10000000014100141000000011110014100000000000001111000")),
    )

    val legacyStarters: List<Sprite> get() = LEGACY.map { s -> Sprite(s.name, 16, s.frames.map { decode(it, 16) }, s.note) }

    /**
     * A05.43 (Tín: "nâng lên 100x100"): the starters at 100×100, drawn for this app as SVG shapes in the palette's colours
     * (an outline, a light and a dark side) and turned into pixels on first use.
     */
    private val HD = listOf(
        Starter("tim", "trái tim (mạng sống)", listOf(
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg"><path d="M50 88 C44 82 8 60 8 34 C8 18 20 8 33 8 C42 8 47 13 50 19 C53 13 58 8 67 8 C80 8 92 18 92 34 C92 60 56 82 50 88 Z" fill="#ef4444"/><path d="M50 88 C56 82 92 60 92 34 C92 26 89 19 84 14 C87 22 87 29 86 35 C82 57 60 76 50 82 Z" fill="#b91c1c"/><ellipse cx="28" cy="28" rx="11" ry="7" transform="rotate(-40 28 28)" fill="#fca5a5"/><rect x="21" y="21" width="7" height="7" fill="#ffffff"/><path d="M50 88 C44 82 8 60 8 34 C8 18 20 8 33 8 C42 8 47 13 50 19 C53 13 58 8 67 8 C80 8 92 18 92 34 C92 60 56 82 50 88 Z" fill="none" stroke="#0b1220" stroke-width="4"/></svg>"""
        )),
        Starter("dong_xu", "đồng xu vàng đang xoay", listOf(
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg"><circle cx="50" cy="50" r="42" fill="#facc15"/><path d="M78 20 A42 42 0 0 1 20 78 A38 38 0 0 0 78 20 Z" fill="#f97316"/><circle cx="50" cy="50" r="30" fill="none" stroke="#a16207" stroke-width="4"/><rect x="43" y="30" width="14" height="40" rx="3" fill="#a16207"/><rect x="43" y="30" width="6" height="40" rx="2" fill="#fde68a"/><path d="M17 44 A34 34 0 0 1 44 16" fill="none" stroke="#fef08a" stroke-width="5"/><circle cx="50" cy="50" r="42" fill="none" stroke="#0b1220" stroke-width="4"/></svg>""",
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg"><ellipse cx="55" cy="50" rx="17" ry="42" fill="#a16207"/><ellipse cx="47" cy="50" rx="17" ry="42" fill="#facc15"/><rect x="44" y="30" width="7" height="40" rx="2" fill="#a16207"/><path d="M36 34 A15 38 0 0 1 44 14" fill="none" stroke="#fef08a" stroke-width="4"/><path d="M47 8 L55 8 A17 42 0 0 1 55 92 L47 92" fill="none" stroke="#0b1220" stroke-width="4"/><ellipse cx="47" cy="50" rx="17" ry="42" fill="none" stroke="#0b1220" stroke-width="4"/></svg>"""
        )),
        Starter("sao", "ngôi sao vàng (điểm thưởng)", listOf(
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg"><polygon points="50.0,8.0 61.8,37.8 93.7,39.8 69.0,60.2 77.0,91.2 50.0,74.0 23.0,91.2 31.0,60.2 6.3,39.8 38.2,37.8" fill="#facc15"/><polygon points="50.0,54.0 50.0,8.0 61.8,37.8" fill="#f97316"/><polygon points="50.0,54.0 93.7,39.8 69.0,60.2" fill="#f97316"/><polygon points="50.0,54.0 77.0,91.2 50.0,74.0" fill="#f97316"/><polygon points="50.0,54.0 23.0,91.2 31.0,60.2" fill="#f97316"/><polygon points="50.0,54.0 6.3,39.8 38.2,37.8" fill="#f97316"/><polygon points="50.0,54.0 6.3,39.8 50.0,8.0" fill="#fef08a"/><polygon points="50.0,8.0 61.8,37.8 93.7,39.8 69.0,60.2 77.0,91.2 50.0,74.0 23.0,91.2 31.0,60.2 6.3,39.8 38.2,37.8" fill="none" stroke="#0b1220" stroke-width="4"/></svg>"""
        )),
        Starter("tao", "quả táo đỏ (trái cây)", listOf(
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg"><path d="M50 30 C42 21 18 20 12 42 C6 64 24 93 42 91 C46 90 48 88 50 88 C52 88 54 90 58 91 C76 93 94 64 88 42 C82 20 58 21 50 30 Z" fill="#ef4444"/><path d="M58 91 C76 93 94 64 88 42 C86 34 82 28 77 25 C83 35 85 48 82 60 C78 75 68 86 58 91 Z" fill="#b91c1c"/><ellipse cx="29" cy="45" rx="7" ry="12" transform="rotate(25 29 45)" fill="#fca5a5"/><rect x="25" y="36" width="5" height="7" fill="#ffffff"/><path d="M50 30 C42 21 18 20 12 42 C6 64 24 93 42 91 C46 90 48 88 50 88 C52 88 54 90 58 91 C76 93 94 64 88 42 C82 20 58 21 50 30 Z" fill="none" stroke="#0b1220" stroke-width="4"/><path d="M48 31 C48 22 50 15 55 8 L60 11 C56 17 54 23 54 31 Z" fill="#a16207" stroke="#0b1220" stroke-width="3"/><path d="M56 20 C62 8 76 6 86 10 C80 22 66 26 56 20 Z" fill="#22c55e" stroke="#0b1220" stroke-width="3"/><path d="M60 19 C68 15 76 12 83 11" fill="none" stroke="#15803d" stroke-width="2"/></svg>"""
        )),
        Starter("bom", "quả bom ngòi đang cháy", listOf(
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg"><circle cx="44" cy="60" r="34" fill="#1f2937"/><path d="M66 34 A34 34 0 0 1 30 91 A40 40 0 0 0 66 34 Z" fill="#0b1220"/><ellipse cx="31" cy="47" rx="11" ry="7" transform="rotate(-40 31 47)" fill="#475569"/><rect x="26" y="41" width="5" height="5" fill="#94a3b8"/><circle cx="44" cy="60" r="34" fill="none" stroke="#0b1220" stroke-width="4"/><rect x="56" y="22" width="18" height="15" rx="3" transform="rotate(42 65 29)" fill="#475569" stroke="#0b1220" stroke-width="3"/><path d="M70 22 C72 14 78 10 84 12" fill="none" stroke="#a16207" stroke-width="4"/><polygon points="96.0,12.0 89.3,14.5 90.5,21.5 85.0,17.0 79.5,21.5 80.7,14.5 74.0,12.0 80.7,9.5 79.5,2.5 85.0,7.0 90.5,2.5 89.3,9.5" fill="#f97316"/><polygon points="90.2,15.0 86.5,14.6 85.0,18.1 83.5,14.6 79.8,15.0 82.0,12.0 79.8,9.0 83.5,9.4 85.0,5.9 86.5,9.4 90.2,9.0 88.0,12.0" fill="#facc15"/><circle cx="85" cy="12" r="2.0" fill="#ffffff"/></svg>""",
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg"><circle cx="44" cy="60" r="34" fill="#1f2937"/><path d="M66 34 A34 34 0 0 1 30 91 A40 40 0 0 0 66 34 Z" fill="#0b1220"/><ellipse cx="31" cy="47" rx="11" ry="7" transform="rotate(-40 31 47)" fill="#475569"/><rect x="26" y="41" width="5" height="5" fill="#94a3b8"/><circle cx="44" cy="60" r="34" fill="none" stroke="#0b1220" stroke-width="4"/><rect x="56" y="22" width="18" height="15" rx="3" transform="rotate(42 65 29)" fill="#475569" stroke="#0b1220" stroke-width="3"/><path d="M70 22 C72 14 78 10 84 12" fill="none" stroke="#a16207" stroke-width="4"/><polygon points="92.7,14.1 87.8,14.8 87.1,19.7 84.0,15.9 79.3,17.7 81.1,13.0 77.3,9.9 82.2,9.2 82.9,4.3 86.0,8.1 90.7,6.3 88.9,11.0" fill="#f97316"/><polygon points="88.1,15.1 85.6,14.3 83.9,16.3 83.3,13.7 80.7,13.1 82.7,11.4 81.9,8.9 84.4,9.7 86.1,7.7 86.7,10.3 89.3,10.9 87.3,12.6" fill="#facc15"/><circle cx="85" cy="12" r="1.4" fill="#ffffff"/></svg>"""
        )),
        Starter("tau", "tàu vũ trụ hướng lên, lửa phụt", listOf(
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg"><path d="M38 76 L62 76 L58 90 L50 98 L42 90 Z" fill="#f97316" stroke="#0b1220" stroke-width="3"/><path d="M44 78 L56 78 L53 87 L50 91 L47 87 Z" fill="#facc15"/><polygon points="34,50 12,74 12,86 34,78" fill="#ef4444" stroke="#0b1220" stroke-width="4"/><polygon points="66,50 88,74 88,86 66,78" fill="#b91c1c" stroke="#0b1220" stroke-width="4"/><path d="M50 6 C62 20 66 40 66 60 L66 78 L34 78 L34 60 C34 40 38 20 50 6 Z" fill="#e5e7eb"/><path d="M50 6 C62 20 66 40 66 60 L66 78 L56 78 L56 60 C56 40 55 22 50 6 Z" fill="#94a3b8"/><path d="M50 6 C56 13 60 20 62 28 L38 28 C40 20 44 13 50 6 Z" fill="#ef4444"/><circle cx="50" cy="47" r="9" fill="#38bdf8" stroke="#0b1220" stroke-width="3"/><rect x="45" y="42" width="4" height="4" fill="#a5f3fc"/><path d="M50 6 C62 20 66 40 66 60 L66 78 L34 78 L34 60 C34 40 38 20 50 6 Z" fill="none" stroke="#0b1220" stroke-width="4"/></svg>""",
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg"><path d="M39 76 L61 76 L57 86 L50 92 L43 86 Z" fill="#f97316" stroke="#0b1220" stroke-width="3"/><path d="M45 78 L55 78 L52 84 L50 86 L48 84 Z" fill="#fef08a"/><polygon points="34,50 12,74 12,86 34,78" fill="#ef4444" stroke="#0b1220" stroke-width="4"/><polygon points="66,50 88,74 88,86 66,78" fill="#b91c1c" stroke="#0b1220" stroke-width="4"/><path d="M50 6 C62 20 66 40 66 60 L66 78 L34 78 L34 60 C34 40 38 20 50 6 Z" fill="#e5e7eb"/><path d="M50 6 C62 20 66 40 66 60 L66 78 L56 78 L56 60 C56 40 55 22 50 6 Z" fill="#94a3b8"/><path d="M50 6 C56 13 60 20 62 28 L38 28 C40 20 44 13 50 6 Z" fill="#ef4444"/><circle cx="50" cy="47" r="9" fill="#38bdf8" stroke="#0b1220" stroke-width="3"/><rect x="45" y="42" width="4" height="4" fill="#a5f3fc"/><path d="M50 6 C62 20 66 40 66 60 L66 78 L34 78 L34 60 C34 40 38 20 50 6 Z" fill="none" stroke="#0b1220" stroke-width="4"/></svg>"""
        )),
        Starter("thien_thach", "thiên thạch xám", listOf(
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg"><polygon points="50,8 67,11 81,21 91,38 90,57 82,74 66,88 46,91 27,84 13,68 9,48 16,29 31,14" fill="#475569"/><polygon points="90,57 82,74 66,88 46,91 27,84 40,84 60,80 76,68 86,50" fill="#1f2937"/><polygon points="31,14 50,8 60,10 42,18 26,32 18,48 13,48 16,29" fill="#94a3b8"/><ellipse cx="60" cy="38" rx="11" ry="9" fill="#1f2937"/><path d="M50 36 A11 9 0 0 1 70 34" fill="none" stroke="#94a3b8" stroke-width="3"/><ellipse cx="34" cy="60" rx="8" ry="7" fill="#1f2937"/><path d="M27 58 A8 7 0 0 1 41 57" fill="none" stroke="#94a3b8" stroke-width="2"/><ellipse cx="62" cy="68" rx="6" ry="5" fill="#0b1220"/><polygon points="50,8 67,11 81,21 91,38 90,57 82,74 66,88 46,91 27,84 13,68 9,48 16,29 31,14" fill="none" stroke="#0b1220" stroke-width="4"/></svg>"""
        )),
        Starter("chim", "chú chim vàng bay sang phải, vỗ cánh", listOf(
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg"><polygon points="18,50 4,40 6,62" fill="#f97316" stroke="#0b1220" stroke-width="3"/><ellipse cx="46" cy="56" rx="32" ry="28" fill="#facc15"/><path d="M76 66 A32 28 0 0 1 22 76 A36 30 0 0 0 76 66 Z" fill="#f97316"/><ellipse cx="54" cy="68" rx="18" ry="11" fill="#fef08a"/><ellipse cx="46" cy="56" rx="32" ry="28" fill="none" stroke="#0b1220" stroke-width="4"/><polygon points="74,48 96,56 74,64" fill="#f97316" stroke="#0b1220" stroke-width="3"/><line x1="76" y1="56" x2="92" y2="56" stroke="#c2410c" stroke-width="2"/><circle cx="62" cy="42" r="10" fill="#ffffff" stroke="#0b1220" stroke-width="3"/><circle cx="65" cy="43" r="4.5" fill="#0b1220"/><rect x="62" y="39" width="3" height="3" fill="#ffffff"/><path d="M24 56 C18 34 38 26 52 46 C44 52 34 56 24 56 Z" fill="#fdba74" stroke="#0b1220" stroke-width="3"/></svg>""",
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg"><polygon points="18,50 4,40 6,62" fill="#f97316" stroke="#0b1220" stroke-width="3"/><ellipse cx="46" cy="56" rx="32" ry="28" fill="#facc15"/><path d="M76 66 A32 28 0 0 1 22 76 A36 30 0 0 0 76 66 Z" fill="#f97316"/><ellipse cx="54" cy="68" rx="18" ry="11" fill="#fef08a"/><ellipse cx="46" cy="56" rx="32" ry="28" fill="none" stroke="#0b1220" stroke-width="4"/><polygon points="74,48 96,56 74,64" fill="#f97316" stroke="#0b1220" stroke-width="3"/><line x1="76" y1="56" x2="92" y2="56" stroke="#c2410c" stroke-width="2"/><circle cx="62" cy="42" r="10" fill="#ffffff" stroke="#0b1220" stroke-width="3"/><circle cx="65" cy="43" r="4.5" fill="#0b1220"/><rect x="62" y="39" width="3" height="3" fill="#ffffff"/><path d="M22 58 C12 80 36 88 48 64 C40 60 30 58 22 58 Z" fill="#fdba74" stroke="#0b1220" stroke-width="3"/></svg>"""
        )),
        Starter("chuot", "mặt chú chuột xám (đập chuột)", listOf(
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg"><circle cx="24" cy="30" r="19" fill="#94a3b8" stroke="#0b1220" stroke-width="4"/><circle cx="76" cy="30" r="19" fill="#94a3b8" stroke="#0b1220" stroke-width="4"/><circle cx="24" cy="30" r="10" fill="#f9a8d4"/><circle cx="76" cy="30" r="10" fill="#f9a8d4"/><ellipse cx="50" cy="60" rx="34" ry="30" fill="#94a3b8"/><path d="M84 60 A34 30 0 0 1 30 84 A36 34 0 0 0 84 60 Z" fill="#475569"/><ellipse cx="34" cy="44" rx="9" ry="5" transform="rotate(-30 34 44)" fill="#e5e7eb"/><ellipse cx="50" cy="60" rx="34" ry="30" fill="none" stroke="#0b1220" stroke-width="4"/><ellipse cx="38" cy="58" rx="5" ry="6" fill="#0b1220"/><ellipse cx="62" cy="58" rx="5" ry="6" fill="#0b1220"/><rect x="37" y="55" width="2" height="2" fill="#ffffff"/><rect x="61" y="55" width="2" height="2" fill="#ffffff"/><ellipse cx="50" cy="71" rx="7" ry="5" fill="#f472b6" stroke="#0b1220" stroke-width="2"/><path d="M44 80 Q50 85 56 80" fill="none" stroke="#0b1220" stroke-width="2"/><line x1="8" y1="66" x2="34" y2="70" stroke="#0b1220" stroke-width="2"/><line x1="10" y1="78" x2="34" y2="74" stroke="#0b1220" stroke-width="2"/><line x1="92" y1="66" x2="66" y2="70" stroke="#0b1220" stroke-width="2"/><line x1="90" y1="78" x2="66" y2="74" stroke="#0b1220" stroke-width="2"/></svg>"""
        )),
        Starter("gio", "cái giỏ hứng đồ", listOf(
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg"><path d="M20 50 C20 6 80 6 80 50" fill="none" stroke="#0b1220" stroke-width="12"/><path d="M20 50 C20 6 80 6 80 50" fill="none" stroke="#a16207" stroke-width="5"/><polygon points="10,52 90,52 80,92 20,92" fill="#d6a77a"/><polygon points="60,52 90,52 80,92 58,92" fill="#a16207"/><line x1="28" y1="57" x2="26" y2="88" stroke="#78350f" stroke-width="2"/><line x1="37" y1="57" x2="35" y2="88" stroke="#78350f" stroke-width="2"/><line x1="46" y1="57" x2="44" y2="88" stroke="#78350f" stroke-width="2"/><line x1="55" y1="57" x2="57" y2="88" stroke="#78350f" stroke-width="2"/><line x1="64" y1="57" x2="66" y2="88" stroke="#78350f" stroke-width="2"/><line x1="73" y1="57" x2="75" y2="88" stroke="#78350f" stroke-width="2"/><line x1="17" y1="64" x2="83" y2="64" stroke="#78350f" stroke-width="2"/><line x1="20" y1="74" x2="80" y2="74" stroke="#78350f" stroke-width="2"/><line x1="22" y1="84" x2="78" y2="84" stroke="#78350f" stroke-width="2"/><polygon points="10,52 90,52 80,92 20,92" fill="none" stroke="#0b1220" stroke-width="4"/><rect x="5" y="44" width="90" height="12" rx="4" fill="#a16207" stroke="#0b1220" stroke-width="4"/><rect x="9" y="47" width="50" height="3" fill="#d6a77a"/></svg>"""
        )),
        Starter("gach", "viên gạch đỏ (tường, ô gạch)", listOf(
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg"><rect x="0" y="0" width="100" height="100" fill="#94a3b8"/><rect x="2" y="2" width="44" height="21" fill="#ef4444"/><rect x="2" y="2" width="44" height="4" fill="#fca5a5"/><rect x="2" y="18" width="44" height="5" fill="#b91c1c"/><rect x="50" y="2" width="44" height="21" fill="#ef4444"/><rect x="50" y="2" width="44" height="4" fill="#fca5a5"/><rect x="50" y="18" width="44" height="5" fill="#b91c1c"/><rect x="98" y="2" width="2" height="21" fill="#ef4444"/><rect x="98" y="2" width="2" height="4" fill="#fca5a5"/><rect x="98" y="18" width="2" height="5" fill="#b91c1c"/><rect x="0" y="27" width="22" height="21" fill="#ef4444"/><rect x="0" y="27" width="22" height="4" fill="#fca5a5"/><rect x="0" y="43" width="22" height="5" fill="#b91c1c"/><rect x="26" y="27" width="44" height="21" fill="#ef4444"/><rect x="26" y="27" width="44" height="4" fill="#fca5a5"/><rect x="26" y="43" width="44" height="5" fill="#b91c1c"/><rect x="74" y="27" width="26" height="21" fill="#ef4444"/><rect x="74" y="27" width="26" height="4" fill="#fca5a5"/><rect x="74" y="43" width="26" height="5" fill="#b91c1c"/><rect x="2" y="52" width="44" height="21" fill="#ef4444"/><rect x="2" y="52" width="44" height="4" fill="#fca5a5"/><rect x="2" y="68" width="44" height="5" fill="#b91c1c"/><rect x="50" y="52" width="44" height="21" fill="#ef4444"/><rect x="50" y="52" width="44" height="4" fill="#fca5a5"/><rect x="50" y="68" width="44" height="5" fill="#b91c1c"/><rect x="98" y="52" width="2" height="21" fill="#ef4444"/><rect x="98" y="52" width="2" height="4" fill="#fca5a5"/><rect x="98" y="68" width="2" height="5" fill="#b91c1c"/><rect x="0" y="77" width="22" height="21" fill="#ef4444"/><rect x="0" y="77" width="22" height="4" fill="#fca5a5"/><rect x="0" y="93" width="22" height="5" fill="#b91c1c"/><rect x="26" y="77" width="44" height="21" fill="#ef4444"/><rect x="26" y="77" width="44" height="4" fill="#fca5a5"/><rect x="26" y="93" width="44" height="5" fill="#b91c1c"/><rect x="74" y="77" width="26" height="21" fill="#ef4444"/><rect x="74" y="77" width="26" height="4" fill="#fca5a5"/><rect x="74" y="93" width="26" height="5" fill="#b91c1c"/></svg>"""
        )),
        Starter("nhan_vat", "nhân vật nhỏ đang đi", listOf(
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg"><polygon points="38,68 48,68 40,90 30,88" fill="#1e3a8a" stroke="#0b1220" stroke-width="3"/><polygon points="52,68 62,68 72,86 64,90" fill="#1e3a8a" stroke="#0b1220" stroke-width="3"/><rect x="22" y="86" width="16" height="8" rx="2" fill="#78350f" stroke="#0b1220" stroke-width="3"/><rect x="62" y="86" width="16" height="8" rx="2" fill="#78350f" stroke="#0b1220" stroke-width="3"/><polygon points="34,46 24,62 30,66 38,54" fill="#fde68a" stroke="#0b1220" stroke-width="3"/><polygon points="66,46 76,58 70,64 62,54" fill="#fde68a" stroke="#0b1220" stroke-width="3"/><rect x="34" y="42" width="32" height="28" rx="4" fill="#38bdf8" stroke="#0b1220" stroke-width="4"/><rect x="54" y="44" width="10" height="24" fill="#0e7490"/><rect x="34" y="62" width="32" height="8" fill="#1e3a8a" stroke="#0b1220" stroke-width="3"/><rect x="32" y="8" width="36" height="34" rx="6" fill="#fde68a" stroke="#0b1220" stroke-width="4"/><path d="M30 22 L30 12 C30 6 36 4 50 4 C64 4 70 6 70 12 L70 18 L58 16 L44 18 Z" fill="#78350f" stroke="#0b1220" stroke-width="3"/><rect x="56" y="24" width="5" height="7" fill="#0b1220"/><rect x="40" y="24" width="5" height="7" fill="#0b1220"/><rect x="44" y="35" width="12" height="3" fill="#c2410c"/></svg>""",
            """<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg"><polygon points="40,68 50,68 48,90 40,90" fill="#1e3a8a" stroke="#0b1220" stroke-width="3"/><polygon points="50,68 60,68 60,90 52,90" fill="#1e3a8a" stroke="#0b1220" stroke-width="3"/><rect x="34" y="86" width="16" height="8" rx="2" fill="#78350f" stroke="#0b1220" stroke-width="3"/><rect x="52" y="86" width="16" height="8" rx="2" fill="#78350f" stroke="#0b1220" stroke-width="3"/><polygon points="34,46 30,66 36,68 38,54" fill="#fde68a" stroke="#0b1220" stroke-width="3"/><polygon points="66,46 70,66 64,68 62,54" fill="#fde68a" stroke="#0b1220" stroke-width="3"/><rect x="34" y="42" width="32" height="28" rx="4" fill="#38bdf8" stroke="#0b1220" stroke-width="4"/><rect x="54" y="44" width="10" height="24" fill="#0e7490"/><rect x="34" y="62" width="32" height="8" fill="#1e3a8a" stroke="#0b1220" stroke-width="3"/><rect x="32" y="8" width="36" height="34" rx="6" fill="#fde68a" stroke="#0b1220" stroke-width="4"/><path d="M30 22 L30 12 C30 6 36 4 50 4 C64 4 70 6 70 12 L70 18 L58 16 L44 18 Z" fill="#78350f" stroke="#0b1220" stroke-width="3"/><rect x="56" y="24" width="5" height="7" fill="#0b1220"/><rect x="40" y="24" width="5" height="7" fill="#0b1220"/><rect x="44" y="35" width="12" height="3" fill="#c2410c"/></svg>"""
        ))
    )

    /** A05.45: the starters' SVG frames (name, note, frames): the template library draws them too. */
    val starterSvg: List<Triple<String, String, List<String>>> get() = HD.map { Triple(it.name, it.note, it.frames) }

    val starters: List<Sprite> by lazy {
        HD.map { s -> Sprite(s.name, SvgArt.SIZE, s.frames.map { f -> SvgArt.frame(f, minPixels = 1) ?: blank(SvgArt.SIZE) }, s.note) }
    }
}

/** Pictures live in the app's private storage: sprites/<name>.sprite (text). The starters are put there once. */
internal class SpriteStore(private val root: File) {
    private companion object {
        const val STARTERS_TIME = 1_700_000_000_000L
        /** "1": A05.41's 16×16 starters were put in; "2": the 100×100 ones (A05.43). */
        const val SEED_VERSION = "2"
    }
    private fun file(name: String): File {
        require(Sprites.NAME.matches(name)) { "Tên ảnh không hợp lệ." }
        return File(root, "$name.sprite")
    }

    /** Newest first. */
    fun list(): List<Sprite> = root.listFiles { f -> f.isFile && f.name.endsWith(".sprite") }.orEmpty()
        .sortedWith(compareByDescending<File> { it.lastModified() }.thenBy { it.name })
        .mapNotNull { f -> runCatching { Sprites.read(f.readText()) }.getOrNull() }
        .distinctBy { it.name }   // A05.42: a copied file with the same name inside shows once (the newest)

    fun load(name: String): Sprite? = runCatching { file(name).takeIf { it.isFile }?.readText()?.let(Sprites::read) }.getOrNull()

    fun save(sprite: Sprite) {
        root.mkdirs()
        val f = file(sprite.name)
        val tmp = File(root, "${sprite.name}.sprite.tmp")
        tmp.writeText(Sprites.write(sprite))
        if (!tmp.renameTo(f)) { f.writeText(Sprites.write(sprite)); tmp.delete() }
    }

    fun delete(name: String) { runCatching { file(name).delete() } }

    /**
     * The starter pictures, the first time only (deleted ones stay deleted).
     * A05.43: A05.41's 16×16 starters that were not changed become the 100×100 ones (same names, so games keep working).
     */
    fun seed() {
        val marker = File(root, ".seeded")
        val version = if (marker.exists()) runCatching { marker.readText().trim() }.getOrDefault("1") else null
        if (version == SEED_VERSION) return
        root.mkdirs()
        if (version == null) {
            // Older than anything drawn later, in their own order (the list shows the newest first).
            Sprites.starters.forEachIndexed { i, s ->
                if (!file(s.name).exists()) { save(s); file(s.name).setLastModified(STARTERS_TIME - i * 1000L) }
            }
        } else {
            val old = Sprites.legacyStarters.associateBy { it.name }
            Sprites.starters.forEach { s ->
                val f = file(s.name)
                if (f.isFile && load(s.name) == old[s.name]) { val time = f.lastModified(); save(s); f.setLastModified(time) }
            }
        }
        marker.writeText(SEED_VERSION)
    }
}
