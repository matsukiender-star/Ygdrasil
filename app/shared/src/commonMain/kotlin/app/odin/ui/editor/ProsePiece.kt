package app.odin.ui.editor

import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em
import app.odin.core.editor.InlineKind
import app.odin.core.editor.InlineMarkdown
import app.odin.core.editor.ProseEditing
import app.odin.ui.kit.Yg

/**
 * Campo de prosa único basado en `BasicTextField(TextFieldState)`.
 * Aplica estilos inline de Markdown y oculta delimitadores por elemento cuando el cursor
 * está fuera de ese elemento (borrándolos en orden inverso y sin solapamientos en
 * `OutputTransformation`). No muta el texto subyacente ni interfiere con IME/teclas muertas.
 */
@Composable
internal fun ProsePiece(
    text: String,
    focusRequester: FocusRequester,
    onTextChange: (String) -> Unit,
    onSelectionChange: (Int, Int) -> Unit,
    onBoundaryKey: (Key, Boolean) -> Boolean,
    onMentionQuery: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Yg.c
    val bodyStyle = Yg.type.body.copy(color = colors.text)
    val state = remember { TextFieldState(text) }
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }

    LaunchedEffect(text) {
        if (state.text.toString() != text) {
            val sel = state.selection
            state.edit {
                replace(0, length, text)
                selection = TextRange(sel.start.coerceIn(0, text.length), sel.end.coerceIn(0, text.length))
            }
        }
    }

    LaunchedEffect(state.text.toString()) {
        val cur = state.text.toString()
        if (cur != text) onTextChange(cur)
        val cursor = state.selection.end.coerceIn(0, cur.length)
        val before = cur.substring(0, cursor)
        val at = Regex("@([^\\s@\\[\\]()]*)$").find(before)
        onMentionQuery(at?.groupValues?.get(1))
    }

    LaunchedEffect(state.selection) {
        onSelectionChange(state.selection.start, state.selection.end)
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
                        else -> Unit
                    }
                }
            }
            // Ocultar marcadores de elementos inactivos (fusionando rangos solapados y borrando de atrás hacia adelante).
            val toHide = mergeRanges(
                spans.filter { !it.containsCursor(curStart, curEnd) && it.kind != InlineKind.TASK_OPEN && it.kind != InlineKind.TASK_DONE }
                    .flatMap { it.hiddenRanges }
                    .map { it.first.coerceIn(0, length) until (it.last + 1).coerceIn(0, length) }
                    .filter { it.first <= it.last },
            )
            for (r in toHide.asReversed()) {
                val s = r.first.coerceIn(0, length)
                val e = (r.last + 1).coerceIn(s, length)
                if (e > s) replace(s, e, "")
            }
        }
    }

    BasicTextField(
        state = state,
        modifier = modifier
            .focusRequester(focusRequester)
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
                            state.edit { replace(0, length, toggled) }
                            onTextChange(toggled)
                        }
                    }
                }
            }
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val cur = state.text.toString()
                val sel = state.selection
                when (ev.key) {
                    Key.Enter -> if (!ev.isShiftPressed && sel.collapsed) {
                        val res = ProseEditing.handleEnter(cur, sel.end)
                        if (res != null) {
                            val (next, nextSel) = res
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
        textStyle = bodyStyle,
        cursorBrush = SolidColor(colors.accent),
        outputTransformation = outputTransform,
        onTextLayout = { getLayout -> textLayout = getLayout() },
    )
}

private fun mergeRanges(ranges: List<IntRange>): List<IntRange> {
    if (ranges.isEmpty()) return emptyList()
    val sorted = ranges.sortedBy { it.first }
    val merged = mutableListOf(sorted.first())
    for (r in sorted.drop(1)) {
        val last = merged.last()
        if (r.first <= last.last + 1) {
            merged[merged.lastIndex] = last.first..maxOf(last.last, r.last)
        } else {
            merged += r
        }
    }
    return merged
}
