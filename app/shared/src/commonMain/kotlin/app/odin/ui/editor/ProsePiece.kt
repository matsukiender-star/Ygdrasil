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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import app.odin.core.Campaign
import app.odin.core.editor.InlineKind
import app.odin.core.editor.InlineMarkdown
import app.odin.core.editor.ProseEditing
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

/** Rango exacto de la consulta `@...` justo antes del cursor (nunca al final del bloque). */
internal data class MentionTrigger(val start: Int, val end: Int, val query: String)

/** Dónde está dibujado el texto de un párrafo, para poner junto al cursor los menús `/` y `@`. */
internal class ProseCaret {
    var layout by mutableStateOf<TextLayoutResult?>(null)

    /** Los símbolos escondidos cambian las columnas pero no los renglones: se busca el renglón y, en él, la columna. */
    fun at(text: String, offset: Int): IntOffset {
        val l = layout ?: return IntOffset.Zero
        val shown = l.layoutInput.text.text
        val before = text.take(offset)
        var start = 0
        repeat(before.count { it == '\n' }) { start = shown.indexOf('\n', start).let { if (it < 0) start else it + 1 } }
        val end = shown.indexOf('\n', start).let { if (it < 0) shown.length else it }
        val r = l.getCursorRect((start + before.length - (before.lastIndexOf('\n') + 1)).coerceAtMost(end))
        return IntOffset(r.left.toInt(), r.top.toInt())
    }
}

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
 * Construye el [AnnotatedString] de solo lectura usando las mismas reglas de ocultado y
 * reemplazo de marcadores que el `OutputTransformation` de Libre (viñetas `• `, casillas
 * `☐ ` / `☑ `, encabezados sin `#`, negritas/cursivas/tachado/código/enlaces/menciones).
 */
