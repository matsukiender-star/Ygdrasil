package app.odin.core

data class Span(val text: String, val bold: Boolean = false, val italic: Boolean = false)

sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val spans: List<Span>) : MdBlock
    data class Bullet(val spans: List<Span>) : MdBlock
}

/**
 * Lo poquito de Markdown que traen las historias de Nivel 20: títulos con `#`, un renglón que es todo
 * `**negrita**` (se lee como título), viñetas con `*` o `-`, y negritas y cursivas dentro del texto.
 * Los renglones seguidos forman un párrafo; un renglón vacío lo corta.
 */
object MarkdownLite {
    private val heading = Regex("""^(#{1,6})\s+(.+)$""")
    private val boldLine = Regex("""^\*\*([^*]+)\*\*$""")
    private val bullet = Regex("""^[*-]\s+(.+)$""")
    private val inline = Regex("""\*\*([^*]+)\*\*|\*([^*]+)\*""")

    fun blocks(text: String): List<MdBlock> {
        val out = mutableListOf<MdBlock>()
        val para = StringBuilder()
        fun flush() {
            if (para.isNotBlank()) out += MdBlock.Paragraph(spans(para.toString().trim()))
            para.clear()
        }
        for (raw in text.lines()) {
            val line = raw.trim()
            val h = heading.matchEntire(line)
            val b = boldLine.matchEntire(line)
            val li = bullet.matchEntire(line)
            when {
                line.isEmpty() -> flush()
                h != null -> { flush(); out += MdBlock.Heading(h.groupValues[1].length, h.groupValues[2].trim()) }
                b != null -> { flush(); out += MdBlock.Heading(3, b.groupValues[1].trim()) }
                li != null -> { flush(); out += MdBlock.Bullet(spans(li.groupValues[1].trim())) }
                else -> { if (para.isNotEmpty()) para.append(' '); para.append(line) }
            }
        }
        flush()
        return out
    }

    fun spans(text: String): List<Span> {
        val out = mutableListOf<Span>()
        var last = 0
        for (m in inline.findAll(text)) {
            if (m.range.first > last) out += Span(text.substring(last, m.range.first))
            out += if (m.groupValues[1].isNotEmpty()) Span(m.groupValues[1], bold = true) else Span(m.groupValues[2], italic = true)
            last = m.range.last + 1
        }
        if (last < text.length) out += Span(text.substring(last))
        return out
    }
}
