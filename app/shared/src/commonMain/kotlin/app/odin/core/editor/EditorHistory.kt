package app.odin.core.editor

/**
 * Historial de deshacer/rehacer de toda la página basado en [Transaction] y [ChangeSet.invert].
 * Agrupa escritura seguida dentro de [coalesceMs] (por defecto 500 ms).
 */
class EditorHistory(
    private val coalesceMs: Long = 500L,
    private val maxEntries: Int = 500,
) {
    private data class Entry(
        val forward: ChangeSet,
        val inverse: ChangeSet,
        val beforeSelection: EditorSelection?,
        val afterSelection: EditorSelection?,
        val userEvent: String?,
        val timestampMs: Long,
    )

    private val undoStack = ArrayDeque<Entry>()
    private val redoStack = ArrayDeque<Entry>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val undoSize: Int get() = undoStack.size

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }

    /**
     * Registra una edición ya verificada: [beforeDoc] -> [afterDoc].
     * Si [userEvent] es `"input.type"` y ocurrió dentro de [coalesceMs], se agrupa con la entrada anterior.
     */
    fun record(
        beforeDoc: String,
        afterDoc: String,
        beforeSelection: EditorSelection? = null,
        afterSelection: EditorSelection? = null,
        userEvent: String? = "input.type",
        timestampMs: Long = 0L,
    ) {
        if (beforeDoc == afterDoc) return
        val fwd = ChangeSet.diff(beforeDoc, afterDoc)
        val inv = fwd.invert(beforeDoc)
        val prev = undoStack.lastOrNull()
        val canMerge = prev != null &&
            userEvent == "input.type" &&
            prev.userEvent == "input.type" &&
            timestampMs - prev.timestampMs in 0..coalesceMs

        if (canMerge) {
            val origBefore = prev.inverse.apply(beforeDoc)
            val mergedFwd = ChangeSet.diff(origBefore, afterDoc)
            val mergedInv = mergedFwd.invert(origBefore)
            undoStack.removeLast()
            undoStack.addLast(
                Entry(mergedFwd, mergedInv, prev.beforeSelection, afterSelection, userEvent, timestampMs)
            )
        } else {
            undoStack.addLast(Entry(fwd, inv, beforeSelection, afterSelection, userEvent, timestampMs))
            while (undoStack.size > maxEntries) undoStack.removeFirst()
        }
        redoStack.clear()
    }

    fun undo(currentDoc: String): Pair<String, EditorSelection?>? {
        val entry = undoStack.removeLastOrNull() ?: return null
        val prevDoc = entry.inverse.apply(currentDoc)
        redoStack.addLast(entry)
        return prevDoc to entry.beforeSelection
    }

    fun redo(currentDoc: String): Pair<String, EditorSelection?>? {
        val entry = redoStack.removeLastOrNull() ?: return null
        val nextDoc = entry.forward.apply(currentDoc)
        undoStack.addLast(entry)
        return nextDoc to entry.afterSelection
    }

    /**
     * Reajusta las pilas de deshacer/rehacer cuando llega un cambio externo
     * (por ejemplo, `Blocks.ensureIds` agregando ` ^b-xxxx` al guardar),
     * para que `undo()` nunca deshaga en un offset desplazado ni deje ids sueltos.
     */
    fun rebaseExternal(beforeExternal: String, afterExternal: String) {
        if (beforeExternal == afterExternal) return
        val ext = ChangeSet.diff(beforeExternal, afterExternal)
        fun rebaseChangeSet(cs: ChangeSet): ChangeSet {
            val mapped = cs.changes.map { ch ->
                val from = ext.mapPos(ch.from, assoc = -1)
                val to = maxOf(from, ext.mapPos(ch.to, assoc = -1))
                ch.copy(from = from, to = to)
            }
            return ChangeSet(mapped, ext.newLength)
        }
        fun rebaseEntry(e: Entry): Entry = e.copy(
            forward = rebaseChangeSet(e.forward),
            inverse = rebaseChangeSet(e.inverse),
            beforeSelection = e.beforeSelection?.map(ext, assoc = -1),
            afterSelection = e.afterSelection?.map(ext, assoc = -1),
        )
        val newUndo = undoStack.map(::rebaseEntry)
        val newRedo = redoStack.map(::rebaseEntry)
        undoStack.clear()
        undoStack.addAll(newUndo)
        redoStack.clear()
        redoStack.addAll(newRedo)
    }
}
