package app.odin.editor

import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.ProseEditing
import app.odin.core.editor.Segment
import app.odin.core.editor.TableAlign
import app.odin.core.notebook.CalloutKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SpecialPiecesTest {
    @Test
    fun mentionsInsideTableCellAndCalloutRoundTrip() {
        val md = """
            | Personaje | Nota |
            | :--- | :---: |
            | @[Lord Varn](e_1) | Sabe del sello |

            > [!secreto] Traición
            > @[Lord Varn](e_1) abrió el portón. ^b-sec9
        """.trimIndent()
        val doc = MarkdownCodec.parse(md)
        assertEquals(md, MarkdownCodec.serialize(doc))
        val table = doc.segments.first { it is Segment.Table } as Segment.Table
        assertEquals("@[Lord Varn](e_1)", table.rows[0][0])
        val callout = doc.segments.first { it is Segment.Callout } as Segment.Callout
        assertTrue(callout.body.contains("@[Lord Varn](e_1)"))
        assertEquals("b-sec9", callout.blockId)
    }

    @Test
    fun tableSerializeAddAndRemoveRowsColumnsKeepsAlignments() {
        val base = MarkdownCodec.serializeTable(
            headers = listOf("Objeto", "Cant"),
            alignments = listOf(TableAlign.LEFT, TableAlign.RIGHT),
            rows = listOf(listOf("Antorcha", "3")),
        )
        val parsed = MarkdownCodec.parse(base).segments.first() as Segment.Table
        assertEquals(listOf(TableAlign.LEFT, TableAlign.RIGHT), parsed.alignments)
        val withRow = MarkdownCodec.serializeTable(parsed.headers, parsed.alignments, parsed.rows + listOf(listOf("Cuerda", "1")))
        assertEquals(2, (MarkdownCodec.parse(withRow).segments.first() as Segment.Table).rows.size)
        val withCol = MarkdownCodec.serializeTable(parsed.headers + "Peso", parsed.alignments + TableAlign.CENTER, parsed.rows.map { it + "1 lb" })
        val pCol = MarkdownCodec.parse(withCol).segments.first() as Segment.Table
        assertEquals(3, pCol.headers.size)
        assertEquals(TableAlign.CENTER, pCol.alignments[2])
    }

    @Test
    fun insertCalloutInMiddleOfParagraphSplitsIt() {
        val md = "Inicio del párrafo.Final del párrafo."
        val callout = MarkdownCodec.serializeCallout(CalloutKind.CHECK, "cd", "15 Percepción", "Oyen pasos.", "b-t1")
        val (updated, _) = ProseEditing.insertBlockSplittingParagraph(md, 19, callout)
        val doc = MarkdownCodec.parse(updated)
        assertEquals(3, doc.segments.size)
        assertIs<Segment.Prose>(doc.segments[0])
        assertIs<Segment.Callout>(doc.segments[1])
        assertIs<Segment.Prose>(doc.segments[2])
    }
}
