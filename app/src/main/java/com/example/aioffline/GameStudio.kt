package com.example.aioffline

import java.io.File

/**
 * A05.30 "Xưởng game": the AI writes a one-file HTML5 game that runs inside the app (WebView),
 * so making a game needs neither Termux nor the gateway. The app, not the model, drives the steps:
 * write the file → run it → send real errors back → rewrite (small models cannot follow a tool protocol).
 */
internal object GameStudio {
    /**
     * The longest game file kept without a "too long" fix. A05.52: 16,000 (was 14,000 from A05.30, a 4096 context). The real
     * Gemma 4 E4B's snake games were 13,229 and 13,940 characters (378 and 395 lines); numbered for changes, 16,000 characters
     * (~450 lines) are ~6,900 tokens, which still leaves ~1,300 of the 8192 context for the edits.
     */
    const val MAX_HTML = 16_000
    const val MAX_FIXES = 2
    /**
     * Output tokens for one whole file. A05.51: up to 3072 (context 8192): the real Gemma 4 E4B's snake game passed 2048
     * tokens and was cut mid-code. A model that is done earlier stops by itself; native also keeps it inside the context.
     */
    /**
     * New tokens for a whole file: what the context leaves after the prompt (about 3 characters a token), at most the native
     * 6144. A05.51: Gemma's snake was still mid-code at 3072 tokens (host run, 317 lines); the answer stops when the file is
     * done ([wholeFileDone]), so a high cap costs nothing on a short game.
     */
    fun tokensFor(prompt: String): Int = (QwenArch.CONTEXT - 300 - prompt.length / 3).coerceIn(600, QwenArch.MAX_NEW)

    fun isGame(request: String): Boolean =
        Regex("""\b(game|games|tro choi|trochoi)\b""").containsMatchIn(ChatIntent.fold(request))

    /** A game for the in-app studio: not one asked in a language that needs Termux or a build (Python, Kotlin…). */
    fun isWebGame(request: String): Boolean = isGame(request) &&
        !Regex("""\b(python|kotlin|java|android|flutter|unity|godot|rust|c\+\+|cpp|pygame|apk)\b""").containsMatchIn(ChatIntent.fold(request))

    private val makeGame = Regex("""\b(lam|tao|viet|xay dung|code|build|make|thiet ke)\b.*\b(game|games|tro choi|trochoi)\b""")
    private val asking = Regex("""\b(nhu the nao|the nao|la gi|huong dan|cach nao|co nen|duoc khong|duoc ko)\b""")

    /**
     * A05.34: "làm game rắn săn mồi", "tạo trò chơi bắn gà"… (not only "làm một game") go to the studio. While a game is
     * being edited, "game mới/khác" or a request naming another game ("làm game bắn gà" while editing ran-san-moi, A05.40)
     * starts a new one; "làm game chạy nhanh hơn" or "làm game có nút" changes the current game.
     */
    fun wantsNewGame(text: String, editing: Boolean = false, current: String? = null): Boolean {
        val s = ChatIntent.fold(text.trim())
        if (s.isEmpty() || s.length > 300 || '\n' in s || '?' in s || asking.containsMatchIn(s)) return false
        if (!makeGame.containsMatchIn(s) || !isWebGame(text)) return false
        if (!editing || Regex("""\b(game|tro choi) (moi|khac)\b""").containsMatchIn(s)) return true
        val words = nameWords(text)
        if (words.isEmpty() || words.any { it in changes }) return false
        val mine = current?.split('-').orEmpty().toSet()
        return words.none { it in mine }
    }

    /** Words that ask to change the game being edited, not to name another one. */
    private val changes = setOf("hon", "them", "bot", "nhanh", "cham", "to", "nho", "lon", "sua", "doi", "lai", "mau", "nut",
        "diem", "khong", "ko", "chua", "van", "de", "kho", "bi", "loi", "bam", "dep", "xau", "giao", "dien", "hieu", "ung",
        "am", "thanh", "nhac", "toc", "do", "man", "hinh", "di", "chuyen", "dieu", "khien")

