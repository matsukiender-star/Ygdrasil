package app.odin.editor

import app.odin.core.editor.EditorNavigation
import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.NavResult
import app.odin.core.editor.PieceCursor
import app.odin.core.editor.Segment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class PieceFocusNavigationTest {
    @Test
    fun exitTableCalloutAndCodeWithArrows() {
        val md = "Arriba\n\n| A | B |\n| --- | --- |\n| 1 | 2 |\n\n> [!leer] Sala\n> Texto.\n\n```kotlin\nval x = 1\n```\n\nAbajo"
        val doc = MarkdownCodec.parse(md)
        val tableIdx = doc.segments.indexOfFirst { it is Segment.Table }
        val calloutIdx = doc.segments.indexOfFirst { it is Segment.Callout }
        val codeIdx = doc.segments.indexOfFirst { it is Segment.CodeBlock }

        val upFromTable = assertIs<NavResult.Move>(EditorNavigation.moveUp(doc, PieceCursor(tableIdx, 0)))
        assertEquals(tableIdx - 1, upFromTable.cursor.segmentIndex)

        val downFromCallout = assertIs<NavResult.Move>(
            EditorNavigation.moveDown(doc, PieceCursor(calloutIdx, doc.segments[calloutIdx].length))
        )
        assertEquals(calloutIdx + 1, downFromCallout.cursor.segmentIndex)

        val downFromCode = assertIs<NavResult.Move>(
            EditorNavigation.moveDown(doc, PieceCursor(codeIdx, doc.segments[codeIdx].length))
        )
        assertEquals(codeIdx + 1, downFromCode.cursor.segmentIndex)
    }

    @Test
    fun tableTabMathAdvancesAndWrapsRows() {
        val totalRows = 3
        val totalCols = 2
        fun move(row: Int, col: Int, forward: Boolean): Pair<Int, Int>? {
            val flat = row * totalCols + col + if (forward) 1 else -1
            if (flat < 0 || flat >= totalRows * totalCols) return null
            return (flat / totalCols) to (flat % totalCols)
        }
        assertEquals(0 to 1, move(0, 0, true))
        assertEquals(1 to 0, move(0, 1, true))
        assertEquals(0 to 1, move(1, 0, false))
        assertEquals(null, move(0, 0, false))
        assertEquals(null, move(2, 1, true))
    }
}
