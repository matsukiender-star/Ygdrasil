package app.odin.editor

import app.odin.core.editor.EditorNavigation
import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.NavResult
import app.odin.core.editor.PieceCursor
import app.odin.core.editor.Segment
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class EditorNavigationTest {
    @Test
    fun consecutiveSpecialPiecesSelectAndDeleteInTwoSteps() {
        val md = "| A | B |\n| --- | --- |\n| 1 | 2 |\n\n> [!leer] Sala\n> Aire.\n\n![Img](a.png)\n\n```\ncode\n```"
        val doc = MarkdownCodec.parse(md)
        val tableIdx = doc.segments.indexOfFirst { it is Segment.Table }
        val nextIdx = tableIdx + 1

        val first = assertIs<NavResult.Move>(EditorNavigation.backspaceAtStart(doc, PieceCursor(nextIdx, 0)))
        assertEquals(tableIdx, first.cursor.segmentIndex)
        assertTrue(first.cursor.selectedSegment)

        val second = assertIs<NavResult.DeleteSegment>(EditorNavigation.backspaceAtStart(doc, first.cursor))
        assertEquals(tableIdx, second.index)
    }

    @Test
    fun deleteAtEndSelectsNextSpecialPiece() {
        val md = "Intro\n\n> [!cd] 15 Percepción\n> Texto."
        val doc = MarkdownCodec.parse(md)
        val calloutIdx = doc.segments.indexOfFirst { it is Segment.Callout }
        val first = assertIs<NavResult.Move>(EditorNavigation.deleteAtEnd(doc, PieceCursor(0, doc.segments[0].length)))
        assertEquals(calloutIdx, first.cursor.segmentIndex)
        assertTrue(first.cursor.selectedSegment)
    }

    @Test
    fun traverseMasterDocumentStartToEndAndBack() {
        val file = listOf(File("pruebas/documento-maestro.md"), File("../../pruebas/documento-maestro.md")).first { it.exists() }
        val doc = MarkdownCodec.parse(file.readText())
        var cur = PieceCursor(0, doc.segments[0].length)
        var steps = 0
        while (cur.segmentIndex < doc.segments.lastIndex && steps < 50) {
            val r = EditorNavigation.moveDown(doc, cur)
            if (r is NavResult.Move) {
                cur = r.cursor.copy(offsetInSegment = doc.segments[r.cursor.segmentIndex].length)
            }
            steps++
        }
        assertEquals(doc.segments.lastIndex, cur.segmentIndex)

        cur = cur.copy(offsetInSegment = 0)
        steps = 0
        while (cur.segmentIndex > 0 && steps < 50) {
            val r = EditorNavigation.moveUp(doc, cur)
            if (r is NavResult.Move) {
                cur = r.cursor.copy(offsetInSegment = 0)
            }
            steps++
        }
        assertEquals(0, cur.segmentIndex)
    }
}
