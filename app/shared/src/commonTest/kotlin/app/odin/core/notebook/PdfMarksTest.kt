package app.odin.core.notebook

import kotlin.test.Test
import kotlin.test.assertEquals

class PdfMarksTest {
    @Test fun roundTrip() {
        val m = PdfMarks(listOf(2, 5), listOf(PdfClip("c1", 3, PdfRect(0.1f, 0.2f, 0.5f, 0.4f), "imagenes/recortes/c1.png", "mapa")))
        assertEquals(m, PdfMarksFile.parse(PdfMarksFile.write(m)))
    }
    @Test fun badTextGivesEmpty() = assertEquals(PdfMarks(), PdfMarksFile.parse("no es json"))
}
