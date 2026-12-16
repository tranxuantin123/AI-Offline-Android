package com.example.aioffline

import java.text.Normalizer

/**
 * Long files on a phone: which part goes to the model (it reads about 1500 characters per message),
 * how the text is split into pages for display, and plain-text search inside it.
 */
internal object FileContext {
    /** The gateway refuses messages over 2000 characters; the file excerpt gets what the rest leaves. */
    private const val MESSAGE_LIMIT = 1950
    const val PAGE_LINES = 300
    const val PAGE_CHARS = 20_000

    /** A part of a file: lines [from]..[to] (1-based) of [total]. [matched] when chosen by the question's words. */
    data class Slice(val text: String, val from: Int, val to: Int, val total: Int, val matched: Boolean, val cut: Boolean)

    private val STOP = setOf(
        "cua", "nay", "trong", "gi", "cho", "voi", "nhung", "cac", "duoc", "khong", "tep", "file", "the", "nao",
        "toi", "ban", "minh", "hay", "giup", "doc", "xem", "noi", "dung", "phan", "muc", "mot", "nhu", "thi",
        "sao", "vay", "den", "lam", "con", "chua", "roi", "what", "how", "and", "this", "that", "with", "from"
    )
    private val WORD = Regex("[\\p{L}\\p{N}_]+")
    private val MARKS = Regex("\\p{Mn}+")

    /** Lower case without Vietnamese marks, so "nhiệm vụ", "nhiem vu" and "NHIỆM VỤ" match. */
    fun fold(s: String): String = MARKS.replace(Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD), "").replace('đ', 'd')

    /** Words worth searching for (and adjacent pairs, for Vietnamese where words are short syllables). */
    fun keywords(question: String): List<String> {
        val words = WORD.findAll(fold(question)).map { it.value }.toList()
        val singles = words.filter { (it.length >= 3 || it.any(Char::isDigit)) && it !in STOP }
        val pairs = words.zipWithNext { a, b -> "$a $b" }.filter { p -> p.split(' ').any { it !in STOP } }
        return (pairs + singles).distinct().take(16)
    }

    fun lines(text: String): List<String> = text.split('\n')

    /** The part of [text] a model should read for [question]: the best match, else from [focusLine] (0-based). */
    fun pick(text: String, question: String, focusLine: Int = 0, max: Int = 1500): Slice {
        val lines = lines(text)
        if (text.length <= max) return Slice(text, 1, lines.size, lines.size, matched = false, cut = false)
        val keys = keywords(question)
        var start = -1
        if (keys.isNotEmpty()) {
            val masks = IntArray(lines.size)
            val counts = IntArray(lines.size)
            for (i in lines.indices) {
                val f = fold(lines[i])
                keys.forEachIndexed { k, w -> if (f.contains(w)) { masks[i] = masks[i] or (1 shl k); counts[i] += if (' ' in w) 2 else 1 } }
            }
            var bestScore = 0
            var checked = 0
            for (h in lines.indices) {
                if (masks[h] == 0) continue
                if (++checked > 3000) break
                val s = maxOf(0, h - 2)
                var mask = 0; var sum = 0; var chars = 0; var e = s
                while (e < lines.size && (e == s || chars + lines[e].length + 1 <= max)) {
                    mask = mask or masks[e]; sum += counts[e]; chars += lines[e].length + 1; e++
                }
                val score = Integer.bitCount(mask) * 100 + sum
                if (score > bestScore) { bestScore = score; start = s }
            }
        }
        val matched = start >= 0
        if (!matched) start = focusLine.coerceIn(0, lines.lastIndex)
        val out = StringBuilder()
        var end = start
        while (end < lines.size && (end == start || out.length + lines[end].length + 1 <= max)) {
            if (end > start) out.append('\n')
            out.append(lines[end]); end++
        }
        val body = if (out.length > max) out.substring(0, max) else out.toString()
        return Slice(body, start + 1, end, lines.size, matched, cut = true)
    }

    /** [title] and the relevant part of [text], within the gateway's message limit. */
    fun prompt(title: String, text: String, question: String, focusLine: Int = 0): String {
        val q = question.take(300)
        val room = (MESSAGE_LIMIT - title.length - q.length - 140).coerceIn(500, 1500)
        val s = pick(text, question, focusLine, room)
        if (!s.cut) return "$title:\n```\n${s.text}\n```\n\nCâu hỏi: $q"
        val where = if (s.total > 1) "dòng ${s.from}–${s.to}/${s.total}" + (if (s.matched) ", đoạn khớp câu hỏi nhất" else "") + ", " else ""
        return "$title ($where" + "đã cắt, tệp dài ${text.length} ký tự):\n```\n${s.text}\n```\n\nCâu hỏi: $q"
    }

    /** Line indexes (0-based) where each page starts. Pages end on a line and avoid splitting a ``` block. */
    fun pages(lines: List<String>, maxLines: Int = PAGE_LINES, maxChars: Int = PAGE_CHARS): List<Int> {
        val starts = mutableListOf(0)
        var count = 0; var chars = 0; var fence = false
        for (i in lines.indices) {
            val full = count >= maxLines || chars >= maxChars
            val forced = count >= maxLines * 2 || chars >= maxChars * 2
            if (count > 0 && full && (!fence || forced)) { starts += i; count = 0; chars = 0 }
            if (lines[i].trimStart().startsWith("```")) fence = !fence
            count++; chars += lines[i].length + 1
        }
        return starts
    }

    /** Index of the page holding [line]. */
    fun pageOf(starts: List<Int>, line: Int): Int = starts.indexOfLast { it <= line }.coerceAtLeast(0)

    /** Next line (0-based) after [after] containing [query], wrapping to the top; null when nowhere. */
    fun find(lines: List<String>, query: String, after: Int): Int? {
        val q = fold(query.trim())
        if (q.isEmpty() || lines.isEmpty()) return null
        val n = lines.size
        for (k in 1..n) {
            val i = (after + k).mod(n)
            if (fold(lines[i]).contains(q)) return i
        }
        return null
    }
}
