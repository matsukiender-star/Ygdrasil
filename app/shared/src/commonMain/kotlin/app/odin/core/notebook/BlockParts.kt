package app.odin.core.notebook

import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.Segment

/** Un trozo del cuerpo en modo Bloques con su id fijo. Los textos concatenados son el cuerpo exacto. */
data class BlockPart(val id: Int, val text: String)

object BlockParts {
    /**
     * Parte [body] en bloques independientes usando [MarkdownCodec]:
     * callouts, tablas, imágenes y bloques de código quedan cada uno en su propio bloque;
     * la prosa se divide por párrafos (`\n\n`) preservando el texto exacto.
     */
    fun splitIntoBlocks(body: String, nextId: () -> Int): List<BlockPart> {
        if (body.isEmpty()) return emptyList()
        val doc = MarkdownCodec.parse(body)
        val out = mutableListOf<BlockPart>()
        for (seg in doc.segments) {
            if (seg is Segment.Prose) {
                var pos = 0
                val raw = seg.raw
                while (pos < raw.length) {
                    val sep = raw.indexOf("\n\n", pos)
                    if (sep < 0) {
                        out += BlockPart(nextId(), raw.substring(pos))
                        break
                    }
                    var end = sep + 2
                    while (end < raw.length && raw[end] == '\n') end++
                    val chunk = raw.substring(pos, end)
                    if (chunk.isNotEmpty()) out += BlockPart(nextId(), chunk)
                    pos = end
                }
            } else {
                out += BlockPart(nextId(), seg.raw)
            }
        }
        return out
    }

    /** Solo re-adjunta `^b-xxxx` si el bloque sigue siendo un callout no vacío. */
    fun rebuildEditedBlock(draft: String, tailId: String?): String {
        if (tailId == null || draft.isBlank()) return draft
        val first = Blocks.parse(draft).firstOrNull()
        return if (first is Block.Callout) draft.trimEnd() + " ^" + tailId else draft
    }

    /** Quita bloques vacíos (salvo [keepId]) y deja `\n\n` limpio entre bloques, preservando `\n` final. */
    fun reflowParts(
        list: List<BlockPart>,
        keepId: Int?,
        preserveTrailingNewline: Boolean = list.lastOrNull()?.text?.endsWith('\n') == true,
    ): List<BlockPart> {
        val keep = list.filter { it.text.isNotBlank() || it.id == keepId }
        return keep.mapIndexed { i, p ->
            val suffix = when {
                i < keep.lastIndex -> "\n\n"
                preserveTrailingNewline -> "\n"
                else -> ""
            }
            p.copy(text = p.text.trim('\n') + suffix)
        }
    }

    fun deletePart(list: List<BlockPart>, id: Int): List<BlockPart> =
        reflowParts(list.filterNot { it.id == id }, keepId = null)

    fun movePart(list: List<BlockPart>, id: Int, delta: Int): List<BlockPart>? {
        val hadTrailingNewline = list.lastOrNull()?.text?.endsWith('\n') == true
        val clean = reflowParts(list, keepId = id, preserveTrailingNewline = hadTrailingNewline).toMutableList()
        val k = clean.indexOfFirst { it.id == id }
        val j = k + delta
        if (k < 0 || j !in clean.indices) return null
        val tmp = clean[k]
        clean[k] = clean[j]
        clean[j] = tmp
        return reflowParts(clean, keepId = id, preserveTrailingNewline = hadTrailingNewline)
    }
}
