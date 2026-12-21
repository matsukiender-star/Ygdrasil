package app.odin.ui.notebook

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import app.odin.core.Campaign
import app.odin.core.Mentions
import app.odin.core.notebook.BlockPart
import app.odin.core.notebook.BlockParts
import app.odin.core.notebook.Blocks
import app.odin.ui.kit.EscapeEffect
import app.odin.ui.kit.MentionFieldHandle
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YMentionField
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import app.odin.ui.kit.matchesQuery
import app.odin.ui.suggestMentions

/** Un trozo del cuerpo con su id fijo (para que el arrastre y el foco sigan al bloque). Los textos juntos son el cuerpo exacto. */
private typealias Part = BlockPart

private class SlashOption(val label: String, val template: String)

private val slashOptions = listOf(
    SlashOption("Párrafo", ""),
    SlashOption("Título", "## "),
    SlashOption("Lista", "- "),
    SlashOption("Lista numerada", "1. "),
    SlashOption("Tarea", "- [ ] "),
    SlashOption("Cita", "> "),
    SlashOption("Tabla", "| Columna | Columna |\n| --- | --- |\n|  |  |"),
    SlashOption("Leer en voz alta", "> [!leer]\n> "),
    SlashOption("CD (tirada)", "> [!cd] 15 Percepción\n> "),
    SlashOption("Secreto", "> [!secreto]\n> "),
    SlashOption("Encuentro", "> [!encuentro]\n> 2 × "),
    SlashOption("Pregunta", "> [!pregunta]\n> "),
    SlashOption("Bloque de código", "```\n\n```"),
)

private val idTail = Regex("[ \t]\\^b-[A-Za-z0-9]+[ \t]*$")
private val slashLine = Regex("^/[\\p{L}]*$")

private fun join(parts: List<Part>) = parts.joinToString("") { it.text }

/** Quita bloques vacíos y deja un renglón en blanco entre bloques; así se pueden cambiar de lugar sin pegarse. */
private fun reflow(list: List<Part>, keepId: Int?): List<Part> = BlockParts.reflowParts(list, keepId)

