package app.odin.core.notebook

import app.odin.core.Campaign
import app.odin.core.Span

/** Un trozo de Markdown ya leído: títulos, listas, tablas simples y párrafos. */
sealed interface MdNode {
    data class Heading(val level: Int, val text: String) : MdNode
    data class Para(val text: String) : MdNode
    /** [checked]: null si es lista normal; true/false si es casilla (`- [ ]`, `- [x]`). */
    data class Item(val marker: String, val text: String, val checked: Boolean? = null) : MdNode
    data class Quote(val text: String) : MdNode
    data class Table(val header: List<String>?, val rows: List<List<String>>) : MdNode
}

object NotebookMd {
    private val heading = Regex("^(#{1,6})[ \t]+(.*)$")
    private val bullet = Regex("^[ \t]*[-*+][ \t]+(.*)$")
    private val numbered = Regex("^[ \t]*(\\d+)[.)][ \t]+(.*)$")
    private val task = Regex("^\\[([ xX])][ \t]*(.*)$")
    private val sep = Regex("^\\|?[ \t]*:?-{2,}:?[ \t]*(\\|[ \t]*:?-{2,}:?[ \t]*)*\\|?$")

    private fun cells(line: String) = line.trim().removePrefix("|").removeSuffix("|").split('|').map { it.trim() }

    fun parse(text: String): List<MdNode> {
        val out = mutableListOf<MdNode>()
        val para = StringBuilder()
        var table = mutableListOf<String>()
        val quote = StringBuilder()
        fun flushQuote() { if (quote.isNotBlank()) out += MdNode.Quote(quote.toString().trim()); quote.clear() }
        fun flushPara() { if (para.isNotBlank()) out += MdNode.Para(para.toString().trim()); para.clear(); flushQuote() }
        fun flushTable() {
            if (table.isEmpty()) return
            val hasHead = table.size > 1 && sep.matches(table[1].trim())
            val rows = table.filterIndexed { i, l -> !(hasHead && i == 1) && !sep.matches(l.trim()) }.map(::cells)
            out += if (hasHead) MdNode.Table(rows.first(), rows.drop(1)) else MdNode.Table(null, rows)
            table = mutableListOf()
        }
        for (raw in text.lines()) {
            val line = raw.trimEnd()
            if (line.trimStart().startsWith("|")) { flushPara(); table += line; continue }
            flushTable()
            if (line.trimStart().startsWith(">")) {
                if (para.isNotBlank()) { out += MdNode.Para(para.toString().trim()); para.clear() }
                if (quote.isNotEmpty()) quote.append('\n')
                quote.append(line.trimStart().removePrefix(">").removePrefix(" "))
                continue
            }
            flushQuote()
            val h = heading.matchEntire(line.trim())
            val b = bullet.matchEntire(line)
            val n = numbered.matchEntire(line)
            when {
                line.isBlank() -> flushPara()
                h != null -> { flushPara(); out += MdNode.Heading(h.groupValues[1].length, h.groupValues[2].trim()) }
                b != null -> {
                    flushPara()
                    val t = task.matchEntire(b.groupValues[1])
                    out += if (t != null) MdNode.Item("", t.groupValues[2], t.groupValues[1] != " ") else MdNode.Item("•", b.groupValues[1])
                }
                n != null -> { flushPara(); out += MdNode.Item(n.groupValues[1] + ".", n.groupValues[2]) }
                else -> { if (para.isNotEmpty()) para.append('\n'); para.append(line.trim()) }
            }
        }
        flushPara()
        flushTable()
        return out
    }

    /** Lo que lleva formato dentro de un renglón. Grupos: 1 y 2 mención y su id, 3 negrita, 4 cursiva, 5 tachado, 6 código. */
    internal val inline = Regex("@\\[([^\\]\\n]{1,80})]\\(([^)\\s]{1,60})\\)|\\*\\*([^*\\n]+)\\*\\*|\\*(?!\\s)([^*\\n]*[^*\\s\\n])\\*|~~([^~\\n]+)~~|`([^`\\n]+)`")

    /** El renglón partido en trozos con su formato, sin marcas; las menciones quedan con el nombre actual. */
    fun spans(text: String, c: Campaign?): List<Span> = buildList {
        var last = 0
        for (m in inline.findAll(text)) {
            if (m.range.first > last) add(Span(text.substring(last, m.range.first)))
            last = m.range.last + 1
            add(when {
                m.groups[1] != null -> Span(c?.entries?.firstOrNull { it.id == m.groupValues[2] }?.name ?: c?.pages?.firstOrNull { it.id == m.groupValues[2] }?.title ?: m.groupValues[1], bold = true)
                m.groups[3] != null -> Span(m.groupValues[3], bold = true)
                m.groups[4] != null -> Span(m.groupValues[4], italic = true)
                else -> Span(m.groupValues[5] + m.groupValues[6])
            })
        }
        if (last < text.length) add(Span(text.substring(last)))
    }
}