internal fun buildReadOnlyProseAnnotated(
    text: String,
    accentColor: Color,
    mutedColor: Color,
    /** Tamaño fijo para los títulos: con `em` se multiplicaba dos veces en los que no van primero. */
    bodySize: androidx.compose.ui.unit.TextUnit,
    entryColors: Map<String, Color> = emptyMap(),
    onMention: (String) -> Unit = {},
): AnnotatedString {
    val spans = InlineMarkdown.parse(text)
    data class Repl(val start: Int, val end: Int, val replacement: String)
    val rawRepls = mutableListOf<Repl>()
    for (span in spans) {
        when (span.kind) {
            InlineKind.BULLET -> {
                val hr = span.hiddenRanges.firstOrNull() ?: continue
                val s = hr.first.coerceIn(0, text.length)
                val e = (hr.last + 1).coerceIn(s, text.length)
                val indent = text.substring(s, e).takeWhile { it == ' ' || it == '\t' }
                rawRepls += Repl(s, e, "$indent• ")
            }
            InlineKind.NUMBERED -> Unit
            InlineKind.TASK_OPEN, InlineKind.TASK_DONE -> {
                val hr = span.hiddenRanges.firstOrNull() ?: continue
                val s = hr.first.coerceIn(0, text.length)
                val e = (hr.last + 1).coerceIn(s, text.length)
                val indent = text.substring(s, e).takeWhile { it == ' ' || it == '\t' }
                val glyph = if (span.kind == InlineKind.TASK_DONE) "☑ " else "☐ "
                rawRepls += Repl(s, e, "$indent$glyph")
            }
            InlineKind.HEADING -> {
                val hr = span.hiddenRanges.firstOrNull() ?: continue
                val s = hr.first.coerceIn(0, text.length)
                val e = (hr.last + 1).coerceIn(s, text.length)
                rawRepls += Repl(s, e, "")
            }
            InlineKind.QUOTE -> {
                val hr = span.hiddenRanges.firstOrNull() ?: continue
                val s = hr.first.coerceIn(0, text.length)
                rawRepls += Repl(s, (hr.last + 1).coerceIn(s, text.length), QUOTE_MARK)
            }
            else -> {
                for (hr in span.hiddenRanges) {
                    val s = hr.first.coerceIn(0, text.length)
                    val e = (hr.last + 1).coerceIn(s, text.length)
                    if (e > s) rawRepls += Repl(s, e, "")
                }
            }
        }
    }
    var ls = 0
    while (ls <= text.length) {
        val le = text.indexOf('\n', ls).let { if (it < 0) text.length else it }
        if (HR_LINE.matches(text.substring(ls, le))) rawRepls += Repl(ls, le, HR_MARK)
        ls = le + 1
    }
    val repls = mutableListOf<Repl>()
    var prevEnd = 0
    for (r in rawRepls.sortedWith(compareBy({ it.start }, { it.end }))) {
        if (r.start >= prevEnd && r.end >= r.start) {
            repls += r
            prevEnd = r.end
        }
    }
    val out = StringBuilder()
    val map = IntArray(text.length + 1)
    var srcPos = 0
    for (r in repls) {
        while (srcPos < r.start) {
            map[srcPos] = out.length
            out.append(text[srcPos])
            srcPos++
        }
        val replStart = out.length
        out.append(r.replacement)
        for (i in r.start..r.end) {
            map[i] = if (i == r.end) out.length else replStart
        }
        srcPos = r.end
    }
    while (srcPos < text.length) {
        map[srcPos] = out.length
        out.append(text[srcPos])
        srcPos++
    }
    map[text.length] = out.length

    val rendered = out.toString()
    return buildAnnotatedString {
        append(rendered)
        for (span in spans) {
            val os = span.contentRange.first.coerceIn(0, text.length)
            val oe = (span.contentRange.last + 1).coerceIn(os, text.length)
            val cs = map[os].coerceIn(0, rendered.length)
            val ce = map[oe].coerceIn(cs, rendered.length)
            if (ce <= cs) continue
            when (span.kind) {
                InlineKind.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), cs, ce)
                InlineKind.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), cs, ce)
                InlineKind.STRIKE -> addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), cs, ce)
                InlineKind.CODE -> addStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = accentColor), cs, ce)
                InlineKind.LINK -> addStyle(SpanStyle(color = accentColor), cs, ce)
                InlineKind.MENTION -> {
                    val targetId = span.target
                    val chipColor = targetId?.let { entryColors[it] } ?: accentColor
                    addStyle(SpanStyle(color = chipColor, fontWeight = FontWeight.SemiBold), cs, ce)
                    if (targetId != null) {
                        addLink(LinkAnnotation.Clickable("mention:$targetId") { onMention(targetId) }, cs, ce)
                    }
                }
                InlineKind.HEADING -> {
                    val level = span.target?.toIntOrNull() ?: 1
                    val scale = when (level) { 1 -> 1.6f; 2 -> 1.35f; 3 -> 1.2f; else -> 1.1f }
                    addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = bodySize * scale), cs, ce)
                }
                InlineKind.QUOTE -> addStyle(SpanStyle(fontStyle = FontStyle.Italic, color = mutedColor), cs, ce)
                InlineKind.TASK_DONE -> addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = mutedColor), cs, ce)
                else -> Unit
            }
        }
    }
}

/**
 * Campo de prosa único basado en `BasicTextField(TextFieldState)` en modo editable
 * y `BasicText` con el mismo dibujo de estilos/reemplazos cuando `readOnly = true`.
 */
