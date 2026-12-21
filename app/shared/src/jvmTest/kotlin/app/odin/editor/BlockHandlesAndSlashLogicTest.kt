package app.odin.editor

import app.odin.core.editor.EditorSelection
import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.PieceCursor
import app.odin.ui.editor.detectSlashTrigger
import app.odin.ui.editor.moveBlockAtOffset
import app.odin.ui.editor.resolveGlobalCursorOffset
import app.odin.ui.editor.splitSegmentsForBlocks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BlockHandlesAndSlashLogicTest {

    @Test
    fun moveBlockHandlerUsesGlobalCursorOffsetNotSegmentStart() {
        val md = "Primero\n\nSegundo\n\nTercero"
        val doc = MarkdownCodec.parse(md)
        // Todo es un solo Segment.Prose; el cursor está dentro de "Segundo" (offset local 11).
        val cursorInSecond = PieceCursor(segmentIndex = 0, offsetInSegment = 11)
        val selInSecond = EditorSelection(anchor = 11, head = 11)
        val globalOffset = resolveGlobalCursorOffset(doc, doc.segments, cursorInSecond, selInSecond)
        assertEquals(11, globalOffset)

        val movedDown = moveBlockAtOffset(md, globalOffset, delta = +1)
        assertNotNull(movedDown)
        assertEquals("Primero\n\nTercero\n\nSegundo", movedDown)

        val movedUp = moveBlockAtOffset(md, globalOffset, delta = -1)
        assertNotNull(movedUp)
        assertEquals("Segundo\n\nPrimero\n\nTercero", movedUp)
    }

    @Test
    fun splitSegmentsForBlocksSplitsMultiParagraphProse() {
        val md = "Uno\n\nDos\n\nTres"
        val doc = MarkdownCodec.parse(md)
        val parts = splitSegmentsForBlocks(doc)
        assertEquals(3, parts.size)
        assertTrue(parts[0].raw.startsWith("Uno"))
        assertTrue(parts[1].raw.startsWith("Dos"))
        assertTrue(parts[2].raw.startsWith("Tres"))
        assertEquals(listOf("Uno", "Dos", "Tres"), parts.map { it.raw })
    }

    @Test
    fun detectSlashTriggerMatchesSlashLineAtEnd() {
        val t1 = detectSlashTrigger("/", 1)
        assertNotNull(t1)
        assertEquals(0, t1.lineStart)
        assertEquals(1, t1.lineEnd)
        assertEquals("", t1.query)

        val t2 = detectSlashTrigger("Hola\n/tab", 9)
        assertNotNull(t2)
        assertEquals(5, t2.lineStart)
        assertEquals(9, t2.lineEnd)
        assertEquals("tab", t2.query)

        assertNull(detectSlashTrigger("Hola /tab", 9))
        assertNull(detectSlashTrigger("/tab", 2))
    }
}
