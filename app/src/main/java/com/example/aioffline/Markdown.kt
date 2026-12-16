package com.example.aioffline

/** Small Markdown subset used for AI replies: headings, lists, quotes, tables, fenced code, inline styles. */
internal sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class ListBlock(val items: List<String>, val ordered: Boolean, val start: Int = 1) : MdBlock
    data class Code(val language: String, val code: String, val closed: Boolean = true) : MdBlock
    data class Table(val header: List<String>, val rows: List<List<String>>) : MdBlock
    data class Quote(val text: String) : MdBlock
    data object Rule : MdBlock
}

internal data class MdInline(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val code: Boolean = false,
    val link: String? = null
)

internal object Markdown {
    private val heading = Regex("^(#{1,6})\\s+(.*?)(\\s+#+)?\\s*$")
    private val rule = Regex("^\\s*([-*_])(\\s*\\1){2,}\\s*$")
    private val bullet = Regex("^\\s*[-*+]\\s+(.*)$")
    private val ordered = Regex("^\\s*(\\d{1,9})[.)]\\s+(.*)$")
    private val tableSeparator = Regex("^\\s*\\|?\\s*:?-{2,}:?\\s*(\\|\\s*:?-{2,}:?\\s*)*\\|?\\s*$")

    fun parse(source: String): List<MdBlock> {
        val lines = source.replace("\r\n", "\n").split('\n')
        val blocks = mutableListOf<MdBlock>()
        val paragraph = mutableListOf<String>()
        fun flush() {
            if (paragraph.isNotEmpty()) blocks += MdBlock.Paragraph(paragraph.joinToString("\n"))
            paragraph.clear()
        }
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            when {
                trimmed.startsWith("```") || trimmed.startsWith("~~~") -> {
                    flush()
                    val fence = trimmed.take(3)
                    val language = trimmed.drop(3).trim()
                    val code = mutableListOf<String>()
                    i++
                    var closed = false
                    while (i < lines.size) {
                        if (lines[i].trim().startsWith(fence)) { closed = true; break }
                        code += lines[i]
                        i++
                    }
                    blocks += MdBlock.Code(language, code.joinToString("\n"), closed)
                }
                trimmed.isEmpty() -> flush()
                heading.matches(trimmed) -> {
                    flush()
                    val m = heading.find(trimmed)!!
                    blocks += MdBlock.Heading(m.groupValues[1].length, m.groupValues[2])
                }
                rule.matches(trimmed) && paragraph.isEmpty() -> { flush(); blocks += MdBlock.Rule }
                '|' in trimmed && i + 1 < lines.size && tableSeparator.matches(lines[i + 1]) && '|' in lines[i + 1] -> {
                    flush()
                    val header = cells(trimmed)
                    val rows = mutableListOf<List<String>>()
                    i += 2
                    while (i < lines.size && '|' in lines[i] && lines[i].isNotBlank()) {
                        val row = cells(lines[i].trim())
                        rows += List(header.size) { row.getOrElse(it) { "" } }
                        i++
                    }
                    blocks += MdBlock.Table(header, rows)
                    continue
                }
                bullet.matches(line) || ordered.matches(line) -> {
                    flush()
                    val isOrdered = ordered.matches(line)
                    val pattern = if (isOrdered) ordered else bullet
                    val start = if (isOrdered) ordered.find(line)!!.groupValues[1].toIntOrNull() ?: 1 else 1
                    val items = mutableListOf<String>()
                    while (i < lines.size) {
                        val m = pattern.find(lines[i])
                        if (m != null && pattern.matches(lines[i])) items += m.groupValues.last()
                        else if (lines[i].isNotBlank() && lines[i].startsWith("  ") && items.isNotEmpty())
                            items[items.lastIndex] = items.last() + " " + lines[i].trim()
                        else break
                        i++
                    }
                    blocks += MdBlock.ListBlock(items, isOrdered, start)
                    continue
                }
                trimmed.startsWith(">") -> {
                    flush()
                    val quote = mutableListOf<String>()
                    while (i < lines.size && lines[i].trim().startsWith(">")) {
                        quote += lines[i].trim().removePrefix(">").removePrefix(" ")
                        i++
                    }
                    blocks += MdBlock.Quote(quote.joinToString("\n"))
                    continue
                }
                else -> paragraph += line.trimEnd()
            }
            i++
        }
        flush()
        return blocks
    }

    private fun cells(line: String): List<String> {
        var body = line.trim()
        if (body.startsWith("|")) body = body.drop(1)
        if (body.endsWith("|") && !body.endsWith("\\|")) body = body.dropLast(1)
        val out = mutableListOf<String>()
        val cell = StringBuilder()
        var k = 0
        while (k < body.length) {
            val c = body[k]
            if (c == '\\' && k + 1 < body.length && body[k + 1] == '|') { cell.append('|'); k += 2; continue }
            if (c == '|') { out += cell.toString().trim(); cell.clear() } else cell.append(c)
            k++
        }
        out += cell.toString().trim()
        return out
    }

    /** Parses inline styles into flat segments; unmatched markers stay as literal text. */
    fun inline(text: String, bold: Boolean = false, italic: Boolean = false): List<MdInline> {
        val out = mutableListOf<MdInline>()
        val plain = StringBuilder()
        fun emit() {
            if (plain.isNotEmpty()) out += MdInline(plain.toString(), bold, italic)
            plain.clear()
        }
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length && text[i + 1] in "\\`*_[]()#|>-+.!~") {
                plain.append(text[i + 1]); i += 2; continue
            }
            if (c == '`') {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    emit(); out += MdInline(text.substring(i + 1, end), bold, italic, code = true); i = end + 1; continue
                }
            }
            if ((c == '*' || c == '_') && text.startsWith("$c$c", i)) {
                val end = text.indexOf("$c$c", i + 2)
                if (end > i + 2) {
                    emit(); out += inline(text.substring(i + 2, end), true, italic); i = end + 2; continue
                }
            }
            if ((c == '*' || c == '_') && i + 1 < text.length && !text[i + 1].isWhitespace() &&
                (c == '*' || i == 0 || !text[i - 1].isLetterOrDigit())
            ) {
                var end = text.indexOf(c, i + 1)
                while (end > 0 && end + 1 < text.length && text[end + 1] == c) end = text.indexOf(c, end + 2)
                val validEnd = end > i + 1 && !text[end - 1].isWhitespace() &&
                    (c == '*' || end + 1 >= text.length || !text[end + 1].isLetterOrDigit())
                if (validEnd) {
                    emit(); out += inline(text.substring(i + 1, end), bold, true); i = end + 1; continue
                }
            }
            if (c == '[') {
                val close = text.indexOf("](", i + 1)
                val end = if (close > 0) text.indexOf(')', close + 2) else -1
                if (close > i && end > close) {
                    emit()
                    val url = text.substring(close + 2, end).trim()
                    inline(text.substring(i + 1, close), bold, italic).forEach { out += it.copy(link = url) }
                    i = end + 1
                    continue
                }
            }
            plain.append(c)
            i++
        }
        emit()
        return out
    }

    /** Plain text for copying: strips fences and inline markers but keeps code content verbatim. */
    fun toPlainText(source: String): String = parse(source).joinToString("\n\n") { block ->
        when (block) {
            is MdBlock.Heading -> plain(block.text)
            is MdBlock.Paragraph -> plain(block.text)
            is MdBlock.ListBlock -> block.items.mapIndexed { n, item ->
                (if (block.ordered) "${block.start + n}. " else "• ") + plain(item)
            }.joinToString("\n")
            is MdBlock.Code -> block.code
            is MdBlock.Table -> (listOf(block.header) + block.rows).joinToString("\n") { row -> row.joinToString("\t") { plain(it) } }
            is MdBlock.Quote -> plain(block.text)
            MdBlock.Rule -> "———"
        }
    }

    private fun plain(text: String) = inline(text).joinToString("") { it.text }
}
