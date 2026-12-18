package com.example.aioffline.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.aioffline.Sprite
import com.example.aioffline.Sprites
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal enum class PixelTool(val label: String) { PEN("Bút"), ERASER("Tẩy"), FILL("Đổ màu"), PICK("Hút màu") }

/** The picture being edited: its frames, the colour and tool in hand, and undo/redo (A05.41). */
internal class SpriteDraft(sprite: Sprite, val isNew: Boolean) {
    val originalName = sprite.name
    var name by mutableStateOf(sprite.name)
    val size = sprite.size
    val note = sprite.note
    val palette = sprite.palette
    val frames = mutableStateListOf<IntArray>().apply { addAll(sprite.frames.map { it.copyOf() }) }
    var frame by mutableIntStateOf(0)
    var color by mutableIntStateOf(1)
    var tool by mutableStateOf(PixelTool.PEN)
    var grid by mutableStateOf(true)
    var playing by mutableStateOf(false)
    var changed by mutableStateOf(isNew)
    private val undos = ArrayDeque<Pair<List<IntArray>, Int>>()
    private val redos = ArrayDeque<Pair<List<IntArray>, Int>>()
    private var stroke = false

    private fun snapshot() = frames.map { it.copyOf() } to frame
    private fun restore(s: Pair<List<IntArray>, Int>) {
        frames.clear(); frames.addAll(s.first); frame = s.second.coerceIn(0, frames.size - 1)
    }
    /** Before a change: remember the picture for undo. */
    fun begin() {
        undos.addLast(snapshot()); if (undos.size > 60) undos.removeFirst()
        redos.clear(); changed = true
    }
    fun undo() { val s = undos.removeLastOrNull() ?: return; redos.addLast(snapshot()); restore(s); changed = true }
    fun redo() { val s = redos.removeLastOrNull() ?: return; undos.addLast(snapshot()); restore(s); changed = true }

    /** A finger on pixel (x, y); [newStroke] at the first touch of a gesture (one undo step per stroke). */
    fun touch(x: Int, y: Int, newStroke: Boolean) {
        if (newStroke) stroke = false
        if (x !in 0 until size || y !in 0 until size) return
        val cur = frames[frame]
        val i = y * size + x
        when (tool) {
            PixelTool.PICK -> if (newStroke) { if (cur[i] != 0) color = cur[i]; tool = PixelTool.PEN }
            PixelTool.FILL -> if (newStroke) {
                val out = Sprites.fill(cur, size, x, y, color)
                if (out !== cur) { begin(); frames[frame] = out }
            }
            PixelTool.PEN, PixelTool.ERASER -> {
                val v = if (tool == PixelTool.ERASER) 0 else color
                if (cur[i] == v) return
                if (!stroke) { begin(); stroke = true }
                frames[frame] = cur.copyOf().also { it[i] = v }
            }
        }
    }

    fun mirror() { begin(); frames[frame] = Sprites.mirror(frames[frame], size) }
    fun clear() { begin(); frames[frame] = Sprites.blank(size) }
    fun addFrame() {
        if (frames.size >= Sprites.MAX_FRAMES) return
        begin(); frames.add(frame + 1, frames[frame].copyOf()); frame += 1
    }
    fun deleteFrame() {
        if (frames.size <= 1) return
        begin(); frames.removeAt(frame); frame = frame.coerceAtMost(frames.size - 1)
    }

    /** The name a game uses (SPRITES.<name>). */
    fun cleanName(existing: Set<String>): String = name.trim().let { n ->
        if (Sprites.NAME.matches(n)) n else Sprites.nameFrom(n, existing - originalName)
    }

    fun toSprite(existing: Set<String>) = Sprite(cleanName(existing), size, frames.map { it.copyOf() }, note, palette)
}

/** What the AI answered when asked to draw: its text, or why it could not. */
internal data class AiDrawing(val text: String?, val error: String?)

/**
 * A05.41 "Xưởng": the pictures (draw by hand, or ask the AI) and the games made in the app.
 * Games draw a picture as SPRITES.<name>; the studio shows that name under each one.
 */
