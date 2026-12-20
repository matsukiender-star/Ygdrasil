package app.odin.core.editor

import app.odin.core.notebook.CalloutKind

/**
 * Parser y serializador Markdown lossless.
 * Garantiza `serialize(parse(md)) == md` para cualquier entrada válida o arbitraria.
 * Los callouts de CD se normalizan siempre al escribir como `> [!cd] 15 Percepción`
 * (nunca `> [!cd 15 Percepción]`) y preservan el id `^b-xxxx`.
 */
object MarkdownCodec {
    private val CALLOUT_HEAD = Regex("^> ?\\[!([^\\]]+)]([+-]?)(.*)$")
    private val ID_TAIL = Regex("[ \t]+\\^(b-[A-Za-z0-9]+)[ \t]*$")
    private val CHECK_TAG = Regex("^cd[ \t]+(\\d+[ \t]+.+)$", RegexOption.IGNORE_CASE)
    private val IMAGE_LINE = Regex("^!\\[([^\\]]*)]\\(([^)\\n]+)\\)[ \t]*$")
    private val IMAGE_WIDTH = Regex("^(.*)\\|(\\d+)$")
    private val FENCE_OPEN = Regex("^(`{3,}|~{3,})(.*)$")
    private val ALIGN_CELL = Regex("^:?-{3,}:?$")

    fun parse(markdown: String): EditorDocument {
        if (markdown.isEmpty()) return EditorDocument(markdown, emptyList())
        val lines = splitLines(markdown)
        val segments = mutableListOf<Segment>()
        var proseStart = 0
        var i = 0

        fun flushProse(until: Int) {
            if (until > proseStart) {
                segments += Segment.Prose(proseStart, until, markdown.substring(proseStart, until))
            }
        }

        while (i < lines.size) {
            val (s, e) = lines[i]
            val line = markdown.substring(s, e)

            // 1. Bloque de código cercado
            val fenceMatch = FENCE_OPEN.matchEntire(line)
            if (fenceMatch != null) {
                val fence = fenceMatch.groupValues[1]
                val lang = fenceMatch.groupValues[2].trim()
                val closeChar = fence[0]
                var j = i + 1
                var closed = false
                while (j < lines.size) {
                    val l = markdown.substring(lines[j].first, lines[j].second).trimEnd()
                    if (l.length >= fence.length && l.all { it == closeChar }) {
                        closed = true
                        break
                    }
                    j++
                }
                if (closed) {
                    flushProse(s)
                    val endEx = lines[j].second
                    val code = if (j > i + 1) {
                        markdown.substring(lines[i + 1].first, lines[j - 1].second)
                    } else ""
                    segments += Segment.CodeBlock(s, endEx, fence, lang, code, markdown.substring(s, endEx))
                    proseStart = endEx
                    i = j + 1
                    continue
                }
            }

            // 2. Callout de Obsidian / caja de rol
            val coMatch = CALLOUT_HEAD.matchEntire(line)
            if (coMatch != null) {
                var j = i
                while (j + 1 < lines.size && markdown.startsWith(">", lines[j + 1].first)) j++
                flushProse(s)
                val endEx = lines[j].second
                segments += parseCallout(markdown, s, endEx, lines, i, j, coMatch)
                proseStart = endEx
                i = j + 1
                continue
            }

            // 3. Tabla GFM (encabezado + separador + 0..n filas)
            if (i + 1 < lines.size && looksLikeTableRow(line)) {
                val sepLine = markdown.substring(lines[i + 1].first, lines[i + 1].second)
                val aligns = parseAlignRow(sepLine)
                if (aligns != null && aligns.size == splitTableCells(line).size) {
                    var j = i + 1
                    while (j + 1 < lines.size) {
                        val next = markdown.substring(lines[j + 1].first, lines[j + 1].second)
                        if (!looksLikeTableRow(next)) break
                        j++
                    }
                    flushProse(s)
                    val endEx = lines[j].second
                    val rawHeaders = splitTableCells(line)
                    val rawRows = (i + 2..j).map { idx ->
                        splitTableCells(markdown.substring(lines[idx].first, lines[idx].second))
                    }
                    val maxCols = maxOf(rawHeaders.size, rawRows.maxOfOrNull { it.size } ?: 0)
                    val headers = if (rawHeaders.size < maxCols) rawHeaders + List(maxCols - rawHeaders.size) { "" } else rawHeaders
                    val normAligns = if (aligns.size < maxCols) aligns + List(maxCols - aligns.size) { TableAlign.NONE } else aligns
                    val rows = rawRows.map { cells ->
                        if (cells.size < maxCols) cells + List(maxCols - cells.size) { "" } else cells
                    }
                    segments += Segment.Table(s, endEx, headers, normAligns, rows, markdown.substring(s, endEx))
                    proseStart = endEx
                    i = j + 1
                    continue
                }
            }

            // 4. Imagen en su propia línea
            val imgMatch = IMAGE_LINE.matchEntire(line)
            if (imgMatch != null) {
                flushProse(s)
                val rawAlt = imgMatch.groupValues[1]
                val wMatch = IMAGE_WIDTH.matchEntire(rawAlt)
                val alt = wMatch?.groupValues?.get(1) ?: rawAlt
                val width = wMatch?.groupValues?.get(2)?.toIntOrNull()
                val path = imgMatch.groupValues[2].trim()
                segments += Segment.Image(s, e, alt, path, width, markdown.substring(s, e))
                proseStart = e
                i++
                continue
            }

            i++
        }

        flushProse(markdown.length)
        return EditorDocument(markdown, segments)
    }

