package app.odin

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import app.odin.ui.notebook.LivePreview
import app.odin.ui.notebook.LiveStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.measureTime

class LivePreviewTest {
    private val box = Color(0xFF223344)
    private val st = LiveStyle(Color.Red, Color.Gray, box)
    private val text = "# Título\nUn **negrita** y *cursiva* aquí\n> [!leer] Caja\n> texto con @[Varn](id-1)\nfin"

    /** Cursor al final: el último renglón es el crudo, los demás se esconden. */
    private fun t(cursorLine: Int = 4) = LivePreview.transform(text, cursorLine, st)

    @Test fun hidesSymbolsOutsideCursorLine() {
        assertEquals("Título\nUn negrita y cursiva aquí\nLEER EN VOZ ALTA · Caja\ntexto con @Varn\nfin", t().text.text)
    }

    @Test fun cursorLineShowsRawMarkdown() {
        for (line in 0..4) {
            val out = LivePreview.transform(text, line, st).text.text.lines()
            // el renglón del cursor se ve crudo, salvo el id de las menciones: `](id)` no se muestra nunca
            assertEquals(text.lines()[line].replace("(id-1)", ""), out[line], "el renglón $line del cursor se ve crudo")
        }
    }

    @Test fun roundTripKeepsEveryPosition() {
        for (line in 0..4) {
            val m = LivePreview.transform(text, line, st).offsetMapping
            val shown = LivePreview.transform(text, line, st).text.text
            for (o in 0..text.length) {
                val tr = m.originalToTransformed(o)
                assertTrue(tr in 0..shown.length, "posición $o fuera de rango")
                val back = m.transformedToOriginal(tr)
                // lo escondido manda el cursor a su final; lo visible vuelve igual
                assertEquals(tr, m.originalToTransformed(back), "ida y vuelta estable en $o (cursor en renglón $line)")
            }
            // dentro de una etiqueta cambiada el cursor cae al final de ella, así que basta con que ya sea estable
            for (tr in 0..shown.length) {
                val o = m.transformedToOriginal(tr)
                assertEquals(o, m.transformedToOriginal(m.originalToTransformed(o)), "texto mostrado $tr")
            }
        }
    }

    @Test fun visiblePositionsComeBackSame() {
        val m = t().offsetMapping
        val at = text.indexOf("negrita")
        for (o in at until at + "negrita".length) assertEquals(o, m.transformedToOriginal(m.originalToTransformed(o)))
        // el cursor no cae dentro de ** ni de #: va al final de lo escondido
        val star = text.indexOf("**")
        assertEquals(star + 2, m.transformedToOriginal(m.originalToTransformed(star + 1)))
    }

    @Test fun calloutIsMarkedAsBox() {
        val spans = t().text.spanStyles
        val s = t().text.text
        val start = s.indexOf("LEER EN VOZ ALTA")
        assertTrue(spans.any { it.item.background == box && it.start <= start && it.end > start }, "la caja cubre el encabezado")
        val body = s.indexOf("texto con")
        assertTrue(spans.any { it.item.background == box && it.start <= body && it.end > body })
        assertFalse(spans.any { it.item.background == box && it.start <= s.indexOf("fin") && it.end > s.indexOf("fin") })
    }

    @Test fun hidesBlockIdAfterInlineSymbols() {
        val out = LivePreview.transform("> [!leer] Caja\n> con **negrita** y @[A](x) ^b-ab12\nfin", 2, st).text.text
        assertEquals("LEER EN VOZ ALTA · Caja\ncon negrita y @A\nfin", out)
    }

    @Test fun calloutHeadersBecomeLabels() {
        fun head(src: String) = LivePreview.transform("$src\nfin", 1, st).text.text.lines()[0]
        assertEquals("CD 15 · Percepción", head("> [!cd 15 Percepción]"))
        assertEquals("CD 12 · Investigación · Pista", head("> [!cd 12 Investigación] Pista ^b-ab12"))
        assertEquals("SECRETO", head("> [!secreto]"))
        assertEquals("ENCUENTRO · Guardianes", head("> [!encuentro] Guardianes"))
        assertEquals("PREGUNTA · ¿Qué quiere?", head("> [!pregunta] ¿Qué quiere?"))
        assertEquals("[!nota] Algo", head("> [!nota] Algo"))
    }

    @Test fun mappingAroundLabelStaysCoherent() {
        val src = "> [!leer] Caja\nfin"
        val m = LivePreview.transform(src, 1, st).offsetMapping
        val after = src.indexOf(" Caja")
        // el cursor justo después de la etiqueta vuelve al mismo punto del texto original
        assertEquals(after, m.transformedToOriginal(m.originalToTransformed(after)))
        // dentro de la etiqueta cae al final de [!leer]
        assertEquals(after, m.transformedToOriginal(3))
    }

    @Test fun tableBarsAreMuted() {
        val src = "| A | B |\n|---|---|\n| 1 | 2 |\nfin"
        val out = LivePreview.transform(src, 3, st).text
        assertEquals(src, out.text)
        val muted = out.spanStyles.filter { it.item.color == Color.Gray }
        assertTrue(muted.any { it.start == src.indexOf('|') && it.end == it.start + 1 }, "barra atenuada")
        assertTrue(muted.any { it.start == src.indexOf("|---") && it.end - it.start == 1 })
        val sep = src.indexOf("|---")
        assertTrue((sep until sep + 7).all { i -> muted.any { it.start <= i && it.end > i } }, "el renglón |---| entero atenuado")
        assertFalse(muted.any { it.start == src.indexOf('1') })
    }

    @Test fun boldGetsBoldWeight() {
        val s = t().text
        val i = s.text.indexOf("negrita")
        assertTrue(s.spanStyles.any { it.item.fontWeight == FontWeight.Bold && it.start <= i && it.end >= i + 7 })
    }

    @Test fun fiveThousandLinesUnder50ms() {
        val big = (1..5000).joinToString("\n") { if (it % 3 == 0) "## Título $it" else if (it % 3 == 1) "Texto **negrita** y *cursiva* con @[Ficha](id-$it)" else "> [!leer] caja $it" }
        repeat(3) { LivePreview.transform(big, 7, st) } // calienta el JIT
        val time = measureTime { LivePreview.transform(big, 2500, st) }
        assertTrue(time.inWholeMilliseconds < 50, "tardó $time")
    }
}
