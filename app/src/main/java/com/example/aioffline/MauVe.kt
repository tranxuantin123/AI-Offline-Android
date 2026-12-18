package com.example.aioffline

import java.text.Normalizer

/**
 * A05.45 "Thư viện mẫu vẽ". Tín: "vẽ con chó" came out as a red blob and a few lines ("Nó vẽ cái gì vậy"): Qwen on the phone
 * cannot place shapes into a dog. The app keeps pictures made for it (tools/mau-ve/gen_mau.py, and the starters):
 * - a request that names one ("vẽ con mèo đen") is drawn at once from it, in the colour asked, and says so ("từ mẫu");
 * - "Vẽ lại" gives the next look of that template (another colour, a collar, a bow);
 * - with more asked than the template has ("con chó đội mũ"), the AI changes the template (it copies what stays);
 * - with nothing that matches, or "AI tự vẽ", the AI draws on its own, as before.
 */
internal object MauVe {
    /** Colours for the roles ({A} main, {S} its shadow, {H} its light, {B} light part, {C} dark part, {D} pink, {K} eye ring) and an extra drawn at <!--x-->. */
    class Look(val colors: Map<Char, String>, val extra: String = "")

    /**
     * A template. [follow]: the roles a colour word changes, and which colour of the family each takes (0 light, 1 main,
     * 2 dark, 3 darker). [weak]: a word that is often part of other things ("cây", "xe") counts only when nothing else is asked.
     */
    class Mau(
        val key: String, val note: String, val words: List<String>, val svg: String, val looks: List<Look>,
        val follow: Map<Char, Int>, val weak: Boolean = false, val frames: List<String> = listOf(svg)
    )

    /** What a request matched: the template, the colour asked ([family], [colorWord]), and what else it asks ([extra]). */
    class Pick(val mau: Mau, val family: String?, val colorWord: String?, val extra: String) {
        val looks: Int get() = mau.looks.size
    }

    /** Output tokens for the AI changing a template (the whole picture again, and what it adds). */
    const val ADAPT_TOKENS = 2000

    /** The starters (A05.43) are templates too, with their frames. */
    private val STARTER_WORDS = mapOf(
        "tim" to listOf("trái tim", "tim", "heart"),
        "dong_xu" to listOf("đồng xu", "đồng tiền", "tiền xu", "xu", "coin"),
        "sao" to listOf("ngôi sao", "sao", "star"),
        "tao" to listOf("quả táo", "trái táo", "táo", "apple"),
        "bom" to listOf("quả bom", "bom", "bomb"),
        "tau" to listOf("tàu vũ trụ", "phi thuyền", "tên lửa", "spaceship", "rocket"),
        "thien_thach" to listOf("thiên thạch", "hòn đá", "tảng đá", "meteor", "asteroid"),
        "chim" to listOf("con chim", "chim", "bird"),
        "gio" to listOf("cái giỏ", "giỏ", "basket"),
        "gach" to listOf("viên gạch", "gạch", "bức tường", "brick"),
        "nhan_vat" to listOf("nhân vật", "người chơi", "cậu bé", "player", "hero")
    )

    val all: List<Mau> by lazy {
        MauVeData.ALL + Sprites.starterSvg.mapNotNull { (name, note, frames) ->
            val words = STARTER_WORDS[name] ?: return@mapNotNull null
            Mau(name, note.substringBefore(" (").substringBefore(","), words, frames.first(), listOf(Look(emptyMap())), emptyMap(), frames = frames)
        }
    }

    /** Words that only fill a request ("vẽ giúp tôi một con … thật dễ thương nhé"): nothing more to draw. */
    private val FILLER = setOf(
        "vẽ", "ve", "hãy", "giúp", "giùm", "hộ", "cho", "tôi", "mình", "em", "anh", "tớ", "tui", "một", "1", "con", "cái", "chiếc",
        "chú", "bé", "quả", "trái", "ngôi", "viên", "thanh", "tấm", "bức", "bông", "đóa", "củ", "đám", "ngọn", "hòn", "lọ", "bình", "căn",
        "cây", "màu", "có", "là", "kiểu", "dạng", "hình", "ảnh", "tranh", "pixel", "sprite", "sprites", "chibi", "hoạt", "họa", "hoạ",
        "cute", "dễ", "thương", "đáng", "yêu", "xinh", "xắn", "đẹp", "thật", "rất", "lắm", "quá", "nhỏ", "to", "lớn", "bự", "mini",
        "xíu", "nhé", "nha", "nhá", "đi", "với", "ạ", "luôn", "ngay", "game", "trò", "chơi", "trong", "của", "đang", "ngồi", "vật",
        "động", "thú", "nuôi", "lông", "100x100", "16x16", "32x32", "64x64", "2d", "tạo", "làm", "ra", "the", "a", "an"
    )
    private const val L = "\\p{L}\\p{N}"
    private val regexCache = HashMap<String, Regex>()
    private fun word(w: String): Regex = synchronized(regexCache) {
        regexCache.getOrPut(w) { Regex("(?<![$L])" + Regex.escape(w) + "(?![$L])") }
    }