    /** Serialización exacta: recompone los segmentos en orden. */
    fun serialize(doc: EditorDocument): String =
        if (doc.segments.isEmpty()) doc.markdown
        else buildString(doc.markdown.length) {
            for (seg in doc.segments) append(seg.raw)
        }

    fun serializeTable(headers: List<String>, alignments: List<TableAlign>, rows: List<List<String>>): String {
        val cols = maxOf(1, headers.size)
        val normHeaders = headers.ifEmpty { listOf("Columna") }
        val normAligns = List(cols) { alignments.getOrElse(it) { TableAlign.NONE } }
        return buildString {
            append("| ").append(normHeaders.joinToString(" | ") { escapePipe(it) }).append(" |\n")
            append("| ").append(normAligns.joinToString(" | ") { alignToken(it) }).append(" |")
            for (row in rows) {
                val padded = List(cols) { escapePipe(row.getOrElse(it) { "" }) }
                append("\n| ").append(padded.joinToString(" | ")).append(" |")
            }
        }
    }

    /**
     * Serializa un callout normalizando `cd`:
     * `> [!cd] 15 Percepción` (nunca `> [!cd 15 Percepción]`).
     * Si [blockId] no es null, se conserva al final de la última línea.
     */
    fun serializeCallout(
        kind: CalloutKind,
        tag: String,
        title: String,
        body: String,
        blockId: String?,
        fold: String = "",
    ): String {
        val normalizedTag: String
        val normalizedTitle: String
        val checkMatch = CHECK_TAG.matchEntire(tag.trim())
        if (kind == CalloutKind.CHECK && checkMatch != null) {
            normalizedTag = "cd"
            val fromTag = checkMatch.groupValues[1].trim()
            normalizedTitle = if (title.isBlank()) fromTag else "$fromTag ${title.trim()}"
        } else {
            normalizedTag = tag.trim().ifEmpty { kind.tag ?: "nota" }
            normalizedTitle = title.trim()
        }

        val lines = mutableListOf<String>()
        val header = if (normalizedTitle.isEmpty()) "> [!$normalizedTag]$fold" else "> [!$normalizedTag]$fold $normalizedTitle"
        lines += header
        if (body.isNotEmpty()) {
            for (l in body.split('\n')) {
                lines += if (l.isEmpty()) ">" else "> $l"
            }
        }
        if (!blockId.isNullOrBlank()) {
            val cleanId = blockId.removePrefix("^").trim()
            lines[lines.lastIndex] = lines.last() + " ^" + cleanId
        }
        return lines.joinToString("\n")
    }

