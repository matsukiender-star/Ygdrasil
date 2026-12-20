package app.odin.core.editor

enum class InlineKind { BOLD, ITALIC, STRIKE, CODE, LINK, MENTION, HEADING, QUOTE, BULLET, NUMBERED, TASK_OPEN, TASK_DONE }

/**
 * Un elemento Markdown dentro de un bloque de prosa con los rangos exactos de sus marcadores
 * para ocultarlos solo cuando el cursor está fuera del elemento.
 */
data class InlineSpan(
    val kind: InlineKind,
    val start: Int,
    val endExclusive: Int,
    val hiddenRanges: List<IntRange>,
    val contentRange: IntRange,
    val target: String? = null,
) {
    fun containsCursor(cursorStart: Int, cursorEnd: Int): Boolean =
        cursorStart <= endExclusive && cursorEnd >= start
}

object InlineMarkdown {
    private val HEADING_PREFIX = Regex("^(#{1,6}) ")
    private val TASK_PREFIX = Regex("^([ \t]*[-*+] \\[([ xX])]) ")
    private val BULLET_PREFIX = Regex("^([ \t]*[-*+]) ")
    private val NUMBERED_PREFIX = Regex("^([ \t]*\\d+[.)]) ")
    private val QUOTE_PREFIX = Regex("^(> ?)")

    private val MENTION = Regex("@\\[([^\\]\\n]+)]\\(([^)\\s]+)\\)")
    private val LINK = Regex("(?<!!)\\[([^\\]\\n]+)]\\(([^)\\s]+)\\)")
    private val INLINE_CODE = Regex("`([^`\\n]+)`")
    private val BOLD_STAR = Regex("\\*\\*([^\\n*](?:.*?[^\\n*])?)\\*\\*")
    private val BOLD_UNDER = Regex("(?<!\\w)__([^\\n_](?:.*?[^\\n_])?)__(?!\\w)")
    private val STRIKE = Regex("~~([^\\n~](?:.*?[^\\n~])?)~~")
    private val ITALIC_STAR = Regex("(?<!\\*)\\*([^\\s*](?:[^*]*?[^\\s*])?)\\*(?!\\*)")
    private val ITALIC_UNDER = Regex("(?<![\\w_])_([^\\s_](?:[^_]*?[^\\s_])?)_(?![\\w_])")

    fun parse(text: String): List<InlineSpan> {
        val out = mutableListOf<InlineSpan>()
        var lineStart = 0
        while (lineStart <= text.length) {
            val nl = text.indexOf('\n', lineStart)
            val lineEnd = if (nl < 0) text.length else nl
            val line = text.substring(lineStart, lineEnd)
            parseLinePrefixes(line, lineStart, out)
            parseInlineTokens(line, lineStart, out)
            if (nl < 0) break
            lineStart = nl + 1
        }
        return out
    }

    private fun parseLinePrefixes(line: String, offset: Int, out: MutableList<InlineSpan>) {
        HEADING_PREFIX.find(line)?.let { m ->
            val hEnd = offset + m.range.last + 1
            out += InlineSpan(
                InlineKind.HEADING, offset, offset + line.length,
                listOf(offset until hEnd), hEnd until (offset + line.length),
                target = m.groupValues[1].length.toString(),
            )
            return
        }
        TASK_PREFIX.find(line)?.let { m ->
            val pEnd = offset + m.range.last + 1
            val done = m.groupValues[2].equals("x", ignoreCase = true)
            out += InlineSpan(
                if (done) InlineKind.TASK_DONE else InlineKind.TASK_OPEN,
                offset, pEnd,
                listOf(offset until pEnd), pEnd until (offset + line.length),
            )
            return
        }
        BULLET_PREFIX.find(line)?.let { m ->
            val pEnd = offset + m.range.last + 1
            out += InlineSpan(InlineKind.BULLET, offset, pEnd, listOf(offset until pEnd), pEnd until (offset + line.length))
            return
        }
        NUMBERED_PREFIX.find(line)?.let { m ->
            val pEnd = offset + m.range.last + 1
            out += InlineSpan(InlineKind.NUMBERED, offset, pEnd, listOf(offset until pEnd), pEnd until (offset + line.length))
            return
        }
        QUOTE_PREFIX.find(line)?.let { m ->
            val pEnd = offset + m.range.last + 1
            out += InlineSpan(InlineKind.QUOTE, offset, offset + line.length, listOf(offset until pEnd), pEnd until (offset + line.length))
        }
    }

