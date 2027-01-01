package app.odin.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import app.odin.core.editor.MarkdownCodec
import app.odin.core.editor.Segment
import app.odin.core.notebook.BlockParts
import app.odin.core.notebook.CalloutKind
import app.odin.ui.editor.insertNewParagraph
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
    fun blocksModeNewParagraphTypedLetterByLetterStaysOwnBlock() {
        var md = "Segundo\n\n- uno\n- dos"
        // Enter Enter al final de "Segundo": el Markdown no cambia y aparece un bloque vacío pendiente.
        val pending = "Segundo".length
        var segs = splitSegmentsForBlocks(MarkdownCodec.parse(md), pending)
        assertEquals(listOf("Segundo", "", "- uno\n- dos"), segs.map { it.raw })
        md = insertNewParagraph(md, pending, "/")
        for (typed in listOf("/a", "/ab", "/abc")) {
            segs = splitSegmentsForBlocks(MarkdownCodec.parse(md))
            val s1 = segs[1]
            assertEquals(typed.dropLast(1), s1.raw)
            md = md.replaceRange(s1.start, s1.endExclusive, typed)
        }
        assertEquals("Segundo\n\n/abc\n\n- uno\n- dos", md)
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
    fun blocksModeHasNoGhostBlocksAndSlicesAreJustText() {
        val md = "# T\n\nUno\n\n> [!leer]\n> a ^b-1\n\n> [!cd] 15 Percepción\n> b\n\nDos\n"
        val segs = splitSegmentsForBlocks(MarkdownCodec.parse(md))
        assertTrue(segs.none { it.raw.isBlank() })
        segs.filterIsInstance<Segment.Prose>().forEach {
            assertEquals(it.raw, md.substring(it.start, it.endExclusive))
            assertFalse(it.raw.startsWith("\n") || it.raw.endsWith("\n"))
        }
        assertEquals(listOf("# T", "Uno", "Dos"), segs.filterIsInstance<Segment.Prose>().map { it.raw })
    }

    @Test
    fun readOnlyProseAndCalloutMatchLibreRendering() {
        val annotated = buildReadOnlyProseAnnotated(
            text = "# Título\n- uno\n- [ ] tarea\n- [x] hecha\n**negrita** @[Kael](e1)",
            accentColor = Color.Red,
            mutedColor = Color.Gray,
            bodySize = androidx.compose.ui.unit.TextUnit(14f, androidx.compose.ui.unit.TextUnitType.Sp),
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
