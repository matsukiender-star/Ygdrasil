package app.odin.ui.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.odin.core.editor.Segment

/** Bloque que se arrastra por su manita: cuál es, cuánto se movió y la altura de cada bloque para saber cuándo cruza. */
internal class BlockDragState {
    var idx by mutableStateOf<Int?>(null)
    var dy by mutableFloatStateOf(0f)
    /** Fila donde empezó el gesto: si desaparece a medio arrastre, el gesto muere con ella y hay que soltar el bloque. */
    var row: Int? = null
    val heights = mutableStateMapOf<Int, Int>()
    /** Texto del que salió el último cambio: hasta que se dibuje el nuevo, las alturas son viejas y no se vuelve a mover. */
    var movedFrom: String? = null

    fun drop() { idx = null; dy = 0f; row = null }
}

/** El bloque recién abierto con «+» o Enter Enter: todavía no existe en el Markdown y su lugar es el final del de arriba. */
private val Segment.isPending get() = start == endExclusive

/**
 * Un bloque del modo Bloques con su fila de manita, Subir, Bajar y Borrar. Al arrastrar más de media altura del vecino,
 * el bloque cambia de lugar con él en el Markdown. [onApply] recibe el Markdown nuevo y el tipo de cambio para el historial.
 */
@Composable
internal fun HandledBlock(
    drag: BlockDragState,
    idx: Int,
    segments: List<Segment>,
    markdown: String,
    active: Boolean,
    onApply: (String, String) -> Unit,
    onDeleteSegment: () -> Unit,
    onAddBelow: () -> Unit,
    onDiscardPending: () -> Unit,
    content: @Composable () -> Unit,
) {
    val seg = segments[idx]
    DisposableEffect(drag, idx) { onDispose { if (drag.row == idx) drag.drop() } }
    BlockHandleRow(
        active = active,
        pending = seg.isPending,
        dragOffsetY = if (drag.idx == idx) drag.dy else 0f,
        onHeight = { drag.heights[idx] = it },
        onDragStart = { if (!seg.isPending) { drag.idx = idx; drag.dy = 0f; drag.row = idx; drag.movedFrom = null } },
        onDragBy = { dy ->
            val cur = drag.idx ?: return@BlockHandleRow
            drag.dy += dy
            val delta = if (drag.dy > 0) 1 else -1
            // Un bloque pendiente en medio se brinca, y se va con el cambio: los de abajo suben un lugar.
            val skip = segments.getOrNull(cur + delta)?.isPending == true
            val neighbor = cur + if (skip) delta * 2 else delta
            val skipH = if (skip) (drag.heights[cur + delta] ?: 0).toFloat() else 0f
            val neighborH = (drag.heights[neighbor] ?: 0).toFloat()
            if (markdown != drag.movedFrom && neighbor in segments.indices && neighborH > 0f && kotlin.math.abs(drag.dy) > skipH + neighborH / 2f) {
                moveBlockAtOffset(markdown, segments[cur].start, delta)?.let {
                    drag.movedFrom = markdown
                    onApply(it, "move.block")
                    drag.idx = neighbor - segments.take(neighbor).count { s -> s.isPending }
                    drag.dy -= delta * (skipH + neighborH)
                }
            }
        },
        onDragEnd = { drag.drop() },
        onAddBelow = onAddBelow,
        onMoveUp = { moveBlockAtOffset(markdown, seg.start, -1)?.let { onApply(it, "move.block") } },
        onMoveDown = { moveBlockAtOffset(markdown, seg.start, 1)?.let { onApply(it, "move.block") } },
        onDelete = { if (seg.isPending) onDiscardPending() else deleteBlockAtOffset(markdown, seg.start)?.let { onApply(it, "delete.block") } ?: onDeleteSegment() },
        content = content,
    )
}
