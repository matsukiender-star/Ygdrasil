package app.odin.core.editor

/**
 * Separa los saltos estructurales que rodean a un bloque especial (`Callout`, `Table`, `Image`, `CodeBlock`)
 * del texto editable de una pieza `Segment.Prose`, evitando:
 * 1. Espacios vacíos gigantes entre bloques.
 * 2. Que escribir antes o después de un bloque se pegue a `> [!` o `|` y lo desarme.
 * 3. Convertir saltos simples (`\n`) en dobles (`\n\n`) sin que el usuario lo pida.
 */
object ProseBoundary {
    fun leadingStripLength(raw: String, hasPrevSpecial: Boolean): Int {
        if (!hasPrevSpecial) return 0
        return when {
            raw.startsWith("\n\n") -> 2
            raw.startsWith("\n") -> 1
            else -> 0
        }
    }

    fun trailingStripLength(raw: String, hasNextSpecial: Boolean): Int {
        if (!hasNextSpecial) return 0
        return when {
            raw.endsWith("\n\n") -> 2
            raw.endsWith("\n") -> 1
            else -> 0
        }
    }

    fun strip(raw: String, hasPrevSpecial: Boolean, hasNextSpecial: Boolean): String {
        val lead = leadingStripLength(raw, hasPrevSpecial)
        val trail = trailingStripLength(raw, hasNextSpecial)
        if (lead + trail >= raw.length) return ""
        return raw.substring(lead, raw.length - trail)
    }

    fun restore(edited: String, hasPrevSpecial: Boolean, hasNextSpecial: Boolean): String {
        if (edited.isEmpty()) {
            return if (hasPrevSpecial || hasNextSpecial) "\n\n" else ""
        }
        val prefix = if (hasPrevSpecial) "\n\n" else ""
        val suffix = if (hasNextSpecial) "\n\n" else ""
        return prefix + edited + suffix
    }

    /** Conserva la cantidad de saltos (`\n` vs `\n\n`) que tenía [originalRaw] en cada borde.
     *  Si [prevIsCallout] es true y [edited] no está vacío, garantiza siempre `\n\n` para evitar
     *  continuación perezosa de la cita en Obsidian/CommonMark. */
    fun restorePreserving(
        originalRaw: String,
        edited: String,
        hasPrevSpecial: Boolean,
        hasNextSpecial: Boolean,
        prevIsCallout: Boolean = false,
    ): String {
        // Párrafo vaciado (borrar o cortar todo): queda solo la separación con sus vecinos. Antes regresaba el
        // texto original, así que borrar un párrafo completo no hacía nada.
        if (edited.isEmpty()) return if (hasPrevSpecial || hasNextSpecial) "\n\n" else ""
        val lead = leadingStripLength(originalRaw, hasPrevSpecial)
        val trail = trailingStripLength(originalRaw, hasNextSpecial)
        val prefix = when {
            !hasPrevSpecial -> ""
            prevIsCallout -> "\n\n"
            else -> "\n".repeat(if (lead > 0) lead else 2)
        }
        val suffix = if (hasNextSpecial) "\n".repeat(if (trail > 0) trail else 2) else ""
        return prefix + edited + suffix
    }

    /**
     * Remapea `cursor` y `activeSelection` (locales al `display` de su segmento)
     * a través de un cambio externo (`Ctrl+Z` de la app o inyección de `^b-xxxx` al guardar).
     * Convierte local -> global en [prevDoc], aplica [ChangeSet.diff], busca el nuevo
     * segmento en [nextDoc] y convierte global -> local en su `display`.
     */
    fun remapAfterExternalEdit(
        prevDoc: EditorDocument,
        nextDoc: EditorDocument,
        cursor: PieceCursor,
        activeSelection: EditorSelection,
    ): Pair<PieceCursor, EditorSelection> {
        if (nextDoc.segments.isEmpty()) return PieceCursor(0, 0) to EditorSelection(0, 0)

        val prevSeg = prevDoc.segments.getOrNull(cursor.segmentIndex)
        val globalStart: Int
        val globalEnd: Int
        if (prevSeg != null) {
            val hasPrev = cursor.segmentIndex > 0 && prevDoc.segments[cursor.segmentIndex - 1] !is Segment.Prose
            val lead = if (prevSeg is Segment.Prose) leadingStripLength(prevSeg.raw, hasPrev) else 0
            globalStart = (prevSeg.start + lead + activeSelection.start).coerceIn(0, prevDoc.markdown.length)
            globalEnd = (prevSeg.start + lead + activeSelection.end).coerceIn(globalStart, prevDoc.markdown.length)
        } else {
            globalStart = 0
            globalEnd = 0
        }

        val diff = ChangeSet.diff(prevDoc.markdown, nextDoc.markdown)
        val newGlobalStart = diff.mapPos(globalStart, assoc = -1)
        val newGlobalEnd = diff.mapPos(globalEnd, assoc = 1).coerceAtLeast(newGlobalStart)
        val newIdx = nextDoc.segmentIndexAt(newGlobalEnd).coerceIn(0, nextDoc.segments.lastIndex)
        val newSeg = nextDoc.segments[newIdx]
        val newHasPrev = newIdx > 0 && nextDoc.segments[newIdx - 1] !is Segment.Prose
        val newHasNext = newIdx < nextDoc.segments.lastIndex && nextDoc.segments[newIdx + 1] !is Segment.Prose
        val newLead = if (newSeg is Segment.Prose) leadingStripLength(newSeg.raw, newHasPrev) else 0
        val newDisplayLen = if (newSeg is Segment.Prose) strip(newSeg.raw, newHasPrev, newHasNext).length else newSeg.length
        val localStart = (newGlobalStart - newSeg.start - newLead).coerceIn(0, newDisplayLen)
        val localEnd = (newGlobalEnd - newSeg.start - newLead).coerceIn(localStart, newDisplayLen)
        return PieceCursor(newIdx, localEnd) to EditorSelection(localStart, localEnd)
    }
}
