package app.odin.core.editor

/**
 * Operaciones sobre una selección que cruza una o varias piezas del documento.
 * El Markdown es la fuente de verdad: copiar, cortar, borrar y dar formato operan
 * sobre el rango global `[sel.start, sel.end)`.
 */
object PageSelectionOps {
    fun copyMarkdown(doc: EditorDocument, selection: EditorSelection): String {
        val s = selection.start.coerceIn(0, doc.markdown.length)
        val e = selection.end.coerceIn(s, doc.markdown.length)
        return doc.markdown.substring(s, e)
    }

    /** Índices de los segmentos que se cruzan con [selection] (red de seguridad tipo Notion). */
    fun touchedSegments(doc: EditorDocument, selection: EditorSelection): List<Int> {
        val s = selection.start
        val e = selection.end
        return doc.segments.mapIndexedNotNull { idx, seg ->
            if (seg.endExclusive > s && seg.start < e) idx else null
        }
    }

    /** Corta el rango global devolviendo el texto cortado y la transacción para aplicarlo. */
    fun cut(doc: EditorDocument, selection: EditorSelection, nowMs: Long = 0L): Pair<String, Transaction> {
        val s = selection.start.coerceIn(0, doc.markdown.length)
        val e = selection.end.coerceIn(s, doc.markdown.length)
        val cutText = doc.markdown.substring(s, e)
        val cs = ChangeSet.single(doc.markdown.length, s, e, "")
        return cutText to Transaction(cs, EditorSelection(s, s), userEvent = "delete.cut", timestampMs = nowMs)
    }

    /** Aplica `**`, `*` o `~~` sobre un rango que puede cruzar múltiples piezas. */
    fun wrapSelection(doc: EditorDocument, selection: EditorSelection, mark: String, nowMs: Long = 0L): Transaction {
        val s = selection.start.coerceIn(0, doc.markdown.length)
        val e = selection.end.coerceIn(s, doc.markdown.length)
        val (updated, nextSel) = ProseEditing.toggleWrap(doc.markdown, s, e, mark)
        val cs = ChangeSet.diff(doc.markdown, updated)
        return Transaction(cs, nextSel, userEvent = "input.format", timestampMs = nowMs)
    }

    /** Pega Markdown en `[selection.start, selection.end)` y lo re-parsea en piezas. */
    fun paste(doc: EditorDocument, selection: EditorSelection, pasted: String, nowMs: Long = 0L): Transaction {
        val s = selection.start.coerceIn(0, doc.markdown.length)
        val e = selection.end.coerceIn(s, doc.markdown.length)
        val cs = ChangeSet.single(doc.markdown.length, s, e, pasted)
        val endPos = s + pasted.length
        return Transaction(cs, EditorSelection(endPos, endPos), userEvent = "input.paste", timestampMs = nowMs)
    }
}
