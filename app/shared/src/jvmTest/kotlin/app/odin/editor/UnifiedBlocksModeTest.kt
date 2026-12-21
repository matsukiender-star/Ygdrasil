package app.odin.editor

import app.odin.core.editor.EditorHistory
import app.odin.core.notebook.BlockParts
import app.odin.ui.editor.filterSlashOptions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class UnifiedBlocksModeTest {
    @Test
    fun slashMenuFiltersAndIncludesCdWithCorrectFormat() {
        val all = filterSlashOptions("")
        assertTrue(all.any { it.label == "Lista numerada" })
        assertTrue(all.any { it.label == "Tarea" })
        assertTrue(all.any { it.label == "Cita" })
        assertTrue(all.any { it.label == "Bloque de código" })

        val cd = filterSlashOptions("cd")
        assertTrue(cd.isNotEmpty())
        assertTrue(cd.first().template.startsWith("> [!cd] 15 Percepción"))
    }

    @Test
    fun moveAndDeleteBlocksUndoByteForByte() {
        val original = "Primero\n\nSegundo\n\nTercero"
        var id = 0
        val parts = BlockParts.splitIntoBlocks(original) { id++ }
        val moved = BlockParts.movePart(parts, parts[0].id, 1)!!
        val afterMove = moved.joinToString("") { it.text }
        assertEquals("Segundo\n\nPrimero\n\nTercero", afterMove)

        val history = EditorHistory(coalesceMs = 0L)
        history.record(original, afterMove, userEvent = "move.block", timestampMs = 100L)

        val deleted = BlockParts.deletePart(moved, moved[1].id)
        val afterDelete = deleted.joinToString("") { it.text }
        assertEquals("Segundo\n\nTercero", afterDelete)
        history.record(afterMove, afterDelete, userEvent = "delete.block", timestampMs = 200L)

        val u1 = history.undo(afterDelete)
        assertNotNull(u1)
        assertEquals(afterMove, u1.first)

        val u2 = history.undo(u1.first)
        assertNotNull(u2)
        assertEquals(original, u2.first)
    }
}
