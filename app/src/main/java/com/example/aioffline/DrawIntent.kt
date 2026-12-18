package com.example.aioffline

import java.text.Normalizer

/** A05.42 (Tín: "chat tự động sử dụng xưởng"): what a chat message wants from the Xưởng đồ họa. */
internal sealed class DrawAsk {
    /**
     * "vẽ con mèo cam": the AI draws it in the chat and keeps it in the Xưởng. [forGame]: "… cho game", "… trong game".
     * [rest]: the message without the drawing ("làm game bắn máy bay, vẽ máy bay" → "làm game bắn máy bay,").
     * [aiOnly] (A05.45): "AI tự vẽ con chó": the AI draws it, not the template library.
     */
    data class Draw(val subject: String, val forGame: Boolean, val rest: String = "", val aiOnly: Boolean = false) : DrawAsk()
    /** "làm đồ họa cho game", "game xấu quá": the game is redrawn with the Xưởng's pictures. */
    object GameArt : DrawAsk()
    /** "dùng tính năng vẽ", "mở xưởng": nothing named to draw, so the Xưởng opens. */
    object Open : DrawAsk()
}

/**
 * Before A05.42 "dùng tính năng vẽ…" went to the project AI, which added features to the project for 10 minutes.
 * Drawing words are read on the text with its accents: "vẽ" and "về" are the same without them.
 */
internal object DrawIntent {
    private const val L = "\\p{L}\\p{N}"
    /** Whole words or phrases (\b does not treat Vietnamese letters as letters). */
    private fun words(alternatives: String) = Regex("(?<![$L])(?:$alternatives)(?![$L])")

    private val draw = words("vẽ")
    /** A05.45: the AI draws it itself, not from the template library. */
    private val selfDraw = words("tự vẽ|tự tay vẽ|tự nghĩ ra|không dùng mẫu|ko dùng mẫu|đừng dùng mẫu|không theo mẫu")
    /** Typed without accents: only a message that starts with "ve …" ("ve con meo"). */
    private val plainDraw = Regex("^((hay|ban|ai|em|giup (toi|minh)|cho (toi|minh)) )*ve (?=[a-z])")
    private val picture = words("sprites?|ảnh pixel|hình pixel|pixel art|ảnh 8-bit|hình 8-bit")
    private val studio = words("xưởng|xưởng vẽ|xưởng đồ họa|xưởng đồ hoạ")
    private val openVerb = words("mở|vào|qua|sang|bật|dùng|sử dụng|xem|đi tới|tới")
    /** Charts, diagrams and code that draws are not pictures for the Xưởng. */
    private val notPicture = words("biểu đồ|sơ đồ|đồ thị|lưu đồ|flowchart|mermaid|chart|graph|diagram|uml")
    private val code = words("code|python|turtle|html|css|javascript|js|canvas|svg|opengl|pygame|kotlin|java|mã|hàm|chương trình|lập trình|thuật toán")
    private val howTo = words("cách vẽ|vẽ như thế nào|vẽ thế nào|vẽ ra sao|làm sao để vẽ|làm sao vẽ|hướng dẫn vẽ|học vẽ|tại sao|vì sao|là gì|nghĩa là")
    /** A05.46: "Nó vẽ cái gì vậy" (Tín, 09:55) asks about the picture just drawn: nothing to draw. */
    private val askWhat = words("vẽ( ra)?( cái| con)?( quái)? gì( (vậy|thế|đấy|đây|zậy|vay|the|z|hả|à|trời))+|vẽ( ra)?( cái| con)?( quái)? gì ?\\?")
    private val game = words("game|games|trò chơi")
    private val otherGame = words("game mới|game khác|trò chơi mới|trò chơi khác")
    /** "đồ họa cho game", "game xấu quá", "làm game đẹp hơn", "dùng ảnh trong xưởng". */
    private val gameArt = listOf(
        words("(đồ họa|đồ hoạ|hình ảnh|ảnh|hình vẽ|sprites?)( pixel)? (cho|của|trong|vào) (game|trò chơi)"),
        words("(game|trò chơi)( này| đó| vừa làm| vừa tạo)?( [\\p{L}]+){0,3} (xấu|chưa đẹp|không đẹp|ko đẹp|đẹp hơn|đẹp lên)"),
        words("(làm|cho|sửa|vẽ)( lại)? (game|trò chơi)( này| đó)? (đẹp hơn|đẹp lên|có đồ họa|có đồ hoạ|có hình ảnh)"),
        words("(dùng|thêm|lấy|đưa) (ảnh|hình|sprites?|đồ họa|đồ hoạ)( pixel)?( trong| từ| ở| của)? xưởng")
    )

