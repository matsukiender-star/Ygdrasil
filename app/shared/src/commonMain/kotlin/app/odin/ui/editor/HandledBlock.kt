package app.odin.ui.editor

import androidx.compose.runtime.Composable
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
    val heights = mutableStateMapOf<Int, Int>()
    /** Texto del que salió el último cambio: hasta que se dibuje el nuevo, las alturas son viejas y no se vuelve a mover. */
    var movedFrom: String? = null
}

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
    content: @Composable () -> Unit,
) {
    val seg = segments[idx]
    BlockHandleRow(
        active = active,
        dragOffsetY = if (drag.idx == idx) drag.dy else 0f,
        onHeight = { drag.heights[idx] = it },
        onDragStart = { drag.idx = idx; drag.dy = 0f; drag.movedFrom = null },
        onDragBy = { dy ->
            val cur = drag.idx ?: return@BlockHandleRow
            drag.dy += dy
            val neighbor = if (drag.dy > 0) cur + 1 else cur - 1
            val neighborH = (drag.heights[neighbor] ?: 0).toFloat()
            if (markdown != drag.movedFrom && neighbor in segments.indices && neighborH > 0f && kotlin.math.abs(drag.dy) > neighborH / 2f) {
                val delta = if (drag.dy > 0) 1 else -1
                moveBlockAtOffset(markdown, segments[cur].start, delta)?.let {
                    drag.movedFrom = markdown
                    onApply(it, "move.block")
                    drag.idx = neighbor
                    drag.dy -= delta * neighborH
                }
            }
        },
        onDragEnd = { drag.idx = null; drag.dy = 0f },
        onAddBelow = onAddBelow,
        onMoveUp = { moveBlockAtOffset(markdown, seg.start, -1)?.let { onApply(it, "move.block") } },
        onMoveDown = { moveBlockAtOffset(markdown, seg.start, 1)?.let { onApply(it, "move.block") } },
        onDelete = { deleteBlockAtOffset(markdown, seg.start)?.let { onApply(it, "delete.block") } ?: onDeleteSegment() },
        content = content,
    )
}
