package app.odin.editor

import app.odin.core.editor.EditorHistory
import app.odin.core.editor.EditorSelection
import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.PageSelectionOps
import app.odin.core.editor.Segment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PageSelectionTest {
    @Test
    fun copyFromMiddleOfParagraphToMiddleOfTableCell() {
        val md = "Inicio del párrafo.\n\n| Col | Val |\n| --- | --- |\n| Dato | Fin |"
        val doc = MarkdownCodec.parse(md)
        val from = md.indexOf("del párrafo")
        val to = md.indexOf("Fin") + 1
        val sel = EditorSelection(from, to)
        val copied = PageSelectionOps.copyMarkdown(doc, sel)
        assertEquals(md.substring(from, to), copied)
        val emptyDoc = MarkdownCodec.parse("")
        val pasteTr = PageSelectionOps.paste(emptyDoc, EditorSelection(0, 0), copied)
        assertEquals(copied, pasteTr.changes.apply(""))
    }

    @Test
    fun cutAcrossTableAndUndoRestoresOriginal() {
        val md = "Antes.\n\n| A | B |\n| --- | --- |\n| 1 | 2 |\n\nDespués."
        val doc = MarkdownCodec.parse(md)
        val sel = EditorSelection(3, md.length - 3)
        val (cut, tr) = PageSelectionOps.cut(doc, sel)
        assertEquals(md.substring(3, md.length - 3), cut)
        val after = tr.changes.apply(md)
        val history = EditorHistory(coalesceMs = 0L)
        history.record(md, after, sel, tr.selection, userEvent = "delete.cut", timestampMs = 100L)
        val undone = history.undo(after)
        assertNotNull(undone)
        assertEquals(md, undone.first)
    }

    @Test
    fun invertedSelectionCopyCutWrap() {
        val md = "Uno dos tres"
        val doc = MarkdownCodec.parse(md)
        val inverted = EditorSelection(anchor = 7, head = 4) // "dos"
        assertEquals("dos", PageSelectionOps.copyMarkdown(doc, inverted))
        val wrapTr = PageSelectionOps.wrapSelection(doc, inverted, "**")
        assertEquals("Uno **dos** tres", wrapTr.changes.apply(md))
    }

    @Test
    fun pasteMultiPieceMarkdownCreatesSegments() {
        val empty = MarkdownCodec.parse("")
        val snippet = "Intro\n\n| A | B |\n| --- | --- |\n| 1 | 2 |\n\n> [!leer] Sala\n> Oscura."
        val tr = PageSelectionOps.paste(empty, EditorSelection(0, 0), snippet)
        val doc = MarkdownCodec.parse(tr.changes.apply(""))
        assertTrue(doc.segments.any { it is Segment.Prose })
        assertTrue(doc.segments.any { it is Segment.Table })
        assertTrue(doc.segments.any { it is Segment.Callout })
    }
}
