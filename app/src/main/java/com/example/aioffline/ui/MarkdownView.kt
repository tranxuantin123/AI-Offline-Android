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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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

@Composable
internal fun MarkdownView(text: String, modifier: Modifier = Modifier) {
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
                is MdBlock.Paragraph -> Text(styled(block.text, c.codeBackground), style = MaterialTheme.typography.bodyLarge, color = c.text)
                is MdBlock.ListBlock -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    block.items.forEachIndexed { n, item ->
                        Row {
                            Text(
                                if (block.ordered) "${block.start + n}." else "•",
                                style = MaterialTheme.typography.bodyLarge, color = c.text,
                                modifier = Modifier.width(if (block.ordered) 28.dp else 18.dp)
                            )
                            Text(styled(item, c.codeBackground), style = MaterialTheme.typography.bodyLarge, color = c.text)
                        }
                    }
                }
                is MdBlock.Code -> CodeBlock(block.language, block.code)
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

@Composable
internal fun CodeBlock(language: String, code: String) {
    val c = LocalChatColors.current
    val runCommand = LocalRunCommand.current
    val playHtml = LocalPlayHtml.current
    val clipboard = LocalClipboardManager.current
    val dark = c.codeBackground.luminance() < 0.5f
    val colored = remember(language, code, dark) { CodeHighlight.annotate(language, code, if (dark) CodePalette.Dark else CodePalette.Light) }
    val playable = remember(language, code) { playHtml != null && CodeHighlight.playable(language, code) }
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1500); copied = false } }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.codeBackground)
            .border(1.dp, c.border, RoundedCornerShape(12.dp))
    ) {
        Row(
            Modifier.fillMaxWidth().background(c.codeHeader).padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(language.ifBlank { "code" }, style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
            if (runCommand != null && com.example.aioffline.Terminal.isShell(language)) Row(
                Modifier.clip(RoundedCornerShape(8.dp)).clickable { runCommand(com.example.aioffline.Terminal.commandFrom(code)) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(AppIcons.Terminal, null, tint = c.textSecondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Chạy", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            }
            if (playable && playHtml != null) Row(
                Modifier.clip(RoundedCornerShape(8.dp)).clickable { playHtml(code) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(AppIcons.Code, null, tint = c.text, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Chơi thử", style = MaterialTheme.typography.labelMedium, color = c.text)
            }
            Row(
                Modifier.clip(RoundedCornerShape(8.dp)).clickable { clipboard.setText(AnnotatedString(code)); copied = true }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(if (copied) AppIcons.Check else AppIcons.Copy, null, tint = c.textSecondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (copied) "Đã sao chép" else "Sao chép", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            }
        }
        Text(
            colored,
            fontFamily = FontFamily.Monospace, fontSize = 13.5.sp, lineHeight = 20.sp, color = c.text,
            softWrap = false,
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(14.dp)
        )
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
