package com.example.aioffline

/** AI edits of a chosen line range: the model rewrites that range, the app shows a diff, the user decides. */
internal object CodeEdit {
    const val MAX_SEGMENT = 1400
    private const val DEFAULT_SEGMENT = 1100

    data class DiffLine(val kind: Char, val text: String, val oldNo: Int?, val newNo: Int?)  // ' ', '-', '+'

    fun lines(text: String): List<String> = text.split("\n")

    /** Lines to offer by default: the whole file when short, otherwise from the start up to about 1100 characters. */
    fun defaultRange(text: String): IntRange {
        val all = lines(text)
        var used = 0; var end = 0
        while (end < all.size && used + all[end].length + 1 <= DEFAULT_SEGMENT) { used += all[end].length + 1; end++ }
        return 1..maxOf(1, end)
    }

    fun segment(text: String, range: IntRange): String {
        val all = lines(text)
        return all.subList((range.first - 1).coerceIn(0, all.size), range.last.coerceIn(0, all.size)).joinToString("\n")
    }

    fun prompt(path: String, text: String, range: IntRange, request: String): String {
        val lang = GitHubClient.languageOf(path)
        return "Sửa đoạn mã trong tệp ${path.substringAfterLast('/')} (dòng ${range.first}–${range.last}) theo yêu cầu: ${request.take(300)}\n" +
            "Trả về TOÀN BỘ đoạn đã sửa trong MỘT khối ```, giữ nguyên các dòng không cần sửa, không bỏ dòng, giải thích tối đa 1 câu.\n" +
            "```$lang\n${segment(text, range)}\n```"
    }

    private val BLOCK = Regex("```[^\\n`]*\\n([\\s\\S]*?)(```|$)")

    /** The rewritten segment from the reply, or null when there is no code block. */
    fun extract(reply: String): String? = BLOCK.find(reply)?.groupValues?.get(1)?.trimEnd('\n', ' ')?.takeIf { it.isNotBlank() }

    /** Reply text outside the code block (the model's short explanation). */
    fun note(reply: String): String = BLOCK.replace(reply, "").trim().take(400)

    fun apply(text: String, range: IntRange, replacement: String): String {
        val all = lines(text)
        val from = (range.first - 1).coerceIn(0, all.size); val to = range.last.coerceIn(from, all.size)
        return (all.subList(0, from) + lines(replacement) + all.subList(to, all.size)).joinToString("\n")
    }

    /** True when the answer looks cut off (far fewer lines than the original), so the user is warned before writing. */
    fun looksTruncated(original: String, replacement: String) =
        lines(original).size >= 6 && lines(replacement).size < lines(original).size / 2

    /** Line diff: common start and end are trimmed, the middle is compared with LCS (bounded). */
    fun diff(old: String, new: String): List<DiffLine> {
        val a = lines(old); val b = lines(new)
        var p = 0
        while (p < a.size && p < b.size && a[p] == b[p]) p++
        var s = 0
        while (s < a.size - p && s < b.size - p && a[a.size - 1 - s] == b[b.size - 1 - s]) s++
        val am = a.subList(p, a.size - s); val bm = b.subList(p, b.size - s)
        val out = mutableListOf<DiffLine>()
        for (i in maxOf(0, p - 2) until p) out += DiffLine(' ', a[i], i + 1, i + 1)
        if (am.size * bm.size <= 250_000) {
            val l = Array(am.size + 1) { IntArray(bm.size + 1) }
            for (i in am.indices.reversed()) for (j in bm.indices.reversed())
                l[i][j] = if (am[i] == bm[j]) l[i + 1][j + 1] + 1 else maxOf(l[i + 1][j], l[i][j + 1])
            var i = 0; var j = 0
            while (i < am.size || j < bm.size) when {
                i < am.size && j < bm.size && am[i] == bm[j] -> { out += DiffLine(' ', am[i], p + i + 1, p + j + 1); i++; j++ }
                i < am.size && (j == bm.size || l[i + 1][j] >= l[i][j + 1]) -> { out += DiffLine('-', am[i], p + i + 1, null); i++ }
                else -> { out += DiffLine('+', bm[j], null, p + j + 1); j++ }
            }
        } else {
            am.forEachIndexed { i, t -> out += DiffLine('-', t, p + i + 1, null) }
            bm.forEachIndexed { j, t -> out += DiffLine('+', t, null, p + j + 1) }
        }
        for (k in 0 until minOf(2, s)) { val i = a.size - s + k; out += DiffLine(' ', a[i], i + 1, b.size - s + k + 1) }
        return out
    }

    /** A local file as chat context (first 1500 characters). */
    fun filePrompt(path: String, text: String, question: String): String {
        val cut = if (text.length > 1500) text.take(1500) + "\n… (đã cắt, tệp dài ${text.length} ký tự)" else text
        return "Tệp ${path.substringAfterLast('/')} ($path):\n```\n$cut\n```\n\nCâu hỏi: ${question.take(300)}"
    }

    /** A folder as chat context: its entries and the start of its README, if any. */
    fun folderPrompt(path: String, entries: List<FsEntry>, readme: String?, question: String): String {
        val tree = entries.joinToString("\n") { if (it.isDir) it.name + "/" else it.name }.take(900)
        val intro = readme?.take(450)?.let { "\nREADME (đầu):\n$it" } ?: ""
        return "Thư mục dự án $path gồm:\n$tree$intro\n\nCâu hỏi: ${question.take(300)}"
    }
}
