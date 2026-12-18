package com.example.aioffline

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.Normalizer

/** A05.46: which work a lesson is for; the prompts of that work get it. */
internal enum class LessonKind(val title: String) { GAME("Game"), DRAW("Vẽ"), CODE("Lập trình"), CHAT("Trò chuyện") }

/** A05.46: where a lesson came from. */
internal enum class LessonFrom(val title: String) {
    CHECK("Lỗi AI tự gặp khi chạy thử"), USER("Bạn phải nhắc"), RULE("Bạn dặn"), WEB("Tự học trên mạng")
}

internal data class Lesson(
    val id: Long, val kind: LessonKind, val from: LessonFrom, val text: String,
    /** WEB: what was studied ("mdn:mobile_touch", "web:ha noi"); the others: empty. */
    val topic: String = "", val title: String = "", val url: String = "",
    val at: Long = 0, val seen: Int = 1, val used: Int = 0
) {
    /** The line a prompt gets. */
    fun line(): String = when (from) {
        LessonFrom.CHECK -> "Tránh lỗi đã gặp khi chạy thử: $text"
        LessonFrom.USER -> "Người dùng từng phải nhắc: «$text»"
        LessonFrom.RULE -> "Người dùng dặn: «$text»"
        LessonFrom.WEB -> (if (title.isBlank()) "" else "(${title.substringAfter("· ").take(40)}) ") + text
    }

    fun encode(): JSONObject = JSONObject().put("id", id).put("kind", kind.name).put("from", from.name).put("text", text)
        .put("topic", topic).put("title", title).put("url", url).put("at", at).put("seen", seen).put("used", used)

    companion object {
        fun decode(o: JSONObject): Lesson? = runCatching {
            Lesson(o.getLong("id"), LessonKind.valueOf(o.getString("kind")), LessonFrom.valueOf(o.getString("from")),
                o.getString("text"), o.optString("topic"), o.optString("title"), o.optString("url"),
                o.optLong("at"), o.optInt("seen", 1), o.optInt("used"))
        }.getOrNull()?.takeIf { it.text.isNotBlank() }
    }
}

/**
 * A05.46 "Sổ kinh nghiệm" (Tín: "nân cấp ai tự huấn luyện và tìm hiểu trên internet để huấn luyện"). The model's weights
 * cannot be trained on the phone, so the AI learns the way a person keeps a notebook: the mistakes the game check found in
 * its own work, what the user had to ask for, what the user told it to remember, and notes it wrote from public pages.
 * Later work of the same kind gets the fitting lessons in its prompt. Kept on this phone only (files/lessons.json), never
 * a password or a key: the user sees every lesson in Bộ nhớ and can delete it.
 */
internal class LessonBook(private val file: File, private val clock: () -> Long = System::currentTimeMillis) {
    companion object {
        const val MAX = 240
        const val TEXT = 220
        private val SPACES = Regex("\\s+")
        private val CONTROL = Regex("[\\p{Cc}\\p{Cf}]")
        private val NON_WORD = Regex("[^a-z0-9]+")
        private val DIGITS = Regex("[0-9]+")
        /** Folded words of a password, key or code: such text is never kept. */
        private val SECRET_WORDS = Regex(
            "(?:^| )(?:mat khau|password|passwd|ma pin|otp|token|api ?key|apikey|secret|bearer|private key|khoa rieng|cccd|" +
                "so the|ma xac minh|keystore|so tai khoan)(?: |$)"
        )
        private val SECRET_SHAPES = Regex("(?:ghp|gho|ghs|github_pat|sk|xox[abp])[-_][A-Za-z0-9_-]{8,}|[A-Za-z0-9+/_-]{32,}")
        private val STOP = setOf(
            "cho", "cua", "mot", "nhung", "cac", "la", "va", "voi", "khi", "trong", "nay", "do", "thi", "ma", "de", "co", "khong",
            "ko", "duoc", "hay", "nhe", "nha", "toi", "minh", "ban", "ai", "lam", "the", "nao", "gi", "roi", "con", "cai", "chu",
            "bi", "ra", "vao", "len", "xuong", "tren", "duoi", "o", "tu", "den", "hon", "nua", "lai", "cung", "rat", "qua", "di",
            "the", "and", "for", "with", "from", "this", "that", "are", "you", "can", "use", "game"
        )

        fun clean(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC).replace(CONTROL, " ")
            .replace(SPACES, " ").trim().let { if (it.length <= TEXT) it else it.take(TEXT - 1).trimEnd() + "…" }

        fun secret(text: String): Boolean {
            val folded = " " + ChatIntent.fold(text).replace(NON_WORD, " ").trim() + " "
            return SECRET_WORDS.containsMatchIn(folded) || SECRET_SHAPES.containsMatchIn(text)
        }

        /** Folded words that say what a text is about (short and common words left out). */
        fun words(text: String): Set<String> =
            ChatIntent.fold(text).split(NON_WORD).filter { it.length >= 2 && it !in STOP && !it.all(Char::isDigit) }.toSet()

        /** Two texts that say the same thing (numbers and punctuation aside). */
        fun same(a: String, b: String): Boolean {
            fun key(s: String) = ChatIntent.fold(s).replace(DIGITS, "").replace(NON_WORD, " ").trim()
            if (key(a) == key(b)) return true
            val x = words(a)
            val y = words(b)
            if (x.size < 3 || y.size < 3) return false
            return (x intersect y).size * 10 >= (x union y).size * 8
        }
    }