@Composable
internal fun ProsePiece(
    text: String,
    readOnly: Boolean = false,
    campaign: Campaign? = null,
    onMention: (String) -> Unit = {},
    bold: Boolean = false,
    align: androidx.compose.ui.text.style.TextAlign = androidx.compose.ui.text.style.TextAlign.Start,
    focusRequester: FocusRequester = remember { FocusRequester() },
    pendingSelection: TextRange? = null,
    onPendingSelectionConsumed: () -> Unit = {},
    onTextChange: (String) -> Unit = {},
    onSelectionChange: (Int, Int) -> Unit = { _, _ -> },
    onBoundaryKey: (Key, Boolean) -> Boolean = { _, _ -> false },
    onMentionTrigger: (MentionTrigger?) -> Unit = {},
    onSlashTrigger: (SlashTrigger?) -> Unit = {},
    onSlashKey: (Key) -> Boolean = { false },
    splitOnDoubleNewline: Boolean = false,
    onDoubleNewlineSplit: ((before: String, after: String) -> Unit)? = null,
    onFocused: () -> Unit = {},
    onPasteImage: () -> Boolean = { false },
    /** Clic derecho: posición dentro del campo. Si no es null, sustituye al menú del sistema. */
    onContextMenu: ((IntOffset) -> Unit)? = null,
    /** Ayuda en gris si el párrafo está vacío: con el cursor encima, o siempre si [hintAlways]. */
    hint: String? = null,
    hintAlways: Boolean = false,
    caret: ProseCaret? = null,
    modifier: Modifier = Modifier,
) {
    val colors = Yg.c
    val baseStyle = Yg.type.body.copy(
        color = colors.text,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        textAlign = align,
    )

    if (readOnly) {
        val entryColors = campaign?.entries?.associate { it.id to Yg.cat(it.category) }.orEmpty()
        val annotated = remember(text, colors.accent, colors.muted, entryColors) {
            buildReadOnlyProseAnnotated(text, colors.accent, colors.muted, baseStyle.fontSize, entryColors, onMention)
        }
        var roLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
        BasicText(
            text = annotated, style = baseStyle, onTextLayout = { roLayout = it },
            modifier = modifier.fillMaxWidth().drawBehind { roLayout?.let { drawRules(it, colors.line, colors.accent) } },
        )
        return
    }

    val state = remember { TextFieldState(text) }
    var lastEmitted by remember { mutableStateOf(text) }
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }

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

    // Sin foco no hay cursor: el de TextFieldState queda al final del texto y destapaba la mención del final del renglón.
    var focused by remember { mutableStateOf(false) }
    val outputTransform = remember(colors.accent, colors.muted, colors.text, focused) {
        OutputTransformation {
            val src = toString()
            val curStart = if (focused) selection.start else -1
            val curEnd = if (focused) selection.end else -1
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
                            addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = baseStyle.fontSize * scale), cStart, cEnd)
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
                            val indent = src.substring(s, e).takeWhile { it == ' ' || it == '\t' }
                            repls += Repl(s until e, "$indent• ")
                        }
                    }
                    InlineKind.NUMBERED -> Unit
                    InlineKind.TASK_OPEN, InlineKind.TASK_DONE -> {
                        val hr = span.hiddenRanges.firstOrNull() ?: continue
                        val s = hr.first.coerceIn(0, length)
                        val e = (hr.last + 1).coerceIn(s, length)
                        val indent = src.substring(s, e).takeWhile { it == ' ' || it == '\t' }
                        val glyph = if (span.kind == InlineKind.TASK_DONE) "☑ " else "☐ "
                        repls += Repl(s until e, "$indent$glyph")
                    }
                    InlineKind.HEADING -> {
                        val hr = span.hiddenRanges.firstOrNull() ?: continue
                        val s = hr.first.coerceIn(0, length)
                        val e = (hr.last + 1).coerceIn(s, length)
                        if (curStart > e || curEnd < s) repls += Repl(s until e, "")
                    }
                    InlineKind.QUOTE -> {
                        // La cita: el `> ` se cambia por la marca y se dibuja la barra (se ve el `>` con el cursor ahí).
                        val hr = span.hiddenRanges.firstOrNull() ?: continue
                        val s = hr.first.coerceIn(0, length)
                        val e = (hr.last + 1).coerceIn(s, length)
                        if (!span.containsCursor(curStart, curEnd)) repls += Repl(s until e, QUOTE_MARK)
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
            // Regla horizontal: el renglón `---` se cambia por un espacio de ancho cero y se dibuja una línea encima.
            var ls = 0
            while (ls <= src.length) {
                val le = src.indexOf('\n', ls).let { if (it < 0) src.length else it }
                if (HR_LINE.matches(src.substring(ls, le)) && (curEnd < ls || curStart > le)) repls += Repl(ls until le, HR_MARK)
                ls = le + 1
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
            .drawBehind { textLayout?.let { drawRules(it, colors.line, colors.accent) } }
            .focusRequester(focusRequester)
            // Al enfocarse avisa también su selección: si no, el editor seguía creyendo que el cursor estaba en el
            // último párrafo que se dibujó (todos avisan al abrir la página) y las flechas o la barra iban a otro bloque.
            .onFocusChanged { focused = it.isFocused; if (it.isFocused) { onSelectionChange(state.selection.start, state.selection.end); onFocused() } }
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
            .pointerInput(onContextMenu) {
                if (onContextMenu == null) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) {
                            val p = e.changes.first().position
                            e.changes.forEach { it.consume() }
                            onContextMenu(IntOffset(p.x.toInt(), p.y.toInt()))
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
                        if (splitOnDoubleNewline && onDoubleNewlineSplit != null && cur.substring(0, sel.end).endsWith('\n')) {
                            val before = cur.substring(0, sel.end - 1)
                            val after = cur.substring(sel.end)
                            lastEmitted = before
                            state.edit {
                                replace(0, length, before)
                                selection = TextRange(before.length)
                            }
                            onDoubleNewlineSplit(before, after)
                            return@onPreviewKeyEvent true
                        }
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
                        } else if (splitOnDoubleNewline && onDoubleNewlineSplit != null) {
                            // Bloques: fuera de una lista, Enter parte el bloque (Shift+Enter hace salto de línea).
                            val before = cur.substring(0, sel.end)
                            lastEmitted = before
                            state.edit {
                                replace(0, length, before)
                                selection = TextRange(before.length)
                            }
                            onDoubleNewlineSplit(before, cur.substring(sel.end))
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
                    Key.Backspace, Key.Delete -> {
                        onSelectionChange(sel.start, sel.end) // la posición de este instante, no la del último efecto
                        onBoundaryKey(ev.key, ev.isShiftPressed)
                    }
                    else -> false
                }
            },
        textStyle = baseStyle,
        cursorBrush = SolidColor(colors.accent),
        outputTransformation = outputTransform,
        onTextLayout = { getLayout -> textLayout = getLayout(); caret?.layout = textLayout },
        decorator = { inner ->
            androidx.compose.foundation.layout.Box {
                if (hint != null && state.text.isEmpty() && (focused || hintAlways)) {
                    BasicText(hint, style = baseStyle.copy(color = colors.muted, fontWeight = FontWeight.Normal))
                }
                inner()
            }
        },
    )
}

