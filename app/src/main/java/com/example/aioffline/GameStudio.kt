package com.example.aioffline

import java.io.File

/**
 * A05.30 "Xưởng game": the AI writes a one-file HTML5 game that runs inside the app (WebView),
 * so making a game needs neither Termux nor the gateway. The app, not the model, drives the steps:
 * write the file → run it → send real errors back → rewrite (small models cannot follow a tool protocol).
 */
internal object GameStudio {
    const val MAX_HTML = 14_000
    const val MAX_FIXES = 2
    /** Output tokens for one whole file (the native limit is 2048; context 4096). */
    fun tokensFor(prompt: String): Int = (3800 - prompt.length / 3).coerceIn(600, 2048)

    fun isGame(request: String): Boolean =
        Regex("""\b(game|games|tro choi|trochoi)\b""").containsMatchIn(ChatIntent.fold(request))

    /** A game for the in-app studio: not one asked in a language that needs Termux or a build (Python, Kotlin…). */
    fun isWebGame(request: String): Boolean = isGame(request) &&
        !Regex("""\b(python|kotlin|java|android|flutter|unity|godot|rust|c\+\+|cpp|pygame|apk)\b""").containsMatchIn(ChatIntent.fold(request))

    private val makeGame = Regex("""\b(lam|tao|viet|xay dung|code|build|make|thiet ke)\b.*\b(game|games|tro choi|trochoi)\b""")
    private val asking = Regex("""\b(nhu the nao|the nao|la gi|huong dan|cach nao|co nen|duoc khong|duoc ko)\b""")

    /**
     * A05.34: "làm game rắn săn mồi", "tạo trò chơi bắn gà"… (not only "làm một game") go to the studio. While a game is
     * being edited, only "game mới/khác" starts another one; "làm game chạy nhanh hơn" changes the current game.
     */
    fun wantsNewGame(text: String, editing: Boolean = false): Boolean {
        val s = ChatIntent.fold(text.trim())
        if (s.isEmpty() || s.length > 300 || '\n' in s || '?' in s || asking.containsMatchIn(s)) return false
        if (!makeGame.containsMatchIn(s) || !isWebGame(text)) return false
        return !editing || Regex("""\b(game|tro choi) (moi|khac)\b""").containsMatchIn(s)
    }

    private val play = Regex("""^(cho (toi|minh|em|anh) )?(chay|choi|mo|thu|play|run)( (thu|game|tro choi|lai|di|nhe|nha|luon|ngay|xem|no|cai nay|nao))*$""")
    private val fence = Regex("```([\\w+-]*)[ \\t]*\\n([\\s\\S]*?)```")

    /** A05.34: "chạy thử", "chơi thử", "chạy game đi"… (short, nothing else asked). */
    fun wantsPlay(text: String): Boolean {
        val s = ChatIntent.fold(text.trim()).trimEnd('.', '!', ' ').replace(Regex("\\s+"), " ")
        return s.length <= 40 && play.matches(s)
    }

    /** The playable web page in an AI reply (a ```html block with a script or canvas), or null. */
    fun htmlIn(reply: String): String? = fence.findAll(reply)
        .map { it.groupValues[1] to it.groupValues[2].trim() }
        .firstOrNull { (lang, code) -> com.example.aioffline.ui.CodeHighlight.playable(lang, code) }?.second

    /**
     * A05.36: the newest reply (newest first) holding a game: (html, false) to play, or ("game <title>", true) for a pygame
     * game to rebuild. Replies without one (an "ai-on" bash block, a plan) are skipped.
     */
    fun findGame(repliesNewestFirst: List<String>): Pair<String, Boolean>? = repliesNewestFirst.asSequence()
        .filter { "```" in it }
        .mapNotNull { r -> htmlIn(r)?.let { it to false } ?: pygameRequest(r)?.let { it to true } }
        .firstOrNull()

    /** A pygame game in an AI reply cannot run on the phone; the studio rebuilds it for the web: "game <caption>". */
    fun pygameRequest(reply: String): String? {
        if (!Regex("(?m)^\\s*(import pygame|from pygame)").containsMatchIn(reply)) return null
        val caption = Regex("set_caption\\(\\s*[\"']([^\"'\\n]{1,60})").find(reply)?.groupValues?.get(1)?.trim()
        return if (caption.isNullOrBlank()) "game" else "game $caption"
    }

    private val skip = setOf("lam", "tao", "viet", "mot", "cai", "game", "tro", "choi", "cho", "toi", "minh", "di", "nhe",
        "giup", "hay", "tu", "xay", "dung", "nao", "do", "ve", "kieu", "dang", "con", "cua", "va", "voi")

