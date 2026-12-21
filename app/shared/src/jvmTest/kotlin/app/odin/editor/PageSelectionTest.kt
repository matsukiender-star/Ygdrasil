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

    @Test
    fun safeCutAcrossTableDoesNotLeaveBrokenRows() {
        val md = "Antes.\n\n| A | B |\n| --- | --- |\n| 1 | 2 |\n\nDespués."
        val doc = MarkdownCodec.parse(md)
        val sel = EditorSelection(md.indexOf("Antes"), md.indexOf("| 1 |") + 3)
        val (_, tr) = PageSelectionOps.safeCut(doc, sel)
        val after = tr.changes.apply(md)
        assertTrue(!after.contains("| --- |"), "No debe quedar separador GFM huérfano: $after")
        assertTrue(after.contains("Después."))
    }

    @Test
    fun safeWrapAcrossTableAndCalloutPreservesStructure() {
        val md = "Hola\n\n| A | B |\n| --- | --- |\n| 1 | 2 |\n\n> [!leer] Sala\n> Aire frío. ^b-123"
        val doc = MarkdownCodec.parse(md)
        val tr = PageSelectionOps.safeWrapSelection(doc, EditorSelection(0, md.length), "**")
        val after = tr.changes.apply(md)
        assertTrue(after.contains("**Hola**"))
        assertTrue(after.contains("| --- | --- |"))
        assertTrue(after.contains("> [!leer] Sala"))
        assertTrue(after.contains("^b-123"))
    }

    @Test
    fun toPlainTextCleansMarkdownAndKeepsNames() {
        val md = "## Título\n\nCon **negrita** y @[Lord Varn](e_1).\n> [!leer] Sala\n> Aire. ^b-1"
        val plain = PageSelectionOps.toPlainText(md)
        assertTrue(plain.contains("Título"))
        assertTrue(plain.contains("@Lord Varn"))
        assertTrue(!plain.contains("**"))
        assertTrue(!plain.contains("^b-1"))
        assertTrue(!plain.contains("[!leer]"))
    }
}
