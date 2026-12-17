package com.example.aioffline.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle

/** A05.34: code colours in chat (Tín: "Code ko có dạng màu chữ"). No purple: blue, green, orange, yellow, teal, grey. */
internal enum class CodeToken { KEYWORD, STRING, NUMBER, COMMENT, FUNCTION, TYPE, TAG }

internal data class CodeSpan(val start: Int, val end: Int, val token: CodeToken)

internal class CodePalette(private val colors: Map<CodeToken, Color>) {
    fun style(token: CodeToken) = SpanStyle(color = colors.getValue(token), fontStyle = if (token == CodeToken.COMMENT) FontStyle.Italic else null)

    companion object {
        val Dark = CodePalette(mapOf(
            CodeToken.KEYWORD to Color(0xFF4FA3E0), CodeToken.STRING to Color(0xFF3FB68B), CodeToken.NUMBER to Color(0xFFE5A04B),
            CodeToken.COMMENT to Color(0xFF8B949E), CodeToken.FUNCTION to Color(0xFFE0C068), CodeToken.TYPE to Color(0xFF4EC9B0),
            CodeToken.TAG to Color(0xFF4FA3E0)
        ))
        val Light = CodePalette(mapOf(
            CodeToken.KEYWORD to Color(0xFF0B61A4), CodeToken.STRING to Color(0xFF0A7D4F), CodeToken.NUMBER to Color(0xFFB35A00),
            CodeToken.COMMENT to Color(0xFF6E7781), CodeToken.FUNCTION to Color(0xFF7A5B00), CodeToken.TYPE to Color(0xFF0F766E),
            CodeToken.TAG to Color(0xFF0B61A4)
        ))
    }
}

internal object CodeHighlight {
    private const val MAX = 20_000

    private val PYTHON = setOf(
        "and", "as", "assert", "async", "await", "break", "class", "continue", "def", "del", "elif", "else", "except",
        "finally", "for", "from", "global", "if", "import", "in", "is", "lambda", "nonlocal", "not", "or", "pass",
        "raise", "return", "try", "while", "with", "yield", "match", "case"
    )
    private val CLIKE = setOf(
        "abstract", "async", "await", "break", "case", "catch", "class", "const", "continue", "data", "default", "do",
        "else", "enum", "export", "extends", "final", "finally", "for", "fun", "function", "if", "implements", "import",
        "in", "instanceof", "interface", "internal", "is", "let", "new", "object", "of", "override", "package", "private",
        "protected", "public", "return", "sealed", "static", "super", "suspend", "switch", "this", "throw", "try",
        "typeof", "val", "var", "void", "when", "while", "yield", "from", "as", "companion", "lateinit", "operator", "inline"
    )
    private val SHELL = setOf(
        "if", "then", "else", "elif", "fi", "for", "while", "do", "done", "case", "esac", "function", "in", "return",
        "export", "local", "echo", "cd", "sudo", "pkg", "apt", "pip", "npm", "git", "python", "node", "curl", "rm", "mkdir"
    )
    private val CONSTANTS = setOf("True", "False", "None", "true", "false", "null", "undefined", "self", "NaN", "Infinity")

    /** "python", "clike", "shell", "html", "css" or "plain" (a guess from the code when the block has no language). */
    fun lang(language: String, code: String): String = when (language.trim().lowercase()) {
        "py", "python", "python3" -> "python"
        "kt", "kts", "kotlin", "java", "js", "javascript", "jsx", "ts", "typescript", "tsx", "c", "cpp", "c++", "cs",
        "csharp", "go", "rust", "rs", "swift", "dart", "json", "gradle", "groovy", "php", "scala" -> "clike"
        "sh", "bash", "shell", "zsh", "console", "termux", "terminal" -> "shell"
        "html", "htm", "xml", "svg", "vue" -> "html"
        "css", "scss", "less" -> "css"
        "" -> when {
            Regex("(?i)<!doctype html|<html|<canvas|<div|<script").containsMatchIn(code) -> "html"
            Regex("(?m)^\\s*(def |import |from \\S+ import |class \\w+.*:\\s*$)").containsMatchIn(code) -> "python"
            Regex("(?m)^\\s*(fun |val |var |function |const |let |public |#include)").containsMatchIn(code) -> "clike"
            else -> "plain"
        }
        else -> "plain"
    }

    private val STRINGS = "\"(?:\\\\.|[^\"\\\\\\n])*\"|'(?:\\\\.|[^'\\\\\\n])*'"
    private val NUMBER = "\\b(?:0x[0-9A-Fa-f]+|\\d+(?:\\.\\d+)?)\\b"
    private val WORD = "[A-Za-z_][A-Za-z0-9_]*"

    // Groups: 1 comment, 2 string, 3 tag, 4 number, 5 word.
    private val patterns = HashMap<String, Regex>()
    private fun pattern(lang: String): Regex = patterns.getOrPut(lang) {
        val comment = when (lang) {
            "python" -> "#[^\\n]*"
            "shell" -> "(?<![\\w$])#[^\\n]*"
            "css" -> "/\\*[\\s\\S]*?\\*/"
            "html" -> "<!--[\\s\\S]*?-->|/\\*[\\s\\S]*?\\*/|(?<![:\"'])//[^\\n]*"
            else -> "/\\*[\\s\\S]*?\\*/|(?<![:\"'])//[^\\n]*"
        }
        val strings = when (lang) {
            "python" -> "\"\"\"[\\s\\S]*?\"\"\"|'''[\\s\\S]*?'''|$STRINGS"
            "clike", "html", "plain" -> "$STRINGS|`(?:\\\\.|[^`\\\\])*`"
            else -> STRINGS
        }
        val tag = if (lang == "html") "</?[A-Za-z][\\w-]*" else "(?!)"
        Regex("($comment)|($strings)|($tag)|($NUMBER)|($WORD)")
    }

    fun spans(language: String, code: String): List<CodeSpan> {
        if (code.length > MAX) return emptyList()
        val lang = lang(language, code)
        val keywords = when (lang) { "python" -> PYTHON; "shell" -> SHELL; "css" -> emptySet(); else -> CLIKE }
        val out = ArrayList<CodeSpan>()
        for (m in pattern(lang).findAll(code)) {
            val r = m.range
            val token = when {
                m.groups[1] != null -> CodeToken.COMMENT
                m.groups[2] != null -> CodeToken.STRING
                m.groups[3] != null -> CodeToken.TAG
                m.groups[4] != null -> CodeToken.NUMBER
                else -> {
                    val w = m.value
                    var next = r.last + 1
                    while (next < code.length && code[next] == ' ') next++
                    when {
                        w in CONSTANTS -> CodeToken.NUMBER
                        w in keywords -> CodeToken.KEYWORD
                        lang != "shell" && next < code.length && code[next] == '(' -> CodeToken.FUNCTION
                        lang != "shell" && w.length > 1 && w[0].isUpperCase() && w.any { it.isLowerCase() } -> CodeToken.TYPE
                        else -> null
                    }
                }
            } ?: continue
            out += CodeSpan(r.first, r.last + 1, token)
        }
        return out
    }

    fun annotate(language: String, code: String, palette: CodePalette): AnnotatedString = buildAnnotatedString {
        append(code)
        for (s in spans(language, code)) addStyle(palette.style(s.token), s.start, s.end)
    }

    /** A whole web page or game in a ```html block: chat offers "Chơi thử". */
    fun playable(language: String, code: String): Boolean =
        lang(language, code) == "html" && Regex("(?i)<script|<canvas").containsMatchIn(code) && code.length <= 60_000
}