    private var cache: MutableList<Lesson>? = null

    private fun list(): MutableList<Lesson> = cache ?: runCatching {
        val a = JSONArray(file.readText())
        (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(Lesson::decode) }.toMutableList()
    }.getOrElse { mutableListOf() }.also { cache = it }

    private fun save(items: List<Lesson>): Boolean = runCatching {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(JSONArray().apply { items.forEach { put(it.encode()) } }.toString())
        if (!tmp.renameTo(file)) {
            file.delete()
            check(tmp.renameTo(file))
        }
        true
    }.getOrDefault(false)

    /** Newest first. */
    @Synchronized fun all(): List<Lesson> = list().sortedByDescending { it.at }

    @Synchronized fun size(): Int = list().size

    /**
     * Keeps a lesson; the same lesson again only counts once more (and comes first again). Null when there is nothing to keep
     * or it looks like a password or a key.
     */
    @Synchronized fun add(kind: LessonKind, from: LessonFrom, text: String, topic: String = "", title: String = "", url: String = ""): Lesson? {
        val t = clean(text)
        if (t.length < 6 || secret(t) || secret(topic)) return null
        val items = list()
        val now = clock()
        val i = items.indexOfFirst { it.kind == kind && same(it.text, t) }
        val kept = if (i >= 0) {
            items[i].copy(text = t, at = now, seen = items[i].seen + 1).also { items[i] = it }
        } else {
            val id = maxOf(now, (items.maxOfOrNull { it.id } ?: 0L) + 1)
            Lesson(id, kind, from, t, clean(topic).take(80), clean(title).take(80), url.take(300), now).also { items += it }
        }
        while (items.size > MAX) {
            // The rules the user gave stay; of the rest, the least seen and used, oldest first, go.
            val out = items.filter { it.from != LessonFrom.RULE }.minWithOrNull(compareBy<Lesson>({ it.seen + it.used }, { it.at }))
                ?: items.minBy { it.at }
            items.remove(out)
        }
        save(items)
        return kept
    }

    @Synchronized fun remove(id: Long): Boolean {
        val items = list()
        if (!items.removeAll { it.id == id }) return false
        return save(items)
    }

    @Synchronized fun clear(): Boolean {
        list().clear()
        return save(emptyList())
    }

    @Synchronized fun studied(topic: String): Boolean = list().any { it.from == LessonFrom.WEB && it.topic == topic }