    private fun parseInlineTokens(line: String, offset: Int, out: MutableList<InlineSpan>) {
        // Primero detectar código en línea para ignorar sintaxis literal dentro de backticks.
        val codeRanges = mutableListOf<IntRange>()
        for (m in INLINE_CODE.findAll(line)) {
            val s = offset + m.range.first
            val e = offset + m.range.last + 1
            codeRanges += s until e
            out += InlineSpan(
                InlineKind.CODE, s, e,
                listOf(s until (s + 1), (e - 1) until e),
                (s + 1) until (e - 1),
            )
        }
        fun inCode(s: Int, e: Int): Boolean = codeRanges.any { s < it.last + 1 && e > it.first }

        for (m in MENTION.findAll(line)) {
            val s = offset + m.range.first
            val e = offset + m.range.last + 1
            if (inCode(s, e)) continue
            val nameStart = s + 2
            val nameEnd = nameStart + m.groupValues[1].length
            out += InlineSpan(
                InlineKind.MENTION, s, e,
                listOf(s until nameStart, nameEnd until e),
                nameStart until nameEnd,
                target = m.groupValues[2],
            )
        }
        for (m in LINK.findAll(line)) {
            val s = offset + m.range.first
            if (s > offset && line[m.range.first - 1] == '@') continue
            val e = offset + m.range.last + 1
            if (inCode(s, e)) continue
            val tStart = s + 1
            val tEnd = tStart + m.groupValues[1].length
            out += InlineSpan(
                InlineKind.LINK, s, e,
                listOf(s until tStart, tEnd until e),
                tStart until tEnd,
                target = m.groupValues[2],
            )
        }
        for (m in BOLD_STAR.findAll(line)) {
            val s = offset + m.range.first
            val e = offset + m.range.last + 1
            if (inCode(s, e)) continue
            out += InlineSpan(
                InlineKind.BOLD, s, e,
                listOf(s until (s + 2), (e - 2) until e),
                (s + 2) until (e - 2),
            )
        }
        for (m in BOLD_UNDER.findAll(line)) {
            val s = offset + m.range.first
            val e = offset + m.range.last + 1
            if (inCode(s, e)) continue
            out += InlineSpan(
                InlineKind.BOLD, s, e,
                listOf(s until (s + 2), (e - 2) until e),
                (s + 2) until (e - 2),
            )
        }
        for (m in STRIKE.findAll(line)) {
            val s = offset + m.range.first
            val e = offset + m.range.last + 1
            if (inCode(s, e)) continue
            out += InlineSpan(
                InlineKind.STRIKE, s, e,
                listOf(s until (s + 2), (e - 2) until e),
                (s + 2) until (e - 2),
            )
        }
        for (m in ITALIC_STAR.findAll(line)) {
            val s = offset + m.range.first
            val e = offset + m.range.last + 1
            if (inCode(s, e)) continue
            out += InlineSpan(
                InlineKind.ITALIC, s, e,
                listOf(s until (s + 1), (e - 1) until e),
                (s + 1) until (e - 1),
            )
        }
        for (m in ITALIC_UNDER.findAll(line)) {
            val s = offset + m.range.first
            val e = offset + m.range.last + 1
            if (inCode(s, e)) continue
            out += InlineSpan(
                InlineKind.ITALIC, s, e,
                listOf(s until (s + 1), (e - 1) until e),
                (s + 1) until (e - 1),
            )
        }
    }
}
