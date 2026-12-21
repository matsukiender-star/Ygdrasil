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

    @Test
    fun thirdReview_externalUndoRemovingCalloutRemapsCursorAndParagraphButtonHitsRightLine() {
        val before = "Intro\n\n> [!leer] Sala\n> Texto.\n\n- [ ] tarea boton\n- dos\nultima linea"
        val after = "Intro\n\n- [ ] tarea boton\n- dos\nultima linea"
        val prevDoc = MarkdownCodec.parse(before)
        val nextDoc = MarkdownCodec.parse(after)

        val segIdx = prevDoc.segments.indexOfLast { it is Segment.Prose }
        val seg = prevDoc.segments[segIdx]
        val prevDisplay = ProseBoundary.strip(seg.raw, hasPrevSpecial = true, hasNextSpecial = false)
        val cursorOffsetInDisplay = prevDisplay.indexOf("ultima linea") + 3

        val (newCursor, newSel) = ProseBoundary.remapAfterExternalEdit(
            prevDoc = prevDoc,
            nextDoc = nextDoc,
            cursor = app.odin.core.editor.PieceCursor(segIdx, cursorOffsetInDisplay),
            activeSelection = EditorSelection(cursorOffsetInDisplay, cursorOffsetInDisplay),
        )
        assertEquals(0, newCursor.segmentIndex)
        val (quoted, _) = ProseEditing.toggleLinePrefix(nextDoc.markdown, newSel.start, newSel.end, "> ")
        assertTrue(quoted.contains("- [ ] tarea boton"))
        assertTrue(quoted.contains("- dos"))
        assertTrue(quoted.endsWith("> ultima linea"))
    }

    @Test
    fun thirdReview_externalBlockIdInjectionRemapsCursorWithoutDrifting() {
        val before = "> [!cd] 15 Percepción\n> Texto.\n\nLinea final"
        val after = Blocks.ensureIds(before) { "b-id9999" }
        val prevDoc = MarkdownCodec.parse(before)
        val nextDoc = MarkdownCodec.parse(after)

        val segIdx = prevDoc.segments.indexOfLast { it is Segment.Prose }
        val prevDisplay = ProseBoundary.strip(prevDoc.segments[segIdx].raw, hasPrevSpecial = true, hasNextSpecial = false)
        val localPos = prevDisplay.indexOf("final")

        val (newCursor, newSel) = ProseBoundary.remapAfterExternalEdit(
            prevDoc = prevDoc,
            nextDoc = nextDoc,
            cursor = app.odin.core.editor.PieceCursor(segIdx, localPos),
            activeSelection = EditorSelection(localPos, localPos),
        )
        val newDisplay = ProseBoundary.strip(nextDoc.segments[newCursor.segmentIndex].raw, hasPrevSpecial = true, hasNextSpecial = false)
        assertEquals(localPos, newSel.start)
        assertEquals("final", newDisplay.substring(newSel.start))
    }

    @Test
    fun thirdReview_emptyDocRemapStaysAtZero() {
        val prevDoc = MarkdownCodec.parse("Algo")
        val nextDoc = MarkdownCodec.parse("")
        val (c, s) = ProseBoundary.remapAfterExternalEdit(
            prevDoc, nextDoc, app.odin.core.editor.PieceCursor(0, 2), EditorSelection(2, 2),
        )
        assertEquals(0, c.segmentIndex)
        assertEquals(0, s.start)
        assertEquals(0, s.end)
    }

    @Test
    fun fourthReview_typingBelowTrailingCalloutLeavesBlankLineAndSurvivesIdsAndSave() {
        // Caso 1: página que ya termina en un callout con un solo salto (`\n`).
        val initial = "> [!leer] Sala\n> Texto.\n"
        val doc = MarkdownCodec.parse(initial)
        val lastIdx = doc.segments.lastIndex
        val lastSeg = doc.segments[lastIdx] as Segment.Prose
        val restored = ProseBoundary.restorePreserving(
            originalRaw = lastSeg.raw,
            edited = "debajo de la caja",
            hasPrevSpecial = true,
            hasNextSpecial = false,
            prevIsCallout = true,
        )
        val updated = initial.replaceRange(lastSeg.start, lastSeg.endExclusive, restored)
        assertTrue(updated.contains("> Texto.\n\ndebajo de la caja"))

        // Sobrevive a Blocks.ensureIds y a PageFile.write / PageFile.parse.
        val withId = Blocks.ensureIds(updated) { "b-c4test" }
        assertEquals("> [!leer] Sala\n> Texto. ^b-c4test\n\ndebajo de la caja", withId)

        val page = app.odin.core.notebook.Page(
            id = "p-c4",
            path = "Prueba.md",
            title = "Prueba",
            mode = app.odin.core.notebook.PageMode.FREE,
            body = withId,
        )
        val saved = app.odin.core.notebook.PageFile.write(page)
        val reloaded = app.odin.core.notebook.PageFile.parse("Prueba.md", saved) { "p-c4" }
        assertEquals("> [!leer] Sala\n> Texto. ^b-c4test\n\ndebajo de la caja", reloaded.body)

        // Caso 2: insertar un callout al final deja `\n\n`.
        val (inserted, _) = ProseEditing.insertBlockSplittingParagraph("Intro", 5, "> [!nota]\n> Cuerpo.")
        assertTrue(inserted.endsWith("\n\n"))
    }
}
