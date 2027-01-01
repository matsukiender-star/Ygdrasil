package app.odin.ui.editor

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import app.odin.core.editor.EditorDocument
import app.odin.core.editor.EditorSelection
import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.PieceCursor
import app.odin.core.editor.ProseBoundary
import app.odin.core.editor.Segment
import app.odin.core.notebook.BlockParts
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.Yg

/**
 * Calcula el offset global dentro del markdown a partir del cursor/selección local en la pieza activa.
 * Evita que `moveBlockHandler` use `activeSeg.start` y mueva siempre el primer párrafo de un tramo largo.
 */
internal fun resolveGlobalCursorOffset(
    doc: EditorDocument,
    segments: List<Segment>,
    cursor: PieceCursor,
    selection: EditorSelection,
): Int {
    val activeSeg = segments.getOrNull(cursor.segmentIndex) ?: return 0
    return if (activeSeg is Segment.Prose) {
        val hasPrevSpecial = cursor.segmentIndex > 0 && segments[cursor.segmentIndex - 1] !is Segment.Prose
        val lead = ProseBoundary.leadingStripLength(activeSeg.raw, hasPrevSpecial)
        (activeSeg.start + lead + selection.end).coerceIn(0, doc.markdown.length)
    } else {
        activeSeg.start.coerceIn(0, doc.markdown.length)
    }
}

/**
 * Mueve hacia arriba (`delta = -1`) o abajo (`delta = +1`) el bloque de `BlockParts`
 * que contiene [globalOffset]. Devuelve el nuevo markdown o `null` si no se puede mover.
 */
internal fun moveBlockAtOffset(markdown: String, globalOffset: Int, delta: Int): String? {
    var nextId = 0
    val parts = BlockParts.splitIntoBlocks(markdown) { nextId++ }
    if (parts.isEmpty()) return null
    val clamped = globalOffset.coerceIn(0, (markdown.length - 1).coerceAtLeast(0))
    var acc = 0
    val target = parts.firstOrNull { p ->
        val hit = clamped in acc until (acc + p.text.length)
        acc += p.text.length
        hit
    } ?: parts.lastOrNull() ?: return null
    val moved = BlockParts.movePart(parts, target.id, delta) ?: return null
    return moved.joinToString("") { it.text }
}

/**
 * Borra el bloque de `BlockParts` que contiene [globalOffset].
 */
internal fun deleteBlockAtOffset(markdown: String, globalOffset: Int): String? {
    var nextId = 0
    val parts = BlockParts.splitIntoBlocks(markdown) { nextId++ }
    if (parts.isEmpty()) return null
    val clamped = globalOffset.coerceIn(0, (markdown.length - 1).coerceAtLeast(0))
    var acc = 0
    val target = parts.firstOrNull { p ->
        val hit = clamped in acc until (acc + p.text.length)
        acc += p.text.length
        hit
    } ?: parts.lastOrNull() ?: return null
    return BlockParts.deletePart(parts, target.id).joinToString("") { it.text }
}

/**
 * Modo Bloques: cada párrafo de prosa es un bloque. El segmento cubre solo el texto del párrafo,
 * sin los `\n\n` que lo separan, así una edición reemplaza ese texto y los separadores no se tocan.
 * Los tramos en blanco no son bloques. [pendingEmptyAt] agrega un párrafo nuevo vacío (recién creado
 * con Enter Enter) en esa posición: no existe en el Markdown hasta que se escribe en él.
 */
internal fun splitSegmentsForBlocks(doc: EditorDocument, pendingEmptyAt: Int? = null): List<Segment> {
    val out = mutableListOf<Segment>()
    for (seg in doc.segments) {
        if (seg !is Segment.Prose) {
            out += seg
            continue
        }
        paragraphRanges(seg.raw).forEach { r ->
            val text = seg.raw.substring(r)
            if (text.isNotBlank()) out += Segment.Prose(seg.start + r.first, seg.start + r.last + 1, text)
        }
    }
    if (pendingEmptyAt != null) {
        val at = out.indexOfFirst { it.start >= pendingEmptyAt && it.endExclusive > pendingEmptyAt }.let { if (it < 0) out.size else it }
        out.add(at, Segment.Prose(pendingEmptyAt, pendingEmptyAt, ""))
    }
    return out
}