    /**
     * The lessons for work of [kinds] about [about], the most useful first, within [budget] characters: the user's rules,
     * what the user had to ask for, the mistakes seen most often; notes from the web for games, drawing and code always
     * fit their kind, for chat only when they are about the question.
     */
    @Synchronized fun pick(kinds: Set<LessonKind>, about: String, budget: Int, max: Int = 6): List<Lesson> {
        val want = words(about)
        val now = clock()
        val scored = list().filter { it.kind in kinds }.mapNotNull { l ->
            val overlap = (words(l.text + " " + l.topic) intersect want).size
            if (l.from == LessonFrom.WEB && l.kind == LessonKind.CHAT && overlap < minOf(2, want.size.coerceAtLeast(1))) return@mapNotNull null
            val base = when (l.from) { LessonFrom.RULE -> 8; LessonFrom.USER -> 5; LessonFrom.CHECK -> 3; LessonFrom.WEB -> 1 }
            val fresh = if (now - l.at < 7L * 24 * 3600 * 1000) 1 else 0
            l to (base + 3 * overlap + minOf(l.seen, 4) + fresh)
        }.sortedWith(compareByDescending<Pair<Lesson, Int>> { it.second }.thenByDescending { it.first.at })
        val out = mutableListOf<Lesson>()
        var size = 0
        var checks = 0
        var notes = 0
        for ((l, _) in scored) {
            if (out.size >= max) break
            if (l.from == LessonFrom.CHECK && checks >= 3) continue
            if (l.from == LessonFrom.WEB && notes >= 3) continue
            val line = l.line().length + 3
            if (size + line > budget) continue
            out += l
            size += line
            if (l.from == LessonFrom.CHECK) checks++
            if (l.from == LessonFrom.WEB) notes++
        }
        return out
    }

    /** The prompt block for [pick] (empty when there is none); the lessons given count as used. */
    @Synchronized fun prompt(kinds: Set<LessonKind>, about: String, budget: Int): String {
        val picked = pick(kinds, about, budget)
        if (picked.isEmpty()) return ""
        val ids = picked.map { it.id }.toSet()
        val items = list()
        items.replaceAll { if (it.id in ids) it.copy(used = it.used + 1) else it }
        save(items)
        val head = if (LessonKind.CHAT in kinds && kinds.size == 1)
            "Ghi chú AI đã tự học và lời dặn của người dùng (dùng nếu liên quan, không nhắc lại nguyên văn):"
        else "Kinh nghiệm AI đã tự học (từ lỗi cũ, lời dặn của người dùng, tài liệu đã đọc), làm theo:"
        return head + "\n" + picked.joinToString("\n") { "- " + it.line() }
    }
}

internal sealed class LearnAsk {
    /** Read about [topic] on the web and keep notes; null: the AI picks what to study (its mistakes first). */
    data class Study(val topic: String?) : LearnAsk()
    data class Remember(val rule: String, val kind: LessonKind) : LearnAsk()
    object Show : LearnAsk()
    /** A question about whether / how the AI learns. */
    object Explain : LearnAsk()
}

/** A05.46: chat messages that teach the AI, ask it to study, or show what it learnt. */
internal object LearnIntent {
    private val NON_WORD = Regex("[^a-z0-9]+")
    private val STUDY = listOf(
        listOf("tu", "hoc"), listOf("tu", "tim", "hieu"), listOf("tu", "nghien", "cuu"), listOf("tu", "huan", "luyen"),
        listOf("tu", "dao", "tao"), listOf("tu", "hoc", "hoi")
    )
    /** Study words that count only with the web named ("học … trên mạng"). */
    private val WEB_STUDY = listOf(listOf("hoc", "hoi"), listOf("tim", "hieu"), listOf("nghien", "cuu"), listOf("hoc"), listOf("huan", "luyen"))
    private val WEB = Regex("(?:^| )(?:tren|qua|tu|tim tren|search) (?:mang|internet|web|google|wikipedia)(?: |$)")
    /** Where the topic ends ("… trên mạng", "… để huấn luyện", "… và …", "… đi"). */
    private val ENDS = listOf(
        listOf("tren", "mang"), listOf("tren", "internet"), listOf("tren", "web"), listOf("qua", "mang"), listOf("qua", "internet"),
        listOf("tu", "internet"), listOf("tu", "mang"), listOf("de", "huan", "luyen"), listOf("de", "hoc"), listOf("de", "lam"),
        listOf("va"), listOf("roi"), listOf("di"), listOf("nhe"), listOf("nha"), listOf("giup", "toi"), listOf("giup", "minh"), listOf("cho", "toi")
    )
    private val LEAD_NOISE = setOf("them", "ve", "nua")
    /** Words that may come before the study words ("h nâng cấp ai tự học", "tôi muốn AI tự học"); others ("con tôi đang tự học…") are not asking the AI. */
    private val PRE_OK = setOf(
        "h", "gio", "bay", "hay", "ai", "ban", "em", "nang", "nan", "cap", "de", "cho", "giup", "toi", "minh", "muon", "can", "phai", "nen",
        "thu", "bat", "dau", "va", "oi", "may", "tiep", "tuc", "lam", "hom", "nay", "di", "ok", "oke", "roi", "xong", "luon", "con"
    )
    private val REMEMBER_REST = listOf(
        listOf("hay", "nho", "la"), listOf("hay", "nho", "rang"), listOf("hay", "nho"), listOf("nho", "la"), listOf("nho", "rang"),
        listOf("ghi", "nho", "la"), listOf("ghi", "nho"), listOf("rut", "kinh", "nghiem", "la"), listOf("rut", "kinh", "nghiem"), listOf("nho", "giup")
    )
    private val REMEMBER_WHOLE = listOf(
        listOf("lan", "sau"), listOf("tu", "gio"), listOf("tu", "nay"), listOf("tu", "lan", "sau"), listOf("ve", "sau"),
        listOf("luon", "luon"), listOf("dung", "bao", "gio"), listOf("khong", "bao", "gio"), listOf("ko", "bao", "gio")
    )
    private val ADDRESS = setOf("ai", "ban", "em", "may", "va", "con", "oi")
    private val PERSONAL = Regex("^(?:toi|minh|tao) (?:ten|la|thich|song|o|que|sinh|lam nghe|hoc)|^(?:ten|que|nha|so dien thoai|sdt|email) (?:toi|minh|cua)")
    private val QUESTION_END = Regex("(?:^| )(?:duoc khong|duoc ko|duoc k|khong|ko|chua|the nao|nhu the nao|la gi|sao|chang|a)$")
    private val LEARN_WORDS = Regex("(?:^| )(?:tu hoc|tu huan luyen|tu dao tao|tu nghien cuu|tu tim hieu|huan luyen|hoc hoi)(?: |$)")

