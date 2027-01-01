package app.odin

import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.Inventory
import app.odin.core.InventoryItem
import app.odin.core.PlayerDiff
import app.odin.core.PlayerExchange
import app.odin.core.PlayerProfile
import app.odin.core.StatBlock
import app.odin.core.system.Recurso
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PlayerExchangeTest {
    private val pj = Entry(
        "e_kael", Category.PLAYER, "Kael", body = "Notas del DM: traicionará al grupo", tags = listOf("principal"),
        stats = StatBlock(armorClass = 15, hitPoints = 20), player = PlayerProfile(playerName = "Ana"),
        inventory = Inventory(items = listOf(InventoryItem("i1", "Espada", 1), InventoryItem("i2", "Antorcha", 5)), money = mapOf("po" to 10)),
    )

    @Test
    fun exportLeavesDmNotesOutAndReadsBack() {
        val text = PlayerExchange.export(pj, "Bruma sobre Puerto Gris", 1L)
        assertTrue("traicionará" !in text)
        val f = PlayerExchange.read(text)
        assertEquals("Kael", f.entry.name)
        assertEquals("Bruma sobre Puerto Gris", f.campaignName)
        assertFailsWith<IllegalArgumentException> { PlayerExchange.read("{\"hola\":1}") }
        assertFailsWith<IllegalArgumentException> { PlayerExchange.read(text.replace("\"version\": 1", "\"version\": 9")) }
    }

    @Test
    fun mergeKeepsWhatIsTheDms() {
        val fromPlayer = PlayerExchange.read(PlayerExchange.export(pj, "", 1L)).entry
            .let { it.copy(stats = it.stats!!.copy(hitPoints = 27), inventory = it.inventory.copy(money = mapOf("po" to 3))) }
        val merged = PlayerExchange.merge(pj, fromPlayer, 2L)
        assertEquals("Notas del DM: traicionará al grupo", merged.body)
        assertEquals(listOf("principal"), merged.tags)
        assertEquals(27, merged.stats!!.hitPoints)
        assertEquals(3, merged.inventory.money["po"])
    }

    @Test
    fun diffListsWhatChanged() {
        val after = pj.copy(
            stats = pj.stats!!.copy(hitPoints = 27),
            inventory = pj.inventory.copy(items = listOf(InventoryItem("i1", "Espada", 1), InventoryItem("i2", "Antorcha", 2), InventoryItem("i3", "Cuerda", 1)), money = mapOf("po" to 3)),
        )
        val ch = PlayerDiff.diff(pj, after).associate { it.label to (it.before to it.after) }
        assertEquals("20" to "27", ch["PG"])
        assertEquals("10" to "3", ch["po"])
        assertEquals("×5" to "×2", ch["Antorcha"])
        assertEquals("—" to "Cuerda ×1", ch["Objeto nuevo"])
        assertTrue("Espada" !in ch)
        assertTrue(PlayerDiff.diff(pj, pj).isEmpty())
    }

    @Test
    fun diffShowsResourcesAndInspiration() {
        val before = pj.copy(player = pj.player!!.copy(resources = listOf(Recurso("furia", "Furia", "2")), resourcesUsed = mapOf("furia" to 1, "dados_golpe" to 1)))
        val after = pj.copy(player = pj.player!!.copy(resources = listOf(Recurso("furia", "Furia", "3")), resourcesUsed = mapOf("furia" to 2, "dados_golpe" to 1), inspired = true))
        val ch = PlayerDiff.diff(before, after).associate { it.label to (it.before to it.after) }
        assertEquals("Furia (2)" to "Furia (3)", ch["Recursos"])
        assertEquals("1" to "2", ch["Furia: gastados"])
        assertEquals("No" to "Sí", ch["Inspiración"])
        assertEquals(3, ch.size) // lo que no cambió no sale
    }
}