    /** Where the subject ends: "vẽ con mèo cho game rắn" → "con mèo". */
    private val cut = Regex("(?<![$L])(cho (game|trò chơi|tôi|mình|em|anh|tui|tớ)|trong (game|trò chơi)|vào (game|trò chơi)|của (game|trò chơi)|để|rồi|sau đó|xong|giúp (tôi|mình|em|anh)|giùm|hộ (tôi|mình|em)|được không|được ko|đc không|đc ko|không|ko|chưa|bị|lỗi)(?![$L])|[,.;:!?\"()\\[\\]]")
    private val lead = Regex("^(cho (tôi|mình|em|anh|tui|tớ)|giúp( tôi| mình| em| anh)?|giùm|hộ|lại|thêm|thử|ra|ngay|luôn|nhanh|một|1|cái|chiếc|bức|tấm|tranh|" +
        "hình ảnh|ảnh pixel|hình pixel|hình vẽ|đồ họa|đồ hoạ|ảnh|pixel|sprites?)(?![$L]) *")
    private val tail = Regex(" *(?<![$L])(đi|nhé|nhe|nha|nhá|với|luôn|ngay|thử|giúp|giùm|hộ|ạ|cho|đẹp hơn|đẹp lên|đẹp|pixel|16x16|32x32|8-bit)$")
    /** Nothing to draw: "vẽ đi", "dùng tính năng vẽ". */
    private val vague = setOf("gì", "gì đó", "cái gì", "thứ gì", "tính năng", "chức năng", "được", "xem", "hình", "lên", "đồ họa", "đồ hoạ")

    fun clean(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC).lowercase().replace(Regex("\\s+"), " ").trim()

    fun detect(text: String): DrawAsk? {
        val t = clean(text)
        if (t.isEmpty() || t.length > 300 || notPicture.containsMatchIn(t) || code.containsMatchIn(t) || howTo.containsMatchIn(t) ||
            askWhat.containsMatchIn(t)) return null
        val plain = t.none { it.code > 127 }
        val drawn = draw.containsMatchIn(t) || picture.containsMatchIn(t) || (plain && plainDraw.containsMatchIn(t))
        val forGame = game.containsMatchIn(t)
        if (drawn) {
            val d = drawing(t)
            return when {
                d != null -> DrawAsk.Draw(d.first, forGame, d.second, selfDraw.containsMatchIn(t))
                forGame && !otherGame.containsMatchIn(t) -> DrawAsk.GameArt
                else -> DrawAsk.Open
            }
        }
        if (!otherGame.containsMatchIn(t) && gameArt.any { it.containsMatchIn(t) }) return DrawAsk.GameArt
        if (studio.containsMatchIn(t) && (openVerb.containsMatchIn(t) || t.startsWith("xưởng"))) return DrawAsk.Open
        return null
    }

    /** What to draw: the words after the last "vẽ" (or "sprite", "ảnh pixel"), up to "cho game", "để"…; null when nothing is named. */
    fun subject(text: String): String? = drawing(clean(text))?.first

    /** The subject, and the message without "vẽ <subject>" (what else it asks: "làm game …"). */
    private fun drawing(t: String): Pair<String, String>? {
        val verb = (draw.findAll(t) + picture.findAll(t)).maxByOrNull { it.range.first } ?: plainDraw.find(t) ?: return null
        // "vẽ giúp tôi một con mèo nhé": the words before the subject go first, then it ends at "cho game", "để"…
        var s = trimmed(t.substring(verb.range.last + 1))
        val end = cut.find(s)
        val after = end?.let { s.substring(it.range.first) }.orEmpty()
        s = trimmed(end?.let { s.substring(0, it.range.first) } ?: s)
        // "vẽ hình tròn": keep "hình" when only one word would be left.
        if (s.startsWith("hình ") && s.count { it == ' ' } >= 2) s = s.removePrefix("hình ").trim()
        // "vẽ lại game cho đẹp" is about the game itself, not a picture in it.
        if (s.isEmpty() || s in vague || s.none { it.isLetter() } || game.find(s)?.range?.first == 0) return null
        return s.take(80).trim() to (t.substring(0, verb.range.first) + " " + after).trim()
    }

    private fun trimmed(text: String): String {
        var s = text.trim()
        while (true) {
            val next = s.replace(lead, "").replace(tail, "").trim()
            if (next == s) return s
            s = next
        }
    }
}
