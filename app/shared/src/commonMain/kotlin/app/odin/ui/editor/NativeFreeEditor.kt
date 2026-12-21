package app.odin.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.editor.ChangeSet
import app.odin.core.editor.EditorHistory
import app.odin.core.editor.EditorNavigation
import app.odin.core.editor.EditorSelection
import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.NavResult
import app.odin.core.editor.PieceCursor
import app.odin.core.editor.ProseBoundary
import app.odin.core.editor.ProseEditing
import app.odin.core.editor.Segment
import app.odin.core.notebook.Page
import app.odin.core.nowMillis
import app.odin.core.readClipboardImagePng
import app.odin.ui.AppState
import app.odin.ui.ShortcutAction
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import app.odin.ui.notebook.NotebookState

/**
 * Editor Libre nativo en Compose.
 * Incluye las correcciones de la auditoría de Claude (20-12-2026):
 * - Página vacía estable (nunca cambia de rama ni pierde foco tras la 1ª letra).
 * - Menciones reemplazadas por rango exacto (`MentionTrigger`) conservando el texto posterior.
 * - Botones Lista/Tarea/Cita/H1-H3 y menciones colocan el cursor después del marcador (`pendingSelection`).
 * - `EditorHistory.rebaseExternal` evita que `↶` corrompa el documento tras `Blocks.ensureIds`.
 * - `globalAt` exacto al insertar bloques desde la barra.
 * - Borrado local de un segmento sin tocar renglones vacíos en el resto de la página.
 */
