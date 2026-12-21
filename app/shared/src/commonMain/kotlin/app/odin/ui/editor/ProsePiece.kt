package app.odin.ui.editor

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em
import app.odin.core.Campaign
import app.odin.core.editor.InlineKind
import app.odin.core.editor.InlineMarkdown
import app.odin.core.editor.ProseEditing
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

/** Rango exacto de la consulta `@...` justo antes del cursor (nunca al final del bloque). */
internal data class MentionTrigger(val start: Int, val end: Int, val query: String)

/** Rango exacto de un comando `/...` en la línea actual del cursor. */
internal data class SlashTrigger(val lineStart: Int, val lineEnd: Int, val query: String)

private val slashLineRegex = Regex("^/([\\p{L}\\d ]*)$")

/** Detecta si la línea donde está el cursor empieza con `/` y el cursor está al final de esa línea. */
internal fun detectSlashTrigger(text: String, cursorOffset: Int): SlashTrigger? {
    val cur = cursorOffset.coerceIn(0, text.length)
    val lineStart = if (cur == 0) 0 else text.lastIndexOf('\n', cur - 1) + 1
    val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
    if (cur != lineEnd) return null
    val line = text.substring(lineStart, lineEnd)
    val match = slashLineRegex.matchEntire(line) ?: return null
    return SlashTrigger(lineStart, lineEnd, match.groupValues[1])
}

/**
 * Campo de prosa único basado en `BasicTextField(TextFieldState)` en modo editable
 * y `BasicText` con el mismo dibujo de estilos/reemplazos cuando `readOnly = true`.
 * - Usa `lastEmitted` para evitar eco entre `LaunchedEffect` y no perder teclas a alta velocidad.
 * - Mantiene visibles los números en listas numeradas.
 * - Reemplaza viñetas (`• `) y casillas (`☐ ` / `☑ `) sin emojis azules.
 * - Preserva el cursor al hacer clic en una casilla.
 * - Aplica [pendingSelection] tras botones de párrafo, menú `/` o inserción de menciones.
 */
