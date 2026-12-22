@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package app.odin.ui.editor

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import app.odin.ui.notebook.dashedBorder
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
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
 * Editor nativo en Compose compartido por Libre y Bloques.
 * - `showBlockHandles = true` (modo Bloques): muestra manita para arrastrar y botones
 *   Subir / Bajar / Borrar (sin robar foco) en cada bloque individual.
 * - Menú `/` conectado en prosa con `SlashMenuPopup`.
 * - `moveBlockHandler` usa el offset global real del cursor dentro del tramo de prosa.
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
    var tableFocusTrigger by remember(page.id) { mutableStateOf<Pair<Int, Int>?>(null) }
    var tableFocusNonce by remember(page.id) { mutableIntStateOf(0) }
    var tableFocusFromTop by remember(page.id) { mutableStateOf(true) }
    var focusedIsProse by remember(page.id) { mutableStateOf(true) }
    /** Menú de clic derecho abierto: índice del bloque y posición dentro de él. */
    var contextMenu by remember(page.id) { mutableStateOf<Pair<Int, androidx.compose.ui.unit.IntOffset>?>(null) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var mentionState by remember(page.id) { mutableStateOf<Pair<Int, MentionTrigger>?>(null) }
    var slashState by remember(page.id) { mutableStateOf<Pair<Int, SlashTrigger>?>(null) }
    var slashHighlight by remember(page.id) { mutableIntStateOf(0) }
    var expandedEmptyGap by remember(page.id) { mutableStateOf<Int?>(null) }
    var dragIdx by remember(page.id) { mutableStateOf<Int?>(null) }
    var pendingEmptyAt by remember(page.id) { mutableStateOf<Int?>(null) }
    var dragDy by remember(page.id) { mutableFloatStateOf(0f) }
    val rowHeights = remember(page.id) { mutableStateMapOf<Int, Int>() }
    val scroll = rememberScrollState()
    val requesters = remember(page.id) { mutableMapOf<Int, FocusRequester>() }
    val blocks = remember(page.id) { BlockSelection() }
    LaunchedEffect(doc) { blocks.range = null } // los índices de la selección dejan de valer

    val renderSegments = remember(doc, showBlockHandles, pendingEmptyAt) {
        val base = if (showBlockHandles) splitSegmentsForBlocks(doc, pendingEmptyAt) else doc.segments
        base.ifEmpty { listOf(Segment.Prose(0, 0, "")) }
    }
    // En Bloques los párrafos no llevan separadores dentro: nunca se quitan ni se agregan `\n\n` al editarlos.
    fun prevSpecial(i: Int) = !showBlockHandles && i > 0 && renderSegments[i - 1] !is Segment.Prose
    fun nextSpecial(i: Int) = !showBlockHandles && i < renderSegments.lastIndex && renderSegments[i + 1] !is Segment.Prose
    fun prevCallout(i: Int) = !showBlockHandles && i > 0 && renderSegments[i - 1] is Segment.Callout
    val navDoc = if (showBlockHandles) doc.copy(segments = renderSegments) else doc

    LaunchedEffect(pendingFocusIndex, renderSegments.size) {
        val target = pendingFocusIndex ?: return@LaunchedEffect
        requesters[target]?.requestFocus()
        pendingFocusIndex = null
    }

    fun applyMarkdown(next: String, recordHistory: Boolean = true, userEvent: String = "input.type") {
        if (next == doc.markdown) return
        pendingEmptyAt = null
        val prev = doc.markdown
        val nextDoc = MarkdownCodec.parse(next)
        if (recordHistory) {
            history.record(prev, next, activeSelection, activeSelection, userEvent, timestampMs = nowMillis())
            historyVersion++
            doc = nextDoc
        } else {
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

    /** Enfoca el bloque [i] al principio ([atStart]) o al final. Imágenes y reglas no tienen campo: se saltan. */
    fun focusBlock(i: Int, atStart: Boolean) {
        val seg = renderSegments.getOrNull(i) ?: return
        cursor = PieceCursor(i, 0)
        when (seg) {
            is Segment.Prose -> {
                val p = if (atStart) 0 else ProseBoundary.strip(seg.raw, prevSpecial(i), nextSpecial(i)).length
                activeSelection = EditorSelection(p, p)
                pendingSelection = i to TextRange(p, p)
                focusedIsProse = true
                requesters[i]?.requestFocus()
            }
            is Segment.Table -> {
                tableFocusFromTop = atStart
                tableFocusNonce++
                tableFocusTrigger = i to tableFocusNonce
            }
            is Segment.Callout, is Segment.CodeBlock -> { focusedIsProse = false; requesters[i]?.requestFocus() }
            else -> focusBlock(i + if (atStart) 1 else -1, atStart)
        }
    }

    fun focusEndOfDocument() {
        if (renderSegments.isEmpty()) {
            cursor = PieceCursor(0, 0)
            activeSelection = EditorSelection(0, 0)
            pendingSelection = 0 to TextRange(0, 0)
            focusedIsProse = true
            requesters[0]?.requestFocus()
        } else if (renderSegments.last() is Segment.Prose) {
            val lastIdx = renderSegments.lastIndex
            val lastSeg = renderSegments[lastIdx]
            val hasPrev = prevSpecial(lastIdx)
            val endPos = ProseBoundary.strip(lastSeg.raw, hasPrev, false).length
            cursor = PieceCursor(lastIdx, endPos)
            activeSelection = EditorSelection(endPos, endPos)
            pendingSelection = lastIdx to TextRange(endPos, endPos)
            focusedIsProse = true
            requesters[lastIdx]?.requestFocus()
        } else if (showBlockHandles) {
            // En Bloques los párrafos en blanco no se dibujan: abajo de una tabla va el párrafo pendiente de Enter Enter.
            pendingEmptyAt = renderSegments.last().endExclusive
            pendingFocusIndex = renderSegments.size
        } else {
            applyMarkdown(doc.markdown + "\n\n", recordHistory = false, userEvent = "external")
            pendingFocusIndex = renderSegments.lastIndex + 1
        }
    }

    /** Flecha que sale de una tabla, caja o código: al bloque de abajo (o al final de la página) o al de arriba. */
    fun exitFrom(i: Int, down: Boolean) {
        val j = i + if (down) 1 else -1
        if (down && j > renderSegments.lastIndex) focusEndOfDocument() else if (j >= 0) focusBlock(j, atStart = down)
    }

    LaunchedEffect(body, rev) {
        if (body != doc.markdown) {
            applyMarkdown(body, recordHistory = false, userEvent = "external")
        }
    }

    fun replaceSegment(index: Int, replacement: String) {
        val seg = renderSegments.getOrNull(index)
        if (seg == null) {
            applyMarkdown(replacement)
            return
        }
        val next = doc.markdown.replaceRange(seg.start, seg.endExclusive, replacement)
        applyMarkdown(next)
    }

    // Bug 18: bloques enteros seleccionados (ver [BlockSelection]).
    fun copyBlocks(r: IntRange): Boolean {
        val md = doc.markdown.substring(renderSegments[r.first].start, renderSegments[r.last].endExclusive)
        return runCatching { clipboard.setText(androidx.compose.ui.text.AnnotatedString(md)) }
            .onFailure { state.notify("No se pudo usar el portapapeles: ${it.message ?: it::class.simpleName}") }.isSuccess
    }

    fun deleteBlocks(r: IntRange) {
        val start = renderSegments[r.first].start
        var end = renderSegments[r.last].endExclusive
        while (end < doc.markdown.length && doc.markdown[end] == '\n') end++
        blocks.range = null
        applyMarkdown(doc.markdown.removeRange(start, end), userEvent = "delete.block")
        cursor = PieceCursor((r.first - 1).coerceAtLeast(0), 0)
        pendingFocusIndex = cursor.segmentIndex
    }

    fun deleteSegment(index: Int) {
        val seg = renderSegments.getOrNull(index) ?: return
        var delStart = seg.start
        var delEnd = seg.endExclusive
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
        val idx = cursor.segmentIndex.coerceIn(0, renderSegments.lastIndex)
        val seg = renderSegments[idx]
        val hasPrevSpecial = prevSpecial(idx)
        val prevIsCallout = prevCallout(idx)
        val hasNextSpecial = nextSpecial(idx)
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
            EditorMenuAction.INSERT_TABLE -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "| Columna | Columna |\n| --- | --- |\n|  |  |").first, userEvent = "input.insert")
            EditorMenuAction.INSERT_IMAGE -> state.platform.pickOpenFile("Elegir imagen", listOf("png", "jpg", "jpeg", "webp", "gif")) { path ->
                path?.let { p ->
                    runCatching { state.platform.readBytes(p) }.getOrNull()?.let { bytes ->
                        storeAndInsertImage(bytes, p.substringAfterLast('.').lowercase(), globalAt)
                    }
                }
            }
            EditorMenuAction.INSERT_MENTION -> if (seg is Segment.Prose) {
                val pos = activeSelection.end.coerceIn(0, display.length)
                updateProse(display.replaceRange(pos, pos, "@") to EditorSelection(pos + 1, pos + 1))
            }
            EditorMenuAction.INSERT_READ -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "> [!leer]\n> Texto.").first, userEvent = "input.insert")
            EditorMenuAction.INSERT_CHECK -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "> [!cd] 15 Percepción\n> Qué encuentran si lo logran.").first, userEvent = "input.insert")
            EditorMenuAction.INSERT_SECRET -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "> [!secreto]\n> Lo que solo sabe el DM.").first, userEvent = "input.insert")
            EditorMenuAction.INSERT_ENCOUNTER -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "> [!encuentro] Encuentro\n> 1 × criatura").first, userEvent = "input.insert")
            EditorMenuAction.INSERT_QUESTION -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "> [!pregunta]\n> ¿Qué quieres que pase aquí?").first, userEvent = "input.insert")
            EditorMenuAction.INSERT_HR -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "---").first, userEvent = "input.insert")
            EditorMenuAction.INSERT_CODE -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "```\n\n```").first, userEvent = "input.insert")
            EditorMenuAction.CUT, EditorMenuAction.COPY, EditorMenuAction.COPY_PLAIN -> if (seg is Segment.Prose) {
                val a = activeSelection.start.coerceIn(0, display.length); val b = activeSelection.end.coerceIn(a, display.length)
                val picked = display.substring(a, b)
                if (picked.isNotEmpty()) {
                    val text = if (action == EditorMenuAction.COPY_PLAIN) plainText(picked) else picked
                    // Si el portapapeles falla, no se corta: así nunca se pierde el texto.
                    val copied = runCatching { clipboard.setText(androidx.compose.ui.text.AnnotatedString(text)) }
                        .onFailure { state.notify("No se pudo usar el portapapeles: ${it.message ?: it::class.simpleName}") }.isSuccess
                    if (copied && action == EditorMenuAction.CUT) updateProse(display.removeRange(a, b) to EditorSelection(a, a))
                }
            }
            EditorMenuAction.PASTE -> if (seg is Segment.Prose) {
                val text = runCatching { clipboard.getText()?.text }.getOrNull().orEmpty()
                val a = activeSelection.start.coerceIn(0, display.length); val b = activeSelection.end.coerceIn(a, display.length)
                if (text.isNotEmpty()) updateProse(display.replaceRange(a, b, text) to EditorSelection(a + text.length, a + text.length))
            }
            EditorMenuAction.SELECT_ALL -> if (seg !is Segment.Prose || (display.isNotEmpty() && activeSelection.start == 0 && activeSelection.end == display.length)) {
                blocks.selectAll(renderSegments.lastIndex) // segunda vez (o fuera de un párrafo): toda la página
            } else {
                pendingSelection = idx to TextRange(0, display.length)
                activeSelection = EditorSelection(0, display.length)
                ns.selection = app.odin.ui.notebook.TextSel(seg.start + lead, seg.start + lead + display.length, display)
            }
            EditorMenuAction.CUT_TO_ENTRY -> if (ns.selection != null) ns.cutRequested = true
        }
    }

    fun applySlashOption(idx: Int, trig: SlashTrigger, opt: SlashOption) {
        val seg = renderSegments.getOrNull(idx) as? Segment.Prose ?: return
        val hasPrevSpecial = prevSpecial(idx)
        val lead = ProseBoundary.leadingStripLength(seg.raw, hasPrevSpecial)
        val globalS = (seg.start + lead + trig.lineStart).coerceIn(0, doc.markdown.length)
        val globalE = (seg.start + lead + trig.lineEnd).coerceIn(globalS, doc.markdown.length)
        val res = applySlashTemplate(doc.markdown, globalS, globalE, opt.template)
        applyMarkdown(res.markdown, userEvent = "input.insert")
        slashState = null
        slashHighlight = 0
        if (res.insertedBlockOffset != null) {
            val nextDoc = MarkdownCodec.parse(res.markdown)
            val nextSegs = if (showBlockHandles) splitSegmentsForBlocks(nextDoc) else nextDoc.segments
            val newIdx = nextSegs.indexOfFirst {
                res.insertedBlockOffset in it.start until it.endExclusive.coerceAtLeast(it.start + 1)
            }
            if (newIdx >= 0) {
                cursor = PieceCursor(newIdx, 0)
                focusedIsProse = false
                if (nextSegs[newIdx] is Segment.Table) {
                    tableFocusNonce++
                    tableFocusTrigger = newIdx to tableFocusNonce
                } else {
                    pendingFocusIndex = newIdx
                }
            }
        } else {
            val afterPos = trig.lineStart + opt.template.length
            pendingSelection = idx to TextRange(afterPos, afterPos)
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
            val globalOffset = resolveGlobalCursorOffset(doc, renderSegments, cursor, activeSelection)
            val next = moveBlockAtOffset(doc.markdown, globalOffset, delta)
            if (next != null) {
                applyMarkdown(next, userEvent = "move.block")
                true
            } else false
        }
        onDispose {
            ns.formatHandler = null
            ns.moveBlockHandler = null
        }
    }

    val canUndo = historyVersion >= 0 && history.canUndo
    val canRedo = historyVersion >= 0 && history.canRedo

    // Bug 19: al enfocar un párrafo más alto que la ventana, Compose subía la vista hasta su inicio.
    CompositionLocalProvider(LocalBringIntoViewSpec provides OnlyFitting) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EditorToolbar(
            onAction = ::applyMenuAction,
            onUndo = ::doUndo,
            onRedo = ::doRedo,
            canUndo = canUndo,
            canRedo = canRedo,
        )
        val lastIndex by rememberUpdatedState(renderSegments.lastIndex)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(1.dp, colors.line, YShape)
                .onPreviewKeyEvent { blocks.onKey(it, lastIndex, ::copyBlocks, ::deleteBlocks) }
                .focusRequester(blocks.focus)
                .focusable()
                .pointerInput(doc) { detectTapGestures { focusEndOfDocument() } }
                .verticalScroll(scroll)
                .padding(16.dp)
                .blockDrag(blocks, { lastIndex }, { dragIdx != null }),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            renderSegments.forEachIndexed { idx, seg ->
                val isSelected = cursor.segmentIndex == idx && cursor.selectedSegment
                val pieceContent: @Composable () -> Unit = {
                    when (seg) {
                        is Segment.Prose -> {
                            val hasPrevSpecial = prevSpecial(idx)
                            val prevIsCallout = prevCallout(idx)
                            val hasNextSpecial = nextSpecial(idx)
                            val isPendingEmpty = showBlockHandles && seg.raw.isEmpty() && seg.start == pendingEmptyAt
                            val display = ProseBoundary.strip(seg.raw, hasPrevSpecial, hasNextSpecial)
                            if (display.isEmpty() && hasPrevSpecial && hasNextSpecial && !showBlockHandles && expandedEmptyGap != idx) {
                                Box(
                                    Modifier.fillMaxWidth().height(10.dp).clickable {
                                        expandedEmptyGap = idx
                                        cursor = PieceCursor(idx, 0)
                                    },
                                )
                            } else {
                                val req = requesters.getOrPut(idx) { FocusRequester() }
                                val lead = ProseBoundary.leadingStripLength(seg.raw, hasPrevSpecial)
                                val activeSlash = slashState?.takeIf { it.first == idx }?.second
                                val slashOptions = if (activeSlash != null) filterSlashOptions(activeSlash.query) else emptyList()
                                Box {
                                    ProsePiece(
                                        text = display,
                                        hint = "Escribe. / para insertar un bloque, @ para mencionar una ficha.",
                                        hintAlways = renderSegments.size == 1,
                                        focusRequester = req,
                                        pendingSelection = pendingSelection?.takeIf { it.first == idx }?.second,
                                        onPendingSelectionConsumed = { pendingSelection = null },
                                        onTextChange = { edited ->
                                            if (edited.isNotEmpty() && expandedEmptyGap == idx) expandedEmptyGap = null
                                            if (isPendingEmpty) {
                                                if (edited.isNotEmpty()) applyMarkdown(insertNewParagraph(doc.markdown, seg.start, edited))
                                            } else {
                                                replaceSegment(idx, ProseBoundary.restorePreserving(seg.raw, edited, hasPrevSpecial, hasNextSpecial, prevIsCallout))
                                            }
                                        },
                                        splitOnDoubleNewline = showBlockHandles,
                                        onDoubleNewlineSplit = { before, after ->
                                            // Enter Enter en Bloques: lo de después del cursor pasa a un bloque nuevo.
                                            // Si no hay nada, el bloque nuevo queda vacío y pendiente hasta que se escribe.
                                            if (isPendingEmpty) return@ProsePiece
                                            val end = seg.start + before.length
                                            // El primer Enter al final del párrafo quedó como un `\n` suelto entre bloques: se quita.
                                            val run = doc.markdown.drop(seg.endExclusive).takeWhile { it == '\n' }.length
                                            val upTo = seg.endExclusive + if (run % 2 == 1 && seg.endExclusive + run < doc.markdown.length) 1 else 0
                                            applyMarkdown(doc.markdown.replaceRange(seg.start, upTo, if (after.isEmpty()) before else "$before\n\n$after"))
                                            if (after.isEmpty()) pendingEmptyAt = end
                                            cursor = PieceCursor(idx + 1, 0)
                                            activeSelection = EditorSelection(0, 0)
                                            pendingSelection = idx + 1 to TextRange(0, 0)
                                            pendingFocusIndex = idx + 1
                                        },
                                        onSelectionChange = { s, e ->
                                            cursor = cursor.copy(segmentIndex = idx, offsetInSegment = e, selectedSegment = false)
                                            activeSelection = EditorSelection(s, e)
                                            // La selección en la página, para «Pasar a ficha nueva» (igual que el editor web).
                                            val a = minOf(s, e).coerceIn(0, display.length); val b = maxOf(s, e).coerceIn(a, display.length)
                                            ns.selection = if (a == b || isPendingEmpty) null
                                                else app.odin.ui.notebook.TextSel(seg.start + lead + a, seg.start + lead + b, display.substring(a, b))
                                        },
                                        onBoundaryKey = { key, _ ->
                                            if (isPendingEmpty && key == Key.Backspace) {
                                                pendingEmptyAt = null
                                                val prevIdx = (idx - 1).coerceAtLeast(0)
                                                val prevLen = renderSegments[prevIdx].raw.length
                                                cursor = PieceCursor(prevIdx, prevLen)
                                                pendingSelection = prevIdx to TextRange(prevLen, prevLen)
                                                pendingFocusIndex = prevIdx
                                                return@ProsePiece true
                                            }
                                            val res = when (key) {
                                                Key.DirectionUp -> EditorNavigation.moveUp(navDoc, cursor)
                                                Key.DirectionDown -> EditorNavigation.moveDown(navDoc, cursor)
                                                Key.DirectionLeft -> EditorNavigation.moveLeft(navDoc, cursor)
                                                Key.DirectionRight -> EditorNavigation.moveRight(navDoc, cursor)
                                                Key.Backspace -> EditorNavigation.backspaceAtStart(navDoc, cursor)
                                                Key.Delete -> EditorNavigation.deleteAtEnd(navDoc, cursor)
                                                else -> NavResult.Unhandled
                                            }
                                            when (res) {
                                                NavResult.Unhandled -> false
                                                is NavResult.Move -> {
                                                    val target = res.cursor.segmentIndex
                                                    if (renderSegments.getOrNull(target) is Segment.Prose) {
                                                        cursor = res.cursor
                                                        requesters[target]?.requestFocus()
                                                    } else {
                                                        // Tabla, caja o código: entra por arriba si bajas y por abajo si subes.
                                                        focusBlock(target, atStart = key == Key.DirectionDown || key == Key.DirectionRight)
                                                    }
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
                                        onSlashTrigger = { trig ->
                                            val prev = slashState?.takeIf { it.first == idx }?.second
                                            if (trig != prev) slashHighlight = 0
                                            slashState = trig?.let { idx to it }
                                        },
                                        onSlashKey = { key ->
                                            val trig = activeSlash ?: return@ProsePiece false
                                            if (slashOptions.isEmpty()) return@ProsePiece false
                                            when (key) {
                                                Key.DirectionDown -> {
                                                    slashHighlight = (slashHighlight + 1) % slashOptions.size
                                                    true
                                                }
                                                Key.DirectionUp -> {
                                                    slashHighlight = (slashHighlight - 1 + slashOptions.size) % slashOptions.size
                                                    true
                                                }
                                                Key.Enter, Key.NumPadEnter, Key.Tab -> {
                                                    applySlashOption(idx, trig, slashOptions[slashHighlight.coerceIn(0, slashOptions.lastIndex)])
                                                    true
                                                }
                                                Key.Escape -> {
                                                    slashState = null
                                                    slashHighlight = 0
                                                    true
                                                }
                                                else -> false
                                            }
                                        },
                                        onFocused = { focusedIsProse = true },
                                        onPasteImage = { pasteImageAt((seg.start + lead + activeSelection.end).coerceIn(0, doc.markdown.length)) },
                                        onContextMenu = { at -> cursor = cursor.copy(segmentIndex = idx); contextMenu = idx to at },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    contextMenu?.takeIf { it.first == idx }?.let { (_, at) ->
                                        ObsidianContextMenu(at, onAction = { a -> contextMenu = null; applyMenuAction(a) }, onDismiss = { contextMenu = null })
                                    }
                                    if (activeSlash != null && slashOptions.isNotEmpty()) {
                                        SlashMenuPopup(
                                            options = slashOptions,
                                            highlightedIndex = slashHighlight.coerceIn(0, slashOptions.lastIndex),
                                            onPick = { opt -> applySlashOption(idx, activeSlash, opt) },
                                            onDismiss = { slashState = null; slashHighlight = 0 },
                                        )
                                    }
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
                            focusTrigger = tableFocusTrigger?.takeIf { it.first == idx }?.second,
                            focusFromTop = tableFocusFromTop,
                            onFocusTriggerConsumed = { tableFocusTrigger = null },
                            onChange = { h, a, r -> replaceSegment(idx, MarkdownCodec.serializeTable(h, a, r)) },
                            onDelete = { deleteSegment(idx) },
                            onFocused = { focusedIsProse = false; cursor = PieceCursor(idx, 0) },
                            onExitUp = { exitFrom(idx, down = false) },
                            onExitDown = { exitFrom(idx, down = true) },
                        )
                        is Segment.Callout -> key(seg.blockId ?: "co-$idx") {
                            CalloutPiece(
                                segment = seg,
                                selected = isSelected,
                                bodyFocusRequester = requesters.getOrPut(idx) { FocusRequester() },
                                onChange = { t, b -> replaceSegment(idx, MarkdownCodec.serializeCallout(seg.kind, seg.tag, t, b, seg.blockId, seg.fold)) },
                                onRoll = onRoll,
                                onDelete = { deleteSegment(idx) },
                                onExitUp = { exitFrom(idx, down = false) },
                                onExitDown = { exitFrom(idx, down = true) },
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
                                codeFocusRequester = requesters.getOrPut(idx) { FocusRequester() },
                                onChange = { lang, code -> replaceSegment(idx, MarkdownCodec.serializeCodeBlock(seg.fence, lang, code)) },
                                onDelete = { deleteSegment(idx) },
                                onExitUp = { exitFrom(idx, down = false) },
                                onExitDown = { exitFrom(idx, down = true) },
                            )
                        }
                    }
                }
                Box(blocks.piece(idx, colors.accent)) {
                if (showBlockHandles) {
                    BlockHandleRow(
                        blockKey = "${seg::class.simpleName}-$idx-${seg.start}",
                        active = cursor.segmentIndex == idx,
                        dragOffsetY = if (dragIdx == idx) dragDy else 0f,
                        onHeight = { rowHeights[idx] = it },
                        onDragStart = { dragIdx = idx; dragDy = 0f },
                        onDragBy = { dy ->
                            val curDrag = dragIdx ?: return@BlockHandleRow
                            dragDy += dy
                            val neighborIdx = if (dragDy > 0) curDrag + 1 else curDrag - 1
                            val neighborH = (rowHeights[neighborIdx] ?: 0).toFloat()
                            if (neighborIdx in renderSegments.indices && neighborH > 0f && kotlin.math.abs(dragDy) > neighborH / 2f) {
                                val delta = if (dragDy > 0) 1 else -1
                                moveBlockAtOffset(doc.markdown, renderSegments[curDrag].start, delta)?.let {
                                    applyMarkdown(it, userEvent = "move.block")
                                    dragIdx = neighborIdx
                                    dragDy -= delta * neighborH
                                }
                            }
                        },
                        onDragEnd = { dragIdx = null; dragDy = 0f },
                        onMoveUp = {
                            moveBlockAtOffset(doc.markdown, seg.start, -1)?.let { applyMarkdown(it, userEvent = "move.block") }
                        },
                        onMoveDown = {
                            moveBlockAtOffset(doc.markdown, seg.start, 1)?.let { applyMarkdown(it, userEvent = "move.block") }
                        },
                        onDelete = {
                            deleteBlockAtOffset(doc.markdown, seg.start)?.let { applyMarkdown(it, userEvent = "delete.block") }
                                ?: deleteSegment(idx)
                        },
                        content = pieceContent,
                    )
                } else {
                    pieceContent()
                }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .pointerInput(doc) { detectTapGestures { focusEndOfDocument() } },
            ) {
                // Si la página cierra con una tabla, código o caja, se marca dónde seguir escribiendo.
                if (renderSegments.last() !is Segment.Prose) {
                    Box(Modifier.fillMaxWidth().height(56.dp).dashedBorder(colors.muted), contentAlignment = Alignment.Center) {
                        YText("Escribe aquí", style = Yg.type.small, color = colors.muted)
                    }
                }
            }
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
}

/**
 * Solo acerca cosas chicas: el cursor, una celda, un bloque corto. Al enfocarse, un campo pide que se vea **entero**; con
 * un párrafo largo eso subía la página hasta su inicio al hacer clic en él (bug 19). El cursor pide aparte su propio
 * rectángulo, así que lo que se escribe sigue a la vista.
 */
private object OnlyFitting : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        if (size > containerSize / 3) 0f else super.calculateScrollDistance(offset, size, containerSize)
}

/** Texto sin las marcas de Markdown en línea (negritas, cursivas, tachado, código y menciones). */
internal fun plainText(md: String): String = md
    .replace(Regex("@\\[([^\\]]*)]\\([^)]*\\)"), "$1")
    .replace(Regex("\\*\\*|~~|`|(?<![\\w*])\\*(?!\\s)|(?<!\\s)\\*(?![\\w*])"), "")
