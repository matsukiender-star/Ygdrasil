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
        assertEquals("Título\nUn negrita y cursiva aquí\n[!leer] Caja\ntexto con @Varn\nfin", t().text.text)
    }

    @Test fun cursorLineShowsRawMarkdown() {
        for (line in 0..4) {
            val out = LivePreview.transform(text, line, st).text.text.lines()
            assertEquals(text.lines()[line], out[line], "el renglón $line del cursor se ve crudo")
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
            for (tr in 0..shown.length) assertEquals(tr, m.originalToTransformed(m.transformedToOriginal(tr)), "texto mostrado $tr")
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
        val start = s.indexOf("[!leer]")
        assertTrue(spans.any { it.item.background == box && it.start <= start && it.end > start }, "la caja cubre el encabezado")
        val body = s.indexOf("texto con")
        assertTrue(spans.any { it.item.background == box && it.start <= body && it.end > body })
        assertFalse(spans.any { it.item.background == box && it.start <= s.indexOf("fin") && it.end > s.indexOf("fin") })
    }

    @Test fun hidesBlockIdAfterInlineSymbols() {
        val out = LivePreview.transform("> [!leer] Caja\n> con **negrita** y @[A](x) ^b-ab12\nfin", 2, st).text.text
        assertEquals("[!leer] Caja\ncon negrita y @A\nfin", out)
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