private val HR_LINE = Regex("[ ]{0,3}(-{3,}|\\*{3,}|_{3,})[ \t]*")
private const val HR_MARK = "\u200B"
/** Marca invisible (ZWNJ): donde va la barra de la cita. */
private const val QUOTE_MARK = "\u200C"

/** Dibuja una línea de lado a lado en cada renglón que quedó como [HR_MARK]. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRules(layout: TextLayoutResult, color: Color, quoteColor: Color) {
    val shown = layout.layoutInput.text.text
    var at = shown.indexOf(HR_MARK)
    while (at >= 0) {
        val line = layout.getLineForOffset(at)
        val y = (layout.getLineTop(line) + layout.getLineBottom(line)) / 2
        drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        at = shown.indexOf(HR_MARK, at + 1)
    }
    // Barra de la cita, como en Obsidian: de arriba a abajo del renglón, aunque se parta en varias líneas.
    at = shown.indexOf(QUOTE_MARK)
    while (at >= 0) {
        val end = shown.indexOf('\n', at).let { if (it < 0) shown.length else it }
        // En el margen, a la izquierda del texto: con sangría, los renglones partidos no se alineaban (y un ParagraphStyle
        // por renglón metía renglones vacíos).
        val x = -8.dp.toPx()
        drawLine(quoteColor, Offset(x, layout.getLineTop(layout.getLineForOffset(at))), Offset(x, layout.getLineBottom(layout.getLineForOffset(end))), strokeWidth = 3.dp.toPx())
        at = shown.indexOf(QUOTE_MARK, end)
    }
}

private val slashNavKeys = setOf(
    Key.DirectionUp, Key.DirectionDown, Key.Enter, Key.NumPadEnter, Key.Tab, Key.Escape,
)
