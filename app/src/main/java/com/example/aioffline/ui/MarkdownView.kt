package com.example.aioffline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aioffline.Markdown
import com.example.aioffline.MdBlock
import kotlinx.coroutines.delay

/** [live]: the reply is still being written (long code shows its last lines only). */
@Composable
internal fun MarkdownView(text: String, modifier: Modifier = Modifier, live: Boolean = false, community: Boolean = false) {
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    // One source per row, only in locally generated reports. Never turn model output into actions.
    fun sourceLink(row: String): Modifier {
        if (!community) return Modifier
        val url = Markdown.inline(row).mapNotNull { it.link }.distinct().singleOrNull()
            ?.takeIf { it.startsWith("https://github.com/") } ?: return Modifier
        return Modifier.clickable(onClickLabel = "Xem nguồn trên GitHub") { runCatching { uri.openUri(url) } }
    }
    val blocks = remember(text) { Markdown.parse(text) }
    val c = LocalChatColors.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> Text(
                    styled(block.text, c.codeBackground),
                    style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    },
                    color = c.text,
                    modifier = Modifier.padding(top = 4.dp)
                )
                is MdBlock.Paragraph -> Text(styled(block.text, c.codeBackground), modifier = sourceLink(block.text), style = MaterialTheme.typography.bodyLarge, color = c.text)
                is MdBlock.ListBlock -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    block.items.forEachIndexed { n, item ->
                        Row {
                            Text(
                                if (block.ordered) "${block.start + n}." else "•",
                                style = MaterialTheme.typography.bodyLarge, color = c.text,
                                modifier = Modifier.width(if (block.ordered) 28.dp else 18.dp)
                            )
                            Text(styled(item, c.codeBackground), modifier = sourceLink(item), style = MaterialTheme.typography.bodyLarge, color = c.text)
                        }
                    }
                }
                is MdBlock.Code -> if (block.language == "sprite") SpriteBlock(block.code, live) else CodeBlock(block.language, block.code, live)
                is MdBlock.Table -> TableBlock(block)
                is MdBlock.Quote -> Row {
                    Box(Modifier.width(3.dp).height(22.dp).background(c.border))
                    Spacer(Modifier.width(10.dp))
                    Text(styled(block.text, c.codeBackground), style = MaterialTheme.typography.bodyLarge, color = c.textSecondary)
                }
                MdBlock.Rule -> HorizontalDivider(color = c.border)
            }
        }
    }
}

private fun styled(text: String, codeBg: androidx.compose.ui.graphics.Color): AnnotatedString = buildAnnotatedString {
    Markdown.inline(text).forEach { s ->
        val style = SpanStyle(
            fontWeight = if (s.bold) FontWeight.SemiBold else null,
            fontStyle = if (s.italic) FontStyle.Italic else null,
            fontFamily = if (s.code) FontFamily.Monospace else null,
            fontSize = if (s.code) 14.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
            background = if (s.code) codeBg else androidx.compose.ui.graphics.Color.Unspecified,
            textDecoration = if (s.link != null) TextDecoration.Underline else null
        )
        withStyle(style) { append(if (s.code) " ${s.text} " else s.text) }
    }
}

/** Set around the chat: shell code blocks get a "Chạy" button that opens the command in Terminal. */
internal val LocalRunCommand = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** A05.34: set around the chat: an HTML page or game in a code block gets "Chơi thử" (runs in the offline sandbox). */
internal val LocalPlayHtml = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** A05.40 (Tín: "mã viết xong phải gói vô, ấn xem mới mở ra xem"): longer code shows as a card; "Xem mã" opens it. */
internal const val CODE_FOLD_LINES = 10
private const val LIVE_TAIL_LINES = 12