    fun serializeImage(alt: String, path: String, widthPx: Int? = null): String {
        val fullAlt = if (widthPx != null && widthPx > 0) "$alt|$widthPx" else alt
        return "![$fullAlt]($path)"
    }

    fun serializeCodeBlock(fence: String, lang: String, code: String): String {
        val f = fence.ifEmpty { "```" }
        return if (code.isEmpty()) "$f$lang\n$f" else "$f$lang\n$code\n$f"
    }

    private fun parseCallout(
        markdown: String,
        start: Int,
        endEx: Int,
        lines: List<Pair<Int, Int>>,
        i: Int,
        j: Int,
        match: MatchResult,
    ): Segment.Callout {
        val rawLines = (i..j).map { markdown.substring(lines[it].first, lines[it].second) }.toMutableList()
        val idMatch = ID_TAIL.find(rawLines.last())
        val blockId = idMatch?.groupValues?.get(1)
        if (idMatch != null) {
            rawLines[rawLines.lastIndex] = rawLines.last().removeRange(idMatch.range)
        }
        val tag = match.groupValues[1].trim()
        val headMatch = CALLOUT_HEAD.matchEntire(rawLines[0])
        val fold = headMatch?.groupValues?.get(2).orEmpty()
        val titleLine = headMatch?.groupValues?.get(3)?.trim().orEmpty()
        val body = if (rawLines.size > 1) {
            rawLines.drop(1).joinToString("\n") { it.removePrefix(">").removePrefix(" ") }
        } else ""
        val word = tag.substringBefore(' ').lowercase()
        val kind = CalloutKind.entries.firstOrNull { it.tag == word } ?: CalloutKind.OTHER
        return Segment.Callout(start, endEx, kind, tag, titleLine, body, blockId, markdown.substring(start, endEx), fold)
    }

    private fun splitLines(text: String): List<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>()
        var pos = 0
        while (pos <= text.length) {
            val nl = text.indexOf('\n', pos)
            if (nl < 0) {
                out += pos to text.length
                break
            }
            out += pos to nl
            pos = nl + 1
        }
        return out
    }

    private fun looksLikeTableRow(line: String): Boolean {
        val t = line.trim()
        return t.startsWith('|') && t.endsWith('|') && t.length >= 3
    }

    private fun splitTableCells(line: String): List<String> {
        val trimmed = line.trim().removePrefix("|").removeSuffix("|")
        val cells = mutableListOf<String>()
        val cur = StringBuilder()
        var escaped = false
        for (ch in trimmed) {
            if (escaped) {
                if (ch == '|') cur.append('|') else { cur.append('\\'); cur.append(ch) }
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == '|') {
                cells += cur.toString().trim()
                cur.clear()
            } else {
                cur.append(ch)
            }
        }
        if (escaped) cur.append('\\')
        cells += cur.toString().trim()
        return cells
    }

    private fun parseAlignRow(line: String): List<TableAlign>? {
        if (!looksLikeTableRow(line)) return null
        val cells = splitTableCells(line)
        if (cells.isEmpty()) return null
        val out = mutableListOf<TableAlign>()
        for (c in cells) {
            if (!ALIGN_CELL.matches(c)) return null
            out += when {
                c.startsWith(':') && c.endsWith(':') -> TableAlign.CENTER
                c.startsWith(':') -> TableAlign.LEFT
                c.endsWith(':') -> TableAlign.RIGHT
                else -> TableAlign.NONE
            }
        }
        return out
    }

    private fun alignToken(align: TableAlign): String = when (align) {
        TableAlign.NONE -> "---"
        TableAlign.LEFT -> ":---"
        TableAlign.CENTER -> ":---:"
        TableAlign.RIGHT -> "---:"
    }

    private fun escapePipe(cell: String): String = cell.replace("|", "\\|")
}
