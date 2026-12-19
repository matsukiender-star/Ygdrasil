package app.odin.desktop

import app.odin.core.notebook.PdfRect
import kotlinx.coroutines.runBlocking
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PdfBoxEngineTest {
    private fun pdf(): String {
        val f = File.createTempFile("ygd", ".pdf").also { it.deleteOnExit() }
        PDDocument().use { d ->
            repeat(3) { i ->
                val p = PDPage(); d.addPage(p)
                PDPageContentStream(d, p).use { c ->
                    c.beginText(); c.setFont(PDType1Font(Standard14Fonts.FontName.HELVETICA), 20f)
                    c.newLineAtOffset(50f, 700f); c.showText(if (i == 1) "Hola Puerto Gris" else "Pagina $i"); c.endText()
                }
            }
            d.save(f)
        }
        return f.path
    }

    @Test fun engine() = runBlocking {
        val e = PdfBoxEngine(); val p = pdf()
        assertEquals(3, e.pageCount(p))
        assertEquals(1, e.search(p, "puerto").single().page)
        assertEquals(400, e.render(p, 0, 400).width)
        val png = e.crop(p, 1, PdfRect(0f, 0f, 0.5f, 0.5f), 200)
        assertTrue(png.take(4) == listOf<Byte>(0x89.toByte(), 0x50, 0x4E, 0x47))
    }
}
