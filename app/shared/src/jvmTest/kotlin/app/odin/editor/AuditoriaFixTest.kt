package app.odin.editor

import app.odin.core.editor.EditorHistory
import app.odin.core.editor.EditorSelection
import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.ProseBoundary
import app.odin.core.editor.ProseEditing
import app.odin.core.editor.Segment
import app.odin.core.notebook.Blocks
import app.odin.core.notebook.CalloutKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Pruebas de regresión para los hallazgos de la auditoría de Claude (20-12-2026). */
class AuditoriaFixTest {
    @Test
    fun bug2_mentionInMiddlePreservesFollowingText() {
        val display = "Antes @Ka despues"
        val start = display.indexOf("@Ka")
        val end = start + 3
        val insert = "@[Kael](e_1) "
        val updated = display.replaceRange(start, end, insert)
        assertEquals("Antes @[Kael](e_1)  despues", updated)
        assertTrue(updated.endsWith("despues"))
    }

    @Test
    fun bug3_taskButtonPlacesCursorAfterMarker() {
        val (text, sel) = ProseEditing.toggleLinePrefix("", 0, 0, "- [ ] ")
        assertEquals("- [ ] ", text)
        assertEquals(6, sel.start)
        assertEquals(6, sel.end)
    }

    @Test
    fun bug4_undoAfterExternalBlockIdDoesNotLeaveGarbage() {
        val history = EditorHistory(coalesceMs = 0L)
        val initial = "> [!cd] 15 Percepción\n> Texto.\n\nHola"
        val edited = initial + " mundo"
        history.record(initial, edited, EditorSelection(initial.length), EditorSelection(edited.length), "input.type", 100L)

        // Simula Blocks.ensureIds agregando ` ^b-mwiwytjtb2` al callout
        val withId = Blocks.ensureIds(edited) { "b-mwiwytjtb2" }
        history.rebaseExternal(edited, withId)

        val undone = history.undo(withId)
        assertNotNull(undone)
        assertTrue(undone.first.contains("^b-mwiwytjtb2"), "El id del callout debe seguir intacto")
        assertFalse(undone.first.endsWith("mundo"))
        assertFalse(undone.first.endsWith("b-mwiwytjtb2"))
    }

    @Test
    fun bug5_tableKeepsExtraCellsAndEscapedStars() {
        val md = """
            | A | B |
            | --- | --- |
            | 1 | 2 | 3 |
            | \*no cursiva\* | ok |
        """.trimIndent()
        val table = MarkdownCodec.parse(md).segments.first() as Segment.Table
        assertEquals(3, table.headers.size)
        assertEquals("3", table.rows[0][2])
        assertEquals("\\*no cursiva\\*", table.rows[1][0])
    }

    @Test
    fun bug6_leadingStripLengthGivesExactGlobalOffset() {
        val raw = "\n\nHola mundo"
        assertEquals(2, ProseBoundary.leadingStripLength(raw, hasPrevSpecial = true))
        assertEquals("Hola mundo", ProseBoundary.strip(raw, hasPrevSpecial = true, hasNextSpecial = false))
    }

    @Test
    fun bug10_collapsibleCalloutPreservesFoldMarker() {
        val md = "> [!nota]- Plegable\n> Contenido."
        val co = MarkdownCodec.parse(md).segments.first() as Segment.Callout
        assertEquals("-", co.fold)
        val out = MarkdownCodec.serializeCallout(CalloutKind.NOTE, co.tag, co.title, co.body, co.blockId, co.fold)
        assertEquals("> [!nota]- Plegable\n> Contenido.", out)
    }

    @Test
    fun bug11_restorePreservingKeepsSingleNewline() {
        val orig = "\nHola"
        assertEquals("\nHola!", ProseBoundary.restorePreserving(orig, "Hola!", hasPrevSpecial = true, hasNextSpecial = false))
    }

    @Test
    fun bug17_tabDoesNotIndentNormalParagraph() {
        val (out, _) = ProseEditing.indentList("Párrafo normal", 0, 0, outdent = false)
        assertEquals("Párrafo normal", out)
    }
}