/** Editor por bloques: se ve formateado; un clic edita ese bloque (su Markdown), `/` abre el menú de tipos. */
@Composable
fun BlockEditor(body: String, onBody: (String) -> Unit, c: Campaign, ns: NotebookState, onRoll: () -> Unit, modifier: Modifier = Modifier) {
    val colors = Yg.c
    val ids = remember { intArrayOf(0) }
    fun split(text: String) = BlockParts.splitIntoBlocks(text) { ids[0]++ }
    var parts by remember { mutableStateOf(split(body)) }
    val latestParts by rememberUpdatedState(parts)
    val latestBody by rememberUpdatedState(body)
    var editing by remember { mutableStateOf<Int?>(null) }
    var draft by remember { mutableStateOf("") }
    var lead by remember { mutableStateOf("") }
    var trail by remember { mutableStateOf("") }
    var tailId by remember { mutableStateOf<String?>(null) }
    var dragId by remember { mutableStateOf<Int?>(null) }
    var dragDy by remember { mutableStateOf(0f) }
    val heights = remember { mutableStateMapOf<Int, Int>() }
    val candidates = remember(c.entries) { c.entries.filter { !it.archived } }

    fun rebuilt() = BlockParts.rebuildEditedBlock(draft, tailId)
    fun apply() {
        val id = editing ?: return
        parts = parts.map { if (it.id == id) it.copy(text = lead + rebuilt() + trail) else it }
        onBody(join(parts))
    }
    /** Cierra la edición sin reacomodar el resto: solo quita el bloque si quedó vacío. */
    fun finish() {
        val id = editing ?: return
        editing = null
        var l = parts
        if (draft.isBlank()) {
            val wasLast = l.lastOrNull()?.id == id
            l = l.filterNot { it.id == id }
            if (wasLast && l.isNotEmpty()) l = l.dropLast(1) + l.last().let { it.copy(text = it.text.trimEnd('\n')) }
        }
        val text = join(l)
        parts = split(text)
        if (text != latestBody) onBody(text)
    }
    fun start(p: Part) {
        val raw = p.text
        lead = raw.takeWhile { it == '\n' }
        trail = if (lead.length == raw.length) "" else raw.takeLastWhile { it == '\n' }
        var core = raw.substring(lead.length, raw.length - trail.length)
        tailId = Blocks.parse(core).firstOrNull()?.id
        if (tailId != null) core = core.replace(idTail, "")
        draft = core
        editing = p.id
    }
    fun addBlock() {
        finish()
        val text = join(parts)
        val sep = when { text.isEmpty() || text.endsWith("\n\n") -> ""; text.endsWith("\n") -> "\n"; else -> "\n\n" }
        val p = Part(ids[0]++, sep)
        parts = parts + p
        start(p)
    }
    fun moveEditing(delta: Int): Boolean {
        val id = editing ?: return false
        if (draft.isBlank()) return false
        val l = reflow(parts, id).toMutableList()
        val k = l.indexOfFirst { it.id == id }
        val j = k + delta
        if (k < 0 || j !in l.indices) return false
        l[k] = l[j].also { l[j] = l[k] }
        parts = reflow(l, id)
        lead = ""
        trail = if (parts.indexOfFirst { it.id == id } < parts.lastIndex) "\n\n" else ""
        draft = draft.trim('\n')
        apply()
        return true
    }
    fun moveBy(id: Int, delta: Int) {
        if (editing == id) { moveEditing(delta); return }
        BlockParts.movePart(parts, id, delta)?.let { parts = it; onBody(join(parts)) }
    }
    fun deleteBlock(id: Int) {
        if (editing == id) editing = null
        parts = BlockParts.deletePart(parts, id)
        onBody(join(parts))
    }
    DisposableEffect(Unit) {
        ns.moveBlockHandler = ::moveEditing
        onDispose { ns.moveBlockHandler = null }
    }
    EscapeEffect(editing != null) { finish() }
    LaunchedEffect(body) {
        if (editing == null && body != join(latestParts)) {
            parts = split(body)
        }
    }

    fun dragStep() {
        val k = parts.indexOfFirst { it.id == dragId }
        if (k < 0) return
        fun swap(a: Int, b: Int) {
            val l = parts.toMutableList()
            val t = l[a]; l[a] = l[b]; l[b] = t
            parts = l
        }
        val next = parts.getOrNull(k + 1)
        val prev = parts.getOrNull(k - 1)
        if (dragDy > 0 && next != null) {
            val h = (heights[next.id] ?: 0).toFloat()
            if (h > 0 && dragDy > h / 2) { swap(k, k + 1); dragDy -= h }
        } else if (dragDy < 0 && prev != null) {
            val h = (heights[prev.id] ?: 0).toFloat()
            if (h > 0 && -dragDy > h / 2) { swap(k, k - 1); dragDy += h }
        }
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (parts.none { it.text.isNotBlank() } && editing == null) {
            YText("Esta página no tiene bloques todavía.", color = colors.muted)
        }
        parts.forEach { p ->
            val active = p.id == editing
            if (!active && p.text.isBlank()) return@forEach
            key(p.id) {
                val rowSrc = remember { MutableInteractionSource() }
                val rowHovered by rowSrc.collectIsHoveredAsState()
                Row(
                    Modifier.fillMaxWidth().hoverable(rowSrc).onSizeChanged { heights[p.id] = it.height + 10 }
                        .graphicsLayer { translationY = if (dragId == p.id) dragDy else 0f },
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier.padding(top = 4.dp).pointerInput(p.id) {
                            detectDragGestures(
                                onDragStart = { finish(); parts = reflow(parts, null); dragId = p.id; dragDy = 0f },
                                onDragEnd = { dragId = null; dragDy = 0f; parts = reflow(parts, null); onBody(join(parts)) },
                                onDragCancel = { dragId = null; dragDy = 0f; parts = reflow(parts, null); onBody(join(parts)) },
                            ) { change, amount -> change.consume(); dragDy += amount.y; dragStep() }
                        },
                    ) { YIcon(Icons.Outlined.DragIndicator, "Arrastrar para mover el bloque", tint = colors.muted, size = 18.dp) }
                    if (active && isTableDraft(draft)) {
                        TableEditing(draft, { draft = it; apply() }, Modifier.weight(1f)) { finish() }
                    } else if (active) {
                        Editing(draft, { draft = it; apply() }, candidates, Modifier.weight(1f), ns, parts.takeWhile { it.id != p.id }.sumOf { it.text.length } + lead.length) { finish() }
                    } else {
                        val block = remember(p.text) { Blocks.parse(p.text).firstOrNull() }
                        Box(Modifier.weight(1f).clickable(role = Role.Button) {
                            // Al cerrar la edición el cuerpo se vuelve a partir: el bloque se busca por su posición.
                            val off = parts.takeWhile { it.id != p.id }.sumOf { it.text.length }
                            finish()
                            var at = 0
                            parts.firstOrNull { q -> (at <= off && off < at + q.text.length).also { at += q.text.length } }?.let { start(it) }
                        }) {
                            if (block != null) BlockView(block, p.text, c, ns::openMention, onRoll)
                        }
                    }
                    // Sin foco: así no cierran la edición del bloque al hacerles clic.
                    val noFocus = Modifier.focusProperties { canFocus = false }
                    Row(noFocus.alpha(if (active || (rowHovered && editing == null)) 1f else 0f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        YIconButton(Icons.Outlined.KeyboardArrowUp, "Subir bloque", { moveBy(p.id, -1) }, noFocus)
                        YIconButton(Icons.Outlined.KeyboardArrowDown, "Bajar bloque", { moveBy(p.id, 1) }, noFocus)
                        YIconButton(Icons.Outlined.Close, "Borrar bloque", { deleteBlock(p.id) }, noFocus)
                    }
                }
            }
        }
        YButton("Añadir bloque", ::addBlock, icon = Icons.Outlined.Add)
    }
}