@Composable
internal fun StudioScreen(
    sprites: List<Sprite>,
    games: List<String>,
    onSave: (Sprite, String?) -> Unit,
    onDelete: (String) -> Unit,
    onDraw: suspend (String, (String) -> Unit) -> AiDrawing,
    onPlay: (String) -> Unit,
    onEditGame: (String) -> Unit,
    openSprite: String? = null,
    onOpened: () -> Unit = {}
) {
    val c = LocalChatColors.current
    var page by rememberSaveable { mutableIntStateOf(0) }
    var draft by remember { mutableStateOf<SpriteDraft?>(null) }
    // A05.42: "Sửa trong Xưởng" under a picture in the chat opens that picture here.
    LaunchedEffect(openSprite, sprites) {
        val s = openSprite?.let { name -> sprites.firstOrNull { it.name == name } } ?: return@LaunchedEffect
        page = 0
        draft = SpriteDraft(s, isNew = false)
        onOpened()
    }
    var askNew by remember { mutableStateOf(false) }
    var askAi by remember { mutableStateOf(false) }
    val names = sprites.map { it.name }.toSet()

    BackHandler(enabled = draft != null) { draft = null }

    val open = draft
    if (open != null) {
        SpriteEditor(open, names,
            onSave = { s -> onSave(s, open.originalName.takeIf { !open.isNew && it != s.name }); draft = null },
            onDelete = { onDelete(open.originalName); draft = null },
            onClose = { draft = null })
        return
    }
    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Xưởng", style = MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.weight(1f))
            Segment("Đồ họa", page == 0) { page = 0 }
            Spacer(Modifier.width(6.dp))
            Segment("Game", page == 1) { page = 1 }
        }
        HorizontalDivider(color = c.border)
        if (page == 0) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Ảnh pixel cho game · ${sprites.size}", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
                PillButton("AI vẽ") { askAi = !askAi }
                Spacer(Modifier.width(8.dp))
                PillButton("Vẽ mới", primary = true) { askNew = true }
            }
            if (askAi) AiDrawPanel(names, onDraw,
                onResult = { s -> askAi = false; onSave(s, null); draft = SpriteDraft(s, isNew = false) },
                onClose = { askAi = false })
            if (sprites.isEmpty()) Text("Chưa có ảnh. Bấm Vẽ mới hoặc AI vẽ.", color = c.textSecondary, modifier = Modifier.padding(16.dp))
            LazyVerticalGrid(GridCells.Adaptive(96.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
                items(sprites, key = { it.name }) { s ->
                    Column(
                        Modifier.padding(6.dp).clip(RoundedCornerShape(14.dp)).background(c.composer)
                            .clickable { draft = SpriteDraft(s, isNew = false) }.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        SpriteThumb(s.frames.first(), s.size, s.palette, Modifier.size(64.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(s.name, style = MaterialTheme.typography.labelMedium, color = c.text, maxLines = 1)
                        if (s.frames.size > 1) Text("${s.frames.size} khung", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                Text("Game làm trong app · ${games.size}", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                Spacer(Modifier.height(8.dp))
                if (games.isEmpty()) Text("Chưa có game. Vào Chat nhắn, ví dụ: làm game bắn thiên thạch dùng ảnh tau.", color = c.textSecondary)
                games.forEach { slug ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(14.dp)).background(c.composer).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(slug, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f), maxLines = 1)
                        PillButton("Sửa") { onEditGame(slug) }
                        Spacer(Modifier.width(8.dp))
                        PillButton("Chơi thử", primary = true) { onPlay(slug) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Game dùng ảnh ở mục Đồ họa bằng tên của ảnh, ví dụ SPRITES.tau. Nhắn \"dùng ảnh cho đẹp\" khi đang sửa game.",
                    style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
        }
    }
    if (askNew) NewSpriteDialog(names, onCreate = { s -> askNew = false; draft = SpriteDraft(s, isNew = true) }, onDismiss = { askNew = false })
}

@Composable
private fun Segment(label: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalChatColors.current
    Box(Modifier.clip(RoundedCornerShape(16.dp)).background(if (on) c.selected else c.background).border(1.dp, c.border, RoundedCornerShape(16.dp))
        .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) c.text else c.textSecondary)
    }
}

/** A picture drawn cell by cell on a checkerboard (transparent shows as squares). */
@Composable
internal fun SpriteThumb(frame: IntArray, size: Int, palette: List<Int>, modifier: Modifier = Modifier) {
    val (a, b) = checker()
    Canvas(modifier.aspectRatio(1f).clip(RoundedCornerShape(6.dp))) { pixels(frame, size, palette, a, b) }
}

/** A05.42: set around the chat: "Sửa trong Xưởng" on a picture the AI drew opens it in the Xưởng editor. */
internal val LocalOpenSprite = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** A05.42: a ```sprite block in the chat: the picture the AI drew (filling in while it draws), then its name in the Xưởng. */
@Composable
internal fun SpriteBlock(code: String, live: Boolean) {
    val c = LocalChatColors.current
    val open = LocalOpenSprite.current
    val picture = remember(code) { Sprites.blockPicture(code) }
    val saved = picture != null && code.trimStart().startsWith("axt-sprite")
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.codeBackground)
            .border(1.dp, c.border, RoundedCornerShape(12.dp)).padding(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    picture == null -> "Ảnh pixel"
                    saved -> "SPRITES.${picture.name} · ${picture.size}×${picture.size}" + if (picture.frames.size > 1) " · ${picture.frames.size} khung" else ""
                    else -> "AI đang vẽ… ${picture.note} dòng"
                },
                style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.weight(1f)
            )
            if (!live && saved && open != null && picture != null) PillButton("Sửa trong Xưởng") { open(picture.name) }
        }
        if (picture != null) SpriteThumb(picture.frames.first(), picture.size, picture.palette,
            Modifier.padding(top = 10.dp).size(144.dp).testTag("sprite-block"))
    }
}

/** Mid greys behind the picture, so its dark outline shows in both themes. */
@Composable
private fun checker(): Pair<Color, Color> {
    val dark = LocalChatColors.current.background.luminance() < 0.5f
    return if (dark) Color(0xFF4B5563) to Color(0xFF374151) else Color(0xFFE5E7EB) to Color(0xFFF9FAFB)
}

private fun DrawScope.pixels(frame: IntArray, n: Int, palette: List<Int>, checkA: Color, checkB: Color) {
    val cell = this.size.width / n
    for (y in 0 until n) for (x in 0 until n) {
        val v = frame[y * n + x]
        val color = if (v == 0 || v >= palette.size) (if ((x / 2 + y / 2) % 2 == 0) checkA else checkB) else Color(palette[v])
        drawRect(color, Offset(x * cell, y * cell), Size(cell + 0.6f, cell + 0.6f))
    }
}

@Composable
private fun SpriteEditor(draft: SpriteDraft, existing: Set<String>, onSave: (Sprite) -> Unit, onDelete: () -> Unit, onClose: () -> Unit) {
    val c = LocalChatColors.current
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var preview by remember { mutableIntStateOf(0) }
    LaunchedEffect(draft.playing) {
        while (draft.playing) { delay(180); preview = (preview + 1) % draft.frames.size.coerceAtLeast(1) }
    }
    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                Icon(AppIcons.Back, "Thư viện ảnh", tint = c.text)
            }
            OutlinedTextField(draft.name, { draft.name = it.take(24); error = null }, singleLine = true, label = { Text("Tên ảnh") },
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp))
            PillButton("Lưu", primary = true) {
                val s = draft.toSprite(existing)
                if (s.name != draft.originalName && s.name in existing) error = "Đã có ảnh tên ${s.name}, đặt tên khác."
                else onSave(s)
            }
        }
        error?.let { Text(it, color = com.example.aioffline.StatusLight.RED.color(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp)) }
        Text("Trong game: SPRITES.${draft.cleanName(existing)} · ${draft.size}×${draft.size}", style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        PixelCanvas(draft, Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().widthIn(max = 420.dp))
        // Tools
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PixelTool.entries.forEach { t -> Segment(t.label, draft.tool == t) { draft.tool = t } }
            Segment("Lật", false) { draft.mirror() }
            Segment("Lưới", draft.grid) { draft.grid = !draft.grid }
            Segment("Hoàn tác", false) { draft.undo() }
            Segment("Làm lại", false) { draft.redo() }
            Segment("Xóa hết", false) { draft.clear() }
        }
        // Palette
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            draft.palette.indices.drop(1).forEach { i ->
                val on = draft.color == i && draft.tool != PixelTool.ERASER
                Box(Modifier.size(36.dp).clip(CircleShape).background(Color(draft.palette[i]))
                    .border(if (on) 3.dp else 1.dp, if (on) c.text else c.border, CircleShape)
                    .clickable { draft.color = i; if (draft.tool == PixelTool.ERASER || draft.tool == PixelTool.PICK) draft.tool = PixelTool.PEN }
                    .testTag("color-$i"))
            }
        }
        // Frames (animation)
        Text("Khung hình (hoạt hình)", style = MaterialTheme.typography.labelLarge, color = c.text, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            draft.frames.forEachIndexed { i, f ->
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).border(if (i == draft.frame) 2.dp else 1.dp, if (i == draft.frame) c.text else c.border, RoundedCornerShape(8.dp))
                    .clickable { draft.frame = i }.padding(3.dp)) { SpriteThumb(f, draft.size, draft.palette, Modifier.fillMaxSize()) }
            }
            if (draft.frames.size < Sprites.MAX_FRAMES) Segment("+ Khung", false) { draft.addFrame() }
            if (draft.frames.size > 1) Segment("Xóa khung", false) { draft.deleteFrame() }
            if (draft.frames.size > 1) Segment(if (draft.playing) "Dừng" else "Xem chạy", draft.playing) { draft.playing = !draft.playing }
        }
        if (draft.playing && draft.frames.size > 1) {
            val f = draft.frames[preview.coerceIn(0, draft.frames.size - 1)]
            SpriteThumb(f, draft.size, draft.palette, Modifier.padding(16.dp).size(96.dp))
        }
        Spacer(Modifier.height(12.dp))
        if (!draft.isNew) Row(Modifier.padding(horizontal = 16.dp)) { PillButton("Xóa ảnh") { confirmDelete = true } }
        Spacer(Modifier.height(24.dp))
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Xóa ảnh ${draft.originalName}?") },
        text = { Text("Game đang dùng SPRITES.${draft.originalName} sẽ báo thiếu ảnh.") },
        confirmButton = { TextButton({ confirmDelete = false; onDelete() }) { Text("Xóa") } },
        dismissButton = { TextButton({ confirmDelete = false }) { Text("Hủy") } }
    )
}

/** The drawing board: tap or drag to paint with the tool in hand. */
@Composable
private fun PixelCanvas(draft: SpriteDraft, modifier: Modifier) {
    val c = LocalChatColors.current
    val frame = draft.frames[draft.frame.coerceIn(0, draft.frames.size - 1)]
    val gridColor = c.text.copy(alpha = 0.12f)
    val (checkA, checkB) = checker()
    Canvas(modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp)).border(1.dp, c.border, RoundedCornerShape(10.dp)).testTag("pixel-canvas")
        .pointerInput(draft) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val n = draft.size
                fun cell(p: Offset) = (p.x / size.width * n).toInt() to (p.y / size.height * n).toInt()
                cell(down.position).let { (x, y) -> draft.touch(x, y, newStroke = true) }
                down.consume()
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    cell(change.position).let { (x, y) -> draft.touch(x, y, newStroke = false) }
                    change.consume()
                }
            }
        }) {
        pixels(frame, draft.size, draft.palette, checkA, checkB)
        if (draft.grid) {
            val n = draft.size
            val step = size.width / n
            for (i in 1 until n) {
                drawLine(gridColor, Offset(i * step, 0f), Offset(i * step, size.height), 1f)
                drawLine(gridColor, Offset(0f, i * step), Offset(size.width, i * step), 1f)
            }
        }
    }
}

@Composable
private fun NewSpriteDialog(existing: Set<String>, onCreate: (Sprite) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Vẽ ảnh mới") },
        text = { Text("Chọn cỡ ảnh. 16×16 hợp cho đa số game; 32×32 chi tiết hơn.") },
        confirmButton = {
            Row {
                Sprites.SIZES.forEach { n ->
                    TextButton({ onCreate(Sprite(Sprites.nameFrom("anh", existing), n, listOf(Sprites.blank(n)))) }) { Text("${n}×$n") }
                }
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("Hủy") } }
    )
}

/** "AI vẽ": the AI writes a grid of colour characters; the picture fills in as the rows come. */
@Composable
private fun AiDrawPanel(existing: Set<String>, onDraw: suspend (String, (String) -> Unit) -> AiDrawing, onResult: (Sprite) -> Unit, onClose: () -> Unit) {
    val c = LocalChatColors.current
    val scope = rememberCoroutineScope()
    var request by rememberSaveable { mutableStateOf("") }
    var job by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var drawing by remember { mutableStateOf(false) }
    var live by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(c.composer).padding(12.dp)) {
        Text("AI vẽ ảnh pixel 16×16", style = MaterialTheme.typography.labelLarge, color = c.text)
        OutlinedTextField(request, { request = it.take(120); error = null }, label = { Text("Vẽ gì? Ví dụ: con mèo cam") },
            enabled = !drawing, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        if (drawing) {
            val rows = live.lines().count { r -> val t = r.trim(); t.length >= 8 && t.all { it in ".0123456789abcdefABCDEF -_" } }
            Text("AI đang vẽ… ${rows.coerceAtMost(16)}/16 dòng", color = c.textSecondary, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp))
            Sprites.parseDrawing(live)?.let { SpriteThumb(it, 16, Sprites.PALETTE, Modifier.padding(top = 8.dp).size(96.dp)) }
        }
        error?.let { Text(it, color = com.example.aioffline.StatusLight.RED.color(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp)) }
        Row(Modifier.padding(top = 8.dp)) {
            PillButton(if (drawing) "Đang vẽ…" else "Vẽ", primary = true, enabled = !drawing && request.isNotBlank()) {
                live = ""; error = null; drawing = true
                job = scope.launch {
                    try {
                        val r = onDraw(request.trim()) { live = it }
                        val grid = r.text?.let { Sprites.parseDrawing(it) }
                        if (grid != null) onResult(Sprite(Sprites.nameFrom(request, existing), 16, listOf(grid), request.trim().take(60)))
                        else error = r.error ?: "AI chưa vẽ ra ảnh (cần 16 dòng ký tự màu). Thử lại hoặc tả đơn giản hơn."
                    } finally { drawing = false }
                }
            }
            Spacer(Modifier.width(8.dp))
            PillButton(if (drawing) "Dừng" else "Đóng") { if (drawing) job?.cancel() else onClose() }
        }
    }
}
