package app.odin.editor

import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.Segment
import app.odin.core.editor.TableAlign
import app.odin.core.editor.TableOps
import kotlin.test.Test
import kotlin.test.assertEquals

class ContextMenuAndTableOpsTest {
    private fun sampleTable(): Segment.Table {
        val md = """
            | A | B | C |
            | :--- | :---: | ---: |
            | 1 | 2 | 3 |
            | 4 | 5 | 6 |
        """.trimIndent()
        return MarkdownCodec.parse(md).segments.first() as Segment.Table
    }

    @Test
    fun insertAndDeleteRowsAtCursor() {
        val t = sampleTable()
        val above = TableOps.insertRowAbove(t, 1)
        assertEquals(3, above.rows.size)
        assertEquals(listOf("1", "2", "3"), above.rows[0])
        assertEquals(listOf("", "", ""), above.rows[1])
        assertEquals(listOf("4", "5", "6"), above.rows[2])

        val below = TableOps.insertRowBelow(t, 0)
        assertEquals(3, below.rows.size)
        assertEquals(listOf("", "", ""), below.rows[1])

        val deleted = TableOps.deleteRow(t, 0)
        assertEquals(1, deleted.rows.size)
        assertEquals(listOf("4", "5", "6"), deleted.rows[0])
    }

    @Test
    fun insertDeleteAndAlignColumnsAtCursor() {
        val t = sampleTable()
        val left = TableOps.insertColLeft(t, 1)
        assertEquals(listOf("A", "Columna", "B", "C"), left.headers)
        assertEquals(listOf("1", "", "2", "3"), left.rows[0])

        val right = TableOps.insertColRight(t, 0)
        assertEquals(listOf("A", "Columna", "B", "C"), right.headers)

        val del = TableOps.deleteCol(t, 1)
        assertEquals(listOf("A", "C"), del.headers)
        assertEquals(listOf("1", "3"), del.rows[0])
        assertEquals(listOf(TableAlign.LEFT, TableAlign.RIGHT), del.alignments)

        val aligned = TableOps.setAlign(t, 0, TableAlign.CENTER)
        assertEquals(TableAlign.CENTER, aligned.alignments[0])
    }
}
