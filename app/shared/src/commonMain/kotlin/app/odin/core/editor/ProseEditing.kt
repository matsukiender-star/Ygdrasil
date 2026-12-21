package app.odin.core.editor

/**
 * Lógica pura de edición de prosa Markdown:
 * formato sobre selección, continuación de listas/casillas/citas en Enter,
 * indentación Tab/Shift+Tab y toggle de casillas.
 */
object ProseEditing {
    private val LIST_TASK = Regex("^([ \t]*)([-*+] \\[([ xX])]) (.*)$")
    private val LIST_BULLET = Regex("^([ \t]*)([-*+]) (.*)$")
    private val LIST_NUMBER = Regex("^([ \t]*)(\\d+)([.)]) (.*)$")
    private val QUOTE_LINE = Regex("^([ \t]*> ?)(.*)$")
    private val HEADING_LINE = Regex("^(#{1,6}) ")
    private val ANY_PREFIX = Regex("^(#{1,6} |[-*+] \\[[ xX]] |[-*+] |\\d+[.)] |> ?)")

    /** Alterna [mark] (`**`, `*`, `~~`, `` ` ``) alrededor de `[selStart, selEnd)`. */
    fun toggleWrap(text: String, selStart: Int, selEnd: Int, mark: String): Pair<String, EditorSelection> {
        val rawStart = minOf(selStart, selEnd)
        val rawEnd = maxOf(selStart, selEnd)
        var from = rawStart.coerceIn(0, text.length)
        var to = rawEnd.coerceIn(from, text.length)
        // Si la selección empieza al inicio de un encabezado (`## Título`), envolver solo el texto.
        val ls = lineStartAt(text, from)
        val heading = HEADING_LINE.find(text.substring(ls, minOf(text.length, ls + 8)))
        if (heading != null && from <= ls + heading.value.length - 1 && to > ls + heading.value.length) {
            from = ls + heading.value.length
        }
        val mLen = mark.length
        val hasBefore = from >= mLen && text.substring(from - mLen, from) == mark
        val hasAfter = to + mLen <= text.length && text.substring(to, to + mLen) == mark
        return if (hasBefore && hasAfter) {
            val next = text.removeRange(to, to + mLen).removeRange(from - mLen, from)
            next to EditorSelection(from - mLen, to - mLen)
        } else {
            val next = text.substring(0, from) + mark + text.substring(from, to) + mark + text.substring(to)
            next to EditorSelection(from + mLen, to + mLen)
        }
    }

    /** Aplica o quita un prefijo de línea (`# `, `## `, `- `, `1. `, `- [ ] `, `> `) en las líneas seleccionadas. */
    fun toggleLinePrefix(text: String, selStart: Int, selEnd: Int, prefix: String): Pair<String, EditorSelection> {
        val start = lineStartAt(text, selStart.coerceIn(0, text.length))
        val end = lineEndAt(text, selEnd.coerceIn(selStart.coerceIn(0, text.length), text.length))
        val block = text.substring(start, end)
        val lines = block.split('\n')
        var firstDelta = 0
        var totalDelta = 0
        val updated = lines.mapIndexed { idx, line ->
            val old = ANY_PREFIX.find(line)?.value.orEmpty()
            val nextPrefix = if (old == prefix) "" else prefix
            val delta = nextPrefix.length - old.length
            if (idx == 0) firstDelta = delta
            totalDelta += delta
            nextPrefix + line.removePrefix(old)
        }.joinToString("\n")
        val result = text.substring(0, start) + updated + text.substring(end)
        val newStart = (selStart + firstDelta).coerceIn(start, result.length)
        val newEnd = (selEnd + totalDelta).coerceIn(newStart, result.length)
        return result to EditorSelection(newStart, newEnd)
    }

    /**
     * Comportamiento de `Enter` en listas, casillas y citas:
     * - Si el elemento tiene texto, continúa con el siguiente marcador.
     * - Si el elemento está vacío, lo termina quitando el marcador.
     */
    fun handleEnter(text: String, cursor: Int): Pair<String, EditorSelection>? {
        val pos = cursor.coerceIn(0, text.length)
        val ls = lineStartAt(text, pos)
        val le = lineEndAt(text, pos)
        val line = text.substring(ls, le)

        LIST_TASK.matchEntire(line)?.let { m ->
            val indent = m.groupValues[1]
            val content = m.groupValues[4]
            return if (content.isBlank()) {
                val next = text.removeRange(ls, le)
                next to EditorSelection(ls, ls)
            } else {
                val insert = "\n${indent}- [ ] "
                val next = text.substring(0, pos) + insert + text.substring(pos)
                next to EditorSelection(pos + insert.length)
            }
        }
        LIST_BULLET.matchEntire(line)?.let { m ->
            val indent = m.groupValues[1]
            val bullet = m.groupValues[2]
            val content = m.groupValues[3]
            return if (content.isBlank()) {
                text.removeRange(ls, le) to EditorSelection(ls, ls)
            } else {
                val insert = "\n${indent}${bullet} "
                val next = text.substring(0, pos) + insert + text.substring(pos)
                next to EditorSelection(pos + insert.length)
            }
        }
        LIST_NUMBER.matchEntire(line)?.let { m ->
            val indent = m.groupValues[1]
            val num = m.groupValues[2].toIntOrNull() ?: 1
            val sep = m.groupValues[3]
            val content = m.groupValues[4]
            return if (content.isBlank()) {
                text.removeRange(ls, le) to EditorSelection(ls, ls)
            } else {
                val insert = "\n${indent}${num + 1}${sep} "
                val next = text.substring(0, pos) + insert + text.substring(pos)
                next to EditorSelection(pos + insert.length)
            }
        }
        QUOTE_LINE.matchEntire(line)?.let { m ->
            val prefix = m.groupValues[1]
            val content = m.groupValues[2]
            return if (content.isBlank()) {
                text.removeRange(ls, le) to EditorSelection(ls, ls)
            } else {
                val insert = "\n$prefix"
                val next = text.substring(0, pos) + insert + text.substring(pos)
                next to EditorSelection(pos + insert.length)
            }
        }
        return null
    }