@Composable
internal fun NativeFreeEditor(
    state: AppState,
    campaign: Campaign,
    ns: NotebookState,
    page: Page,
    body: String,
    rev: Int,
    onBody: (String) -> Unit,
    onRoll: () -> Unit,
    modifier: Modifier = Modifier,
    showBlockHandles: Boolean = false,
) {
    val colors = Yg.c
    val history = remember(page.id) { EditorHistory() }
    var historyVersion by remember(page.id) { mutableIntStateOf(0) }
    var doc by remember(page.id) { mutableStateOf(MarkdownCodec.parse(body)) }
    var cursor by remember(page.id) { mutableStateOf(PieceCursor(0, 0)) }
    var activeSelection by remember(page.id) { mutableStateOf(EditorSelection(0, 0)) }
    var pendingSelection by remember(page.id) { mutableStateOf<Pair<Int, TextRange>?>(null) }
    var pendingFocusIndex by remember(page.id) { mutableStateOf<Int?>(null) }
    var focusedIsProse by remember(page.id) { mutableStateOf(true) }
    var mentionState by remember(page.id) { mutableStateOf<Pair<Int, MentionTrigger>?>(null) }
    var expandedEmptyGap by remember(page.id) { mutableStateOf<Int?>(null) }
    val scroll = rememberScrollState()
    val requesters = remember(page.id) { mutableMapOf<Int, FocusRequester>() }

    LaunchedEffect(pendingFocusIndex) {
        val target = pendingFocusIndex ?: return@LaunchedEffect
        requesters[target]?.requestFocus()
        pendingFocusIndex = null
    }

    fun applyMarkdown(next: String, recordHistory: Boolean = true, userEvent: String = "input.type") {
        if (next == doc.markdown) return
        val prev = doc.markdown
        val nextDoc = MarkdownCodec.parse(next)
        if (recordHistory) {
            history.record(prev, next, activeSelection, activeSelection, userEvent, timestampMs = nowMillis())
            historyVersion++
            doc = nextDoc
        } else {
            // Al llegar un cambio externo (p. ej. `^b-` del guardado o Ctrl+Z de la app):
            // 1) vaciamos el historial para no aplicar ediciones viejas sobre offsets desplazados.
            // 2) remapeamos cursor/selección local -> global -> diff -> nuevo segmento -> local.
            val (nextCursor, nextSel) = ProseBoundary.remapAfterExternalEdit(doc, nextDoc, cursor, activeSelection)
            history.clear()
            cursor = nextCursor
            activeSelection = nextSel
            pendingSelection = nextCursor.segmentIndex to TextRange(nextSel.start, nextSel.end)
            historyVersion++
            doc = nextDoc
        }
        onBody(next)
    }

    fun focusEndOfDocument() {
        if (doc.segments.isEmpty()) {
            cursor = PieceCursor(0, 0)
            activeSelection = EditorSelection(0, 0)
            pendingSelection = 0 to TextRange(0, 0)
            focusedIsProse = true
            requesters[0]?.requestFocus()
        } else if (doc.segments.last() is Segment.Prose) {
            val lastIdx = doc.segments.lastIndex
            val lastSeg = doc.segments[lastIdx]
            val hasPrev = lastIdx > 0 && doc.segments[lastIdx - 1] !is Segment.Prose
            val endPos = ProseBoundary.strip(lastSeg.raw, hasPrev, false).length
            cursor = PieceCursor(lastIdx, endPos)
            activeSelection = EditorSelection(endPos, endPos)
            pendingSelection = lastIdx to TextRange(endPos, endPos)
            focusedIsProse = true
            requesters[lastIdx]?.requestFocus()
        } else {
            applyMarkdown(doc.markdown + "\n\n", recordHistory = false, userEvent = "external")
            pendingFocusIndex = doc.segments.lastIndex
        }
    }

    LaunchedEffect(body, rev) {
        if (body != doc.markdown) {
            applyMarkdown(body, recordHistory = false, userEvent = "external")
        }
    }

    fun replaceSegment(index: Int, replacement: String) {
        val seg = doc.segments.getOrNull(index)
        if (seg == null) {
            applyMarkdown(replacement)
            return
        }
        val next = doc.markdown.replaceRange(seg.start, seg.endExclusive, replacement)
        applyMarkdown(next)
    }

    fun deleteSegment(index: Int) {
        val seg = doc.segments.getOrNull(index) ?: return
        var delStart = seg.start
        var delEnd = seg.endExclusive
        // Limpiar solo saltos adyacentes a este segmento, nunca en otras partes de la página.
        if (delEnd + 2 <= doc.markdown.length && doc.markdown.substring(delEnd, delEnd + 2) == "\n\n") {
            delEnd += 2
        } else if (delStart >= 2 && doc.markdown.substring(delStart - 2, delStart) == "\n\n") {
            delStart -= 2
        }
        val next = doc.markdown.removeRange(delStart, delEnd)
        applyMarkdown(next, userEvent = "delete.block")
        cursor = PieceCursor((index - 1).coerceAtLeast(0), 0)
    }

    fun storeAndInsertImage(bytes: ByteArray, ext: String, atOffset: Int) {
        val rel = runCatching { state.repo.storeFile(campaign.id, "imagenes", "pegada-${nowMillis()}.$ext", bytes) }.getOrNull()
        if (rel == null) {
            state.notify("No se pudo guardar la imagen")
            return
        }
        applyMarkdown(
            ProseEditing.insertBlockSplittingParagraph(doc.markdown, atOffset, "![]($rel)").first,
            userEvent = "input.insert",
        )
    }

    fun pasteImageAt(atOffset: Int): Boolean {
        val png = readClipboardImagePng() ?: return false
        storeAndInsertImage(png, "png", atOffset)
        return true
    }

    fun applyMenuAction(action: EditorMenuAction) {
        val renderList = doc.segments.ifEmpty { listOf(Segment.Prose(0, 0, "")) }
        val idx = cursor.segmentIndex.coerceIn(0, renderList.lastIndex)
        val seg = renderList[idx]
        val hasPrevSpecial = idx > 0 && renderList[idx - 1] !is Segment.Prose
        val prevIsCallout = idx > 0 && renderList[idx - 1] is Segment.Callout
        val hasNextSpecial = idx < renderList.lastIndex && renderList[idx + 1] !is Segment.Prose
        val display = if (seg is Segment.Prose) ProseBoundary.strip(seg.raw, hasPrevSpecial, hasNextSpecial) else ""

        fun updateProse(pair: Pair<String, EditorSelection>) {
            if (seg is Segment.Prose) {
                val (transformed, nextSel) = pair
                replaceSegment(idx, ProseBoundary.restorePreserving(seg.raw, transformed, hasPrevSpecial, hasNextSpecial, prevIsCallout))
                pendingSelection = idx to TextRange(nextSel.start, nextSel.end)
            }
        }

        val lead = if (seg is Segment.Prose) ProseBoundary.leadingStripLength(seg.raw, hasPrevSpecial) else 0
        val globalAt = (seg.start + lead + activeSelection.end.coerceIn(0, display.length.coerceAtLeast(seg.length))).coerceIn(0, doc.markdown.length)
        when (action) {
            EditorMenuAction.BOLD -> if (focusedIsProse && seg is Segment.Prose) updateProse(ProseEditing.toggleWrap(display, activeSelection.start, activeSelection.end, "**"))
            EditorMenuAction.ITALIC -> if (focusedIsProse && seg is Segment.Prose) updateProse(ProseEditing.toggleWrap(display, activeSelection.start, activeSelection.end, "*"))
            EditorMenuAction.STRIKE -> if (focusedIsProse && seg is Segment.Prose) updateProse(ProseEditing.toggleWrap(display, activeSelection.start, activeSelection.end, "~~"))
            EditorMenuAction.CODE_INLINE -> if (focusedIsProse && seg is Segment.Prose) updateProse(ProseEditing.toggleWrap(display, activeSelection.start, activeSelection.end, "`"))
            EditorMenuAction.H1 -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, "# "))
            EditorMenuAction.H2 -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, "## "))
            EditorMenuAction.H3 -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, "### "))
            EditorMenuAction.H4 -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, "#### "))
            EditorMenuAction.H5 -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, "##### "))
            EditorMenuAction.H6 -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, "###### "))
            EditorMenuAction.PARAGRAPH -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, ""))
            EditorMenuAction.BULLET -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, "- "))
            EditorMenuAction.NUMBERED -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, "1. "))
            EditorMenuAction.TASK -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, "- [ ] "))
            EditorMenuAction.QUOTE -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, "> "))
            EditorMenuAction.INSERT_TABLE -> {
                val block = "| Columna | Columna |\n| --- | --- |\n|  |  |"
                applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, block).first, userEvent = "input.insert")
            }
            EditorMenuAction.INSERT_IMAGE -> state.platform.pickOpenFile("Elegir imagen", listOf("png", "jpg", "jpeg", "webp", "gif")) { path ->
                path?.let { p ->
                    runCatching { state.platform.readBytes(p) }.getOrNull()?.let { bytes ->
                        storeAndInsertImage(bytes, p.substringAfterLast('.').lowercase(), globalAt)
                    }
                }
            }
            EditorMenuAction.INSERT_MENTION -> if (seg is Segment.Prose) {
                val pos = activeSelection.end.coerceIn(0, display.length)
                val replaced = display.replaceRange(pos, pos, "@")
                updateProse(replaced to EditorSelection(pos + 1, pos + 1))
            }
            EditorMenuAction.INSERT_READ -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "> [!leer]\n> Texto.").first, userEvent = "input.insert")
            EditorMenuAction.INSERT_CHECK -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "> [!cd] 15 Percepción\n> Qué encuentran si lo logran.").first, userEvent = "input.insert")
            EditorMenuAction.INSERT_SECRET -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "> [!secreto]\n> Lo que solo sabe el DM.").first, userEvent = "input.insert")
            EditorMenuAction.INSERT_ENCOUNTER -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "> [!encuentro] Encuentro\n> 1 × criatura").first, userEvent = "input.insert")
            EditorMenuAction.INSERT_QUESTION -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "> [!pregunta]\n> ¿Qué quieres que pase aquí?").first, userEvent = "input.insert")
            EditorMenuAction.INSERT_HR -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "---").first, userEvent = "input.insert")
            EditorMenuAction.INSERT_CODE -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "```\n\n```").first, userEvent = "input.insert")
            EditorMenuAction.CUT, EditorMenuAction.COPY, EditorMenuAction.COPY_PLAIN, EditorMenuAction.PASTE,
            EditorMenuAction.SELECT_ALL, EditorMenuAction.CUT_TO_ENTRY -> Unit
        }
    }

    fun doUndo() {
        history.undo(doc.markdown)?.let { (prevText, prevSel) ->
            doc = MarkdownCodec.parse(prevText)
            onBody(prevText)
            if (prevSel != null) pendingSelection = cursor.segmentIndex to TextRange(prevSel.start, prevSel.end)
            historyVersion++
        }
    }

    fun doRedo() {
        history.redo(doc.markdown)?.let { (nextText, nextSel) ->
            doc = MarkdownCodec.parse(nextText)
            onBody(nextText)
            if (nextSel != null) pendingSelection = cursor.segmentIndex to TextRange(nextSel.start, nextSel.end)
            historyVersion++
        }
    }

    DisposableEffect(page.id) {
        ns.formatHandler = { a ->
            when (a) {
                ShortcutAction.BOLD -> { applyMenuAction(EditorMenuAction.BOLD); true }
                ShortcutAction.ITALIC -> { applyMenuAction(EditorMenuAction.ITALIC); true }
                ShortcutAction.STRIKETHROUGH -> { applyMenuAction(EditorMenuAction.STRIKE); true }
                ShortcutAction.UNDO -> { doUndo(); true }
                ShortcutAction.REDO -> { doRedo(); true }
                else -> false
            }
        }
        ns.moveBlockHandler = { delta ->
            var nextId = 0
            val bp = app.odin.core.notebook.BlockParts.splitIntoBlocks(doc.markdown) { nextId++ }
            val activeSeg = doc.segments.getOrNull(cursor.segmentIndex)
            val activeOffset = activeSeg?.start ?: 0
            var acc = 0
            val targetPart = bp.firstOrNull { p ->
                val hit = activeOffset in acc until (acc + p.text.length)
                acc += p.text.length
                hit
            } ?: bp.lastOrNull()
            val moved = targetPart?.let { app.odin.core.notebook.BlockParts.movePart(bp, it.id, delta) }
            if (moved != null) {
                applyMarkdown(moved.joinToString("") { it.text }, userEvent = "move.block")
                true
            } else false
        }
        onDispose {
            ns.formatHandler = null
            ns.moveBlockHandler = null
        }
    }

    // Lectura explícita de historyVersion para que canUndo/canRedo recompongan la barra.
    val canUndo = historyVersion >= 0 && history.canUndo
    val canRedo = historyVersion >= 0 && history.canRedo
    val renderSegments = doc.segments.ifEmpty { listOf(Segment.Prose(0, 0, "")) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EditorToolbar(
            onAction = ::applyMenuAction,
            onUndo = ::doUndo,
            onRedo = ::doRedo,
            canUndo = canUndo,
            canRedo = canRedo,
        )
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(1.dp, colors.line, YShape)
                // Solo toques del mouse: `clickable` también toma la tecla Espacio que sube del campo
                // enfocado y mandaba el cursor al final de la página en cada espacio.
                .pointerInput(doc) { detectTapGestures { focusEndOfDocument() } }
                .verticalScroll(scroll)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            renderSegments.forEachIndexed { idx, seg ->
                val isSelected = cursor.segmentIndex == idx && cursor.selectedSegment
                when (seg) {
                    is Segment.Prose -> {
                        val hasPrevSpecial = idx > 0 && renderSegments[idx - 1] !is Segment.Prose
                        val prevIsCallout = idx > 0 && renderSegments[idx - 1] is Segment.Callout
                        val hasNextSpecial = idx < renderSegments.lastIndex && renderSegments[idx + 1] !is Segment.Prose
                        val display = ProseBoundary.strip(seg.raw, hasPrevSpecial, hasNextSpecial)
                        if (display.isEmpty() && hasPrevSpecial && hasNextSpecial && expandedEmptyGap != idx) {
                            Box(
                                Modifier.fillMaxWidth().height(10.dp).clickable {
                                    expandedEmptyGap = idx
                                    cursor = PieceCursor(idx, 0)
                                },
                            )
                        } else {
                            val req = requesters.getOrPut(idx) { FocusRequester() }
                            val lead = ProseBoundary.leadingStripLength(seg.raw, hasPrevSpecial)
                            Box {
                                ProsePiece(
                                    text = display,
                                    focusRequester = req,
                                    pendingSelection = pendingSelection?.takeIf { it.first == idx }?.second,
                                    onPendingSelectionConsumed = { pendingSelection = null },
                                    onTextChange = { edited ->
                                        if (edited.isNotEmpty() && expandedEmptyGap == idx) expandedEmptyGap = null
                                        replaceSegment(idx, ProseBoundary.restorePreserving(seg.raw, edited, hasPrevSpecial, hasNextSpecial, prevIsCallout))
                                    },
                                    onSelectionChange = { s, e ->
                                        cursor = cursor.copy(segmentIndex = idx, offsetInSegment = e, selectedSegment = false)
                                        activeSelection = EditorSelection(s, e)
                                    },
                                    onBoundaryKey = { key, _ ->
                                        val res = when (key) {
                                            Key.DirectionUp -> EditorNavigation.moveUp(doc, cursor)
                                            Key.DirectionDown -> EditorNavigation.moveDown(doc, cursor)
                                            Key.DirectionLeft -> EditorNavigation.moveLeft(doc, cursor)
                                            Key.DirectionRight -> EditorNavigation.moveRight(doc, cursor)
                                            Key.Backspace -> EditorNavigation.backspaceAtStart(doc, cursor)
                                            Key.Delete -> EditorNavigation.deleteAtEnd(doc, cursor)
                                            else -> NavResult.Unhandled
                                        }
                                        when (res) {
                                            NavResult.Unhandled -> false
                                            is NavResult.Move -> {
                                                cursor = res.cursor
                                                requesters[res.cursor.segmentIndex]?.requestFocus()
                                                true
                                            }
                                            is NavResult.DeleteSegment -> {
                                                deleteSegment(res.index)
                                                true
                                            }
                                            is NavResult.MergeProse -> false
                                        }
                                    },
                                    onMentionTrigger = { trig -> mentionState = trig?.let { idx to it } },
                                    onFocused = { focusedIsProse = true },
                                    onPasteImage = { pasteImageAt((seg.start + lead + activeSelection.end).coerceIn(0, doc.markdown.length)) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                val activeTrig = mentionState?.takeIf { it.first == idx }?.second
                                if (activeTrig != null) {
                                    MentionSearchPopup(
                                        campaign = campaign,
                                        query = activeTrig.query,
                                        onPick = { entry ->
                                            val insert = "@[${entry.name}](${entry.id}) "
                                            val s = activeTrig.start.coerceIn(0, display.length)
                                            val e = activeTrig.end.coerceIn(s, display.length)
                                            val replaced = display.replaceRange(s, e, insert)
                                            replaceSegment(idx, ProseBoundary.restorePreserving(seg.raw, replaced, hasPrevSpecial, hasNextSpecial, prevIsCallout))
                                            val afterPos = s + insert.length
                                            pendingSelection = idx to TextRange(afterPos, afterPos)
                                            mentionState = null
                                        },
                                        onDismiss = { mentionState = null },
                                    )
                                }
                            }
                        }
                    }
                    is Segment.Table -> TablePiece(
                        segment = seg,
                        selected = isSelected,
                        onChange = { h, a, r -> replaceSegment(idx, MarkdownCodec.serializeTable(h, a, r)) },
                        onDelete = { deleteSegment(idx) },
                    )
                    is Segment.Callout -> key(seg.blockId ?: "co-$idx") {
                        CalloutPiece(
                            segment = seg,
                            selected = isSelected,
                            onChange = { t, b -> replaceSegment(idx, MarkdownCodec.serializeCallout(seg.kind, seg.tag, t, b, seg.blockId, seg.fold)) },
                            onRoll = onRoll,
                            onDelete = { deleteSegment(idx) },
                        )
                    }
                    is Segment.Image -> ImagePiece(
                        segment = seg,
                        selected = isSelected,
                        onResize = { w -> replaceSegment(idx, MarkdownCodec.serializeImage(seg.alt, seg.path, w)) },
                        onDelete = { deleteSegment(idx) },
                    )
                    is Segment.CodeBlock -> key("code-$idx-${seg.start}") {
                        CodeBlockPiece(
                            segment = seg,
                            selected = isSelected,
                            onChange = { lang, code -> replaceSegment(idx, MarkdownCodec.serializeCodeBlock(seg.fence, lang, code)) },
                            onDelete = { deleteSegment(idx) },
                        )
                    }
                }
            }
            // Zona clickeable debajo del texto para enfocar el último bloque de prosa al final.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .pointerInput(doc) { detectTapGestures { focusEndOfDocument() } },
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            YText(
                "Editor nativo · ${doc.wordCount()} palabras · ${doc.markdown.length} caracteres · Ctrl+V pega imágenes",
                style = Yg.type.small,
                color = colors.muted,
            )
        }
    }
}