/**
 * Rangos de los párrafos de [raw]. Entre párrafos van tramos de `\n`; si un tramo tiene un número impar de saltos
 * el primero es un salto de línea del párrafo (Shift+Enter) y el resto es la separación. Un `\n` solo al final
 * es el salto final del archivo, no del párrafo.
 * Así el campo y el segmento cubren el mismo texto y escribir después del salto no deja un `\n` de más.
 */
internal fun paragraphRanges(raw: String): List<IntRange> {
    val out = mutableListOf<IntRange>()
    var i = 0
    while (i < raw.length) {
        while (i < raw.length && raw[i] == '\n') i++
        if (i >= raw.length) break
        val start = i
        var end = i
        while (end < raw.length) {
            if (raw[end] != '\n') { end++; continue }
            var run = 0
            while (end + run < raw.length && raw[end + run] == '\n') run++
            if (run == 1 && end + run < raw.length) { end += 1; continue } // salto simple dentro del párrafo
            // El primero de un tramo impar es del párrafo; al final, un salto solo es el salto final del archivo.
            if (run % 2 == 1 && !(run == 1 && end + run == raw.length)) end += 1
            break
        }
        out += start until end
        i = end
    }
    return out
}

/** Texto que queda al escribir [typed] en el párrafo vacío pendiente que vive en [at]. */
internal fun insertNewParagraph(markdown: String, at: Int, typed: String): String =
    markdown.substring(0, at).let { before ->
        val after = markdown.substring(at)
        // Una tabla o caja puede tener el texto pegado abajo con un solo salto: sin otro más, se juntaría con lo nuevo.
        val glued = after.length > 1 && after[0] == '\n' && after[1] != '\n'
        before + "\n\n" + typed + (if (glued) "\n" else "") + after
    }

/**
 * Fila con manita para arrastrar y botones Agregar abajo / Subir / Bajar / Borrar (sin robar foco)
 * para el modo Bloques (`showBlockHandles = true`).
 */
@Composable
internal fun BlockHandleRow(
    active: Boolean,
    /** Bloque vacío que aún no existe en la página: solo se puede cerrar. */
    pending: Boolean,
    dragOffsetY: Float,
    onHeight: (Int) -> Unit,
    onDragStart: () -> Unit,
    onDragBy: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onAddBelow: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = Yg.c
    val rowSrc = remember { MutableInteractionSource() }
    val rowHovered by rowSrc.collectIsHoveredAsState()
    val noFocus = Modifier.focusProperties { canFocus = false }
    // El gesto sigue vivo mientras los bloques cambian de lugar, así que lee siempre lo último y nunca se reinicia a medias.
    val start by rememberUpdatedState(onDragStart)
    val move by rememberUpdatedState(onDragBy)
    val end by rememberUpdatedState(onDragEnd)
    Row(
        Modifier
            .fillMaxWidth()
            .hoverable(rowSrc)
            .onSizeChanged { onHeight(it.height + 10) }
            .graphicsLayer { translationY = dragOffsetY },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .padding(top = 4.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { start() },
                        onDrag = { change, amount ->
                            change.consume()
                            move(amount.y)
                        },
                        onDragEnd = { end() },
                        onDragCancel = { end() },
                    )
                },
        ) {
            YIcon(Icons.Outlined.DragIndicator, "Arrastrar bloque", tint = colors.muted, size = 18.dp)
        }
        Box(Modifier.weight(1f)) {
            content()
        }
        Row(
            noFocus.alpha(if (active || rowHovered) 1f else 0.45f),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (!pending) {
                YIconButton(Icons.Outlined.Add, "Agregar bloque abajo", onAddBelow, noFocus.size(26.dp))
                YIconButton(Icons.Outlined.KeyboardArrowUp, "Subir bloque", onMoveUp, noFocus.size(26.dp))
                YIconButton(Icons.Outlined.KeyboardArrowDown, "Bajar bloque", onMoveDown, noFocus.size(26.dp))
            }
            YIconButton(Icons.Outlined.Close, "Borrar bloque", onDelete, noFocus.size(26.dp))
        }
    }
}