@Composable
private fun Editing(draft: String, onDraft: (String) -> Unit, candidates: List<app.odin.core.Entry>, modifier: Modifier, ns: NotebookState, base: Int, onDone: () -> Unit) {
    val colors = Yg.c
    val handle = remember { MentionFieldHandle() }
    val focus = remember { FocusRequester() }
    var had by remember { mutableStateOf(false) }
    var sel by remember { mutableIntStateOf(0) }
    var dismissed by remember { mutableStateOf<String?>(null) }
    val cur = handle.cursor.coerceIn(0, draft.length)
    val ls = draft.lastIndexOf('\n', cur - 1) + 1
    val le = draft.indexOf('\n', cur).let { if (it < 0) draft.length else it }
    val lineText = draft.substring(ls, le)
    val options = if (slashLine.matches(lineText)) slashOptions.filter { matchesQuery(it.label, lineText.drop(1)) } else emptyList()
    val showMenu = options.isNotEmpty() && dismissed != lineText
    if (sel >= options.size) sel = 0
    EscapeEffect(showMenu) { dismissed = lineText }
    fun pick(o: SlashOption) {
        val text = draft.substring(0, ls) + o.template + draft.substring(le)
        handle.set(text, ls + o.template.length)
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val text by rememberUpdatedState(draft)
    val offset by rememberUpdatedState(base)
    LaunchedEffect(handle) {
        snapshotFlow { handle.selStart to handle.selEnd }.collect { (s, e) ->
            if (e > s && e <= text.length) ns.selection = TextSel(offset + s, offset + e, text.substring(s, e))
            else if (e == s) ns.selection = null
        }
    }
    Box(
        modifier.border(1.dp, colors.accent, YShape).background(colors.bg, YShape)
            .onFocusChanged { if (it.hasFocus) had = true else if (had) onDone() }
            .onPreviewKeyEvent { ev ->
                if (!showMenu || ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.DirectionDown -> { sel = (sel + 1) % options.size; true }
                    Key.DirectionUp -> { sel = (sel - 1 + options.size) % options.size; true }
                    Key.Enter, Key.NumPadEnter, Key.Tab -> { pick(options[sel]); true }
                    else -> false
                }
            }
            .padding(8.dp),
    ) {
        YMentionField(
            value = draft,
            onChange = onDraft,
            suggest = { text, cursor -> suggestMentions(candidates, text, cursor) },
            complete = { text, cursor, opt -> Mentions.complete(text, cursor, opt.name, opt.id) },
            placeholder = "Escribe. / para elegir el tipo de bloque, @ para mencionar.",
            bare = true,
            minLines = 2,
            handle = handle,
            focusRequester = focus,
        )
        if (showMenu) {
            Popup(alignment = Alignment.BottomStart, properties = PopupProperties(focusable = false)) {
                Column(Modifier.width(260.dp).background(colors.surface, YShape).border(1.dp, colors.line, YShape).padding(vertical = 4.dp)) {
                    options.forEachIndexed { i, o ->
                        val src = remember { MutableInteractionSource() }
                        val hovered by src.collectIsHoveredAsState()
                        Row(
                            Modifier.fillMaxWidth().background(if (i == sel || hovered) colors.line else Color.Transparent)
                                .hoverable(src).clickable(role = Role.Button) { pick(o) }.padding(horizontal = 12.dp, vertical = 8.dp),
                        ) { YText(o.label, color = if (i == sel) colors.accent else colors.text) }
                    }
                }
            }
        }
    }
}