    /** A short folder name from the request ("làm game rắn săn mồi" → "ran-san-moi"), unique among [existing]. */
    fun slug(request: String, existing: Set<String>): String {
        val words = ChatIntent.fold(request).split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() && it !in skip }
        val base = words.take(4).joinToString("-").take(32).trim('-').ifEmpty { "game" }
        if (base !in existing) return base
        var i = 2
        while ("$base-$i" in existing) i++
        return "$base-$i"
    }

    private const val RULES = "Bắt buộc: một tệp HTML có <canvas>, JavaScript thuần trong <script>; điện thoại không có bàn phím nên game có " +
        "di chuyển (rắn, xe, nhân vật…) PHẢI tự có 4 nút <button> ◀ ▲ ▼ ▶ to 64px hiện ngay dưới canvas (canvas cao tối đa 60% màn hình), " +
        "mỗi nút addEventListener('touchstart') và ('click') để đổi hướng; vẫn nhận phím mũi tên; game khác chạm màn hình; " +
        "có điểm số, thua thì hiện chữ \"Chơi lại\" và chạm để chơi lại; chữ tiếng Việt; KHÔNG dùng thư viện, ảnh hay liên kết ngoài; mã gọn dưới 150 dòng."
    private const val ANSWER = "Chỉ trả lời đúng MỘT khối ```html chứa TOÀN BỘ tệp, không giải thích."

    fun createPrompt(request: String): String =
        "Viết trò chơi HTML5 theo yêu cầu: \"${request.take(160)}\". Nếu yêu cầu chung chung, làm game rắn săn mồi đơn giản.\n$RULES\n$ANSWER"

    fun fixPrompt(request: String, html: String, errors: List<String>): String =
        "Trò chơi \"${request.take(80)}\" bị lỗi khi chạy thử:\n" + errors.take(4).joinToString("\n") { "- " + it.take(200) } +
            "\nSửa các lỗi đó, giữ nguyên trò chơi. $RULES\n$ANSWER\n```html\n$html\n```"

    fun improvePrompt(change: String, html: String): String =
        "Đây là trò chơi hiện tại. Sửa theo yêu cầu: \"${change.take(200)}\". Giữ phần còn lại chạy được. $RULES\n$ANSWER\n```html\n$html\n```"

    /** The HTML file in a reply: a ```html block (even if cut off), else the text from <!DOCTYPE/<html to </html>. */
    fun extract(reply: String): String? {
        val fence = Regex("```[ \\t]*(?:html|HTML)?[ \\t]*\\r?\\n").find(reply)
        val body = if (fence != null) {
            val rest = reply.substring(fence.range.last + 1)
            rest.substringBefore("```")
        } else {
            val start = Regex("(?i)<!doctype html|<html").find(reply)?.range?.first ?: return null
            val rest = reply.substring(start)
            val end = Regex("(?i)</html\\s*>").find(rest)?.range?.last
            if (end != null) rest.substring(0, end + 1) else rest
        }
        val html = body.trim()
        return html.takeIf { "<" in it && (Regex("(?i)<script").containsMatchIn(it) || Regex("(?i)<canvas").containsMatchIn(it)) }
    }

    /** Problems found without running the file. */
    fun problems(html: String): List<String> = buildList {
        if (html.length > MAX_HTML) add("Mã quá dài (${html.length} ký tự), cần gọn hơn dưới 150 dòng.")
        val opens = Regex("(?i)<script").findAll(html).count()
        val closes = Regex("(?i)</script\\s*>").findAll(html).count()
        if (opens == 0) add("Thiếu mã JavaScript trong thẻ <script>.")
        else if (closes < opens || !Regex("(?i)</html\\s*>").containsMatchIn(html)) add("Mã bị cắt giữa chừng (thiếu </script> hoặc </html>), hãy viết gọn hơn.")
        if (Regex("(?i)(src|href)\\s*=\\s*[\"']?\\s*(https?:)?//").containsMatchIn(html) || Regex("(?i)import\\s.*from\\s*[\"']https?:").containsMatchIn(html))
            add("Dùng thư viện hoặc tệp từ mạng (bị chặn), hãy viết mã thuần trong tệp.")
        // A05.38: arrow keys only = unplayable on the phone (Tín: "thiếu nút di chuyển").
        if (steers.containsMatchIn(html) && !Regex("(?i)<button").containsMatchIn(html)) add(NO_BUTTONS)
    }

    const val NO_BUTTONS = "Game điều khiển bằng phím nhưng không có nút: điện thoại không có bàn phím, cần 4 nút <button> ◀ ▲ ▼ ▶ hiện ngay dưới canvas."
    private val steers = Regex("Arrow(Up|Down|Left|Right)|\\b(keyCode|which)\\b")

    /**
     * A05.39, phone 00:22: the AI's rewrite said "không thấy lỗi" yet no button showed. The sandbox now measures the page
     * like a tester ("w=…;h=…;b=VH,VH…": per button visible/handled) and the AI gets told what is wrong, to fix it itself.
     */
    fun controlProblems(probe: String, html: String): List<String> {
        if (!steers.containsMatchIn(html)) return emptyList()
        val f = probe.trim('"').split(';').mapNotNull { it.split('=', limit = 2).takeIf { p -> p.size == 2 }?.let { p -> p[0] to p[1] } }.toMap()
        val w = f["w"]?.toIntOrNull() ?: 0
        val h = f["h"]?.toIntOrNull() ?: 0
        if (w < 100 || h < 100) return emptyList()      // the page was not laid out: nothing measured
        val buttons = f["b"].orEmpty().split(',').filter { it.length == 2 }
        val shown = buttons.filter { it[0] == '1' }
        return when {
            buttons.isEmpty() -> listOf(NO_BUTTONS)
            shown.size < 2 -> listOf("Có ${buttons.size} nút nhưng không hiện trên màn hình ${w}x${h}px (bị ẩn, quá nhỏ hoặc nằm ngoài khung): " +
                "đặt 4 nút ◀ ▲ ▼ ▶ ngay dưới canvas, canvas cao tối đa 60% màn hình.")
            shown.none { it[1] == '1' } -> listOf("Các nút ◀ ▲ ▼ ▶ hiện ra nhưng bấm không có tác dụng: gắn addEventListener('touchstart') và ('click') cho từng nút để đổi hướng.")
            else -> emptyList()
        }
    }

    private val feedback = Regex("""\b(game|tro choi|nut|di chuyen|duy chuyen|dieu khien|bam|cham|man hinh|toc do|diem|chet|thua|thang|level|man choi)\b""")

    /**
     * A05.39, phone 00:22: "ko có nút duy chuyển" right after a game (chip closed or never shown) went to plain chat.
     * A remark about the game ([slug] words or game words, not a question) changes that game.
     */
    fun aboutGame(text: String, slug: String): Boolean {
        val s = ChatIntent.fold(text.trim()).replace(Regex("\\s+"), " ")
        if (s.isEmpty() || s.length > 200 || '?' in s || asking.containsMatchIn(s)) return false
        return feedback.containsMatchIn(s) || (slug.contains('-') && slug.replace('-', ' ') in s)
    }

    private val showCode = Regex("""^(hay |cho (toi|minh|em|anh) )?(gui|xem|hien|dua|in|mo|cho xem|show)( lai| ra| cho (toi|minh|em|anh))*( toan bo| het)? (code|ma|ma nguon|source)( game)?( mo[wi]\w{0,2}| nay| do| vua (sua|lam|tao))?( (di|nhe|nha|voi|luon|xem))*$""")

    /** A05.38: "gửi lại code mới", "xem mã game"… (short): show the game's file instead of starting a project task. */
    fun wantsCode(text: String): Boolean {
        val s = ChatIntent.fold(text.trim()).trimEnd('.', '!', ' ').replace(Regex("\\s+"), " ")
        return s.length <= 50 && showCode.matches(s)
    }

    fun lines(html: String) = html.count { it == '\n' } + 1
}

/** Games live in the app's private storage (no Termux): games/<slug>/index.html, the previous version kept as index.prev.html. */
internal class GameStore(private val root: File) {
    companion object { val NAME = Regex("[a-z0-9][a-z0-9-]{0,47}") }
    private fun dir(slug: String): File {
        require(NAME.matches(slug)) { "Tên game không hợp lệ." }
        return File(root, slug)
    }
    fun list(): Set<String> = root.listFiles()?.filter { it.isDirectory && NAME.matches(it.name) && File(it, "index.html").isFile }
        ?.map { it.name }?.toSet().orEmpty()
    fun load(slug: String): String? = runCatching { File(dir(slug), "index.html").takeIf { it.isFile }?.readText() }.getOrNull()
    fun save(slug: String, html: String) {
        val d = dir(slug)
        d.mkdirs()
        val file = File(d, "index.html")
        if (file.isFile) file.copyTo(File(d, "index.prev.html"), overwrite = true)
        val tmp = File(d, "index.html.tmp")
        tmp.writeText(html)
        if (!tmp.renameTo(file)) { file.writeText(html); tmp.delete() }
    }
}
