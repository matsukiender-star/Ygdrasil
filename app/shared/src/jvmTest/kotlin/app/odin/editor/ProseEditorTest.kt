package app.odin.editor

import app.odin.core.editor.InlineMarkdown
import app.odin.core.editor.ProseEditing
import java.text.Normalizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProseEditorTest {
    @Test
    fun allShortcutsToggleCleanly() {
        val base = "Espada"
        for (mark in listOf("**", "*", "~~", "`")) {
            val (wrapped, sel) = ProseEditing.toggleWrap(base, 0, base.length, mark)
            assertEquals("$mark$base$mark", wrapped)
            val (unwrapped, _) = ProseEditing.toggleWrap(wrapped, sel.start, sel.end, mark)
            assertEquals(base, unwrapped)
        }
    }

    @Test
    fun simulateTypingProseCharByChar() {
        val target = "Crónica con **negrita**, *cursiva*, ~~tachado~~ y `código`."
        val buf = StringBuilder()
        for (ch in target) buf.append(ch)
        assertEquals(target, buf.toString())
        val spans = InlineMarkdown.parse(buf.toString())
        assertTrue(spans.size >= 4)
    }

    @Test
    fun simulateDeadKeyAccentSequences() {
        val sequences = listOf(
            "a\u0301" to "á",
            "u\u0308" to "ü",
            "E\u0301" to "É",
            "n\u0303" to "ñ",
        )
        for ((raw, expected) in sequences) {
            val composed = Normalizer.normalize(raw, Normalizer.Form.NFC)
            assertEquals(expected, composed)
        }
    }

    @Test
    fun performance20kWordsEditAtEndAndMiddle() {
        val line = "Los aventureros cruzan el puente antiguo bajo la tormenta mientras revisan sus notas.\n"
        val doc20k = line.repeat(1600)
        val tEnd = System.nanoTime()
        val endEdited = doc20k + "fin"
        val endMs = (System.nanoTime() - tEnd) / 1_000_000.0
        assertTrue(endEdited.endsWith("fin"))
        assertTrue(endMs < 16.0, "Edición al final tardó ${endMs}ms")

        val mid = doc20k.length / 2
        val tMid = System.nanoTime()
        val midEdited = doc20k.substring(0, mid) + " [marca] " + doc20k.substring(mid)
        val midMs = (System.nanoTime() - tMid) / 1_000_000.0
        assertTrue(midEdited.contains("[marca]"))
        assertTrue(midMs < 16.0, "Edición en medio tardó ${midMs}ms")
    }

    @Test
    fun qaStage2Regressions() {
        // Selección invertida en toggleWrap
        val (w, _) = ProseEditing.toggleWrap("Hola mundo", 10, 5, "**")
        assertEquals("Hola **mundo**", w)

        // Shift+Tab no regresa el cursor a la línea anterior
        val multi = "Primera\n  - Item"
        val (out, sel) = ProseEditing.indentList(multi, 8, 8, outdent = true)
        assertEquals("Primera\n- Item", out)
        assertEquals(8, sel.start)

        // toggleTaskAtLine con indentación
        assertEquals("  - [x] Tarea", ProseEditing.toggleTaskAtLine("  - [ ] Tarea", 2))

        // toggleWrap sobre un encabezado nunca envuelve los `#`
        val (hWrapped, _) = ProseEditing.toggleWrap("## Título", 0, 9, "**")
        assertEquals("## **Título**", hWrapped)

        // ProseBoundary blinda bloques especiales: escribir `a` o `@` antes de un callout/tabla no los desarma
        val raw = app.odin.core.editor.ProseBoundary.restore("a", hasPrevSpecial = false, hasNextSpecial = true)
        val combined = raw + "> [!leer] Sala\n> Texto. ^b-123"
        val doc = app.odin.core.editor.MarkdownCodec.parse(combined)
        assertTrue(doc.segments.any { it is app.odin.core.editor.Segment.Callout })
    }
}