    private fun words(text: String): Pair<List<String>, List<String>> {
        val orig = Normalizer.normalize(text, Normalizer.Form.NFC).trim().split(Regex("\\s+"))
            .map { it.trim(',', '.', '!', '?', ':', ';', '"', '\'', '«', '»', '“', '”', '(', ')') }.filter { it.isNotEmpty() }
        return orig to orig.map { ChatIntent.fold(it).replace(NON_WORD, "") }
    }

    private fun List<String>.at(i: Int, seq: List<String>) = i + seq.size <= size && seq.indices.all { this[i + it] == seq[it] }

    private fun find(fw: List<String>, seqs: List<List<String>>, from: Int = 0): Pair<Int, Int>? {
        for (i in from until fw.size) for (s in seqs.sortedByDescending { it.size }) if (fw.at(i, s)) return i to s.size
        return null
    }

    fun detect(text: String): LearnAsk? {
        val t = Normalizer.normalize(text, Normalizer.Form.NFC).trim()
        if (t.isEmpty() || t.length > 300 || '\n' in t) return null
        val f = ChatIntent.fold(t).replace(NON_WORD, " ").trim()
        if (Regex("^(?:xem |mo |doc )?(?:so kinh nghiem|so tay kinh nghiem|kinh nghiem da hoc|bai hoc da hoc|nhung gi ai da hoc)$").matches(f) ||
            Regex("^(?:ai |ban |em )?(?:da )?(?:tu )?hoc (?:duoc )?(?:gi|nhung gi)(?: roi)?(?: chua)?$").matches(f)) return LearnAsk.Show
        val question = t.endsWith("?") || QUESTION_END.containsMatchIn(f) || f.startsWith("co the ") || f.startsWith("lam sao ")
        if (question) return if (LEARN_WORDS.containsMatchIn(f)) LearnAsk.Explain else null
        study(t)?.let { return it }
        return remember(t)
    }

    private fun study(t: String): LearnAsk.Study? {
        val (orig, fw) = words(t)
        val f = fw.joinToString(" ")
        val hit = find(fw, STUDY) ?: if (WEB.containsMatchIn(" $f ")) find(fw, WEB_STUDY) else null
        hit ?: return null
        if (hit.first > 6 || (0 until hit.first).any { fw[it] !in PRE_OK }) return null
        var i = hit.first + hit.second
        while (i < fw.size && (fw[i] in LEAD_NOISE && (fw[i] != "ve" || orig[i].lowercase() != "vẽ"))) i++
        var end = fw.size
        for (j in i until fw.size) if (ENDS.any { fw.at(j, it) }) { end = j; break }
        val topic = orig.subList(i, end).joinToString(" ").trim()
        val ok = topic.length in 2..80 && topic.split(' ').size <= 10 && Regex("[\\p{L}\\p{N} .+#-]+").matches(topic) &&
            words(topic).second.any { it.length >= 2 && it !in setOf("ai", "toi", "minh", "ban", "them", "gi", "nua", "di") }
        return LearnAsk.Study(if (ok) topic else null)
    }