@Composable
internal fun ProsePiece(
    text: String,
    readOnly: Boolean = false,
    campaign: Campaign? = null,
    onMention: (String) -> Unit = {},
    bold: Boolean = false,
    focusRequester: FocusRequester = remember { FocusRequester() },
    pendingSelection: TextRange? = null,
    onPendingSelectionConsumed: () -> Unit = {},
    onTextChange: (String) -> Unit = {},
    onSelectionChange: (Int, Int) -> Unit = { _, _ -> },
    onBoundaryKey: (Key, Boolean) -> Boolean = { _, _ -> false },
    onMentionTrigger: (MentionTrigger?) -> Unit = {},
    onSlashTrigger: (SlashTrigger?) -> Unit = {},
    onSlashKey: (Key) -> Boolean = { false },
    onFocused: () -> Unit = {},
    onPasteImage: () -> Boolean = { false },
    modifier: Modifier = Modifier,
) {
    val colors = Yg.c
    val baseStyle = Yg.type.body.copy(
        color = colors.text,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    )

    if (readOnly) {
        val entryColors = campaign?.entries?.associate { it.id to Yg.cat(it.category) }.orEmpty()
        val annotated = remember(text, colors, entryColors) {
            buildAnnotatedString {
                val lines = text.split('\n')
                lines.forEachIndexed { lineIdx, line ->
                    if (lineIdx > 0) append('\n')
                    val spans = InlineMarkdown.parse(line)
                    val lineStart = length
                    append(line)
                    for (span in spans) {
                        val cStart = (lineStart + span.contentRange.first).coerceIn(lineStart, length)
                        val cEnd = (lineStart + span.contentRange.last + 1).coerceIn(cStart, length)
                        if (cEnd > cStart) {
                            when (span.kind) {
                                InlineKind.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), cStart, cEnd)
                                InlineKind.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), cStart, cEnd)
                                InlineKind.STRIKE -> addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), cStart, cEnd)
                                InlineKind.CODE -> addStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = colors.accent), cStart, cEnd)
                                InlineKind.LINK -> addStyle(SpanStyle(color = colors.accent), cStart, cEnd)
                                InlineKind.MENTION -> {
                                    val targetId = span.target
                                    val chipColor = targetId?.let { entryColors[it] } ?: colors.accent
                                    addStyle(SpanStyle(color = chipColor, fontWeight = FontWeight.SemiBold), cStart, cEnd)
                                    if (targetId != null) {
                                        addLink(LinkAnnotation.Clickable("mention:$targetId") { onMention(targetId) }, cStart, cEnd)
                                    }
                                }
                                InlineKind.HEADING -> {
                                    val level = span.target?.toIntOrNull() ?: 1
                                    val scale = when (level) { 1 -> 1.6f; 2 -> 1.35f; 3 -> 1.2f; else -> 1.1f }
                                    addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = scale.em), cStart, cEnd)
                                }
                                InlineKind.QUOTE -> addStyle(SpanStyle(fontStyle = FontStyle.Italic, color = colors.muted), cStart, cEnd)
                                InlineKind.TASK_DONE -> addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = colors.muted), cStart, cEnd)
                                else -> Unit
                            }
                        }
                    }
                }
            }
        }
        BasicText(
            text = annotated,
            style = baseStyle,
            modifier = modifier.fillMaxWidth(),
        )
        return
    }

    val state = remember { TextFieldState(text) }
    var lastEmitted by remember { mutableStateOf(text) }
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }

    // Solo sincroniza desde el padre si el texto NO fue lo último que emitió este mismo campo.
    LaunchedEffect(text) {
        if (text != lastEmitted && text != state.text.toString()) {
            val sel = state.selection
            lastEmitted = text
            state.edit {
                replace(0, length, text)
                selection = TextRange(sel.start.coerceIn(0, text.length), sel.end.coerceIn(0, text.length))
            }
        }
    }

    LaunchedEffect(pendingSelection) {
        val ps = pendingSelection ?: return@LaunchedEffect
        val max = state.text.length
        state.edit {
            selection = TextRange(ps.start.coerceIn(0, max), ps.end.coerceIn(0, max))
        }
        onPendingSelectionConsumed()
    }

    LaunchedEffect(state.text.toString()) {
        val cur = state.text.toString()
        if (cur != lastEmitted) {
            lastEmitted = cur
            onTextChange(cur)
        }
        val cursor = state.selection.end.coerceIn(0, cur.length)
        val before = cur.substring(0, cursor)
        val at = Regex("@([^\\n@\\[\\]()]*)$").find(before)
        onMentionTrigger(at?.let { MentionTrigger(it.range.first, cursor, it.groupValues[1]) })
        onSlashTrigger(detectSlashTrigger(cur, cursor))
    }

    LaunchedEffect(state.selection) {
        onSelectionChange(state.selection.start, state.selection.end)
        val cur = state.text.toString()
        val cursor = state.selection.end.coerceIn(0, cur.length)
        val before = cur.substring(0, cursor)
        val at = Regex("@([^\\n@\\[\\]()]*)$").find(before)
        onMentionTrigger(at?.let { MentionTrigger(it.range.first, cursor, it.groupValues[1]) })
        onSlashTrigger(detectSlashTrigger(cur, cursor))
    }

    val outputTransform = remember(colors.accent, colors.muted, colors.text) {
        OutputTransformation {
            val src = toString()
            val curStart = selection.start
            val curEnd = selection.end
            val spans = InlineMarkdown.parse(src)
            for (span in spans) {
                val cStart = span.contentRange.first.coerceIn(0, length)
                val cEnd = (span.contentRange.last + 1).coerceIn(cStart, length)
                if (cEnd > cStart) {
                    when (span.kind) {
                        InlineKind.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), cStart, cEnd)
                        InlineKind.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), cStart, cEnd)
                        InlineKind.STRIKE -> addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), cStart, cEnd)
                        InlineKind.CODE -> addStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = colors.accent), cStart, cEnd)
                        InlineKind.LINK, InlineKind.MENTION -> addStyle(SpanStyle(color = colors.accent), cStart, cEnd)
                        InlineKind.HEADING -> {
                            val level = span.target?.toIntOrNull() ?: 1
                            val scale = when (level) { 1 -> 1.6f; 2 -> 1.35f; 3 -> 1.2f; else -> 1.1f }
                            addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = scale.em), cStart, cEnd)
                        }
                        InlineKind.QUOTE -> addStyle(SpanStyle(fontStyle = FontStyle.Italic, color = colors.muted), cStart, cEnd)
                        InlineKind.TASK_DONE -> addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = colors.muted), cStart, cEnd)
                        else -> Unit
                    }
                }
            }
            data class Repl(val range: IntRange, val text: String)
            val repls = mutableListOf<Repl>()
            for (span in spans) {
                when (span.kind) {
                    InlineKind.BULLET -> {
                        val hr = span.hiddenRanges.firstOrNull() ?: continue
                        val s = hr.first.coerceIn(0, length)
                        val e = (hr.last + 1).coerceIn(s, length)
                        if (curStart > e || curEnd < s) {
                            val raw = src.substring(s, e)
                            val indent = raw.takeWhile { it == ' ' || it == '\t' }
                            repls += Repl(s until e, "$indent• ")
                        }
                    }
                    InlineKind.NUMBERED -> Unit // Los números de lista siempre se mantienen visibles.
                    InlineKind.TASK_OPEN, InlineKind.TASK_DONE -> {
                        val hr = span.hiddenRanges.firstOrNull() ?: continue
                        val s = hr.first.coerceIn(0, length)
                        val e = (hr.last + 1).coerceIn(s, length)
                        val raw = src.substring(s, e)
                        val indent = raw.takeWhile { it == ' ' || it == '\t' }
                        val glyph = if (span.kind == InlineKind.TASK_DONE) "☑ " else "☐ "
                        repls += Repl(s until e, "$indent$glyph")
                    }
                    InlineKind.HEADING -> {
                        val hr = span.hiddenRanges.firstOrNull() ?: continue
                        val s = hr.first.coerceIn(0, length)
                        val e = (hr.last + 1).coerceIn(s, length)
                        if (curStart > e || curEnd < s) {
                            repls += Repl(s until e, "")
                        }
                    }
                    else -> {
                        if (!span.containsCursor(curStart, curEnd)) {
                            for (hr in span.hiddenRanges) {
                                val s = hr.first.coerceIn(0, length)
                                val e = (hr.last + 1).coerceIn(s, length)
                                if (e > s) repls += Repl(s until e, "")
                            }
                        }
                    }
                }
            }
            val sorted = repls.sortedByDescending { it.range.first }
            var lastStart = Int.MAX_VALUE
            for (r in sorted) {
                val s = r.range.first.coerceIn(0, length)
                val e = (r.range.last + 1).coerceIn(s, length)
                if (e <= lastStart && e >= s) {
                    replace(s, e, r.text)
                    lastStart = s
                }
            }
        }
    }

    BasicTextField(
        state = state,
        modifier = modifier
            .focusRequester(focusRequester)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val layout = textLayout ?: return@detectTapGestures
                    val cur = state.text.toString()
                    val offset = layout.getOffsetForPosition(pos).coerceIn(0, cur.length)
                    val ls = if (offset == 0) 0 else cur.lastIndexOf('\n', offset - 1) + 1
                    val le = cur.indexOf('\n', ls).let { if (it < 0) cur.length else it }
                    val line = cur.substring(ls, le)
                    val taskMatch = Regex("^([ \t]*)[-*+] \\[[ xX]]").find(line)
                    if (taskMatch != null && (offset - ls) in taskMatch.range) {
                        val toggled = ProseEditing.toggleTaskAtLine(cur, ls)
                        if (toggled != cur) {
                            val prevSel = state.selection
                            lastEmitted = toggled
                            state.edit {
                                replace(0, length, toggled)
                                selection = TextRange(prevSel.start.coerceIn(0, toggled.length), prevSel.end.coerceIn(0, toggled.length))
                            }
                            onTextChange(toggled)
                        }
                    }
                }
            }
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if ((ev.isCtrlPressed || ev.isMetaPressed) && ev.key == Key.V) {
                    if (onPasteImage()) return@onPreviewKeyEvent true
                }
                if (ev.key in slashNavKeys && onSlashKey(ev.key)) return@onPreviewKeyEvent true
                val cur = state.text.toString()
                val sel = state.selection
                when (ev.key) {
                    Key.Enter, Key.NumPadEnter -> if (!ev.isShiftPressed && sel.collapsed) {
                        val res = ProseEditing.handleEnter(cur, sel.end)
                        if (res != null) {
                            val (next, nextSel) = res
                            lastEmitted = next
                            state.edit {
                                replace(0, length, next)
                                selection = TextRange(nextSel.start, nextSel.end)
                            }
                            onTextChange(next)
                            true
                        } else false
                    } else false
                    Key.Tab -> {
                        val (next, nextSel) = ProseEditing.indentList(cur, sel.start, sel.end, outdent = ev.isShiftPressed)
                        if (next == cur) return@onPreviewKeyEvent false
                        lastEmitted = next
                        state.edit {
                            replace(0, length, next)
                            selection = TextRange(nextSel.start, nextSel.end)
                        }
                        onTextChange(next)
                        true
                    }
                    Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight,
                    Key.Backspace, Key.Delete -> onBoundaryKey(ev.key, ev.isShiftPressed)
                    else -> false
                }
            },
        textStyle = baseStyle,
        cursorBrush = SolidColor(colors.accent),
        outputTransformation = outputTransform,
        onTextLayout = { getLayout -> textLayout = getLayout() },
    )
}

private val slashNavKeys = setOf(
    Key.DirectionUp, Key.DirectionDown, Key.Enter, Key.NumPadEnter, Key.Tab, Key.Escape,
)
