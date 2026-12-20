package app.odin.editor

import app.odin.core.editor.EditorDocument
import app.odin.core.editor.EditorHistory
import app.odin.core.editor.EditorNavigation
import app.odin.core.editor.EditorSelection
import app.odin.core.editor.InlineMarkdown
import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.NavResult
import app.odin.core.editor.PageSelectionOps
import app.odin.core.editor.PieceCursor
import app.odin.core.editor.ProseEditing
import app.odin.core.editor.Segment
import app.odin.core.notebook.Blocks
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class EditorCoreStagesTest {
    @Test
    fun proseFormattingAndLists() {
        val (bolded, sel) = ProseEditing.toggleWrap("Hola mundo", 5, 10, "**")
        assertEquals("Hola **mundo**", bolded)
        assertEquals(EditorSelection(7, 12), sel)

        val (unbolded, sel2) = ProseEditing.toggleWrap(bolded, sel.start, sel.end, "**")
        assertEquals("Hola mundo", unbolded)
        assertEquals(EditorSelection(5, 10), sel2)

        val (nextBullet, _) = ProseEditing.handleEnter("- Uno", 5)!!
        assertEquals("- Uno\n- ", nextBullet)

        val (endedBullet, _) = ProseEditing.handleEnter("- ", 2)!!
        assertEquals("", endedBullet)

        val (nextNum, _) = ProseEditing.handleEnter("1. Primero", 10)!!
        assertEquals("1. Primero\n2. ", nextNum)

        val (nextTask, _) = ProseEditing.handleEnter("- [x] Hecho", 11)!!
        assertEquals("- [x] Hecho\n- [ ] ", nextTask)

        val toggled = ProseEditing.toggleTaskAtLine("- [ ] Pendiente", 2)
        assertEquals("- [x] Pendiente", toggled)

        val (indented, _) = ProseEditing.indentList("- Nivel", 0, 7, outdent = false)
        assertEquals("  - Nivel", indented)
        val (outdented, _) = ProseEditing.indentList(indented, 0, indented.length, outdent = true)
        assertEquals("- Nivel", outdented)
    }

    @Test
    fun deadKeysAndAccentsRoundTrip() {
        val accented = "á é í ó ú ñ ü Á É Í Ó Ú — pingüino, ñandú, café"
        val doc = MarkdownCodec.parse(accented)
        assertEquals(accented, MarkdownCodec.serialize(doc))
        val spans = InlineMarkdown.parse("Con **negrita** y @[Lord Varn](e_1)")
        assertTrue(spans.any { it.target == "e_1" })
    }

    @Test
    fun insertTableSplitsParagraphInTwo() {
        val text = "Antes.Después."
        val table = "| Col A | Col B |\n| --- | --- |\n| 1 | 2 |"
        val (updated, _) = ProseEditing.insertBlockSplittingParagraph(text, 6, table)
        val doc = MarkdownCodec.parse(updated)
        assertEquals(3, doc.segments.size)
        assertIs<Segment.Prose>(doc.segments[0])
        assertIs<Segment.Table>(doc.segments[1])
        assertIs<Segment.Prose>(doc.segments[2])
    }

    @Test
    fun navigationBetweenPiecesSelectsThenDeletesSpecial() {
        val md = "Intro\n\n| A | B |\n| --- | --- |\n| 1 | 2 |\n\nFinal"
        val doc = MarkdownCodec.parse(md)
        val tableIdx = doc.segments.indexOfFirst { it is Segment.Table }
        val afterIdx = tableIdx + 1

        val firstBs = EditorNavigation.backspaceAtStart(doc, PieceCursor(afterIdx, 0))
        val selected = assertIs<NavResult.Move>(firstBs)
        assertEquals(tableIdx, selected.cursor.segmentIndex)
        assertTrue(selected.cursor.selectedSegment)

        val secondBs = EditorNavigation.backspaceAtStart(doc, selected.cursor)
        val deleted = assertIs<NavResult.DeleteSegment>(secondBs)
        assertEquals(tableIdx, deleted.index)
    }

    @Test
    fun navigationTraverseForwardAndBack() {
        val md = "Primero\n\n> [!leer] Sala\n> Aire frío. ^b-a1\n\nTercero"
        val doc = MarkdownCodec.parse(md)
        var cur = PieceCursor(0, doc.segments[0].length)
        val visited = mutableListOf(cur.segmentIndex)
        repeat(10) {
            val r = EditorNavigation.moveDown(doc, cur)
            if (r is NavResult.Move) {
                cur = r.cursor
                visited += cur.segmentIndex
                val segLen = doc.segments[cur.segmentIndex].length
                cur = cur.copy(offsetInSegment = segLen)
            }
        }
        assertEquals(doc.segments.lastIndex, cur.segmentIndex)
        cur = cur.copy(offsetInSegment = 0)
        repeat(10) {
            val r = EditorNavigation.moveUp(doc, cur)
            if (r is NavResult.Move) {
                cur = r.cursor.copy(offsetInSegment = 0)
            }
        }
        assertEquals(0, cur.segmentIndex)
        assertTrue(visited.size >= doc.segments.size)
    }

    @Test
    fun crossPieceSelectionCopyCutUndo() {
        val md = "Párrafo uno.\n\n| A | B |\n| --- | --- |\n| 1 | 2 |\n\nPárrafo dos."
        val doc = MarkdownCodec.parse(md)
        val sel = EditorSelection(5, md.length - 4)
        val copied = PageSelectionOps.copyMarkdown(doc, sel)
        assertEquals(md.substring(5, md.length - 4), copied)
        assertEquals(listOf(0, 1, 2), PageSelectionOps.touchedSegments(doc, sel))

        val (cut, tr) = PageSelectionOps.cut(doc, sel)
        assertEquals(copied, cut)
        val after = tr.changes.apply(md)
        val history = EditorHistory()
        history.record(md, after, sel, tr.selection, userEvent = "delete.cut")
        val undone = history.undo(after)
        assertNotNull(undone)
        assertEquals(md, undone.first)
    }

    @Test
    fun history200RandomEditsUndoToOriginal() {
        val rng = Random(42)
        val history = EditorHistory(coalesceMs = 0L)
        var doc = "Inicio de campaña con **negrita** y @[Lord Varn](e_1)."
        val original = doc
        val words = listOf("espada", "torre", "goblin", "café", "ñandú", "\n\n> [!cd] 15 Sigilo\n> Texto.")

        repeat(200) { idx ->
            val before = doc
            val pos = if (doc.isEmpty()) 0 else rng.nextInt(0, doc.length + 1)
            doc = if (rng.nextBoolean() || doc.length < 5) {
                val ins = " " + words[rng.nextInt(words.size)]
                doc.substring(0, pos) + ins + doc.substring(pos)
            } else {
                val from = rng.nextInt(0, doc.length - 2)
                val to = rng.nextInt(from + 1, minOf(doc.length, from + 6))
                doc.removeRange(from, to)
            }
            history.record(before, doc, EditorSelection(pos), EditorSelection(pos), "input.edit", idx * 1000L)
        }

        while (history.canUndo) {
            doc = history.undo(doc)!!.first
        }
        assertEquals(original, doc)
    }

    @Test
    fun silentSaveWithBlockIdsPreservesCursor() {
        val before = "> [!cd] 15 Percepción\n> Miran el techo.\n\nEscribiendo aquí."
        val cursor = before.indexOf("aquí")
        val withId = Blocks.ensureIds(before) { "b-z9y8" }
        val diff = app.odin.core.editor.ChangeSet.diff(before, withId)
        val mapped = diff.mapPos(cursor)
        assertEquals("aquí", withId.substring(mapped, mapped + 4))
    }

    @Test
    fun performance20kWordsParseWithinBudget() {
        val base = "Los aventureros cruzan el puente antiguo bajo la tormenta mientras revisan sus notas.\n\n"
        val doc20k = base.repeat(1600) // ~20,800 palabras
        val t0 = System.nanoTime()
        val parsed = MarkdownCodec.parse(doc20k)
        val ms = (System.nanoTime() - t0) / 1_000_000.0
        assertTrue(parsed.segments.isNotEmpty())
        assertTrue(ms < 1000.0, "Parseo de 20k palabras tardó demasiado: ${ms}ms")
    }
}