@Composable
private fun CodeBlockPiece(
    segment: Segment.CodeBlock,
    selected: Boolean,
    onChange: (lang: String, code: String) -> Unit,
    onDelete: () -> Unit,
) {
    val colors = Yg.c
    val clipboard = LocalClipboardManager.current
    val langState = remember { TextFieldState(segment.lang) }
    val codeState = remember { TextFieldState(segment.code) }
    LaunchedEffect(segment.code) {
        if (codeState.text.toString() != segment.code) codeState.edit { replace(0, length, segment.code) }
    }
    LaunchedEffect(langState.text.toString(), codeState.text.toString()) {
        val l = langState.text.toString()
        val c = codeState.text.toString()
        if (l != segment.lang || c != segment.code) onChange(l, c)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, YShape)
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.line, YShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                if (langState.text.isEmpty()) YText("código", style = Yg.type.small, color = colors.muted)
                BasicTextField(
                    state = langState,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = Yg.type.small.copy(fontFamily = FontFamily.Monospace, color = colors.muted),
                    cursorBrush = SolidColor(colors.accent),
                )
            }
            Box(
                Modifier.focusProperties { canFocus = false }.border(1.dp, colors.line, YShape)
                    .clickable(role = Role.Button) { clipboard.setText(AnnotatedString(codeState.text.toString())) }
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) { YText("Copiar", style = Yg.type.small, color = colors.muted) }
            Box(
                Modifier.focusProperties { canFocus = false }.border(1.dp, colors.line, YShape)
                    .clickable(role = Role.Button, onClick = onDelete)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) { YText("×", style = Yg.type.small, color = colors.danger) }
        }
        BasicTextField(
            state = codeState,
            modifier = Modifier.fillMaxWidth(),
            textStyle = Yg.type.body.copy(fontFamily = FontFamily.Monospace, color = colors.text),
            cursorBrush = SolidColor(colors.accent),
        )
    }
}
