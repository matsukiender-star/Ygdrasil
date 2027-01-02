package app.odin.core.export

import app.odin.core.Campaign
import app.odin.core.Span
import app.odin.core.notebook.NotebookMd

/** Lo que se va a imprimir o guardar, sin decir todavía en qué formato. Los textos llevan el Markdown de un renglón. */
data class Doc(val title: String, val subtitle: String = "", val blocks: List<DocBlock>, /** Con portada, índice y cada título grande en su página. */ val book: Boolean = false)

sealed interface DocBlock {
    data class Heading(val level: Int, val text: String) : DocBlock
    data class Text(val text: String, val marker: String = "") : DocBlock
    data class Table(val header: List<String>?, val rows: List<List<String>>) : DocBlock
    /** Ruta relativa dentro de la campaña. */
    data class Image(val path: String) : DocBlock
    /** Recuadro: un bloque de la Libreta o una cita. */
    data class Box(val title: String, val blocks: List<DocBlock>) : DocBlock
    /** Datos cortos en columnas: «Fuerza» y «16 (+3)». */
    data class Facts(val items: List<Pair<String, String>>) : DocBlock
    /** Tarjetas para recortar, cuatro por hoja. */
    data class Cards(val cards: List<Card>) : DocBlock
    data object PageBreak : DocBlock
}

data class Card(val title: String, val subtitle: String, val lines: List<String>)

/** Hoja para llenar en la computadora o a mano: grupos de campos cortos o un recuadro grande de texto. */
data class FormGroup(val title: String, val fields: List<Pair<String, String>> = emptyList(), val text: String? = null, val lines: Int = 0)

data class Form(val title: String, val groups: List<FormGroup>, /** Más datos por hoja, con letra chica. */ val compact: Boolean)

enum class Paper(val label: String) { LETTER("Carta"), A4("A4") }

/** Quién arma el PDF y las imágenes; solo lo hay en computadora. Las menciones se escriben con los nombres de [Campaign]. */
interface DocPrinter {
    fun pdf(doc: Doc, c: Campaign, paper: Paper, image: (String) -> ByteArray?): ByteArray
    fun form(form: Form, paper: Paper): ByteArray
    /** Una imagen JPG por página. */
    fun jpg(pdf: ByteArray): List<ByteArray>
}

object DocMarkdown {
    fun write(d: Doc, c: Campaign): String = buildString {
        append("# ${d.title}\n\n")
        if (d.subtitle.isNotBlank()) append("*${d.subtitle}*\n\n")
        blocks(d.blocks, c)
    }.replace(Regex("\n{3,}"), "\n\n").trimEnd() + "\n"

    private fun StringBuilder.blocks(list: List<DocBlock>, c: Campaign) {
        list.forEachIndexed { i, b ->
            when (b) {
                is DocBlock.Heading -> append("#".repeat((b.level + 1).coerceAtMost(6)) + " ${plain(b.text, c)}\n\n")
                is DocBlock.Text -> append(if (b.marker.isEmpty()) "${keep(b.text, c)}\n\n" else "${if (b.marker == "•") "-" else b.marker} ${keep(b.text, c)}\n" + if ((list.getOrNull(i + 1) as? DocBlock.Text)?.marker.isNullOrEmpty()) "\n" else "")
                is DocBlock.Table -> {
                    val head = b.header ?: List(b.rows.maxOfOrNull { it.size } ?: 1) { "" }
                    (listOf(head, head.map { "---" }) + b.rows).forEach { r -> append("| " + r.joinToString(" | ") { keep(it, c) } + " |\n") }
                    append('\n')
                }
                is DocBlock.Image -> append("![](${b.path})\n\n")
                is DocBlock.Box -> {
                    val inside = buildString { if (b.title.isNotBlank()) append("**${plain(b.title, c)}**\n\n"); blocks(b.blocks, c) }.trim()
                    append(inside.lines().joinToString("\n") { "> $it".trimEnd() } + "\n\n")
                }
                is DocBlock.Facts -> { b.items.forEach { (n, v) -> append("- **$n:** ${keep(v, c)}\n") }; append('\n') }
                is DocBlock.Cards -> b.cards.forEach { k -> append("### ${k.title}\n\n*${k.subtitle}*\n\n" + k.lines.joinToString("\n\n") { keep(it, c) } + "\n\n") }
                DocBlock.PageBreak -> append("---\n\n")
            }
        }
    }

    private fun plain(t: String, c: Campaign) = NotebookMd.spans(t, c).joinToString("") { it.text }

    /** El mismo Markdown, pero con las menciones como nombres, para que se lea fuera de la app. */
    private fun keep(t: String, c: Campaign) = Regex("""@\[[^\]\n]+]\([^)\s]+\)""").replace(t) { m -> plain(m.value, c) }
}

/** El texto sin nada de formato, para tarjetas y formularios. */
internal fun List<Span>.plain(): String = joinToString("") { it.text }
