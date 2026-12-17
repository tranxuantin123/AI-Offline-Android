package com.example.aioffline

import java.text.Normalizer

internal enum class ChatIntentKind { EDIT_CODE, READ_PROJECT, NEW_PROJECT }

/**
 * Understands short programming commands typed in chat, misspelled or without marks
 * ("sữa mã", "sua ma", "xửa lỗi" all mean "sửa mã"), so the app can guide the user
 * instead of letting the small offline model guess ("sữa" = milk).
 */
internal object ChatIntent {
    private val WORD = Regex("[\\p{L}\\p{M}\\p{N}]+")
    private val MARKS = Regex("\\p{M}+")
    private const val MAX_WORDS = 8

    private val EDIT = setOf("sua", "xua", "fix", "debug", "chinh", "edit")
    private val READ = setOf("doc", "xem", "phantich", "kiemtra", "review", "mo")
    private val NEW = setOf("tao", "lam", "viet", "xaydung")
    private val CODE = setOf(
        "ma", "code", "loi", "bug", "file", "tep", "duan", "project", "app", "ungdung",
        "chuongtrinh", "nguon", "source", "thumuc", "khoma", "ham", "script"
    )
    private val BUILDS = setOf("duan", "project", "app", "ungdung", "chuongtrinh", "game", "web", "website", "trochoi")
    private val FILLER = setOf(
        "giup", "toi", "minh", "tui", "em", "anh", "chi", "ban", "ai", "cho", "di", "nhe", "nha", "voi",
        "ne", "dum", "ho", "cai", "nay", "do", "the", "nao", "sao", "lam", "hay", "oi", "a", "can", "muon",
        "moi", "mot", "cac", "nhung", "lai", "luon", "giu", "duoc", "khong", "ko", "dang", "cua", "trong", "va",
        "tu", "thu", "nho", "dongian", "ngay"
    )
    private val JOIN = mapOf(
        "du" to "an", "ung" to "dung", "chuong" to "trinh", "thu" to "muc",
        "phan" to "tich", "kiem" to "tra", "xay" to "dung", "kho" to "ma", "tro" to "choi", "don" to "gian"
    )
    private val MA_FORMS = setOf("ma", "mã", "má", "mả", "mạ")

