package app.odin

import app.odin.core.notebook.BlockParts
import app.odin.ui.notebook.parseTable
import app.odin.ui.notebook.parseTableAlignments
import app.odin.ui.notebook.writeTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BlockEditorTest {
    @Test
    fun splitIntoBlocksSeparatesAllTypesLosslessly() {
        val md = """
            Intro

            | A | B |
            | :--- | ---: |
            | 1 | 2 |

            > [!cd] 15 Percepción
            > Pista. ^b-c1

            ![Mapa](imagenes/m.png)

            ```kotlin
            val x = 1
            ```
        """.trimIndent()
        var id = 0
        val parts = BlockParts.splitIntoBlocks(md) { id++ }
        assertEquals(md, parts.joinToString("") { it.text })
        assertTrue(parts.size >= 5)
    }

    @Test
    fun rebuildEditedBlockOnlyKeepsTailIdOnCallout() {
        assertEquals("> [!leer] Sala\n> Texto. ^b-abc", BlockParts.rebuildEditedBlock("> [!leer] Sala\n> Texto.", "b-abc"))
        assertEquals("Párrafo normal", BlockParts.rebuildEditedBlock("Párrafo normal", "b-abc"))
        assertFalse(BlockParts.rebuildEditedBlock("", "b-abc").contains("^b-abc"))
    }

    @Test
    fun reflowDeleteAndMoveKeepContentClean() {
        var id = 0
        val parts = BlockParts.splitIntoBlocks("Uno\n\nDos\n\nTres") { id++ }
        val moved = BlockParts.movePart(parts, parts[0].id, 1)
        assertNotNull(moved)
        assertEquals("Dos\n\nUno\n\nTres", moved.joinToString("") { it.text })
        val deleted = BlockParts.deletePart(moved, moved[1].id)
        assertEquals("Dos\n\nTres", deleted.joinToString("") { it.text })
    }

    @Test
    fun emptyTableDoesNotCrashAndAlignmentsSurviveRoundTrip() {
        val empty = parseTable("| --- |")
        assertTrue(empty.isNotEmpty())
        assertTrue(empty.first().isNotEmpty())

        val md = "| A | B | C |\n| :--- | :---: | ---: |\n| 1 | 2 | 3 |"
        val aligns = parseTableAlignments(md)
        val rows = parseTable(md)
        val rewritten = writeTable(rows, aligns)
        assertTrue(rewritten.contains("| :--- | :---: | ---: |"))
    }
}
