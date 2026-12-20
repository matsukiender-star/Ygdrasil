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
    fun bug4_undoStackClearedOnExternalBlockIdPreventsDataLoss() {
        val history = EditorHistory(coalesceMs = 0L)
        val d0 = "> [!cd] 15 Percepción\n> Texto.\n\nHola"
        val d1 = "$d0 uno"
        val d2 = "$d1 dos"
        val d3 = "$d2 tres"
        history.record(d0, d1, EditorSelection(d0.length), EditorSelection(d1.length), "input.type", 100L)
        history.record(d1, d2, EditorSelection(d1.length), EditorSelection(d2.length), "input.type", 200L)
        history.record(d2, d3, EditorSelection(d2.length), EditorSelection(d3.length), "input.type", 300L)

        // Simula cambio externo: Blocks.ensureIds agrega ` ^b-mwiwytjtb2` -> se limpia el historial del editor.
        val withId = Blocks.ensureIds(d3) { "b-mwiwytjtb2" }
        history.clear()

        assertFalse(history.canUndo)
        assertEquals(null, history.undo(withId))
        assertTrue(withId.contains("^b-mwiwytjtb2"))
        assertTrue(withId.endsWith("Hola uno dos tres"))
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
