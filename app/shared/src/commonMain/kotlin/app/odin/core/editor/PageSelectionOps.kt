package app.odin.core.editor

/**
 * Operaciones sobre una selección que cruza una o varias piezas del documento.
 * - `safeCut` / `safeDelete`: si el rango corta parcialmente una tabla o callout, expande
 *   el rango al bloque completo para nunca dejar tablas GFM rotas ni `^b-xxxx` huérfano.
 * - `safeWrapSelection`: aplica formato (`**`, `*`, `~~`) solo dentro del texto de prosa
 *   y del cuerpo de los callouts, sin envolver `|`, `| --- |`, `> [!tipo]` ni `^b-xxxx`.
 * - `toPlainText`: convierte Markdown a texto plano para portapapeles.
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

    /** Expande una selección para no cortar parcialmente tablas ni callouts (red de seguridad). */
    fun expandToSafeBlocks(doc: EditorDocument, selection: EditorSelection): EditorSelection {
        var s = selection.start.coerceIn(0, doc.markdown.length)
        var e = selection.end.coerceIn(s, doc.markdown.length)
        for (idx in touchedSegments(doc, selection)) {
            val seg = doc.segments[idx]
            if (seg is Segment.Table || seg is Segment.Callout || seg is Segment.Image || seg is Segment.CodeBlock) {
                s = minOf(s, seg.start)
                e = maxOf(e, seg.endExclusive)
            }
        }
        return EditorSelection(s, e)
    }

    /** Corta el rango global devolviendo el texto cortado y la transacción para aplicarlo. */
    fun cut(doc: EditorDocument, selection: EditorSelection, nowMs: Long = 0L): Pair<String, Transaction> {
        val s = selection.start.coerceIn(0, doc.markdown.length)
        val e = selection.end.coerceIn(s, doc.markdown.length)
        val cutText = doc.markdown.substring(s, e)
        val cs = ChangeSet.single(doc.markdown.length, s, e, "")
        return cutText to Transaction(cs, EditorSelection(s, s), userEvent = "delete.cut", timestampMs = nowMs)
    }

    /** Corte seguro: expande tablas/callouts parcialmente tocados para no dejar Markdown roto. */
    fun safeCut(doc: EditorDocument, selection: EditorSelection, nowMs: Long = 0L): Pair<String, Transaction> =
        cut(doc, expandToSafeBlocks(doc, selection), nowMs)

    /** Borrado seguro: igual que [safeCut] pero descarta el texto. */
    fun safeDelete(doc: EditorDocument, selection: EditorSelection, nowMs: Long = 0L): Transaction =
        safeCut(doc, selection, nowMs).second

    /** Aplica `**`, `*` o `~~` sobre un rango que puede cruzar múltiples piezas. */
    fun wrapSelection(doc: EditorDocument, selection: EditorSelection, mark: String, nowMs: Long = 0L): Transaction {
        val s = selection.start.coerceIn(0, doc.markdown.length)
        val e = selection.end.coerceIn(s, doc.markdown.length)
        val (updated, nextSel) = ProseEditing.toggleWrap(doc.markdown, s, e, mark)
        val cs = ChangeSet.diff(doc.markdown, updated)
        return Transaction(cs, nextSel, userEvent = "input.format", timestampMs = nowMs)
    }

    /**
     * Formato seguro multi-pieza: solo envuelve texto en segmentos `Prose` y el cuerpo
     * de segmentos `Callout`, dejando intactas tablas (`| --- |`), encabezados `> [!tipo]` e ids `^b-`.
     */
    fun safeWrapSelection(doc: EditorDocument, selection: EditorSelection, mark: String, nowMs: Long = 0L): Transaction {
        val s = selection.start.coerceIn(0, doc.markdown.length)
        val e = selection.end.coerceIn(s, doc.markdown.length)
        val touched = touchedSegments(doc, EditorSelection(s, e))
        var result = doc.markdown
        for (idx in touched.asReversed()) {
            val seg = doc.segments[idx]
            when (seg) {
                is Segment.Prose -> {
                    val ls = maxOf(s, seg.start) - seg.start
                    val le = minOf(e, seg.endExclusive) - seg.start
                    if (le > ls) {
                        val sub = seg.raw.substring(ls, le)
                        val trimmed = sub.trim()
                        if (trimmed.isNotEmpty()) {
                            val padStart = sub.indexOf(trimmed)
                            val padEnd = padStart + trimmed.length
                            val (wrapped, _) = ProseEditing.toggleWrap(seg.raw, ls + padStart, ls + padEnd, mark)
                            result = result.replaceRange(seg.start, seg.endExclusive, wrapped)
                        }
                    }
                }
                is Segment.Callout -> if (seg.body.isNotBlank()) {
                    val (wrappedBody, _) = ProseEditing.toggleWrap(seg.body, 0, seg.body.length, mark)
                    val newRaw = MarkdownCodec.serializeCallout(seg.kind, seg.tag, seg.title, wrappedBody, seg.blockId, seg.fold)
                    result = result.replaceRange(seg.start, seg.endExclusive, newRaw)
                }
                else -> Unit // No romper tablas, imágenes ni bloques de código.
            }
        }
        val cs = ChangeSet.diff(doc.markdown, result)
        return Transaction(cs, EditorSelection(s, e), userEvent = "input.format", timestampMs = nowMs)
    }

    /** Pega Markdown en `[selection.start, selection.end)` y lo re-parsea en piezas. */
    fun paste(doc: EditorDocument, selection: EditorSelection, pasted: String, nowMs: Long = 0L): Transaction {
        val s = selection.start.coerceIn(0, doc.markdown.length)
        val e = selection.end.coerceIn(s, doc.markdown.length)
        val cs = ChangeSet.single(doc.markdown.length, s, e, pasted)
        val endPos = s + pasted.length
        return Transaction(cs, EditorSelection(endPos, endPos), userEvent = "input.paste", timestampMs = nowMs)
    }

    /** Convierte Markdown a texto plano limpio para el portapapeles. */
    fun toPlainText(markdown: String): String = markdown
        .replace(Regex("[ \t]+\\^b-[A-Za-z0-9]+"), "")
        .replace(Regex("@\\[([^\\]]+)]\\([^)]+\\)"), "@$1")
        .replace(Regex("(?m)^> ?\\[![^\\]]+][+-]? ?"), "")
        .replace(Regex("(?m)^> ?"), "")
        .replace(Regex("(?m)^#{1,6} "), "")
        .replace(Regex("\\*\\*|~~|`"), "")
        .replace(Regex("(?m)^\\| ?(:?-{3,}:? ?\\|)+$"), "")
        .replace(Regex("(?m)^\\| ?| ?\\|$"), "")
        .replace(" | ", "\t")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
}