    /** The words of a request that name the game ("làm game bắn gà" → [ban, ga]). */
    private fun nameWords(request: String): List<String> =
        ChatIntent.fold(request).split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() && it !in skip && it !in vague }

    /** "khác", "mới"…: they ask for another game without naming it. */
    private val vague = setOf("khac", "moi", "nua", "them", "1", "mot", "hay", "vui", "dep", "du", "an", "project")

    /** A05.40: "làm game khác", "tạo trò chơi mới": no game named, so the studio picks one not made yet. */
    fun unnamed(request: String): Boolean = nameWords(request).isEmpty()

    /**
     * A05.40, phone ~00:45: "làm game khác" was still a snake ("nếu yêu cầu chung chung, làm rắn săn mồi"). Unnamed requests get
     * the first kind not made yet. These are game kinds (genres), described in our own words.
     */
    val IDEAS = listOf(
        "ran-san-moi" to "rắn săn mồi: rắn ăn mồi thì dài ra, chạm tường hoặc thân mình thì thua",
        "ban-gach" to "bắn gạch: thanh đỡ dưới đáy đỡ quả bóng nảy lên phá các hàng gạch nhiều màu",
        "hung-trai-cay" to "hứng trái cây: giỏ dưới đáy đi trái/phải hứng trái cây rơi, tránh bom, rơi nhanh dần",
        "chim-bay" to "chim bay: chạm màn hình để chim vỗ cánh bay lên, bay qua khe giữa các cột",
        "ban-thien-thach" to "bắn thiên thạch: tàu dưới đáy đi trái/phải, tự bắn thiên thạch rơi xuống",
        "dap-chuot" to "đập chuột: chạm vào chuột hiện lên từ 9 lỗ trước khi nó trốn, 60 giây",
        "lat-the" to "lật thẻ: 16 thẻ úp, lật 2 thẻ giống nhau thì giữ lại, đếm số lượt",
        "co-caro" to "cờ caro 3x3: người chơi X, máy chơi O, máy biết chặn"
    )

    /**
     * A05.50: what to build for a game kind a GitHub search found (our own words, as [IDEAS]): small models write a better
     * game from a short description than from a name alone. Kinds without one (any web game, Python…) are built as named.
     */
    fun describe(topic: CodeTopic): String? = when (topic) {
        CodeTopic.SNAKE -> IDEAS[0].second
        CodeTopic.BRICKS -> IDEAS[1].second
        CodeTopic.BIRD -> IDEAS[3].second
        CodeTopic.SHOOTER -> IDEAS[4].second
        CodeTopic.CARDS -> IDEAS[6].second
        CodeTopic.BOARD -> IDEAS[7].second
        CodeTopic.PLATFORM -> "đi cảnh: nhân vật chạy nhảy qua các bục bằng nút trái, phải, nhảy trên màn hình, nhặt sao lấy điểm, " +
            "tránh gai, rơi xuống vực thì thua"
        CodeTopic.RPG -> "nhập vai 2D: bản đồ ô vuông nhìn từ trên xuống, nhân vật đi bằng 4 nút mũi tên trên màn hình, chạm quái thì " +
            "đánh theo lượt, thắng được vàng và kinh nghiệm, đủ kinh nghiệm thì lên cấp, có thanh máu và bình hồi máu"
        else -> null
    }

    private val sourceWords = Regex("""\b(github|kho ma|ma nguon mo)\b""")
    private val howTo = Regex("""\b(nhu the nao|the nao|la gi|huong dan|cach nao|co nen)\b""")
    /** Words that end the name of a game in a sentence ("game nhập vai 2D trên GitHub" → "nhập vai 2D"). */
    private val nameEnds = setOf("tren", "tu", "de", "va", "roi", "cho", "bang", "voi", "trong", "theo", "nhe", "di", "luon",
        "github", "kho", "ma", "lien", "chay", "thu", "sau", "giup", "hay", "nhung", "cac", "o", "tai", "la", "thi")

    /**
     * A05.50, phone 23:25: "Tự tìm và phân tích ít nhất 2 kho mã nguồn mở trên GitHub liên quan đến game nhập vai 2D. So sánh
     * kỹ thuật, chọn phương án phù hợp rồi tự viết game, chạy thử, phát hiện lỗi và sửa lỗi. Lưu lại kinh nghiệm… Báo cáo kết
     * quả và nguồn tham khảo." got only the GitHub report: a message that asks both to look at GitHub and to write a web game
     * is the studio's whole job. (game to name it by, what to build when it is only a kind with a [describe]), or null.
     * Long and multi-line messages are fine here.
     */
    fun researchedGame(text: String): Pair<String, String?>? {
        // A line break ends a part of the request, as a full stop does.
        val s = ChatIntent.fold(text.trim()).replace(Regex("\\s*\\n\\s*"), ". ").replace(Regex("\\s+"), " ")
        if (s.isEmpty() || s.length > 1500 || howTo.containsMatchIn(s)) return null
        if (!sourceWords.containsMatchIn(s) || !asksToBuild(s) || !isWebGame(text)) return null
        val topic = CodeTopic.detect(text)
        val named = gameNames(text).let { all -> all.firstOrNull { it.second } ?: all.firstOrNull() }?.first
        val generic = topic == null || topic == CodeTopic.CANVAS || topic == CodeTopic.PYGAME || topic == CodeTopic.PYTHON || topic == CodeTopic.COMPOSE
        val game = when {
            named != null -> "game $named"
            !generic -> "game " + topic!!.label.lowercase()
            else -> "game"
        }
        // The kind's description only when the name is just the kind ("nhập vai 2D"); more words are the user's own wishes.
        val spec = topic?.takeIf { CodeTopic.detect(game) == it && nameWords(game).size <= 3 }?.let(::describe)
        return game to spec
    }

    private val verbs = setOf("lam", "tao", "viet", "code", "build", "make", "dung", "ke")

    /**
     * The games [text] names: the words after each "game"/"trò chơi" up to a word that starts another part of the sentence
     * (at most 8), and whether a verb that makes it comes just before ("viết game …", "làm một trò chơi …"). Unnamed ones
     * ("game khác") are left out.
     */
    private fun gameNames(text: String): List<Pair<String, Boolean>> {
        val words = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFC).split(Regex("\\s+")).filter { it.isNotEmpty() }
        val bare = words.map { w -> ChatIntent.fold(w).trim { !it.isLetterOrDigit() } }
        fun ends(w: String) = !w.last().isLetterOrDigit()
        val out = mutableListOf<Pair<String, Boolean>>()
        for (i in words.indices) {
            val last = when {
                bare[i] == "game" -> i
                bare[i] == "tro" && i + 1 < words.size && bare[i + 1] == "choi" -> i + 1
                else -> continue
            }
            val name = mutableListOf<String>()
            if (!ends(words[last])) for (j in last + 1 until minOf(words.size, last + 9)) {
                if (bare[j].isEmpty() || bare[j] in nameEnds || bare[j] == "game") break
                name += words[j].trim { !it.isLetterOrDigit() }
                if (ends(words[j])) break
            }
            val made = (i >= 1 && bare[i - 1] in verbs) || (i >= 2 && bare[i - 2] in verbs && bare[i - 1] in setOf("mot", "cai", "1", "con"))
            val phrase = name.joinToString(" ")
            if (phrase.isNotEmpty() && !unnamed("game $phrase")) out += phrase to made
        }
        return out
    }

    /**
     * The game's name for the chat: "Làm game rắn săn mồi" → "rắn săn mồi" (A05.50 campaign: the studio said "AI viết game
     * Làm game rắn săn mồi"), "game nhập vai 2D" or a kind's description ("nhập vai 2D: bản đồ…") → "nhập vai 2D".
     */
    fun title(what: String): String {
        val head = what.substringBefore(':').trim()
        val folded = ChatIntent.fold(head)
        if (folded.startsWith("game ")) return head.substring(5).trim().take(80)
        val names = gameNames(head)
        return ((names.firstOrNull { it.second } ?: names.firstOrNull())?.first ?: head).take(80)
    }

    private val buildVerb = Regex("""\b(lam|tao|viet|xay dung|code|build|make|thiet ke)\b(?=.*\b(game|games|tro choi|trochoi)\b)""")
    private val clauseStart = Regex("""[.,;:!?\n]|\b(roi|va|sau do|sau khi|xong|tiep theo|cuoi cung)\b""")

    /**
     * Whether folded [s] asks for a game to be made, not only names the purpose of a search: "… rồi tự viết game",
     * "Làm game nhập vai…" do; "Tìm kho GitHub để làm game rắn săn mồi" (find repositories *to* make one) does not.
     */
    private fun asksToBuild(s: String): Boolean = buildVerb.findAll(s).any { verb ->
        val before = s.substring(0, verb.range.first)
        val clause = before.substring(clauseStart.findAll(before).lastOrNull()?.range?.last?.plus(1) ?: 0)
        !Regex("""\bde\b""").containsMatchIn(clause)
    }

    /** A05.50: what one studio run made, for the report. */
    data class Outcome(val slug: String, val lines: Int, val errors: List<String>, val fixes: Int, val lessons: Int)

    /**
     * A05.50: the report a research-and-build request ends with (Tín: "Báo cáo kết quả và nguồn tham khảo"): the
     * repositories read, the techniques advised and whether the game's code uses them, the check in the app, the lessons kept.
     * [report] null: GitHub was not read ([note] says why, when known).
     */
    fun researchReport(game: Outcome, report: CodeReport?, code: String, kept: Int, note: String = ""): String = buildString {
        append("**Báo cáo** · game **${game.slug}**")
        val sources = report?.sources.orEmpty()
        if (sources.isEmpty()) {
            append("\n- Nguồn tham khảo: chưa đọc được kho GitHub nào" + (note.ifBlank { report?.warning.orEmpty() }.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "") +
                ". Game viết theo kinh nghiệm sẵn có của AI.")
        } else {
            append("\n- Nguồn tham khảo: " + sources.joinToString(", ") { (repo, license, _) -> "[$repo](https://github.com/$repo) ($license)" } + ".")
            if (sources.size > 1) {
                val (best, _, most) = sources.first()
                val least = sources.last().third
                append(if (most > least) "\n- So sánh: $best có nhiều kỹ thuật nhận diện được hơn ($most so với $least), chọn làm mẫu chính."
                else "\n- So sánh: các kho có số kỹ thuật nhận diện được như nhau ($most).")
            }
            val applied = report!!.applied(code)
            val used = applied.filter { it.second != null }
            val missing = applied.filter { it.second == null }
            if (applied.isEmpty()) append("\n- Kỹ thuật: chưa nhận diện được kỹ thuật nào trong mã đã đọc.")
            else {
                if (used.isNotEmpty()) append("\n- Kỹ thuật đã áp dụng: " + used.joinToString(", ") { "${it.first.name} (dòng ${it.second})" } + ".")
                if (missing.isNotEmpty()) append("\n- Chưa có trong mã game: " + missing.joinToString(", ") { it.first.name } + ".")
            }
        }
        val fixed = if (game.fixes > 0) ", AI tự sửa ${game.fixes} lần" else ""
        append("\n- Chạy thử trong app: " + (if (game.errors.isEmpty()) "không thấy lỗi$fixed" else "còn lỗi: ${game.errors.first()}$fixed") + ".")
        val lessons = game.lessons + kept
        append("\n- Kinh nghiệm: " + (if (lessons > 0) "đã ghi $lessons bài học vào Sổ kinh nghiệm (Bộ nhớ → Sổ kinh nghiệm)" else "không có bài học mới") + ".")
        append("\nNhắn **chạy thử** để chơi.")
    }

    /** The kind to make for an unnamed request: the first not in [existing] (games keep their kind's name as slug). */
    fun idea(existing: Set<String>): Pair<String, String> =
        IDEAS.firstOrNull { (kind, _) -> existing.none { it == kind || it.startsWith("$kind-") } } ?: IDEAS[existing.size % IDEAS.size]

    /** (slug, what to make): a named request as asked, an unnamed one becomes a kind not made yet. */
    fun plan(request: String, existing: Set<String>): Pair<String, String> {
        if (!unnamed(request)) return slug(request, existing) to request.trim().take(160)
        val (kind, what) = idea(existing)
        return slug(kind.replace('-', ' '), existing) to what
    }

    private val play = Regex("""^(cho (toi|minh|em|anh) )?(chay|choi|mo|thu|play|run)( (thu|game|tro choi|lai|di|nhe|nha|luon|ngay|xem|no|cai nay|nao))*$""")
    private val fence = Regex("```([\\w+-]*)[ \\t]*\\n([\\s\\S]*?)```")

    /** A05.34: "chạy thử", "chơi thử", "chạy game đi"… (short, nothing else asked). */
    fun wantsPlay(text: String): Boolean {
        val s = ChatIntent.fold(text.trim()).trimEnd('.', '!', ' ').replace(Regex("\\s+"), " ")
        return s.length <= 40 && play.matches(s)
    }

    /**
     * A05.49: where a script goes to run before the game's own: after <head>, else after <html>, else after the doctype.
     * Never in front of the doctype: a page that does not start with it is laid out the old way ("quirks mode").
     */
    fun headAt(html: String): Int = (Regex("(?i)<head(?:\\s[^>]*)?>").find(html) ?: Regex("(?i)<html(?:\\s[^>]*)?>").find(html)
        ?: Regex("(?i)^\\s*<!doctype[^>]*>").find(html))?.range?.last?.plus(1) ?: 0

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
        "có điểm số, thua thì hiện chữ \"Chơi lại\" và chạm để chơi lại; chữ tiếng Việt; KHÔNG dùng thư viện, ảnh hay liên kết ngoài; mã gọn dưới 180 dòng."

    /** A05.40 (Tín: "game làm ra còn quá xấu"): what a good-looking game is, in numbers a small model can follow. */
    private const val LOOK = "Giao diện đẹp: body nền tối gradient (#0b1220→#1e293b), canh giữa, không cuộn; canvas rộng 92% màn hình, " +
        "bo góc 16px, đổ bóng; vẽ vật thể bằng hình tròn/bo góc màu tươi (#22c55e, #ef4444, #facc15, #38bdf8) có viền sáng hoặc shadowBlur, " +
        "không ô vuông trơn; điểm số chữ trắng đậm 20px; nút tròn nền rgba(255,255,255,.14), chữ trắng 28px, không viền, sáng lên khi bấm; " +
        "màn hình bắt đầu và thua là lớp phủ mờ, chữ lớn; chuyển động bằng requestAnimationFrame; có hiệu ứng nhỏ khi ghi điểm."
    private const val ANSWER = "Chỉ trả lời đúng MỘT khối ```html chứa TOÀN BỘ tệp, không giải thích."

    /** A05.40 (Tín: "khi yêu cầu sửa thì AI viết lại toàn bộ… tốn thời gian"): changes come back as numbered-line edits. */
    private const val EDITS = "KHÔNG viết lại cả tệp, chỉ viết những chỗ cần đổi. Mỗi chỗ: một dòng EDIT <từ>-<đến> (số dòng bên trái) " +
        "rồi khối ```html chứa các dòng mới thay cho các dòng đó, không ghi số dòng. Chèn sau dòng n: EDIT n-n, chép lại dòng n rồi viết thêm. " +
        "Có thể nhiều EDIT, không giải thích."

    /**
     * [art] (A05.41): the studio's pictures the game may draw (Sprites.promptList), empty when there are none.
     * [lessons] (A05.46): what the AI learnt from earlier games (LessonBook.prompt), empty when nothing.
     */
    fun createPrompt(request: String, art: String = "", lessons: String = ""): String =
        "Viết trò chơi HTML5: \"${request.take(300)}\". Nếu chưa rõ, tự chọn một trò chơi đơn giản.\n$RULES\n$LOOK\n${extra(art)}${extra(lessons)}$ANSWER"

    private fun extra(art: String) = if (art.isBlank()) "" else art.trim() + "\n"

    /** The game with line numbers ("12| …") so the AI can say which lines to change. */
    fun numbered(html: String): String = html.split("\n").mapIndexed { i, line -> "${i + 1}| $line" }.joinToString("\n")

    fun fixPrompt(request: String, html: String, errors: List<String>, art: String = ""): String =
        "Trò chơi \"${request.take(80)}\" khi chạy thử có lỗi:\n" + errors.take(4).joinToString("\n") { "- " + it.take(220) } +
            "\nSửa các lỗi đó, giữ nguyên trò chơi. $EDITS\n$RULES\n${extra(art)}```\n${numbered(html)}\n```"

    fun editPrompt(change: String, html: String, art: String = "", lessons: String = ""): String =
        "Đây là trò chơi hiện tại (mỗi dòng có số). Sửa theo yêu cầu: \"${change.take(200)}\". $EDITS\n$RULES\n$LOOK\n${extra(art)}${extra(lessons)}```\n${numbered(html)}\n```"

    /** The old way, kept for when the edits do not fit the file: the whole file again. */
    fun improvePrompt(change: String, html: String, art: String = ""): String =
        "Đây là trò chơi hiện tại. Sửa theo yêu cầu: \"${change.take(200)}\". Giữ phần còn lại chạy được. $RULES\n$LOOK\n${extra(art)}$ANSWER\n```html\n$html\n```"

    /**
     * Output tokens for line edits: far fewer than a whole file. A05.51: up to 1600; with Gemma a numbered 200-line game is
     * ~3,300 tokens, which with 796 more did not fit the old 4096 context ("cho rắn chạy chậm hơn" failed at once).
     */
    fun editTokens(prompt: String): Int = (QwenArch.CONTEXT - 300 - prompt.length / 3).coerceIn(300, 1600)

    data class LineEdit(val from: Int, val to: Int, val lines: List<String>)
    data class Revision(val html: String, val edits: Int)

    private val editBlock = Regex("""(?m)^[ \t*#>-]*(?:EDIT|SỬA|SUA)\s+(?:dòng\s+|dong\s+)?(\d{1,4})(?:\s*[-–]\s*(\d{1,4}))?[^\n]*\n\s*```[\w+-]*[ \t]*\r?\n([\s\S]*?)```""")
    private val numberPrefix = Regex("""^\s{0,3}\d{1,4}\| """)

    /**
     * "EDIT 12-14" + ```…``` blocks in a reply (line numbers the model copied from the prompt are taken off). A05.51: with no
     * such block, "EDIT 12-14" and the lines after it up to the next EDIT (the real Gemma's fix came without ```).
     */
    fun lineEdits(reply: String): List<LineEdit> {
        val fenced = editBlock.findAll(reply).map { m ->
            val from = m.groupValues[1].toInt()
            val to = m.groupValues[2].toIntOrNull() ?: from
            val body = m.groupValues[3].trimEnd('\n', '\r', ' ').split("\n").map { it.trimEnd('\r') }
            val lines = body.map { it.replace(numberPrefix, "") }
            LineEdit(from, to, if (lines.size == 1 && lines[0].isEmpty()) emptyList() else lines)
        }.toList()
        if (fenced.isNotEmpty()) return fenced
        val lines = reply.split("\n").map { it.trimEnd('\r') }
        val heads = lines.indices.filter { editHead.matches(lines[it]) }
        return heads.mapIndexed { k, at ->
            val m = editHead.find(lines[at])!!
            val from = m.groupValues[1].toInt()
            val body = lines.subList(at + 1, heads.getOrElse(k + 1) { lines.size })
                .filterNot { it.trimStart().startsWith("```") }.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }
            LineEdit(from, m.groupValues[2].toIntOrNull() ?: from, body.map { it.replace(numberPrefix, "") })
        }
    }
    private val editHead = Regex("""[ \t*#>-]*(?:EDIT|SỬA|SUA)\s+(?:dòng\s+|dong\s+)?(\d{1,4})(?:\s*[-–]\s*(\d{1,4}))?[^\n]*""")

    /** Net "(", "[" and "{" left open by [lines] (strings and comments are counted too: rare in game code, and both sides alike). */
    private fun brackets(lines: List<String>): IntArray {
        val open = IntArray(3)
        for (line in lines) for (ch in line) when (ch) {
            '(' -> open[0]++; ')' -> open[0]--; '[' -> open[1]++; ']' -> open[1]--; '{' -> open[2]++; '}' -> open[2]--
        }
        return open
    }

    /**
     * A05.51: the edits that keep the file's brackets as they are, or bring them closer to closed (a fix for a missing "}").
     * The real Gemma, asked to fix its snake, sent the right two lines plus "EDIT 326-326" with a whole new keydown handler
     * for that one line: applied, the old handler's body would stay below it and the file would not run.
     */
    fun wellFormed(base: String, edits: List<LineEdit>): List<LineEdit> {
        val lines = base.split("\n")
        val file = brackets(lines)
        val before = file.sumOf { kotlin.math.abs(it) }
        return edits.filter { e ->
            if (e.from < 1 || e.to < e.from || e.to > lines.size) return@filter true   // applyEdits refuses the set
            val old = brackets(lines.subList(e.from - 1, e.to))
            val new = brackets(e.lines)
            old.contentEquals(new) || (0..2).sumOf { kotlin.math.abs(file[it] - old[it] + new[it]) } < before
        }
    }

    /** Applies [edits] (from the bottom up); null when one is out of the file or they overlap. */
    fun applyEdits(html: String, edits: List<LineEdit>): String? {
        val lines = html.split("\n").toMutableList()
        var above = Int.MAX_VALUE
        for (e in edits.sortedByDescending { it.from }) {
            if (e.from < 1 || e.to < e.from || e.to > lines.size || e.to >= above) return null
            above = e.from
            repeat(e.to - e.from + 1) { lines.removeAt(e.from - 1) }
            lines.addAll(e.from - 1, e.lines)
        }
        return lines.joinToString("\n")
    }

    /**
     * The game after the AI's reply: its line edits applied to [base], or (no base, or a whole file sent anyway) the file in
     * the reply. Null when neither works; a code snippet is never taken for the whole game.
     */
    fun revise(reply: String, base: String?): Revision? {
        if (base != null) {
            val found = lineEdits(reply)
            if (found.isNotEmpty()) {
                val edits = wellFormed(base, found)
                return if (edits.isEmpty()) null else applyEdits(base, edits)?.let { Revision(it, edits.size) }
            }
            return extract(reply)?.takeIf { Regex("(?i)<html|<!doctype").containsMatchIn(it) }?.let { Revision(it, 0) }
        }
        return extract(reply)?.let { Revision(it, 0) }
    }

    /** A05.51: prompts whose answer is one whole file (new game, whole file again), not line edits. */
    fun wholeFile(prompt: String): Boolean = ANSWER in prompt

    /**
     * A05.51: a whole-file answer is done once its ```html block is closed after </html>. Nothing after it is used, and on
     * the phone every token costs time, so the writing stops there.
     */
    fun wholeFileDone(text: String): Boolean {
        val open = text.indexOf("```html", ignoreCase = true)
        if (open < 0) return false
        val end = htmlEnd.find(text, open + 7) ?: return false
        return text.indexOf("```", end.range.last + 1) >= 0
    }
    private val htmlEnd = Regex("(?i)</html\\s*>")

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

    /** Problems found without running the file; [sprites] (A05.41) the studio's picture names, to catch SPRITES.x that does not exist. */
    fun problems(html: String, sprites: Set<String>? = null): List<String> = buildList {
        if (html.length > MAX_HTML) add("Mã quá dài (${html.length} ký tự, tối đa $MAX_HTML): bỏ bớt chú thích, dòng trống và phần lặp lại.")
        val opens = Regex("(?i)<script").findAll(html).count()
        val closes = Regex("(?i)</script\\s*>").findAll(html).count()
        if (opens == 0) add("Thiếu mã JavaScript trong thẻ <script>.")
        else if (closes < opens || !Regex("(?i)</html\\s*>").containsMatchIn(html)) add("Mã bị cắt giữa chừng (thiếu </script> hoặc </html>), hãy viết gọn hơn.")
        if (Regex("(?i)(src|href)\\s*=\\s*[\"']?\\s*(https?:)?//").containsMatchIn(html) || Regex("(?i)import\\s.*from\\s*[\"']https?:").containsMatchIn(html))
            add("Dùng thư viện hoặc tệp từ mạng (bị chặn), hãy viết mã thuần trong tệp.")
        // A05.38: arrow keys only = unplayable on the phone (Tín: "thiếu nút di chuyển").
        if (steers.containsMatchIn(html) && !Regex("(?i)<button").containsMatchIn(html)) add(NO_BUTTONS)
        if (sprites != null) {
            val missing = Sprites.missing(html, sprites)
            if (missing.isNotEmpty()) add("Không có ảnh " + missing.joinToString(", ") { "SPRITES.$it" } + " trong Xưởng đồ họa" +
                (if (sprites.isEmpty()) "; vẽ bằng hình thay cho ảnh." else "; chỉ dùng: " + sprites.sorted().take(16).joinToString(", ") + "."))
        }
    }

    /** A05.46: the lesson an error of the check teaches; no line number (the same mistake in another game is the same lesson). */
    fun lesson(error: String): String =
        error.replace(Regex("^dòng \\d+: "), "Lỗi JavaScript: ").replace(Regex("\\s+"), " ").trim().take(200)

    const val NO_BUTTONS ="Game điều khiển bằng phím nhưng không có nút: điện thoại không có bàn phím, cần 4 nút <button> ◀ ▲ ▼ ▶ hiện ngay dưới canvas."
    private val steers = Regex("Arrow(Up|Down|Left|Right)|\\b(keyCode|which)\\b")

    /**
     * A05.39, phone 00:22: the AI's rewrite said "không thấy lỗi" yet no button showed. The sandbox measures the page like a
     * tester ("w=…;h=…;b=VH,…;bg=…;cw=…;d=…") and the AI is told what is wrong, to fix it itself:
     * buttons (V on screen, H reacts to a tap) for games steered by keys; A05.40 the look (bg page background set, cw canvas
     * width in % of the screen, d buttons still in the browser's default grey look) for every game.
     */
    /**
     * A05.51 (host run with the real Gemma: its snake stood still at the start, so 0.2 s after "Bắt Đầu" it "bit its tail"):
     * the sandbox saw the game lost 0.6 s after starting it, before any key or button.
     */
    const val LOST_AT_ONCE = "Vừa bắt đầu, chưa bấm gì mà game đã thua ngay (chưa tới 1 giây đã hiện chữ thua hoặc \"Chơi lại\"): " +
        "lúc bắt đầu vật phải có sẵn hướng đi (ví dụ rắn đi sang phải, không đứng yên), kiểm tra va chạm với chính nó và vị trí xuất phát."

    /**
     * A05.53: the real Gemma's Python-to-web snake (414 lines) stopped at "dòng 152: Uncaught SyntaxError", one "}" missing in
     * its own SPRITES object, and two AI fix rounds did not find it; one "}" at the end of line 151 made it run (Chromium).
     * The one-character changes at the line of a SyntaxError, for the app to check in the sandbox before an AI round: a "}",
     * ")" or "]" at the end of the line before or at the start of the line, or one of them taken out of the line.
     */
    fun syntaxRepairs(html: String, error: String): List<String> {
        val at = syntaxError.find(error)?.groupValues?.get(1)?.toIntOrNull() ?: return emptyList()
        val lines = html.split("\n")
        if (at < 1 || at > lines.size) return emptyList()
        val i = at - 1
        fun with(line: Int, text: String) = lines.toMutableList().also { it[line] = text }.joinToString("\n")
        val out = LinkedHashSet<String>()
        val cur = lines[i]
        val lead = cur.length - cur.trimStart().length
        for (c in "})]") {
            if (i > 0) out += with(i - 1, lines[i - 1].trimEnd() + c)
            out += with(i, cur.substring(0, lead) + c + cur.substring(lead))
        }
        for (c in "})]") cur.indexOf(c).takeIf { it >= 0 }?.let { out += with(i, cur.removeRange(it, it + 1)) }
        out.remove(html)
        return out.toList()
    }

    /** "dòng 152: Uncaught SyntaxError: …" from the sandbox check: the line of a syntax error in the game. */
    private val syntaxError = Regex("""^dòng (\d+): .*SyntaxError""")

    fun isSyntaxError(error: String): Boolean = syntaxError.containsMatchIn(error)

    fun pageProblems(probe: String, html: String): List<String> {
        val f = probe.trim('"').split(';').mapNotNull { it.split('=', limit = 2).takeIf { p -> p.size == 2 }?.let { p -> p[0] to p[1] } }.toMap()
        val w = f["w"]?.toIntOrNull() ?: 0
        val h = f["h"]?.toIntOrNull() ?: 0
        if (w < 100 || h < 100) return emptyList()      // the page was not laid out: nothing measured
        val out = mutableListOf<String>()
        if (f["o"] == "1") out += LOST_AT_ONCE
        if (steers.containsMatchIn(html)) {
            val buttons = f["b"].orEmpty().split(',').filter { it.length == 2 }
            val shown = buttons.filter { it[0] == '1' }
            when {
                buttons.isEmpty() -> out += NO_BUTTONS
                shown.size < 2 -> out += "Có ${buttons.size} nút nhưng không hiện trên màn hình ${w}x${h}px (bị ẩn, quá nhỏ hoặc nằm ngoài khung): " +
                    "đặt 4 nút ◀ ▲ ▼ ▶ ngay dưới canvas, canvas cao tối đa 60% màn hình."
                shown.none { it[1] == '1' } -> out += "Các nút ◀ ▲ ▼ ▶ hiện ra nhưng bấm không có tác dụng: gắn addEventListener('touchstart') và ('click') cho từng nút để đổi hướng."
            }
        }
        if (f["bg"] == "0") out += "Giao diện: trang còn nền trắng mặc định, đặt cho body nền tối gradient (#0b1220→#1e293b)."
        val cw = f["cw"]?.toIntOrNull() ?: 0
        if (cw in 1..59) out += "Giao diện: khung game nhỏ (rộng $cw% màn hình), cho canvas rộng khoảng 92%."
        val plain = f["d"]?.toIntOrNull() ?: 0
        if (plain > 0) out += "Giao diện: $plain nút còn kiểu mặc định (xám, vuông), làm nút tròn nền rgba(255,255,255,.14), chữ trắng 28px, không viền."
        return out
    }

    private val feedback = Regex("""\b(game|tro choi|nut|di chuyen|duy chuyen|dieu khien|bam|cham|man hinh|toc do|diem|chet|thua|thang|level|man choi|do hoa|sprite|hinh anh|dep hon)\b""")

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
    /** A05.42: the game changed last ("làm đồ họa cho game" with no game named or open). */
    fun newest(): String? = list().maxByOrNull { File(dir(it), "index.html").lastModified() }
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
