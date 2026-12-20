package app.odin.ui.editor

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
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
import app.odin.core.editor.ProseEditing
import app.odin.core.editor.Segment
import app.odin.core.notebook.Page
import app.odin.ui.ShortcutAction
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import app.odin.ui.notebook.NotebookState

/**
 * Editor Libre nativo en Compose: reemplazo sin Chromium de `WebFreeEditor`.
 * - El Markdown es la única fuente de verdad.
 * - Las piezas se editan en su lugar (Prosa, Tabla, Callout, Imagen, Código).
 * - Los cambios externos (como ids `^b-`) se aplican con `ChangeSet.diff` sin perder el cursor ni el scroll.
 */
@Composable
internal fun NativeFreeEditor(
    campaign: Campaign,
    ns: NotebookState,
    page: Page,
    body: String,
    rev: Int,
    onBody: (String) -> Unit,
    onRoll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Yg.c
    val history = remember(page.id) { EditorHistory() }
    var doc by remember(page.id) { mutableStateOf(MarkdownCodec.parse(body)) }
    var cursor by remember(page.id) { mutableStateOf(PieceCursor(0, 0)) }
    var activeSelection by remember(page.id) { mutableStateOf(EditorSelection(0, 0)) }
    var mentionQuery by remember(page.id) { mutableStateOf<String?>(null) }
    val scroll = rememberScrollState()
    val requesters = remember(page.id) { mutableMapOf<Int, FocusRequester>() }

    fun applyMarkdown(next: String, recordHistory: Boolean = true, userEvent: String = "input.type") {
        if (next == doc.markdown) return
        val prev = doc.markdown
        if (recordHistory) {
            history.record(prev, next, activeSelection, activeSelection, userEvent, timestampMs = app.odin.core.nowMillis())
        } else {
            val diff = ChangeSet.diff(prev, next)
            activeSelection = activeSelection.map(diff)
        }
        doc = MarkdownCodec.parse(next)
        onBody(next)
    }

    // Sincronización externa (ej. Blocks.ensureIds al guardar): diff silencioso sin recargar.
    LaunchedEffect(body, rev) {
        if (body != doc.markdown) {
            applyMarkdown(body, recordHistory = false, userEvent = "external")
        }
    }

    fun replaceSegment(index: Int, replacement: String) {
        val seg = doc.segments.getOrNull(index) ?: return
        val next = doc.markdown.replaceRange(seg.start, seg.endExclusive, replacement)
        applyMarkdown(next)
    }

    fun applyMenuAction(action: EditorMenuAction) {
        val idx = cursor.segmentIndex.coerceIn(0, (doc.segments.size - 1).coerceAtLeast(0))
        val seg = doc.segments.getOrNull(idx)
        when (action) {
            EditorMenuAction.BOLD -> if (seg is Segment.Prose) {
                val (n, _) = ProseEditing.toggleWrap(seg.raw, activeSelection.start, activeSelection.end, "**")
                replaceSegment(idx, n)
            }
            EditorMenuAction.ITALIC -> if (seg is Segment.Prose) {
                val (n, _) = ProseEditing.toggleWrap(seg.raw, activeSelection.start, activeSelection.end, "*")
                replaceSegment(idx, n)
            }
            EditorMenuAction.STRIKE -> if (seg is Segment.Prose) {
                val (n, _) = ProseEditing.toggleWrap(seg.raw, activeSelection.start, activeSelection.end, "~~")
                replaceSegment(idx, n)
            }
            EditorMenuAction.H1 -> if (seg is Segment.Prose) replaceSegment(idx, ProseEditing.toggleLinePrefix(seg.raw, activeSelection.start, activeSelection.end, "# ").first)
            EditorMenuAction.H2 -> if (seg is Segment.Prose) replaceSegment(idx, ProseEditing.toggleLinePrefix(seg.raw, activeSelection.start, activeSelection.end, "## ").first)
            EditorMenuAction.H3 -> if (seg is Segment.Prose) replaceSegment(idx, ProseEditing.toggleLinePrefix(seg.raw, activeSelection.start, activeSelection.end, "### ").first)
            EditorMenuAction.BULLET -> if (seg is Segment.Prose) replaceSegment(idx, ProseEditing.toggleLinePrefix(seg.raw, activeSelection.start, activeSelection.end, "- ").first)
            EditorMenuAction.NUMBERED -> if (seg is Segment.Prose) replaceSegment(idx, ProseEditing.toggleLinePrefix(seg.raw, activeSelection.start, activeSelection.end, "1. ").first)
            EditorMenuAction.TASK -> if (seg is Segment.Prose) replaceSegment(idx, ProseEditing.toggleLinePrefix(seg.raw, activeSelection.start, activeSelection.end, "- [ ] ").first)
            EditorMenuAction.QUOTE -> if (seg is Segment.Prose) replaceSegment(idx, ProseEditing.toggleLinePrefix(seg.raw, activeSelection.start, activeSelection.end, "> ").first)
            EditorMenuAction.INSERT_TABLE -> {
                val at = (seg?.start ?: doc.markdown.length) + activeSelection.end
                val block = "| Columna | Columna |\n| --- | --- |\n|  |  |"
                applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, at, block).first, userEvent = "input.insert")
            }
            EditorMenuAction.INSERT_READ -> {
                val at = (seg?.start ?: doc.markdown.length) + activeSelection.end
                applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, at, "> [!leer] Leer en voz alta\n> Texto.").first, userEvent = "input.insert")
            }
            EditorMenuAction.INSERT_CHECK -> {
                val at = (seg?.start ?: doc.markdown.length) + activeSelection.end
                applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, at, "> [!cd] 15 Percepción\n> Qué encuentran si lo logran.").first, userEvent = "input.insert")
            }
            EditorMenuAction.INSERT_SECRET -> {
                val at = (seg?.start ?: doc.markdown.length) + activeSelection.end
                applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, at, "> [!secreto]\n> Lo que solo sabe el DM.").first, userEvent = "input.insert")
            }
            EditorMenuAction.INSERT_CODE -> {
                val at = (seg?.start ?: doc.markdown.length) + activeSelection.end
                applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, at, "```\n\n```").first, userEvent = "input.insert")
            }
        }
    }

    DisposableEffect(page.id) {
        ns.formatHandler = { a ->
            when (a) {
                ShortcutAction.BOLD -> { applyMenuAction(EditorMenuAction.BOLD); true }
                ShortcutAction.ITALIC -> { applyMenuAction(EditorMenuAction.ITALIC); true }
                ShortcutAction.STRIKETHROUGH -> { applyMenuAction(EditorMenuAction.STRIKE); true }
                ShortcutAction.UNDO -> { history.undo(doc.markdown)?.let { applyMarkdown(it.first, recordHistory = false) }; true }
                ShortcutAction.REDO -> { history.redo(doc.markdown)?.let { applyMarkdown(it.first, recordHistory = false) }; true }
                else -> false
            }
        }
        onDispose { ns.formatHandler = null }
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EditorToolbar(
            onAction = ::applyMenuAction,
            onUndo = { history.undo(doc.markdown)?.let { applyMarkdown(it.first, recordHistory = false) } },
            onRedo = { history.redo(doc.markdown)?.let { applyMarkdown(it.first, recordHistory = false) } },
            canUndo = history.canUndo,
            canRedo = history.canRedo,
        )
        mentionQuery?.let { q ->
            MentionSuggestions(campaign, q, onPick = { entry ->
                val idx = cursor.segmentIndex
                val seg = doc.segments.getOrNull(idx)
                if (seg is Segment.Prose) {
                    val replaced = seg.raw.replace(Regex("@([^\\s@\\[\\]()]*)$"), "@[${entry.name}](${entry.id})")
                    replaceSegment(idx, replaced)
                }
                mentionQuery = null
            })
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().border(1.dp, colors.line, YShape).verticalScroll(scroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (doc.segments.isEmpty()) {
                val req = requesters.getOrPut(0) { FocusRequester() }
                ProsePiece(
                    text = "",
                    focusRequester = req,
                    onTextChange = { applyMarkdown(it) },
                    onSelectionChange = { s, e -> activeSelection = EditorSelection(s, e) },
                    onBoundaryKey = { _, _ -> false },
                    onMentionQuery = { mentionQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                doc.segments.forEachIndexed { idx, seg ->
                    val isSelected = cursor.segmentIndex == idx && cursor.selectedSegment
                    when (seg) {
                        is Segment.Prose -> {
                            val req = requesters.getOrPut(idx) { FocusRequester() }
                            ProsePiece(
                                text = seg.raw,
                                focusRequester = req,
                                onTextChange = { replaceSegment(idx, it) },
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
                                            val target = doc.segments[res.index]
                                            applyMarkdown(doc.markdown.removeRange(target.start, target.endExclusive))
                                            cursor = res.nextCursor
                                            true
                                        }
                                        is NavResult.MergeProse -> false
                                    }
                                },
                                onMentionQuery = { mentionQuery = it },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        is Segment.Table -> TablePiece(
                            segment = seg,
                            selected = isSelected,
                            onChange = { h, a, r -> replaceSegment(idx, MarkdownCodec.serializeTable(h, a, r)) },
                        )
                        is Segment.Callout -> CalloutPiece(
                            segment = seg,
                            selected = isSelected,
                            onChange = { t, b -> replaceSegment(idx, MarkdownCodec.serializeCallout(seg.kind, seg.tag, t, b, seg.blockId)) },
                            onRoll = onRoll,
                        )
                        is Segment.Image -> ImagePiece(
                            segment = seg,
                            selected = isSelected,
                            onResize = { w -> replaceSegment(idx, MarkdownCodec.serializeImage(seg.alt, seg.path, w)) },
                        )
                        is Segment.CodeBlock -> CodeBlockPiece(
                            segment = seg,
                            selected = isSelected,
                            onChange = { code -> replaceSegment(idx, MarkdownCodec.serializeCodeBlock(seg.fence, seg.lang, code)) },
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            YText(
                "Editor nativo · ${doc.wordCount()} palabras · ${doc.markdown.length} caracteres",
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
    onChange: (String) -> Unit,
) {
    val colors = Yg.c
    val state = remember { TextFieldState(segment.code) }
    LaunchedEffect(segment.code) {
        if (state.text.toString() != segment.code) state.edit { replace(0, length, segment.code) }
    }
    LaunchedEffect(state.text.toString()) {
        val cur = state.text.toString()
        if (cur != segment.code) onChange(cur)
    }
    Box(
        Modifier
            .fillMaxWidth()
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.line, YShape)
            .padding(10.dp),
    ) {
        BasicTextField(
            state = state,
            modifier = Modifier.fillMaxWidth(),
            textStyle = Yg.type.body.copy(fontFamily = FontFamily.Monospace, color = colors.text),
            cursorBrush = SolidColor(colors.accent),
        )
    }
}
