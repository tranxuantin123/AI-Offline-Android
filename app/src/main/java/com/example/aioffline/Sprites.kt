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
    val SIZES = listOf(16, 32)
    const val MAX_FRAMES = 8

    /** Our palette: 0 transparent, then 15 colours that match the games' look (bright on a dark page). */
    val PALETTE: List<Int> = listOf(
        0x00000000, 0xFF0B1220.toInt(), 0xFFFFFFFF.toInt(), 0xFF94A3B8.toInt(), 0xFF475569.toInt(), 0xFFEF4444.toInt(),
        0xFFF97316.toInt(), 0xFFFACC15.toInt(), 0xFF22C55E.toInt(), 0xFF15803D.toInt(), 0xFF38BDF8.toInt(), 0xFF1D4ED8.toInt(),
        0xFFF9A8D4.toInt(), 0xFFA16207.toInt(), 0xFFFDE68A.toInt(), 0xFF7F1D1D.toInt()
    )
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
        val words = ChatIntent.fold(text).split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() && it !in NAME_SKIP }
        var base = words.joinToString("_").take(20).trim('_').ifEmpty { "anh" }
        if (!base[0].isLetter()) base = "anh_$base"
        if (base !in existing) return base
        var i = 2
        while ("${base}_$i" in existing) i++
        return "${base}_$i"
    }
    private val NAME_SKIP = setOf("ve", "cho", "toi", "minh", "mot", "con", "cai", "chiec", "hinh", "anh", "pixel", "sprite", "giup", "hay", "nhe", "di")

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
        val palette = value("palette")?.split(' ')?.mapNotNull(::parseColor)?.takeIf { it.size in 2..ALPHABET.length } ?: PALETTE
        val frames = lines.filter { it.startsWith("frame ") }.map { decode(it.substring(6).trim(), size) }
            .map { f -> IntArray(f.size) { if (f[it] < palette.size) f[it] else 0 } }.take(MAX_FRAMES)
        if (frames.isEmpty()) return null
        return Sprite(name, size, frames, value("note").orEmpty(), palette)
    }

    // ---- The AI draws ----

    /** The request for the AI: a 16×16 grid of palette characters (small models manage this; they cannot make PNGs). */
    fun drawPrompt(request: String, size: Int = 16): String {
        val colors = PALETTE.indices.joinToString("\n") { i -> (if (i == 0) "." else ALPHABET[i].toString()) + " = " + COLOR_NAMES[i] }
        return "Vẽ ảnh pixel ${size}x$size kiểu game 8-bit: \"${request.take(120)}\".\n" +
            "Bảng màu, mỗi ký tự là một ô:\n$colors\n" +
            "Trả lời đúng MỘT khối ``` gồm $size dòng, mỗi dòng đúng $size ký tự lấy trong bảng trên, không giải thích.\n" +
            "Hình to, nằm giữa, chiếm gần hết khung, nhìn là nhận ra; viền 1 bao quanh; tô màu chính; điểm sáng 2 ở phía trên bên trái, " +
            "màu đậm hơn ở phía dưới bên phải; nền là dấu chấm.\n" +
            "Ví dụ cách viết (chỉ là mẫu cách viết, không chép):\n```\n....1111....\n...177771...\n..17722771..\n...177771...\n....1111....\n```"
    }

    /** Output tokens for a drawing: rows of [size] characters and a little room. */
    fun drawTokens(size: Int = 16): Int = (size * size / 2 + 200).coerceAtMost(900)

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
        val items = all.joinToString("; ") { s -> "SPRITES.${s.name} = ${s.label()}" + if (s.frames.size > 1) " (${s.frames.size} khung)" else "" }
        val use = if (first.isEmpty()) "" else " Nên dùng: " + first.take(6).joinToString(", ") { "SPRITES.${it.name} cho ${it.label()}" } + "."
        return "Ảnh pixel có sẵn trong app (đã nạp sẵn, không cần tải, không phải ảnh ngoài): $items." + use + " " +
            "Dùng ảnh hợp với game thay cho hình vẽ tay, vẽ to 32–64px: ctx.imageSmoothingEnabled=false; ctx.drawImage(SPRITES.ten, x, y, rộng, cao); " +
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

    private val STARTERS = listOf(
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

    val starters: List<Sprite> get() = STARTERS.map { s -> Sprite(s.name, 16, s.frames.map { decode(it, 16) }, s.note) }
}

/** Pictures live in the app's private storage: sprites/<name>.sprite (text). The starters are put there once. */
internal class SpriteStore(private val root: File) {
    private companion object { const val STARTERS_TIME = 1_700_000_000_000L }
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

    /** The starter pictures, the first time only (deleted ones stay deleted). */
    fun seed() {
        val marker = File(root, ".seeded")
        if (marker.exists()) return
        root.mkdirs()
        // Older than anything drawn later, in their own order (the list shows the newest first).
        Sprites.starters.forEachIndexed { i, s ->
            if (!file(s.name).exists()) { save(s); file(s.name).setLastModified(STARTERS_TIME - i * 1000L) }
        }
        marker.writeText("1")
    }
}
