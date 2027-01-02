package app.odin.desktop

import app.odin.core.*
import app.odin.core.export.*
import app.odin.core.notebook.Page
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PdfPrinterTest {
    private val printer = PdfPrinter()
    private val c = SampleCampaign.build("Prueba", 1000L).let { c ->
        val long = (1..40).joinToString("\n\n") { "Párrafo $it con **negritas**, *cursivas* y acentos: ñandú, ¿qué?, «así». Un emoji 🎲 que la letra no trae. " + "La marea sube despacio sobre las piedras. ".repeat(4) }
        c.copy(entries = c.entries + (1..5).map { i -> Entry("b$i", Category.CREATURE, "Criatura $i", summary = "Vive en la costa.", stats = StatBlock(armorClass = 12 + i, hitPoints = 20, attacks = listOf(Attack("Mordida", "+4", "1d8+2")), traits = "Olfato agudo. ".repeat(i * i * 8))) }, pages = c.pages + listOf(
            Page("x1", "Novela/Acto 1/Uno.md", "El faro", body = "# Costa\n\n$long\n\n> [!leer] La torre\n> " + "Un viento frío. ".repeat(60)),
            Page("x2", "Novela/Acto 2/Dos.md", "La cueva", body = "## Tabla\n\n| Lugar | Qué hay |\n|---|---|\n" + (1..50).joinToString("\n") { "| Sala $it | ${"algo que pesa ".repeat(it % 7 + 1)} |" } + "\n\n- [ ] por hacer\n- [x] hecho\n1. uno\n2. dos"),
        ))
    }
    private val maker = DocMaker(c, false)

    private fun check(name: String, pdf: ByteArray): String {
        System.getenv("YGD_SHOTS")?.let { d -> File(d).mkdirs(); File(d, "$name.pdf").writeBytes(pdf); printer.jpg(pdf).take(4).forEachIndexed { i, b -> File(d, "$name-$i.jpg").writeBytes(b) } }
        return Loader.loadPDF(pdf).use { PDFTextStripper().getText(it) }
    }

    @Test fun aBookHasCoverIndexAndItsPages() {
        val pdf = printer.pdf(maker.notebook("Novela"), c, Paper.LETTER) { null }
        val text = check("libro", pdf)
        assertTrue("Índice" in text && "Acto 2" in text && "ñandú" in text && "Sala 50" in text, text.take(400))
        // El índice dice la página en la que de verdad está.
        Loader.loadPDF(pdf).use { d ->
            val n = Regex("Acto 2\\s*(\\d+)").find(text)!!.groupValues[1].toInt()
            assertTrue("Acto 2" in PDFTextStripper().apply { startPage = n; endPage = n }.getText(d))
            assertTrue(d.documentCatalog.documentOutline.hasChildren())
        }
    }

    @Test fun theSheetCanBeFilledAndKeepsTheData() {
        val p = c.entries.first { it.category == Category.PLAYER }
        for (compact in listOf(false, true)) {
            val pdf = printer.form(maker.form(p.id, compact)!!, Paper.A4)
            check("hoja-$compact", pdf)
            Loader.loadPDF(pdf).use { d ->
                val fields = d.documentCatalog.acroForm.fields
                assertEquals(p.name, fields.first { it.alternateFieldName == "Nombre" }.valueAsString)
                fields.first { it.alternateFieldName == "Notas" }.setValue("Lo que escriba la gente, con ñ.")
                assertTrue(fields.size > 40)
            }
        }
    }

    @Test fun entriesCardsAndReadingSheet() {
        check("fichas", printer.pdf(maker.entries(Category.CHARACTER), c, Paper.LETTER) { null })
        val cards = printer.pdf(maker.cards(Category.CREATURE), c, Paper.LETTER) { null }
        check("tarjetas", cards)
        check("pj", printer.pdf(maker.entry(c.entries.first { it.category == Category.PLAYER }.id)!!, c, Paper.LETTER) { null })
        Loader.loadPDF(cards).use { assertEquals((c.entries.count { it.category == Category.CREATURE && !it.archived } + 3) / 4, it.numberOfPages) }
    }
}
