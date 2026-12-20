package app.odin.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
 * Editor Libre nativo en Compose: reemplazo sin Chromium de `WebFreeEditor`.
 * - Bordes blindados (`ProseBoundary`): escribir antes o después de un bloque nunca lo rompe ni expone `^b-`.
 * - Espaciado compacto entre bloques (separador de 8dp clickeable si no hay prosa).
 * - Botón `Eliminar` en cada bloque especial (recuperable con `Ctrl+Z`).
 * - Buscador `@` flotante con filtros por categoría y scroll sin límite de 8.
 * - Pegado de imágenes (`Ctrl+V`) y selector de archivo (`Imagen`).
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
) {
    val colors = Yg.c
    val history = remember(page.id) { EditorHistory() }
    var doc by remember(page.id) { mutableStateOf(MarkdownCodec.parse(body)) }
    var cursor by remember(page.id) { mutableStateOf(PieceCursor(0, 0)) }
    var activeSelection by remember(page.id) { mutableStateOf(EditorSelection(0, 0)) }
    var mentionState by remember(page.id) { mutableStateOf<Pair<Int, String>?>(null) }
    var expandedEmptyGap by remember(page.id) { mutableStateOf<Int?>(null) }
    val scroll = rememberScrollState()
    val requesters = remember(page.id) { mutableMapOf<Int, FocusRequester>() }

    fun applyMarkdown(next: String, recordHistory: Boolean = true, userEvent: String = "input.type") {
        if (next == doc.markdown) return
        val prev = doc.markdown
        if (recordHistory) {
            history.record(prev, next, activeSelection, activeSelection, userEvent, timestampMs = nowMillis())
        } else {
            val diff = ChangeSet.diff(prev, next)
            activeSelection = activeSelection.map(diff)
        }
        doc = MarkdownCodec.parse(next)
        onBody(next)
    }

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

    fun deleteSegment(index: Int) {
        val seg = doc.segments.getOrNull(index) ?: return
        val next = doc.markdown.removeRange(seg.start, seg.endExclusive).replace("\n\n\n", "\n\n")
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
        val idx = cursor.segmentIndex.coerceIn(0, (doc.segments.size - 1).coerceAtLeast(0))
        val seg = doc.segments.getOrNull(idx)
        val hasPrevSpecial = idx > 0 && doc.segments[idx - 1] !is Segment.Prose
        val hasNextSpecial = idx < doc.segments.lastIndex && doc.segments[idx + 1] !is Segment.Prose
        val display = if (seg is Segment.Prose) ProseBoundary.strip(seg.raw, hasPrevSpecial, hasNextSpecial) else ""

        fun updateProse(transformed: String) {
            if (seg is Segment.Prose) {
                replaceSegment(idx, ProseBoundary.restore(transformed, hasPrevSpecial, hasNextSpecial))
            }
        }

        val globalAt = (seg?.start ?: doc.markdown.length) + activeSelection.end.coerceIn(0, seg?.length ?: 0)
        when (action) {
            EditorMenuAction.BOLD -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleWrap(display, activeSelection.start, activeSelection.end, "**").first)
            EditorMenuAction.ITALIC -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleWrap(display, activeSelection.start, activeSelection.end, "*").first)
            EditorMenuAction.STRIKE -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleWrap(display, activeSelection.start, activeSelection.end, "~~").first)
            EditorMenuAction.H1 -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, "# ").first)
            EditorMenuAction.H2 -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, "## ").first)
            EditorMenuAction.H3 -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, "### ").first)
            EditorMenuAction.BULLET -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, "- ").first)
            EditorMenuAction.NUMBERED -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, "1. ").first)
            EditorMenuAction.TASK -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, "- [ ] ").first)
            EditorMenuAction.QUOTE -> if (seg is Segment.Prose) updateProse(ProseEditing.toggleLinePrefix(display, activeSelection.start, activeSelection.end, "> ").first)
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
            EditorMenuAction.INSERT_READ -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "> [!leer]\n> Texto.").first, userEvent = "input.insert")
            EditorMenuAction.INSERT_CHECK -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "> [!cd] 15 Percepción\n> Qué encuentran si lo logran.").first, userEvent = "input.insert")
            EditorMenuAction.INSERT_SECRET -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "> [!secreto]\n> Lo que solo sabe el DM.").first, userEvent = "input.insert")
            EditorMenuAction.INSERT_CODE -> applyMarkdown(ProseEditing.insertBlockSplittingParagraph(doc.markdown, globalAt, "```\n\n```").first, userEvent = "input.insert")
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
        Column(
            Modifier.weight(1f).fillMaxWidth().border(1.dp, colors.line, YShape).verticalScroll(scroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (doc.segments.isEmpty()) {
                val req = requesters.getOrPut(0) { FocusRequester() }
                Box {
                    ProsePiece(
                        text = "",
                        focusRequester = req,
                        onTextChange = { applyMarkdown(it) },
                        onSelectionChange = { s, e -> activeSelection = EditorSelection(s, e) },
                        onBoundaryKey = { _, _ -> false },
                        onMentionQuery = { q -> mentionState = q?.let { 0 to it } },
                        onPasteImage = { pasteImageAt(0) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (mentionState?.first == 0) {
                        MentionSearchPopup(
                            campaign = campaign,
                            query = mentionState!!.second,
                            onPick = { entry ->
                                applyMarkdown("@[${entry.name}](${entry.id}) ")
                                mentionState = null
                            },
                            onDismiss = { mentionState = null },
                        )
                    }
                }
            } else {
                doc.segments.forEachIndexed { idx, seg ->
                    val isSelected = cursor.segmentIndex == idx && cursor.selectedSegment
                    when (seg) {
                        is Segment.Prose -> {
                            val hasPrevSpecial = idx > 0 && doc.segments[idx - 1] !is Segment.Prose
                            val hasNextSpecial = idx < doc.segments.lastIndex && doc.segments[idx + 1] !is Segment.Prose
                            val display = ProseBoundary.strip(seg.raw, hasPrevSpecial, hasNextSpecial)
                            if (display.isEmpty() && hasPrevSpecial && hasNextSpecial && expandedEmptyGap != idx) {
                                // Separador compacto entre dos bloques especiales (sin espacio gigante); clic para escribir en medio.
                                Box(
                                    Modifier.fillMaxWidth().height(10.dp).clickable {
                                        expandedEmptyGap = idx
                                        cursor = PieceCursor(idx, 0)
                                    },
                                )
                            } else {
                                val req = requesters.getOrPut(idx) { FocusRequester() }
                                Box {
                                    ProsePiece(
                                        text = display,
                                        focusRequester = req,
                                        onTextChange = { edited ->
                                            if (edited.isNotEmpty() && expandedEmptyGap == idx) expandedEmptyGap = null
                                            replaceSegment(idx, ProseBoundary.restore(edited, hasPrevSpecial, hasNextSpecial))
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
                                        onMentionQuery = { q -> mentionState = q?.let { idx to it } },
                                        onPasteImage = { pasteImageAt((seg.start + activeSelection.end).coerceIn(0, doc.markdown.length)) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    if (mentionState?.first == idx) {
                                        MentionSearchPopup(
                                            campaign = campaign,
                                            query = mentionState!!.second,
                                            onPick = { entry ->
                                                val replaced = display.replace(Regex("@([^\\n@\\[\\]()]*)$"), "@[${entry.name}](${entry.id})")
                                                replaceSegment(idx, ProseBoundary.restore(replaced, hasPrevSpecial, hasNextSpecial))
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
                        is Segment.Callout -> CalloutPiece(
                            segment = seg,
                            selected = isSelected,
                            onChange = { t, b -> replaceSegment(idx, MarkdownCodec.serializeCallout(seg.kind, seg.tag, t, b, seg.blockId)) },
                            onRoll = onRoll,
                            onDelete = { deleteSegment(idx) },
                        )
                        is Segment.Image -> ImagePiece(
                            segment = seg,
                            selected = isSelected,
                            onResize = { w -> replaceSegment(idx, MarkdownCodec.serializeImage(seg.alt, seg.path, w)) },
                            onDelete = { deleteSegment(idx) },
                        )
                        is Segment.CodeBlock -> CodeBlockPiece(
                            segment = seg,
                            selected = isSelected,
                            onChange = { lang, code -> replaceSegment(idx, MarkdownCodec.serializeCodeBlock(seg.fence, lang, code)) },
                            onDelete = { deleteSegment(idx) },
                        )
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