    fun fold(s: String): String =
        MARKS.replace(Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD), "").replace('đ', 'd')

    /** Folded words with common two-word terms joined ("dự án" -> "duan"); "mà" never counts as "mã". */
    private fun tokens(text: String): List<String> {
        val raw = WORD.findAll(Normalizer.normalize(text.lowercase(), Normalizer.Form.NFC)).map { it.value }.toList()
        val out = mutableListOf<String>()
        var i = 0
        while (i < raw.size) {
            val f = if (raw[i] == "mà") "ma_" else fold(raw[i])
            val next = raw.getOrNull(i + 1)?.let(::fold)
            val pair = JOIN[f]
            if (pair != null && next == pair && !(f == "kho" && raw[i + 1] == "mà")) {
                out += f + pair; i += 2
            } else {
                out += f; i++
            }
        }
        return out
    }

    /** Folded words for routing (A05.33 ToolRouter). */
    fun words(text: String): List<String> = tokens(text)

    /** A bare programming command (only known words, ≤8 words, no code or newline), or null. */
    fun detect(text: String): ChatIntentKind? {
        val t = text.trim()
        if (t.isEmpty() || '\n' in t || "```" in t || ':' in t || t.length > 80) return null
        val w = tokens(t)
        if (w.isEmpty() || w.size > MAX_WORDS) return null
        val known = EDIT + READ + NEW + CODE + BUILDS + FILLER
        if (w.any { it !in known }) return null
        fun verbThen(verbs: Set<String>, objects: Set<String>): Boolean {
            val v = w.indexOfFirst { it in verbs }
            return v >= 0 && w.drop(v + 1).any { it in objects }
        }
        return when {
            verbThen(EDIT, CODE) -> ChatIntentKind.EDIT_CODE
            verbThen(READ, CODE) -> ChatIntentKind.READ_PROJECT
            verbThen(NEW, BUILDS) || verbThen(NEW, setOf("ma", "code")) -> ChatIntentKind.NEW_PROJECT
            else -> null
        }
    }

    /**
     * "sữa", "sửa mã", "sửa dự án này": asks for an edit without saying what to change
     * (no file, feature or error named), so the project AI explores the project by itself first.
     */
    fun vagueEdit(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty() || '\n' in t || t.length > 60) return false
        val w = tokens(t)
        if (w.isEmpty() || w.size > MAX_WORDS || w.none { it in EDIT }) return false
        val generic = EDIT + FILLER + (CODE + BUILDS - setOf("loi", "bug"))
        return w.all { it in generic }
    }

    /** "tự tạo dự án đi", "tạo đi": asks to create without saying what (no game, app or feature named). */
    fun genericNew(text: String): Boolean {
        val w = tokens(text.trim())
        if (w.isEmpty() || w.size > MAX_WORDS || w.none { it in NEW }) return false
        return w.all { it in NEW || it in FILLER || it in setOf("duan", "project", "ma", "code") }
    }

    /** What to build: a generic "tự tạo dự án đi" reuses the user's last concrete request ("làm một game") from [earlier] (oldest first). */
    /** A05.40: "dự án khác", "cái khác": the user wants something else, not the earlier request again. */
    fun wantsAnother(text: String): Boolean = Regex("""\bkhac\b""").containsMatchIn(fold(text))

    fun newProjectRequest(text: String, earlier: List<String>): String =
        if (!genericNew(text) || wantsAnother(text)) text.trim()
        else earlier.asReversed().take(6).firstOrNull { detect(it) == ChatIntentKind.NEW_PROJECT && !genericNew(it) }?.trim() ?: text.trim()

    /** The project AI's task for a new project (kept under the 300-character task limit of the prompts). */
    fun newProjectTask(request: String): String =
        "Tạo dự án mới: \"${request.take(60)}\". Nếu yêu cầu chung chung, làm bản nhỏ bằng Python thuần chạy trong Termux " +
            "(game: đoán số). Bước: PLAN, NEW <tên-ngắn>, CREATE main.py, CREATE test_main.py (unittest, không nhập bàn phím), " +
            "CREATE README.md, TEST python; lỗi thì READ/EDIT rồi TEST lại."

    /** The task given to the project AI for a vague "sửa mã": find out what the code is, then fix what is clearly wrong. */
    const val EXPLORE_TASK = "Tự tìm hiểu dự án rồi sửa: READ README và tệp chính để biết mã làm gì; " +
        "nếu có kiểm thử thì TEST; tìm lỗi rõ ràng và sửa ít dòng; nếu không chắc thì không sửa, " +
        "chỉ báo dự án làm gì, lỗi/điểm cần sửa và đề xuất."

    /** "sữa mã" / "sua ma" / "xửa lỗi" -> "sửa mã" / "sửa mã" / "sửa lỗi"; anything else is kept as typed. */
    fun fixTypos(text: String): String {
        val s = Normalizer.normalize(text, Normalizer.Form.NFC)
        val words = WORD.findAll(s).toList()
        if (words.size < 2) return text
        val sb = StringBuilder()
        var last = 0
        var changed = false
        for (k in 0 until words.size - 1) {
            val verb = words[k]
            val obj = words[k + 1]
            val lv = verb.value.lowercase()
            val fv = fold(lv)
            if (fv != "sua" && fv != "xua") continue
            if (s.substring(verb.range.last + 1, obj.range.first).isNotBlank()) continue
            val lo = obj.value.lowercase()
            val fo = fold(lo)
            val isMa = lo in MA_FORMS
            val after = words.getOrNull(k + 2)?.value?.let(::fold)
            val isCode = isMa || (fo in CODE && fo != "ma") ||
                (JOIN[fo]?.let { it == after && fo + it in CODE } == true)
            val fixVerb = lv != "sửa"
            val fixObj = isMa && lo != "mã"
            if (!isCode || !(fixVerb || fixObj)) continue
            if (fixVerb) {
                sb.append(s, last, verb.range.first).append(sameCase(verb.value, "sửa"))
                last = verb.range.last + 1
            }
            if (fixObj) {
                sb.append(s, last, obj.range.first).append(sameCase(obj.value, "mã"))
                last = obj.range.last + 1
            }
            changed = true
        }
        if (!changed) return text
        sb.append(s, last, s.length)
        return sb.toString()
    }

    private fun sameCase(original: String, word: String): String = when {
        original.length > 1 && original.all { !it.isLetter() || it.isUpperCase() } -> word.uppercase()
        original.first().isUpperCase() -> word.replaceFirstChar { it.uppercase() }
        else -> word
    }

    fun guide(kind: ChatIntentKind, projectLabel: String): String {
        val folder = "đang chọn: `$projectLabel`"
        return when (kind) {
            ChatIntentKind.EDIT_CODE -> """
                Anh muốn **sửa mã**. Để AI tự đọc và sửa mã trong dự án:
                1. Vào **Kho mã → Bộ nhớ máy**, mở thư mục dự án ($folder).
                2. Bấm **Bật AI đọc & sửa dự án** bên dưới.
                3. Gõ việc cần làm, ví dụ: *sửa lỗi nút Gửi không chạy trong main.py*.

                AI sẽ tự đọc tệp, cho xem phần thay đổi và hỏi trước khi ghi. Hoặc dán đoạn mã kèm thông báo lỗi vào đây để hỏi trực tiếp.
            """.trimIndent()
            ChatIntentKind.READ_PROJECT -> """
                Anh muốn **AI đọc dự án**:
                1. Vào **Kho mã → Bộ nhớ máy**, mở thư mục dự án ($folder).
                2. Bấm **Bật AI đọc & sửa dự án** bên dưới.
                3. Gõ ví dụ: *đọc dự án và tóm tắt cấu trúc, các tệp chính*.

                AI chỉ đọc khi anh chưa yêu cầu sửa.
            """.trimIndent()
            ChatIntentKind.NEW_PROJECT -> """
                Anh muốn **tạo dự án mới**:
                1. Vào **Kho mã → Bộ nhớ máy**, mở (hoặc tạo) một thư mục trống ($folder).
                2. Bấm **Bật AI đọc & sửa dự án** bên dưới.
                3. Mô tả yêu cầu, ví dụ: *tạo app Python ghi chú, có kiểm thử*.

                AI sẽ lập kế hoạch, tạo tệp và chạy kiểm thử (hỏi trước khi ghi và chạy lệnh).
            """.trimIndent()
        }
    }
}
