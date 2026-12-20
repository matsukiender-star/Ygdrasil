package app.odin

import app.odin.ui.notebook.isTableDraft
import app.odin.ui.notebook.parseTable
import app.odin.ui.notebook.writeTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TableEditingTest {
    @Test
    fun roundTripKeepsSpacesAndHeader() {
        val md = "| Columna | Columna |\n| --- | --- |\n| dos y tres  | b |"
        assertTrue(isTableDraft(md))
        val rows = parseTable(md)
        assertEquals(listOf("dos y tres ", "b"), rows[1])
        assertEquals(md, writeTable(rows))
    }

    @Test
    fun shortRowsArePaddedAndPipesReplaced() {
        val rows = parseTable("|a|b|\n|---|---|\n|c|")
        assertEquals(listOf("c", ""), rows[1])
        rows[1][1] = "x|y"
        assertEquals("| a | b |\n| --- | --- |\n| c | x/y |", writeTable(rows))
    }
}