    private val plainLead = Regex("^((hay|ban|ai|em|giup (toi|minh)|cho (toi|minh)|tu) )*ve ")

    private fun clean(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFC).lowercase().replace(Regex("\\s+"), " ").trim()

    /**
     * The template a request names, or null. "vẽ con chó cho game rắn" reads "con chó" (what DrawIntent takes as the subject);
     * typed without accents, one-word names count only after "con" ("ve con cho"), as "cho" is also "for".
     */
    fun find(request: String): Pick? {
        val t = clean(request)
        if (t.isEmpty()) return null
        val plain = t.none { it.code > 127 }
        // Without accents DrawIntent would take the last "cho" for "for" ("ve con cho"): only "ve …" goes.
        val subject = if (plain) t.replace(plainLead, "").substringBefore(" cho game").trim() else DrawIntent.subject(t) ?: t
        val text = subject
        val skip = if (plain) FILLER.map { ChatIntent.fold(it) }.toSet() else FILLER
        fun onlyFiller(part: String) = part.split(Regex("[^$L]+")).all { it.isEmpty() || it in skip }
        class Hit(val mau: Mau, val range: IntRange)
        val hits = ArrayList<Hit>()
        for (m in all) for (w in m.words) {
            val key = if (plain) ChatIntent.fold(w) else w
            if (plain && key != w && ' ' !in key) {
                word("con $key").find(text)?.let { hits += Hit(m, (it.range.first + 4)..it.range.last) }
                continue
            }
            word(key).find(text)?.let { hits += Hit(m, it.range) }
        }
        val order = compareBy<Hit>({ it.range.first }, { -(it.range.last - it.range.first) })
        val strong = hits.filter { !it.mau.weak }.minWithOrNull(order)
        val hit = strong ?: hits.minWithOrNull(order) ?: return null
        // The colour asked: a colour word right after the name ("mèo đen", "mèo màu đen", "mèo lông trắng"). "cá vàng" is a
        // name, and in "chó đội mũ đỏ" the red is the hat's, so the AI gets it with the rest.
        var color: Pair<String, IntRange>? = null
        for ((w, fam) in MauVeData.COLOR_WORDS) {
            val key = if (plain) ChatIntent.fold(w) else w
            val m = word(key).findAll(text).firstOrNull { it.range.first > hit.range.last && onlyFiller(text.substring(hit.range.last + 1, it.range.first)) }
                ?: continue
            if (color == null || m.range.first < color.second.first) color = fam to m.range
        }
        val rest = StringBuilder(text)
        listOfNotNull(hit.range, color?.second).sortedByDescending { it.first }.forEach { rest.replace(it.first, it.last + 1, " ") }
        var extra = rest.split(Regex("[^$L]+")).filter { it.isNotEmpty() && it !in skip }.joinToString(" ")
        var family = color?.first
        val colorWord = color?.second?.let { text.substring(it.first, it.last + 1) }
        // A template with fixed colours (the starters): another colour is something to change.
        if (family != null && hit.mau.follow.isEmpty()) { extra = (colorWord + " " + extra).trim(); family = null }
        // "cây thông", "xe cứu thương": not the tree or the car of the library; the AI draws it.
        if (hit.mau.weak && extra.isNotEmpty()) return null
        return Pick(hit.mau, family, colorWord.takeIf { family != null }, extra)
    }

