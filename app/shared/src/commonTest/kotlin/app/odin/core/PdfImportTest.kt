package app.odin.core

import app.odin.core.PdfImport.OnDuplicate
import app.odin.core.PdfImport.Page
import kotlin.test.*

class PdfImportTest {
    private val wolf = "LOBO GRIS\nBestia Mediana, sin alineamiento\nClase de armadura 13 (armadura natural)\nPuntos de golpe 11 (2d8 + 2)\nVelocidad 40 pies\nFUE DES CON INT SAB CAR\n12 (+1) 15 (+2) 12 (+1) 3 (-4) 12 (+1) 6 (-2)\nDesafío 1/4 (50 PX)\nAcciones\nMordisco. Ataque de arma cuerpo a cuerpo: +4 al ataque. Impacto: 7 (2d4 + 2) de daño perforante."

    @Test fun readsPageRanges() {
        assertEquals(listOf(3, 4, 5, 8), PdfImport.pages("3-5, 8", 20)); assertEquals(listOf(1, 2), PdfImport.pages(" ", 2)); assertEquals(listOf(9, 10), PdfImport.pages("9-40", 10))
        listOf("0", "5-3", "a", "21", "3--4", "99999999999").forEach { assertNull(PdfImport.pages(it, 20), it) }
    }

    @Test fun findsEveryStatBlockWithItsPage() {
        val d = PdfImport.creatures(listOf(Page(4, "Capítulo 2\nUn texto cualquiera.\n$wolf"), Page(5, wolf.replace("LOBO GRIS", "Lobo huargo") + "\n"), Page(6, "ca 12 no es criatura")), "Mi libro")
        assertEquals(listOf("Lobo gris" to 4, "Lobo huargo" to 5), d.map { it.entry.name to it.page })
        assertEquals(13, d[0].entry.stats!!.armorClass); assertEquals(1, d[0].entry.stats!!.attacks.size, "el ataque no se pasa al siguiente")
        assertEquals("Mi libro, página 4", d[0].entry.credit)
    }

    @Test fun understandsWhatAModelAnswers() {
        val batch = listOf(Page(7, "x"), Page(8, "y"))
        val reply = "Claro:\n```json\n[{\"nombre\":\"Lía\",\"tipo\":\"Personaje\",\"resumen\":\"Bruja\",\"texto\":\"Vive [lejos]\",\"pagina\":8},{\"tipo\":\"lugar\"},3,{\"nombre\":\"La Mano\",\"tipo\":\"Facción\",\"pagina\":\"99\"},{\"nombre\":\"Lobo\",\"tipo\":\"criatura\",\"bloque\":${kotlinx.serialization.json.JsonPrimitive(wolf)}}]\n```"
        val d = PdfImport.read(reply, batch, "Libro")
        assertEquals(listOf(Category.CHARACTER, Category.FACTION, Category.CREATURE), d.map { it.entry.category })
        assertEquals(listOf(8, 7, 7), d.map { it.page }); assertEquals(11, d[2].entry.stats!!.hitPoints)
        assertTrue(PdfImport.read("[]", batch, "L").isEmpty())
        assertFailsWith<IllegalArgumentException> { PdfImport.read("No pude leerlo", batch, "L") }; assertFailsWith<IllegalArgumentException> { PdfImport.read("[{\"nombre\":", batch, "L") }
    }

    @Test fun duplicatesNeverOverwriteWhatTheDmWrote() {
        val c = Campaign(id = "c", name = "C", entries = listOf(Entry("mia", Category.CHARACTER, "Lía", summary = "La mía")))
        fun d(how: OnDuplicate) = PdfImport.check(listOf(PdfImport.Draft(Entry("n", Category.CHARACTER, " lia ", summary = "La del libro", body = "Texto"), 1)), c).map { it.copy(onDuplicate = how) }
        assertEquals("mia", d(OnDuplicate.SKIP).single().duplicateOf)
        assertEquals(c, PdfImport.apply(c, d(OnDuplicate.SKIP), 5)); assertEquals(2, PdfImport.apply(c, d(OnDuplicate.ADD), 5).entries.size)
        PdfImport.apply(c, d(OnDuplicate.FILL), 5).entries.single().let { assertEquals("La mía", it.summary); assertEquals("Texto", it.body); assertEquals("Lía", it.name) }
        assertEquals(c, PdfImport.apply(c, d(OnDuplicate.ADD).map { it.copy(chosen = false) }, 5))
    }

    @Test fun splitsLongDocumentsWithoutLosingPages() {
        val p = (1..9).map { Page(it, "a".repeat(5_000)) } + Page(10, "  ") + Page(11, "b".repeat(50_000))
        assertEquals((1..9).toList() + 11, PdfImport.batches(p).flatten().map { it.page }); assertEquals(6, PdfImport.batches(p).size)
    }
}
