package app.odin.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.Segment
import app.odin.core.notebook.BlockParts
import app.odin.core.notebook.CalloutKind
import app.odin.ui.editor.applyBlocksProseEdit
import app.odin.ui.editor.applySlashTemplate
import app.odin.ui.editor.buildReadOnlyProseAnnotated
import app.odin.ui.editor.calloutLabel
import app.odin.ui.editor.detectSlashTrigger
import app.odin.ui.editor.filterSlashOptions
import app.odin.ui.editor.splitSegmentsForBlocks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ClaudeManualFixesTest {

    @Test
    fun blocksModeTypingSlashAbcDoesNotDuplicateParagraph() {
        var md = "Primer párrafo"
        // Simula Enter, Enter en modo Bloques -> split de bloque 0 con un bloque 1 vacío.
        var doc = MarkdownCodec.parse(md)
        var segs = splitSegmentsForBlocks(doc)
        val split = applyBlocksProseEdit(doc, segs, 0, "Primer párrafo\n\n")
        md = split.markdown
        assertEquals("Primer párrafo\n\n", md)
        assertEquals(1, split.focusSegmentIndex)

        var activeIdx = split.focusSegmentIndex!!
        for (typed in listOf("/", "/a", "/ab", "/abc")) {
            doc = MarkdownCodec.parse(md)
            segs = splitSegmentsForBlocks(doc)
            val step = applyBlocksProseEdit(doc, segs, activeIdx, typed)
            md = step.markdown
            if (step.focusSegmentIndex != null) activeIdx = step.focusSegmentIndex!!
        }
        assertEquals("Primer párrafo\n\n/abc", md)
        assertEquals(1, md.split("Primer párrafo").size - 1)
        assertFalse(md.contains("/ab\n"))
        assertFalse(md.contains("/a\n"))
        assertFalse(md.contains("/\n"))
    }

    @Test
    fun slashReadBoxInsertsBlankLinesBeforeAndAfterAndFocusesCallout() {
        val md = "Primero\n/\nSegundo párrafo"
        val lineStart = md.indexOf("/")
        val lineEnd = lineStart + 1
        val res = applySlashTemplate(md, lineStart, lineEnd, "> [!leer]\n> ")
        assertEquals("Primero\n\n> [!leer]\n> \n\nSegundo párrafo", res.markdown)
        assertNotNull(res.insertedBlockOffset)

        val parsed = MarkdownCodec.parse(res.markdown)
        val callout = parsed.segments.firstOrNull { it is Segment.Callout } as? Segment.Callout
        assertNotNull(callout)
        assertFalse(callout.body.contains("Segundo párrafo"))
        assertTrue(res.insertedBlockOffset in callout.start until callout.endExclusive)
        assertTrue(parsed.segments.any { it is Segment.Prose && it.raw.contains("Segundo párrafo") })
    }

    @Test
    fun blocksModeSlashMenuTriggersInNewEmptyBlock() {
        val doc = MarkdownCodec.parse("Primero\n\n")
        val segs = splitSegmentsForBlocks(doc)
        assertEquals(2, segs.size)
        val trig = detectSlashTrigger("/", 1)
        assertNotNull(trig)
        assertEquals("", trig.query)
        assertTrue(filterSlashOptions(trig.query).any { it.label == "Leer en voz alta" })
    }

    @Test
    fun readOnlyProseAndCalloutMatchLibreRendering() {
        val annotated = buildReadOnlyProseAnnotated(
            text = "# Título\n- uno\n- [ ] tarea\n- [x] hecha\n**negrita** @[Kael](e1)",
            accentColor = Color.Red,
            mutedColor = Color.Gray,
        )
        val rendered = annotated.text
        assertFalse(rendered.contains("# Título"))
        assertFalse(rendered.contains("- uno"))
        assertFalse(rendered.contains("- [ ]"))
        assertFalse(rendered.contains("**"))
        assertFalse(rendered.contains("(e1)"))
        assertTrue(rendered.contains("Título"))
        assertTrue(rendered.contains("• uno"))
        assertTrue(rendered.contains("☐ tarea"))
        assertTrue(rendered.contains("☑ hecha"))
        assertTrue(rendered.contains("negrita"))
        assertTrue(rendered.contains("Kael"))
        assertTrue(annotated.getLinkAnnotations(0, rendered.length).any { it.item is LinkAnnotation.Clickable })
        assertEquals("Leer en voz alta", calloutLabel(CalloutKind.READ, "leer"))
        assertEquals("Prueba (CD)", calloutLabel(CalloutKind.CHECK, "cd"))
    }

    @Test
    fun movePartPreservesTrailingNewline() {
        var id = 0
        val withNewline = BlockParts.splitIntoBlocks("Uno\n\nDos\n") { id++ }
        val movedWithNewline = BlockParts.movePart(withNewline, withNewline[0].id, +1)!!
        assertEquals("Dos\n\nUno\n", movedWithNewline.joinToString("") { it.text })

        var id2 = 0
        val withoutNewline = BlockParts.splitIntoBlocks("Uno\n\nDos") { id2++ }
        val movedWithoutNewline = BlockParts.movePart(withoutNewline, withoutNewline[0].id, +1)!!
        assertEquals("Dos\n\nUno", movedWithoutNewline.joinToString("") { it.text })
    }
}
