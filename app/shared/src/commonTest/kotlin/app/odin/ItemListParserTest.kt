package app.odin

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.Inventory
import app.odin.core.InventoryItem
import app.odin.core.InventoryOps
import app.odin.core.ItemListParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Lector de listas de objetos pegadas a mano (una por renglón, separadas por comas o punto y coma). */
class ItemListParserTest {

    @Test
    fun parsesCommasLinesAndQuantities() = assertEquals(
        listOf("Mochila" to 1, "cuerda" to 1, "pociones" to 3, "Daga" to 2, "Flecha" to 20),
        ItemListParser.parse("Mochila, cuerda, 3 pociones\n* Daga x2\nFlecha (20)"),
    )

    @Test
    fun keepsCommasInsideParentheses() = assertEquals(
        listOf("Nota (ubicación, otra librería)" to 1),
        ItemListParser.parse("Nota (ubicación, otra librería)"),
    )

    @Test
    fun numberInsideTheNameStays() = assertEquals(
        listOf("raciones para 5 días" to 1),
        ItemListParser.parse("raciones para 5 días"),
    )

    @Test
    fun mergesRepeatsAndSkipsJunk() = assertEquals(
        listOf("Poción" to 3),
        ItemListParser.parse("Poción ×2\n---\npoción\noro: 610"),
    )

    @Test
    fun readsPrefixXAndOtherBullets() = assertEquals(
        listOf("Poción" to 3, "Daga" to 2, "Mochila" to 1),
        ItemListParser.parse("3x Poción; Daga ×2; • Mochila"),
    )

    @Test
    fun addFromTextMergesIntoExistingRows() {
        val base = Campaign(
            id = "c",
            name = "Prueba",
            entries = listOf(
                Entry("pj", Category.PLAYER, "Liriel", inventory = Inventory(listOf(InventoryItem("i", "Poción", 3)))),
            ),
        )
        val c = InventoryOps.addFromText(base, "pj", "poción, Cuerda", 10)
        val items = c.entries.single().inventory.items
        assertEquals(listOf("Poción", "Cuerda"), items.map { it.name })
        assertEquals(listOf(4, 1), items.map { it.quantity })
        assertEquals(10, c.updatedAt)
        assertEquals(10, c.entries.single().updatedAt)
    }

    @Test
    fun addFromTextOnlyMergesRowsWithoutALink() {
        val base = Campaign(
            id = "c",
            name = "Prueba",
            entries = listOf(
                Entry(
                    "pj", Category.PLAYER, "Liriel",
                    inventory = Inventory(listOf(InventoryItem("i", "Poción", 3, itemEntryId = "rel"))),
                ),
            ),
        )
        val c = InventoryOps.addFromText(base, "pj", "poción", 10)
        val items = c.entries.single().inventory.items
        assertEquals(2, items.size)
        assertEquals(3, items.single { it.itemEntryId == "rel" }.quantity)
        assertNull(items.single { it.itemEntryId == null }.itemEntryId)
    }

    @Test
    fun anXInsideAWordIsPartOfTheName() = assertEquals(
        listOf("Box" to 2, "Fénix 3" to 1, "Anillo de ónix 2" to 1, "Tabla 2x4" to 1, "xilófonos" to 3, "Poción" to 4, "Daga" to 2),
        ItemListParser.parse("Box x2\nFénix 3\nAnillo de ónix 2\nTabla 2x4\n3 xilófonos\nPoción×3\nPoción x1\n2x Daga"),
    )

    @Test
    fun anUnclosedParenthesisStopsAtTheLineEnd() =
        assertEquals(listOf("Bolsa (oro" to 1, "Daga" to 1, "Cuerda" to 1), ItemListParser.parse("Bolsa (oro\nDaga\nCuerda"))

    @Test
    fun hugeNumbersDoNotWrapAround() {
        val big = ItemListParser.parse("99999999999 flechas\n2000000000 virotes\n2000000000 virotes")
        assertEquals(Int.MAX_VALUE, big.single { it.first == "flechas" }.second)
        assertEquals(Int.MAX_VALUE, big.single { it.first == "virotes" }.second)
    }
}