    /** The colours of [look] (wrapping), with the colour asked put on the roles it changes. */
    fun colors(pick: Pick, look: Int): Map<Char, String> {
        val l = pick.mau.looks[Math.floorMod(look, pick.mau.looks.size)]
        val out = HashMap(l.colors)
        val fam = pick.family?.let { MauVeData.FAMILIES[it] }
        if (fam != null) {
            pick.mau.follow.forEach { (role, slot) -> out[role] = fam[slot] }
            out['K'] = if (pick.family in MauVeData.DARK) "#ffffff" else out['A'] ?: fam[1]
        }
        if ('K' !in out) out['K'] = out['A'] ?: "#0b1220"
        return out
    }

    /** The SVG of each frame for [look]. */
    fun svgs(pick: Pick, look: Int): List<String> {
        val l = pick.mau.looks[Math.floorMod(look, pick.mau.looks.size)]
        val c = colors(pick, look)
        return pick.mau.frames.map { f ->
            var s = f.replace("<!--x-->", l.extra)
            c.forEach { (k, v) -> s = s.replace("{$k}", v) }
            s
        }
    }

    /** The picture from the template, [size]×[size] (100: as drawn; smaller: each pixel the colour most of it has). */
    fun sprite(pick: Pick, look: Int, name: String, note: String, size: Int = SvgArt.SIZE): Sprite {
        val n = size.coerceIn(Sprites.SIZES.first(), SvgArt.SIZE)
        val frames = svgs(pick, look).map { s -> picture(s, n) ?: Sprites.blank(n) }
        return Sprite(name, n, frames, note)
    }

    private fun picture(svg: String, size: Int): IntArray? =
        if (size >= SvgArt.SIZE) SvgArt.frame(svg, SvgArt.SIZE, minPixels = 1) else SvgArt.frameSmall(svg, size)

    /** For the AI: change the template into what was asked; what stays is copied as it is. */
    fun adaptPrompt(pick: Pick, request: String, look: Int): String {
        val svg = svgs(pick, look).first()
        val what = request.trim().take(120)
        return "Đây là ảnh SVG 100x100 vẽ sẵn: ${pick.mau.note}. Mỗi bộ phận có ghi chú tên ngay trước nó.\n" +
            "Sửa ảnh này thành \"$what\" (phần cần thêm hoặc đổi: ${pick.extra}).\n" +
            "Cách sửa:\n" +
            "- Bộ phận nào không cần đổi thì chép y nguyên, giữ đúng tọa độ và màu.\n" +
            "- Phần thêm mới vẽ bằng vài hình đơn giản (circle, ellipse, rect, polygon, path), đặt đúng chỗ trên hình: " +
            "x tính từ trái sang phải, y từ trên xuống dưới; viền #0b1220 dày 2 đến 3; có ghi chú tên ngay trước nó.\n" +
            "- Hình nằm trước thì viết sau. Không chữ, không gradient.\n" +
            "Trả lời đúng MỘT khối ```svg chứa cả ảnh đã sửa, từ <svg đến </svg>, không giải thích.\n" +
            "```svg\n$svg\n```"
    }

    /**
     * The picture the AI made from the template; null when it broke it (too few shapes left, or most of the picture gone):
     * then the template itself is used.
     */
    fun adapted(reply: String, pick: Pick, look: Int, name: String, note: String, size: Int = SvgArt.SIZE): Sprite? {
        val src = SvgArt.source(reply) ?: return null
        val template = svgs(pick, look).first()
        if (Sprites.shapeCount(src) * 10 < Sprites.shapeCount(template) * 6) return null
        val drawn = SvgArt.frame(src, SvgArt.SIZE, minPixels = 1) ?: return null
        val ref = SvgArt.frame(template, SvgArt.SIZE, minPixels = 1) ?: return null
        if (drawn.count { it != 0 } * 2 < ref.count { it != 0 }) return null
        val n = size.coerceIn(Sprites.SIZES.first(), SvgArt.SIZE)
        val frame = if (n >= SvgArt.SIZE) drawn else SvgArt.frameSmall(src, n) ?: return null
        return Sprite(name, n, listOf(frame), note)
    }

    /** "chú chó ngồi" (and the colour asked): what the picture is, for the user. */
    fun label(pick: Pick): String = pick.mau.note + (pick.colorWord?.let { " màu $it" } ?: "")

    /** A few names of the library, for the hint under the request. */
    fun sample(count: Int = 12): String = all.take(count).joinToString(", ") { it.words.first() }
}