    private fun remember(t: String): LearnAsk.Remember? {
        val (orig, fw) = words(t)
        var s = 0
        while (s < fw.size - 1 && fw[s] in ADDRESS) s++
        val rest = REMEMBER_REST.firstOrNull { fw.at(s, it) }
        val whole = if (rest == null) REMEMBER_WHOLE.firstOrNull { fw.at(s, it) } else null
        if (rest == null && whole == null) return null
        val from = if (rest != null) s + rest.size else s
        val rule = orig.drop(from).joinToString(" ").trim().trimStart(':', '-', ' ')
            .replaceFirstChar { it.uppercase() }
        val folded = ChatIntent.fold(rule).replace(NON_WORD, " ").trim()
        if (rule.length !in 6..200 || PERSONAL.containsMatchIn(folded)) return null
        // "lần sau mình sẽ thử lại": the user speaking of themself, not a rule for the AI.
        if (whole != null && Regex("^(?:\\S+ ){${whole.size}}(?:toi|minh|tao|em) (?:se|dang|da|di|vua)(?: |$)").containsMatchIn(folded)) return null
        return LearnAsk.Remember(rule, kindOf(rule))
    }

    /** What a rule or topic is about: game, drawing, code, else chat. */
    fun kindOf(text: String): LessonKind {
        val lower = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFC)
        val f = " " + ChatIntent.fold(lower).replace(NON_WORD, " ").trim() + " "
        fun has(vararg w: String) = w.any { f.contains(" $it ") }
        return when {
            has("game", "tro choi", "ran san moi", "nut bam", "diem so", "level", "man choi", "canvas", "html5", "choi thu") -> LessonKind.GAME
            Regex("(?<![\\p{L}])vẽ(?![\\p{L}])").containsMatchIn(lower) || has("sprite", "pixel", "anh pixel", "xuong do hoa", "hinh ve") -> LessonKind.DRAW
            Regex("(?<![\\p{L}])mã(?![\\p{L}])").containsMatchIn(lower) ||
                has("code", "lap trinh", "python", "kotlin", "java", "javascript", "html", "css", "du an", "termux") -> LessonKind.CODE
            else -> LessonKind.CHAT
        }
    }

    private val COMPLAINT = Regex(
        "(?:^| )(?:(?:ko|k|khong|chua|chang|van chua|van ko|van khong) (?:co|hien|thay|chay|duoc|dung|bam|an|di chuyen|duy chuyen|choi|nhay|ra|giong)|" +
            "thieu|bi|sai|xau|kho nhin|kho choi|qua (?:nhanh|cham|nho|to|kho|de|xau|toi|sang|it|nhieu)|dau phai|khong phai|ko phai|chang phai|" +
            "cai gi vay|gi vay|gi day|chang ra gi|nhin khong ra|chua dep|khong dep|ko dep|te qua|do qua)(?: |$)"
    )
    private val ERROR_WORD = Regex("(?<![\\p{L}])lỗi(?![\\p{L}])")
    private val ACCENTED = Regex("[\\p{M}đĐ]")

    /** A remark that says the work was wrong or lacking ("ko có nút duy chuyển", "game quá nhanh", "này đâu phải con mèo"). */
    fun complaint(text: String): Boolean {
        val t = Normalizer.normalize(text, Normalizer.Form.NFC).trim()
        if (t.isEmpty() || t.length > 240) return false
        val f = " " + ChatIntent.fold(t).replace(NON_WORD, " ").trim() + " "
        if (COMPLAINT.containsMatchIn(f)) return true
        // "lỗi" (fault), not "lời" (words): with accents written, only the accented word counts.
        val plain = !ACCENTED.containsMatchIn(Normalizer.normalize(t, Normalizer.Form.NFD))
        return if (plain) f.contains(" loi ") else ERROR_WORD.containsMatchIn(t.lowercase())
    }
}