    /** `Tab` o `Shift+Tab` para cambiar el nivel de una lista, casilla o cita (2 espacios). No afecta párrafos normales. */
    fun indentList(text: String, selStart: Int, selEnd: Int, outdent: Boolean): Pair<String, EditorSelection> {
        val start = lineStartAt(text, selStart.coerceIn(0, text.length))
        val end = lineEndAt(text, selEnd.coerceIn(selStart.coerceIn(0, text.length), text.length))
        val lines = text.substring(start, end).split('\n')
        var firstDelta = 0
        var totalDelta = 0
        val updated = lines.mapIndexed { idx, line ->
            val isListOrQuote = LIST_TASK.matches(line) || LIST_BULLET.matches(line) || LIST_NUMBER.matches(line) || QUOTE_LINE.matches(line)
            val next = if (!isListOrQuote) {
                line
            } else if (outdent) {
                when {
                    line.startsWith("  ") -> line.drop(2)
                    line.startsWith("\t") -> line.drop(1)
                    else -> line
                }
            } else {
                "  $line"
            }
            val delta = next.length - line.length
            if (idx == 0) firstDelta = delta
            totalDelta += delta
            next
        }.joinToString("\n")
        val result = text.substring(0, start) + updated + text.substring(end)
        val newStart = (selStart + firstDelta).coerceIn(start, result.length)
        val newEnd = (selEnd + totalDelta).coerceIn(newStart, result.length)
        return result to EditorSelection(newStart, newEnd)
    }

    /** Marca o desmarca la casilla `- [ ]` / `- [x]` de la línea que contiene [offsetInLine]. */
    fun toggleTaskAtLine(text: String, offset: Int): String {
        val ls = lineStartAt(text, offset.coerceIn(0, text.length))
        val le = lineEndAt(text, offset.coerceIn(0, text.length))
        val line = text.substring(ls, le)
        val m = LIST_TASK.matchEntire(line) ?: return text
        val done = m.groupValues[3].equals("x", ignoreCase = true)
        val boxPos = ls + line.indexOf('[') + 1
        return text.replaceRange(boxPos, boxPos + 1, if (done) " " else "x")
    }

    /** Inserta [blockMarkdown] en medio o al final de un párrafo dividiéndolo limpiamente en dos. */
    fun insertBlockSplittingParagraph(markdown: String, cursor: Int, blockMarkdown: String): Pair<String, EditorSelection> {
        val pos = cursor.coerceIn(0, markdown.length)
        val before = markdown.substring(0, pos)
        val after = markdown.substring(pos)
        val prefix = when {
            before.isEmpty() -> ""
            before.endsWith("\n\n") -> ""
            before.endsWith("\n") -> "\n"
            else -> "\n\n"
        }
        val suffix = when {
            after.isEmpty() -> if (blockMarkdown.trimStart().startsWith(">")) "\n\n" else "\n"
            after.startsWith("\n\n") -> ""
            after.startsWith("\n") -> "\n"
            else -> "\n\n"
        }
        val next = before + prefix + blockMarkdown + suffix + after
        val newCursor = before.length + prefix.length + blockMarkdown.length + suffix.length
        return next to EditorSelection(newCursor.coerceIn(0, next.length))
    }

    fun currentLineStyle(text: String, cursor: Int): String {
        val ls = lineStartAt(text, cursor.coerceIn(0, text.length))
        val le = lineEndAt(text, cursor.coerceIn(0, text.length))
        val line = text.substring(ls, le)
        HEADING_LINE.find(line)?.let { return "h${it.groupValues[1].length}" }
        return when {
            LIST_TASK.matches(line) -> "task"
            LIST_BULLET.matches(line) -> "ul"
            LIST_NUMBER.matches(line) -> "ol"
            QUOTE_LINE.matches(line) -> "quote"
            else -> "p"
        }
    }

    private fun lineStartAt(text: String, pos: Int): Int {
        if (pos <= 0) return 0
        return text.lastIndexOf('\n', (pos - 1).coerceAtLeast(0)) + 1
    }

    private fun lineEndAt(text: String, pos: Int): Int {
        val nl = text.indexOf('\n', pos.coerceAtLeast(0))
        return if (nl < 0) text.length else nl
    }
}
