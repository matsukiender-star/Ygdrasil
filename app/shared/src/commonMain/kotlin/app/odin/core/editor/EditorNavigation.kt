package app.odin.core.editor

/** Posición lógica del foco dentro de un [EditorDocument]. */
data class PieceCursor(
    val segmentIndex: Int,
    val offsetInSegment: Int = 0,
    val preferredColumn: Int = 0,
    val selectedSegment: Boolean = false,
)

/** Resultado de una acción de navegación (`↑`/`↓`/`←`/`→`, `Backspace`, `Delete`). */
sealed interface NavResult {
    /** No se salió del segmento; el campo nativo maneja la tecla. */
    data object Unhandled : NavResult

    /** Mover el foco a [cursor] (otra pieza o la misma marcada como seleccionada). */
    data class Move(val cursor: PieceCursor) : NavResult

    /** Eliminar un segmento completo (segundo Backspace/Delete sobre pieza seleccionada). */
    data class DeleteSegment(val index: Int, val nextCursor: PieceCursor) : NavResult

    /** Unir dos segmentos de prosa contiguos al pulsar Backspace al inicio del segundo. */
    data class MergeProse(val firstIndex: Int, val secondIndex: Int, val joinOffset: Int) : NavResult
}

/**
 * Navegación pura entre piezas de un [EditorDocument].
 * - `Backspace` al inicio de una pieza tras una pieza especial: 1º selecciona, 2º borra.
 * - `Delete` al final de una pieza antes de una pieza especial: igual hacia adelante.
 * - `Backspace` entre dos párrafos los une.
 * - Flechas `↑`/`↓`/`←`/`→` mantienen la columna aproximada al saltar.
 */
object EditorNavigation {
    fun moveLeft(doc: EditorDocument, cursor: PieceCursor): NavResult {
        val seg = doc.segments.getOrNull(cursor.segmentIndex) ?: return NavResult.Unhandled
        if (cursor.selectedSegment) {
            return NavResult.Move(cursor.copy(selectedSegment = false, offsetInSegment = 0))
        }
        if (cursor.offsetInSegment > 0) return NavResult.Unhandled
        if (cursor.segmentIndex == 0) return NavResult.Unhandled
        val prevIdx = cursor.segmentIndex - 1
        val prev = doc.segments[prevIdx]
        return NavResult.Move(PieceCursor(prevIdx, prev.length, columnOfEnd(prev.raw)))
    }

    fun moveRight(doc: EditorDocument, cursor: PieceCursor): NavResult {
        val seg = doc.segments.getOrNull(cursor.segmentIndex) ?: return NavResult.Unhandled
        if (cursor.selectedSegment) {
            return NavResult.Move(cursor.copy(selectedSegment = false, offsetInSegment = seg.length))
        }
        if (cursor.offsetInSegment < seg.length) return NavResult.Unhandled
        if (cursor.segmentIndex >= doc.segments.lastIndex) return NavResult.Unhandled
        val nextIdx = cursor.segmentIndex + 1
        return NavResult.Move(PieceCursor(nextIdx, 0, 0))
    }

    fun moveUp(doc: EditorDocument, cursor: PieceCursor): NavResult {
        val seg = doc.segments.getOrNull(cursor.segmentIndex) ?: return NavResult.Unhandled
        val inFirstLine = seg.raw.indexOf('\n') < 0 || cursor.offsetInSegment <= seg.raw.indexOf('\n')
        if (!inFirstLine && !cursor.selectedSegment) return NavResult.Unhandled
        if (cursor.segmentIndex == 0) return NavResult.Unhandled
        val prevIdx = cursor.segmentIndex - 1
        val prev = doc.segments[prevIdx]
        val col = if (cursor.preferredColumn > 0) cursor.preferredColumn else cursor.offsetInSegment
        val offset = offsetInLastLine(prev.raw, col)
        return NavResult.Move(PieceCursor(prevIdx, offset, col))
    }

    fun moveDown(doc: EditorDocument, cursor: PieceCursor): NavResult {
        val seg = doc.segments.getOrNull(cursor.segmentIndex) ?: return NavResult.Unhandled
        val lastNl = seg.raw.lastIndexOf('\n')
        val inLastLine = lastNl < 0 || cursor.offsetInSegment > lastNl
        if (!inLastLine && !cursor.selectedSegment) return NavResult.Unhandled
        if (cursor.segmentIndex >= doc.segments.lastIndex) return NavResult.Unhandled
        val nextIdx = cursor.segmentIndex + 1
        val next = doc.segments[nextIdx]
        val col = if (cursor.preferredColumn > 0) cursor.preferredColumn else columnAt(seg.raw, cursor.offsetInSegment)
        val offset = offsetInFirstLine(next.raw, col)
        return NavResult.Move(PieceCursor(nextIdx, offset, col))
    }

    fun backspaceAtStart(doc: EditorDocument, cursor: PieceCursor): NavResult {
        if (cursor.selectedSegment) {
            val prevIdx = (cursor.segmentIndex - 1).coerceAtLeast(0)
            val prevLen = if (cursor.segmentIndex > 0) doc.segments[prevIdx].length else 0
            return NavResult.DeleteSegment(cursor.segmentIndex, PieceCursor(prevIdx, prevLen))
        }
        if (cursor.offsetInSegment > 0 || cursor.segmentIndex == 0) return NavResult.Unhandled
        val cur = doc.segments[cursor.segmentIndex]
        val prevIdx = cursor.segmentIndex - 1
        val prev = doc.segments[prevIdx]
        return if (cur is Segment.Prose && prev is Segment.Prose) {
            NavResult.MergeProse(prevIdx, cursor.segmentIndex, prev.length)
        } else {
            NavResult.Move(PieceCursor(prevIdx, 0, 0, selectedSegment = true))
        }
    }

    fun deleteAtEnd(doc: EditorDocument, cursor: PieceCursor): NavResult {
        val cur = doc.segments.getOrNull(cursor.segmentIndex) ?: return NavResult.Unhandled
        if (cursor.selectedSegment) {
            val nextIdx = cursor.segmentIndex.coerceAtMost((doc.segments.size - 2).coerceAtLeast(0))
            return NavResult.DeleteSegment(cursor.segmentIndex, PieceCursor(nextIdx, 0))
        }
        if (cursor.offsetInSegment < cur.length || cursor.segmentIndex >= doc.segments.lastIndex) return NavResult.Unhandled
        val nextIdx = cursor.segmentIndex + 1
        val next = doc.segments[nextIdx]
        return if (cur is Segment.Prose && next is Segment.Prose) {
            NavResult.MergeProse(cursor.segmentIndex, nextIdx, cur.length)
        } else {
            NavResult.Move(PieceCursor(nextIdx, 0, 0, selectedSegment = true))
        }
    }

    private fun columnAt(text: String, offset: Int): Int {
        val clamped = offset.coerceIn(0, text.length)
        val ls = if (clamped == 0) 0 else text.lastIndexOf('\n', clamped - 1) + 1
        return clamped - ls
    }

    private fun columnOfEnd(text: String): Int = columnAt(text, text.length)

    private fun offsetInFirstLine(text: String, col: Int): Int {
        val nl = text.indexOf('\n').let { if (it < 0) text.length else it }
        return col.coerceIn(0, nl)
    }

    private fun offsetInLastLine(text: String, col: Int): Int {
        val ls = text.lastIndexOf('\n') + 1
        return (ls + col).coerceIn(ls, text.length)
    }
}