@Composable
internal fun CodeBlock(language: String, code: String, live: Boolean = false) {
    val c = LocalChatColors.current
    val runCommand = LocalRunCommand.current
    val playHtml = LocalPlayHtml.current
    val clipboard = LocalClipboardManager.current
    val dark = c.codeBackground.luminance() < 0.5f
    val lineCount = remember(code) { code.count { it == '\n' } + 1 }
    val folded = !live && lineCount > CODE_FOLD_LINES
    // While the AI writes, only the newest lines show (the chat stays readable, and colouring stays cheap).
    val shownCode = if (live && lineCount > LIVE_TAIL_LINES) code.lines().takeLast(LIVE_TAIL_LINES).joinToString("\n") else code
    val colored = remember(language, shownCode, dark, folded) {
        if (folded) AnnotatedString("") else CodeHighlight.annotate(language, shownCode, if (dark) CodePalette.Dark else CodePalette.Light)
    }
    val playable = remember(language, code) { playHtml != null && CodeHighlight.playable(language, code) }
    var copied by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1500); copied = false } }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.codeBackground)
            .border(1.dp, c.border, RoundedCornerShape(12.dp))
    ) {
        Row(
            Modifier.fillMaxWidth().background(c.codeHeader).padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val name = language.ifBlank { "code" }
            Text(
                when { live && lineCount > LIVE_TAIL_LINES -> "$name · đang viết · $lineCount dòng"; folded -> "$name · $lineCount dòng"; else -> name },
                style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.weight(1f)
            )
            if (!live && runCommand != null && com.example.aioffline.Terminal.isShell(language)) CodeAction(AppIcons.Terminal, "Chạy", c.textSecondary) {
                runCommand(com.example.aioffline.Terminal.commandFrom(code))
            }
            if (!live && playable && playHtml != null) CodeAction(AppIcons.Code, "Chơi thử", c.text) { playHtml(code) }
            if (!live) CodeAction(if (copied) AppIcons.Check else AppIcons.Copy, if (copied) "Đã sao chép" else "Sao chép", c.textSecondary) {
                clipboard.setText(AnnotatedString(code)); copied = true
            }
        }
        if (folded) Row(
            Modifier.fillMaxWidth().clickable { open = true }.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                code.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty(),
                fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = c.textSecondary, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            Text("Xem mã", style = MaterialTheme.typography.labelLarge, color = c.text)
        }
        else Text(
            colored,
            fontFamily = FontFamily.Monospace, fontSize = 13.5.sp, lineHeight = 20.sp, color = c.text,
            softWrap = false,
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(14.dp)
        )
    }
    if (open) CodeViewer(language, code, playable, onPlay = { open = false; playHtml?.invoke(code) }) { open = false }
}

@Composable
private fun CodeAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tint: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint)
    }
}

/** Full screen code: line numbers, colours, scrolls both ways; Sao chép / Chơi thử / Đóng. */
@Composable
internal fun CodeViewer(language: String, code: String, playable: Boolean, onPlay: () -> Unit, onDismiss: () -> Unit) {
    val c = LocalChatColors.current
    val clipboard = LocalClipboardManager.current
    val dark = c.codeBackground.luminance() < 0.5f
    val colored = remember(language, code, dark) { CodeHighlight.annotate(language, code, if (dark) CodePalette.Dark else CodePalette.Light) }
    val count = remember(code) { code.count { it == '\n' } + 1 }
    val numbers = remember(count) { (1..count).joinToString("\n") }
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1500); copied = false } }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxWidth().fillMaxHeight().background(c.background)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${language.ifBlank { "code" }} · $count dòng", style = MaterialTheme.typography.titleMedium, color = c.text,
                    modifier = Modifier.weight(1f), maxLines = 1)
                PillButton(if (copied) "Đã chép" else "Sao chép") { clipboard.setText(AnnotatedString(code)); copied = true }
                if (playable) { Spacer(Modifier.width(8.dp)); PillButton("Chơi thử", primary = true, onClick = onPlay) }
                Spacer(Modifier.width(8.dp))
                PillButton("Đóng", onClick = onDismiss)
            }
            Row(
                Modifier.fillMaxWidth().weight(1f).background(c.codeBackground).verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp)
            ) {
                Text(numbers, fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 20.sp, color = c.textSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.padding(start = 8.dp, end = 10.dp))
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(colored, fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 20.sp, color = c.text, softWrap = false,
                        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(end = 14.dp))
                }
            }
        }
    }
}

@Composable
private fun TableBlock(table: MdBlock.Table) {
    val c = LocalChatColors.current
    val widths = table.header.indices.map { col ->
        val longest = (listOf(table.header) + table.rows).maxOf { Markdown.inline(it.getOrElse(col) { "" }).sumOf { s -> s.text.length } }
        (longest * 8 + 28).coerceIn(72, 260).dp
    }
    Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        Column(Modifier.width(IntrinsicSize.Max).clip(RoundedCornerShape(10.dp)).border(1.dp, c.border, RoundedCornerShape(10.dp))) {
            (listOf(table.header) + table.rows).forEachIndexed { r, row ->
                if (r > 0) HorizontalDivider(color = c.border)
                Row(Modifier.background(if (r == 0) c.codeHeader else c.background)) {
                    row.forEachIndexed { col, cell ->
                        Text(
                            styled(cell, c.codeBackground),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (r == 0) FontWeight.SemiBold else null,
                            color = c.text,
                            modifier = Modifier.width(widths[col]).padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }
            }
        }
    }
}
