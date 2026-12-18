package com.example.aioffline.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.aioffline.Sprite
import com.example.aioffline.Sprites
import com.example.aioffline.SvgArt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal enum class PixelTool(val label: String) { PEN("Bút"), ERASER("Tẩy"), FILL("Đổ màu"), PICK("Hút màu"), MOVE("Kéo") }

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
    /** A05.43: pen width in pixels (1 for small pictures; 3 or 6 help on 100×100). */
    var brush by mutableIntStateOf(1)
    /** A05.43: the board's zoom (1 = whole picture) and offset, in board pixels. */
    var zoom by mutableFloatStateOf(1f)
    var pan by mutableStateOf(androidx.compose.ui.geometry.Offset.Zero)
    /** The board's width on screen, in pixels (for the zoom buttons). */
    var side = 0f
    private val undos = ArrayDeque<Pair<List<IntArray>, Int>>()
    private val redos = ArrayDeque<Pair<List<IntArray>, Int>>()
    private var stroke = false
    private var lastX = -1
    private var lastY = -1

    /** Frames are never changed in place (each change makes a new array), so undo keeps references, not copies. */
    private fun snapshot() = frames.toList() to frame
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

    /**
     * A finger on pixel (x, y); [newStroke] at the first touch of a gesture (one undo step per stroke).
     * A05.43: a quick drag paints the whole line between two touches, [brush] pixels wide.
     */
    fun touch(x: Int, y: Int, newStroke: Boolean) {
        if (newStroke) { stroke = false; lastX = -1; lastY = -1 }
        val inside = x in 0 until size && y in 0 until size
        val cur = frames[frame]
        when (tool) {
            PixelTool.MOVE -> Unit
            PixelTool.PICK -> if (newStroke && inside) { val v = cur[y * size + x]; if (v != 0) color = v; tool = PixelTool.PEN }
            PixelTool.FILL -> if (newStroke && inside) {
                val out = Sprites.fill(cur, size, x, y, color)
                if (out !== cur) { begin(); stroke = true; frames[frame] = out }
            }
            PixelTool.PEN, PixelTool.ERASER -> {
                val v = if (tool == PixelTool.ERASER) 0 else color
                val from = if (lastX >= 0) lastX to lastY else x to y
                lastX = x; lastY = y
                var out: IntArray? = null
                for ((px, py) in Sprites.line(from.first, from.second, x, y)) {
                    for (by in py - (brush - 1) / 2..py + brush / 2) for (bx in px - (brush - 1) / 2..px + brush / 2) {
                        if (bx !in 0 until size || by !in 0 until size) continue
                        val i = by * size + bx
                        if ((out ?: cur)[i] == v) continue
                        if (out == null) out = cur.copyOf()
                        out[i] = v
                    }
                }
                val changed = out ?: return
                if (!stroke) { begin(); stroke = true }
                frames[frame] = changed
            }
        }
    }

    /** A second finger came down: what the first one painted in this gesture is taken back (it was meant to zoom). */
    fun cancelStroke() {
        if (!stroke) return
        stroke = false
        val s = undos.removeLastOrNull() ?: return
        restore(s)
    }

    /** Pinch and drag: zoom 1–16× around [centroid], keeping the picture on the board ([side]: the board's width). */
    fun transform(zoomBy: Float, panBy: androidx.compose.ui.geometry.Offset, centroid: androidx.compose.ui.geometry.Offset, side: Float) {
        val z = (zoom * zoomBy).coerceIn(1f, 16f)
        val p = centroid - (centroid - pan) * (z / zoom) + panBy
        zoom = z
        val min = side * (1 - z)
        pan = androidx.compose.ui.geometry.Offset(p.x.coerceIn(min, 0f), p.y.coerceIn(min, 0f))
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

/** A05.45: what the AI is asked to draw: [request] at [size]; [prompt] in place of the usual one (the AI changing a template). */
internal class DrawJob(val request: String, val size: Int, val prompt: String? = null, val tokens: Int? = null)

/**
 * A05.44 (Tín: "thoát ra xưởng AI không vẽ nữa"): what the Xưởng keeps while another tab is shown; it belongs to the app,
 * not to the Xưởng screen. Leaving the Xưởng (another tab, Back) does not stop the AI's drawing: coming back shows how far it
 * got, or the picture, already saved. "Vẽ lại" with the same request draws again in place of the picture just made (same name).
 * The picture being edited by hand stays open too, with its unsaved changes.
 */
internal class StudioState {
    /** The picture open in the editor (null: the library). */
    var draft by mutableStateOf<SpriteDraft?>(null)
    var open by mutableStateOf(false)
    var request by mutableStateOf("")
    var size by mutableIntStateOf(SvgArt.SIZE)
    var live by mutableStateOf("")
    var running by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    /** The picture just drawn (saved), and the request it was drawn for. */
    var result by mutableStateOf<Sprite?>(null)
    var resultFor by mutableStateOf("")
    /** A05.45: how the picture was made ("Vẽ từ mẫu có sẵn …", "AI sửa từ mẫu …", "AI tự vẽ."). */
    var how by mutableStateOf("")
    /** The template of the picture (null: the AI drew it alone), and which of its looks. */
    var mau by mutableStateOf<String?>(null)
    var look by mutableIntStateOf(0)
    /** While drawing: the AI is changing a template (not drawing alone). */
    var adapting by mutableStateOf(false)
    private var job: kotlinx.coroutines.Job? = null

    /** The same request again after a picture: draw it again in place of that picture. */
    val redraw: Boolean get() = result != null && request.trim() == resultFor

    /**
     * A05.45: a request the template library knows is drawn from it at once ("Vẽ lại": its next look); asking more than the
     * template has, the AI changes the template; otherwise, or with [aiOnly] ("AI tự vẽ"), the AI draws alone.
     */
    fun start(
        scope: kotlinx.coroutines.CoroutineScope,
        existing: suspend () -> Set<String>,
        draw: suspend (DrawJob, (String) -> Unit) -> AiDrawing,
        save: suspend (Sprite) -> Unit,
        aiOnly: Boolean = false
    ) {
        val what = request.trim()
        if (running || what.isEmpty()) return
        val again = redraw
        val replace = if (again) result?.name else null
        val n = size
        val pick = if (aiOnly) null else com.example.aioffline.MauVe.find(what)
        val nextLook = if (again && pick != null && mau == pick.mau.key) look + 1 else 0
        live = ""; error = null; result = null; how = ""; running = true; adapting = pick != null && pick.extra.isNotEmpty()
        job = scope.launch {
            try {
                val name = replace ?: Sprites.nameFrom(what, existing())
                val note = what.take(60)
                fun done(sprite: Sprite, from: String?, text: String) { result = sprite; resultFor = what; mau = from; look = nextLook; how = text }
                // Drawing the template's pixels takes a moment: not on the screen's thread.
                suspend fun <T> work(block: () -> T): T = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { block() }
                if (pick != null && pick.extra.isEmpty()) {
                    val sprite = work { com.example.aioffline.MauVe.sprite(pick, nextLook, name, note, n) }
                    save(sprite)
                    done(sprite, pick.mau.key, "Vẽ từ mẫu có sẵn: ${com.example.aioffline.MauVe.label(pick)}" +
                        (if (pick.looks > 1) " (kiểu ${Math.floorMod(nextLook, pick.looks) + 1}/${pick.looks})." else "."))
                    return@launch
                }
                if (pick != null) {
                    val prompt = com.example.aioffline.MauVe.adaptPrompt(pick, what, nextLook)
                    val r = draw(DrawJob(what, SvgArt.SIZE, prompt, com.example.aioffline.MauVe.ADAPT_TOKENS)) { live = it }
                    val changed = r.text?.let { work { com.example.aioffline.MauVe.adapted(it, pick, nextLook, name, note, n) } }
                    if (changed != null) {
                        save(changed)
                        done(changed, pick.mau.key, "AI sửa từ mẫu «${pick.mau.note}»: thêm «${pick.extra}».")
                    } else {
                        // The template, without what the AI could not add: a picture all the same, and the user knows.
                        val plain = work { com.example.aioffline.MauVe.sprite(pick, nextLook, name, note, n) }
                        save(plain)
                        done(plain, pick.mau.key, "AI chưa thêm được «${pick.extra}»" + (r.error?.let { " ($it)" } ?: "") +
                            ", đã vẽ từ mẫu có sẵn: ${com.example.aioffline.MauVe.label(pick)}. Có thể bấm Sửa để vẽ thêm.")
                    }
                    return@launch
                }
                val r = draw(DrawJob(what, n)) { live = it }
                val sprite = r.text?.let { work { Sprites.fromReply(it, name, note) } }
                if (sprite != null) { save(sprite); done(sprite, null, "AI tự vẽ.") }
                else error = r.error ?: ("AI chưa vẽ ra ảnh. Thử lại hoặc tả đơn giản hơn." + Sprites.replyHint(r.text))
            } catch (e: kotlinx.coroutines.CancellationException) {
                error = "Đã dừng."
                throw e
            } finally { running = false; job = null }
        }
    }

    fun stop() { job?.cancel() }
}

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
    studio: StudioState,
    onStartDrawing: (aiOnly: Boolean) -> Unit,
    onPlay: (String) -> Unit,
    onEditGame: (String) -> Unit,
    openSprite: String? = null,
    onOpened: () -> Unit = {}
) {
    val c = LocalChatColors.current
    var page by rememberSaveable { mutableIntStateOf(0) }
    // A05.42: "Sửa trong Xưởng" under a picture in the chat opens that picture here.
    LaunchedEffect(openSprite, sprites) {
        val s = openSprite?.let { name -> sprites.firstOrNull { it.name == name } } ?: return@LaunchedEffect
        page = 0
        studio.draft = SpriteDraft(s, isNew = false)
        onOpened()
    }
    var askNew by remember { mutableStateOf(false) }
    val names = sprites.map { it.name }.toSet()

    BackHandler(enabled = studio.draft != null) { studio.draft = null }

    val open = studio.draft
    if (open != null) {
        SpriteEditor(open, names,
            onSave = { s -> onSave(s, open.originalName.takeIf { !open.isNew && it != s.name }); studio.draft = null },
            onDelete = { onDelete(open.originalName); studio.draft = null },
            onClose = { studio.draft = null })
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
                PillButton(if (studio.running) "AI đang vẽ…" else "AI vẽ") { studio.open = !studio.open }
                Spacer(Modifier.width(8.dp))
                PillButton("Vẽ mới", primary = true) { askNew = true }
            }
            if (studio.open) AiDrawPanel(studio, onStartDrawing,
                onEdit = { name -> sprites.firstOrNull { it.name == name }?.let { studio.draft = SpriteDraft(it, isNew = false) } })
            if (sprites.isEmpty()) Text("Chưa có ảnh. Bấm Vẽ mới hoặc AI vẽ.", color = c.textSecondary, modifier = Modifier.padding(16.dp))
            LazyVerticalGrid(GridCells.Adaptive(96.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
                items(sprites, key = { it.name }) { s ->
                    Column(
                        Modifier.padding(6.dp).clip(RoundedCornerShape(14.dp)).background(c.composer)
                            .clickable { studio.draft = SpriteDraft(s, isNew = false) }.padding(8.dp),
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
    if (askNew) NewSpriteDialog(names, onCreate = { s -> askNew = false; studio.draft = SpriteDraft(s, isNew = true) }, onDismiss = { askNew = false })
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
    val image = remember(frame, size, palette) { frameImage(frame, size, palette) }
    Canvas(modifier.aspectRatio(1f).clip(RoundedCornerShape(6.dp))) { pixels(image, a, b) }
}

/** A05.43: a frame as one small image (a 100×100 picture is 10 000 pixels: drawn as squares, it would be slow). */
private fun frameImage(frame: IntArray, n: Int, palette: List<Int>): ImageBitmap {
    val argb = IntArray(n * n) { i -> val v = frame.getOrElse(i) { 0 }; if (v <= 0 || v >= palette.size) 0 else palette[v] }
    return android.graphics.Bitmap.createBitmap(argb, n, n, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** A05.42: set around the chat: "Sửa trong Xưởng" on a picture the AI drew opens it in the Xưởng editor. */
internal val LocalOpenSprite = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** A05.42: a ```sprite block in the chat: the picture the AI drew (filling in while it draws), then its name in the Xưởng. */
@Composable
internal fun SpriteBlock(code: String, live: Boolean) {
    val c = LocalChatColors.current
    val open = LocalOpenSprite.current
    // A05.43: while the AI draws a 100×100 picture the block holds its SVG so far; each finished shape shows at once.
    val svg = "<svg" in code
    val picture = remember(code) {
        if (svg) SvgArt.frame(code, minPixels = 1)?.let { Sprite("ve", SvgArt.SIZE, listOf(it)) } else Sprites.blockPicture(code)
    }
    val saved = picture != null && code.trimStart().startsWith("axt-sprite")
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.codeBackground)
            .border(1.dp, c.border, RoundedCornerShape(12.dp)).padding(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    saved && picture != null -> "SPRITES.${picture.name} · ${picture.size}×${picture.size}" + if (picture.frames.size > 1) " · ${picture.frames.size} khung" else ""
                    // A stopped drawing stays in the chat as it was: say so, not "drawing" for ever.
                    svg -> (if (live) "AI đang vẽ… " else "Vẽ dở, đã dừng · ") + "${Sprites.shapeCount(code)} hình"
                    picture == null -> if (live) "AI đang vẽ…" else "Ảnh pixel"
                    else -> (if (live) "AI đang vẽ… " else "Vẽ dở, đã dừng · ") + "${picture.note} dòng"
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

/** The picture on an 8×8 checkerboard (see-through parts show as squares), sharp pixels at any size. */
private fun DrawScope.pixels(image: ImageBitmap, checkA: Color, checkB: Color) {
    val side = this.size.width
    val cell = side / 8
    drawRect(checkB, Offset.Zero, Size(side, side))
    for (y in 0 until 8) for (x in 0 until 8) if ((x + y) % 2 == 0) drawRect(checkA, Offset(x * cell, y * cell), Size(cell + 0.6f, cell + 0.6f))
    drawImage(image, dstSize = IntSize(side.roundToInt(), side.roundToInt()), filterQuality = FilterQuality.None)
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
            PixelTool.entries.filter { it != PixelTool.MOVE || draft.size > 32 }.forEach { t -> Segment(t.label, draft.tool == t) { draft.tool = t } }
            Segment("Lật", false) { draft.mirror() }
            Segment("Lưới", draft.grid) { draft.grid = !draft.grid }
            Segment("Hoàn tác", false) { draft.undo() }
            Segment("Làm lại", false) { draft.redo() }
            Segment("Xóa hết", false) { draft.clear() }
        }
        // A05.43: big pictures: pen width and zoom (two fingers also zoom and move the board).
        if (draft.size > 32) {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1, 3, 6).forEach { b -> Segment("Nét $b", draft.brush == b) { draft.brush = b } }
                Segment("Phóng to", false) { draft.transform(2f, Offset.Zero, Offset(draft.side / 2, draft.side / 2), draft.side) }
                Segment("Vừa khung", draft.zoom == 1f) { draft.zoom = 1f; draft.pan = Offset.Zero }
            }
            Text("Hai ngón để phóng to và kéo ảnh; Kéo để di chuyển bằng một ngón.", style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary, modifier = Modifier.padding(horizontal = 16.dp))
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

/**
 * The drawing board: tap or drag to paint with the tool in hand.
 * A05.43: two fingers zoom and move the board (what the first finger painted is taken back); the Kéo tool moves it with one.
 */
@Composable
private fun PixelCanvas(draft: SpriteDraft, modifier: Modifier) {
    val c = LocalChatColors.current
    val frame = draft.frames[draft.frame.coerceIn(0, draft.frames.size - 1)]
    val image = remember(frame, draft.size, draft.palette) { frameImage(frame, draft.size, draft.palette) }
    val gridColor = c.text.copy(alpha = 0.12f)
    val (checkA, checkB) = checker()
    Canvas(modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp)).border(1.dp, c.border, RoundedCornerShape(10.dp)).testTag("pixel-canvas")
        .onSizeChanged { draft.side = it.width.toFloat() }
        .pointerInput(draft) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val n = draft.size
                fun cell(p: Offset): Pair<Int, Int> {
                    val q = (p - draft.pan) / draft.zoom
                    return kotlin.math.floor(q.x / size.width * n).toInt() to kotlin.math.floor(q.y / size.height * n).toInt()
                }
                val moving = draft.tool == PixelTool.MOVE
                if (!moving) cell(down.position).let { (x, y) -> draft.touch(x, y, newStroke = true) }
                down.consume()
                var twoFingers = false
                while (true) {
                    val event = awaitPointerEvent()
                    val pressed = event.changes.count { it.pressed }
                    if (pressed == 0) break
                    if (pressed >= 2 && !twoFingers) { twoFingers = true; draft.cancelStroke() }
                    if (twoFingers || moving) {
                        draft.transform(event.calculateZoom(), event.calculatePan(), event.calculateCentroid(useCurrent = true), size.width.toFloat())
                        event.changes.forEach { it.consume() }
                        continue
                    }
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    cell(change.position).let { (x, y) -> draft.touch(x, y, newStroke = false) }
                    change.consume()
                }
            }
        }) {
        withTransform({ translate(draft.pan.x, draft.pan.y); scale(draft.zoom, draft.zoom, pivot = Offset.Zero) }) {
            pixels(image, checkA, checkB)
            val n = draft.size
            val step = size.width / n
            // Lines only when the cells are big enough on screen to see them.
            if (draft.grid && step * draft.zoom >= 8.dp.toPx()) {
                val w = 1f / draft.zoom
                for (i in 1 until n) {
                    drawLine(gridColor, Offset(i * step, 0f), Offset(i * step, size.height), w)
                    drawLine(gridColor, Offset(0f, i * step), Offset(size.width, i * step), w)
                }
            }
        }
    }
}

@Composable
private fun NewSpriteDialog(existing: Set<String>, onCreate: (Sprite) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Vẽ ảnh mới") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Chọn cỡ ảnh. 100×100 chi tiết nhất (hai ngón để phóng to khi vẽ); 16×16 và 32×32 kiểu 8-bit, vẽ nhanh.")
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Sprites.SIZES.reversed().forEach { n ->
                        Segment("${n}×$n", n == SvgArt.SIZE) { onCreate(Sprite(Sprites.nameFrom("anh", existing), n, listOf(Sprites.blank(n)))) }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text("Hủy") } }
    )
}

/**
 * "AI vẽ": A05.43: a 100×100 picture the AI writes as SVG shapes (each finished shape shows at once), or the A05.41
 * 16×16 grid of colour characters. When nothing can be drawn from the reply, what the AI wrote is shown (not a wrong error).
 * A05.44: the drawing goes on when the Xưởng is left; the finished picture (already saved) shows here, with Vẽ lại and Sửa.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun AiDrawPanel(d: StudioState, onStart: (aiOnly: Boolean) -> Unit, onEdit: (String) -> Unit) {
    val c = LocalChatColors.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(c.composer).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("AI vẽ ảnh ${d.size}×${d.size}", style = MaterialTheme.typography.labelLarge, color = c.text, modifier = Modifier.weight(1f))
            Segment("100×100", d.size == SvgArt.SIZE) { if (!d.running) d.size = SvgArt.SIZE }
            Spacer(Modifier.width(6.dp))
            Segment("16×16", d.size == 16) { if (!d.running) d.size = 16 }
        }
        OutlinedTextField(d.request, { d.request = it.take(120); d.error = null }, label = { Text("Vẽ gì? Ví dụ: con mèo cam") },
            enabled = !d.running, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        if (d.running) {
            val svg = SvgArt.source(d.live)
            val status = when {
                svg != null -> (if (d.adapting) "AI đang sửa mẫu… " else "AI đang vẽ… ") + "${Sprites.shapeCount(svg)} hình"
                d.size == 16 -> "AI đang vẽ… " + d.live.lines().count { r -> val t = r.trim(); t.length >= 8 && t.all { it in ".0123456789abcdefABCDEF -_" } }.coerceAtMost(16) + "/16 dòng"
                d.adapting -> "AI đang đọc mẫu…"
                else -> "AI đang nghĩ…"
            }
            Text("$status Có thể rời Xưởng, AI vẫn vẽ tiếp.", color = c.textSecondary, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp))
            val preview = remember(d.live) {
                if (svg != null) SvgArt.frame(svg, minPixels = 1)?.let { it to SvgArt.SIZE } else Sprites.parseDrawing(d.live)?.let { it to 16 }
            }
            preview?.let { (f, n) -> SpriteThumb(f, n, Sprites.PALETTE, Modifier.padding(top = 8.dp).size(120.dp).testTag("ai-draw-preview")) }
        }
        val done = d.result.takeIf { !d.running }
        if (done == null && !d.running && d.error == null) {
            // A05.45: what is drawn at once, so the user knows before asking.
            Text("Có sẵn ${com.example.aioffline.MauVe.all.size} mẫu vẽ ngay: ${com.example.aioffline.MauVe.sample()}… Thứ khác thì AI tự vẽ.",
                color = c.textSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
        }
        if (done != null) {
            val next = when {
                !d.redraw -> ""
                d.mau != null -> " Bấm Vẽ lại để đổi kiểu, hoặc AI tự vẽ."
                else -> " Chưa giống thì bấm Vẽ lại (thay ảnh này)."
            }
            Text(d.how.ifEmpty { "Đã vẽ xong." } + " Đã lưu: SPRITES.${done.name}." + next,
                color = c.textSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
            SpriteThumb(done.frames.first(), done.size, done.palette, Modifier.padding(top = 8.dp).size(120.dp).testTag("ai-draw-result"))
        }
        d.error?.let { Text(it, color = com.example.aioffline.StatusLight.RED.color(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp)) }
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(if (d.running) "Đang vẽ…" else if (d.redraw) "Vẽ lại" else "Vẽ", primary = true, enabled = !d.running && d.request.isNotBlank()) { onStart(false) }
            // A05.45: the picture came from a template; the AI can still draw it alone.
            if (done != null && d.mau != null && d.redraw) PillButton("AI tự vẽ") { onStart(true) }
            if (done != null) PillButton("Sửa") { onEdit(done.name) }
            PillButton(if (d.running) "Dừng" else "Đóng") {
                if (d.running) d.stop() else { d.open = false; d.result = null; d.error = null }
            }
        }
    }
}
