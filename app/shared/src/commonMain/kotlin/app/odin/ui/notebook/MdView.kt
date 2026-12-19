package app.odin.ui.notebook

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

/** Un trozo de Markdown ya leído: títulos, listas, tablas simples y párrafos. */
sealed interface MdNode {
    data class Heading(val level: Int, val text: String) : MdNode
    data class Para(val text: String) : MdNode
    data class Item(val marker: String, val text: String) : MdNode
    data class Table(val header: List<String>?, val rows: List<List<String>>) : MdNode
}

object NotebookMd {
    private val heading = Regex("^(#{1,6})[ \t]+(.*)$")
    private val bullet = Regex("^[ \t]*[-*+][ \t]+(.*)$")
    private val numbered = Regex("^[ \t]*(\\d+)[.)][ \t]+(.*)$")
    private val sep = Regex("^\\|?[ \t]*:?-{2,}:?[ \t]*(\\|[ \t]*:?-{2,}:?[ \t]*)*\\|?$")

    private fun cells(line: String) = line.trim().removePrefix("|").removeSuffix("|").split('|').map { it.trim() }

    fun parse(text: String): List<MdNode> {
        val out = mutableListOf<MdNode>()
        val para = StringBuilder()
        var table = mutableListOf<String>()
        fun flushPara() { if (para.isNotBlank()) out += MdNode.Para(para.toString().trim()); para.clear() }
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
            val h = heading.matchEntire(line.trim())
            val b = bullet.matchEntire(line)
            val n = numbered.matchEntire(line)
            when {
                line.isBlank() -> flushPara()
                h != null -> { flushPara(); out += MdNode.Heading(h.groupValues[1].length, h.groupValues[2].trim()) }
                b != null -> { flushPara(); out += MdNode.Item("•", b.groupValues[1]) }
                n != null -> { flushPara(); out += MdNode.Item(n.groupValues[1] + ".", n.groupValues[2]) }
                else -> { if (para.isNotEmpty()) para.append('\n'); para.append(line.trim()) }
            }
        }
        flushPara()
        flushTable()
        return out
    }

    private val inline = Regex("@\\[([^\\]\\n]{1,80})]\\(([^)\\s]{1,60})\\)|\\*\\*([^*\\n]+)\\*\\*|\\*(?!\\s)([^*\\n]*[^*\\s\\n])\\*")

    /** Negritas, cursivas y menciones (`@Nombre` clicable que llama a [onMention] con el id). */
    fun inline(text: String, c: Campaign?, mention: (Category?) -> Color, onMention: (String) -> Unit): AnnotatedString = buildAnnotatedString {
        var last = 0
        for (m in inline.findAll(text)) {
            append(text.substring(last, m.range.first))
            last = m.range.last + 1
            when {
                m.groups[1] != null -> {
                    val id = m.groupValues[2]
                    val entry = c?.entries?.firstOrNull { it.id == id }
                    val name = entry?.name ?: c?.pages?.firstOrNull { it.id == id }?.title ?: m.groupValues[1]
                    val style = SpanStyle(fontWeight = FontWeight.SemiBold, background = mention(entry?.category))
                    withLink(LinkAnnotation.Clickable(id, TextLinkStyles(style)) { onMention(id) }) { append("@$name") }
                }
                m.groups[3] != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(m.groupValues[3]) }
                else -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(m.groupValues[4]) }
            }
        }
        append(text.substring(last))
    }
}

/** Texto Markdown con el estilo de la app. [book]: títulos con filete del color de acento (vista de libro). */
@Composable
fun MdBody(text: String, c: Campaign?, onMention: (String) -> Unit, modifier: Modifier = Modifier, book: Boolean = false) {
    val colors = Yg.c
    val nodes = remember(text) { NotebookMd.parse(text) }
    val pills = Category.entries.associateWith { Yg.cat(it).copy(alpha = 0.3f) }
    val fallback = colors.line
    val inline = { s: String -> NotebookMd.inline(s, c, { cat -> pills[cat] ?: fallback }, onMention) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(if (book) 10.dp else 6.dp)) {
        nodes.forEach { n ->
            when (n) {
                is MdNode.Heading -> Column(Modifier.padding(top = 4.dp)) {
                    YText(n.text, style = if (n.level <= 2) Yg.type.title else Yg.type.heading, color = colors.text)
                    if (book) Box(Modifier.padding(top = 4.dp).fillMaxWidth(if (n.level <= 2) 0.5f else 0.25f).height(1.dp).background(colors.accent))
                }
                is MdNode.Para -> BasicText(inline(n.text), style = Yg.type.body.copy(color = colors.text))
                is MdNode.Item -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    YText(n.marker, color = colors.accent)
                    BasicText(inline(n.text), Modifier.weight(1f), style = Yg.type.body.copy(color = colors.text))
                }
                is MdNode.Table -> MdTable(n, inline)
            }
        }
    }
}

@Composable
private fun MdTable(t: MdNode.Table, inline: (String) -> AnnotatedString) {
    val colors = Yg.c
    val cols = maxOf(t.header?.size ?: 0, t.rows.maxOfOrNull { it.size } ?: 0)
    if (cols == 0) return
    Column(Modifier.fillMaxWidth().border(1.dp, colors.line, YShape)) {
        val all = listOfNotNull(t.header) + t.rows
        all.forEachIndexed { r, row ->
            val head = t.header != null && r == 0
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(if (head) colors.surface else Color.Transparent)) {
                for (i in 0 until cols) {
                    if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(colors.line))
                    BasicText(
                        inline(row.getOrElse(i) { "" }),
                        Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 5.dp),
                        style = Yg.type.body.copy(color = colors.text, fontWeight = if (head) FontWeight.Bold else null),
                    )
                }
            }
            if (r < all.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
        }
    }
}
