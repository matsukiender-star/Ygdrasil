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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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

/** Resultado de aplicar una edición de prosa en modo Bloques. */
internal data class BlocksProseEdit(
    val markdown: String,
    val focusSegmentIndex: Int?,
    val cursorInSegment: Int?,
)

/**
 * Divide cualquier `Segment.Prose` con varios párrafos (`\n\n`) en sub-segmentos contiguos
 * para que el modo Bloques muestre manita y botones por bloque individual.
 * Si un tramo termina en `\n\n`, incluye un bloque vacío final para recibir foco de inmediato.
 */
internal fun splitSegmentsForBlocks(doc: EditorDocument): List<Segment> {
    if (doc.segments.isEmpty()) return emptyList()
    val out = mutableListOf<Segment>()
    for (seg in doc.segments) {
        if (seg !is Segment.Prose) {
            out += seg
            continue
        }
        val raw = seg.raw
        var pos = 0
        while (pos < raw.length) {
            val sep = raw.indexOf("\n\n", pos)
            val end = if (sep < 0) raw.length else sep + 2
            val slice = raw.substring(pos, end)
            if (slice.isNotBlank() || out.isEmpty()) {
                out += Segment.Prose(seg.start + pos, seg.start + end, slice)
            }
            pos = end
        }
        if (raw.endsWith("\n\n")) {
            out += Segment.Prose(seg.endExclusive, seg.endExclusive, "")
        }
    }
    return out
}

/**
 * Aplica una edición sobre el bloque [idx] en modo Bloques.
 * Si el texto editado contiene `\n\n`, calcula el nuevo bloque donde quedó el sufijo
 * para transferir el foco y evitar que el bloque anterior siga duplicando texto.
 */
internal fun applyBlocksProseEdit(
    doc: EditorDocument,
    segments: List<Segment>,
    idx: Int,
    edited: String,
): BlocksProseEdit {
    val seg = segments.getOrNull(idx) ?: return BlocksProseEdit(edited, null, null)
    val hasPrevSpecial = idx > 0 && segments[idx - 1] !is Segment.Prose
    val prevIsCallout = idx > 0 && segments[idx - 1] is Segment.Callout
    val hasNext = idx < segments.lastIndex
    val restored = ProseBoundary.restorePreserving(seg.raw, edited, hasPrevSpecial, hasNext, prevIsCallout)
    val nextMd = doc.markdown.replaceRange(seg.start, seg.endExclusive, restored)
    if (!edited.contains("\n\n")) {
        return BlocksProseEdit(nextMd, null, null)
    }
    val tail = edited.substringAfterLast("\n\n")
    val nextSegments = splitSegmentsForBlocks(MarkdownCodec.parse(nextMd))
    val targetIdx = (idx + 1).coerceIn(0, (nextSegments.size - 1).coerceAtLeast(0))
    return BlocksProseEdit(nextMd, targetIdx, tail.length)
}

/**
 * Fila con manita para arrastrar y botones Subir / Bajar / Borrar (sin robar foco)
 * para el modo Bloques (`showBlockHandles = true`).
 */
@Composable
internal fun BlockHandleRow(
    blockKey: Any,
    active: Boolean,
    dragOffsetY: Float,
    onHeight: (Int) -> Unit,
    onDragStart: () -> Unit,
    onDragBy: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = Yg.c
    val rowSrc = remember { MutableInteractionSource() }
    val rowHovered by rowSrc.collectIsHoveredAsState()
    val noFocus = Modifier.focusProperties { canFocus = false }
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
                .pointerInput(blockKey) {
                    detectDragGestures(
                        onDragStart = { onDragStart() },
                        onDrag = { change, amount ->
                            change.consume()
                            onDragBy(amount.y)
                        },
                        onDragEnd = { onDragEnd() },
                        onDragCancel = { onDragEnd() },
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
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            YIconButton(Icons.Outlined.KeyboardArrowUp, "Subir bloque", onMoveUp, noFocus)
            YIconButton(Icons.Outlined.KeyboardArrowDown, "Bajar bloque", onMoveDown, noFocus)
            YIconButton(Icons.Outlined.Close, "Borrar bloque", onDelete, noFocus)
        }
    }
}
