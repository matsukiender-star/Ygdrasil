package app.odin

import app.odin.core.Campaign
import app.odin.core.CampaignOps
import app.odin.core.Category
import app.odin.core.CurrencyOps
import app.odin.core.ItemProfile
import app.odin.core.moneyRows
import app.odin.core.history
import app.odin.core.SessionLog
import app.odin.core.Entry
import app.odin.core.Inventory
import app.odin.core.InventoryItem
import app.odin.core.InventoryOps
import app.odin.core.PlayerProfile
import app.odin.core.StatBlock
import app.odin.core.label
import app.odin.core.withCategory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InventoryTest {
    private val base = Campaign(
        id = "c",
        name = "Prueba",
        entries = listOf(
            Entry(
                "liriel", Category.PLAYER, "Liriel",
                player = PlayerProfile("Ana", "Elfa"),
                stats = StatBlock(hitPoints = 30),
                inventory = Inventory(
                    listOf(
                        InventoryItem("pocion", "Poción", 3, "de curación"),
                        InventoryItem("reliquia", "La reliquia", 1, itemEntryId = "rel"),
                    ),
                    mapOf("Oro" to 10),
                ),
            ),
            Entry("varn", Category.CHARACTER, "Varn", inventory = Inventory(listOf(InventoryItem("p2", "poción ", 1, "suya")))),
            Entry("puerto", Category.PLACE, "Puerto"),
            Entry("rel", Category.ITEM, "La reliquia"),
        ),
    )

    private fun Campaign.inv(id: String) = entries.single { it.id == id }.inventory.items

    @Test
    fun givePartOfAStackMergesByName() {
        val c = InventoryOps.give(base, "liriel", "pocion", "varn", 2, 10)
        assertEquals(1, c.inv("liriel").single { it.id == "pocion" }.quantity)
        assertEquals(1, c.inv("varn").size)
        assertEquals(3, c.inv("varn").single().quantity)
        assertEquals("suya", c.inv("varn").single().note)
        assertEquals(10, c.updatedAt)
    }

    @Test
    fun giveMoreThanThereIsGivesEverythingAndRemovesTheRow() {
        val c = InventoryOps.give(base, "liriel", "pocion", "varn", 99, 10)
        assertTrue(c.inv("liriel").none { it.id == "pocion" })
        assertEquals(4, c.inv("varn").single().quantity)
    }

    @Test
    fun giveZeroOrNegativeGivesOne() {
        for (q in listOf(0, -5)) {
            val c = InventoryOps.give(base, "liriel", "pocion", "varn", q, 10)
            assertEquals(2, c.inv("liriel").single { it.id == "pocion" }.quantity)
            assertEquals(2, c.inv("varn").single().quantity)
        }
    }

    @Test
    fun giveToSomeoneWithoutTheItemAddsANewRow() {
        val c = InventoryOps.give(base, "varn", "p2", "liriel", 1, 10)
        assertTrue(c.inv("varn").isEmpty())
        assertEquals(4, c.inv("liriel").single { it.id == "pocion" }.quantity)
        val back = InventoryOps.give(c, "liriel", "reliquia", "varn", 1, 11)
        val row = back.inv("varn").single()
        assertEquals("La reliquia", row.name)
        assertEquals("rel", row.itemEntryId)
        assertTrue(back.inv("liriel").none { it.id == "reliquia" })
    }

    @Test
    fun linkedItemKeepsItsLinkWhenGiven() {
        val c = InventoryOps.give(base, "liriel", "reliquia", "varn", 1, 10)
        assertEquals("rel", c.inv("varn").single { it.itemEntryId != null }.itemEntryId)
        assertEquals(listOf("varn"), InventoryOps.holdersOf(c, "rel").map { it.first.id })
    }

    @Test
    fun linkedAndUnlinkedRowsWithTheSameNameDoNotMerge() {
        val c0 = InventoryOps.addItem(base, "varn", InventoryItem("copia", "La reliquia", 1), 5)
        val c = InventoryOps.give(c0, "liriel", "reliquia", "varn", 1, 10)
        assertEquals(3, c.inv("varn").size)
    }

    @Test
    fun cannotGiveToSelfOrToAPlace() {
        assertFailsWith<IllegalArgumentException> { InventoryOps.give(base, "liriel", "pocion", "liriel", 1, 10) }
        assertFailsWith<IllegalArgumentException> { InventoryOps.give(base, "liriel", "pocion", "puerto", 1, 10) }
        assertFailsWith<IllegalArgumentException> { InventoryOps.give(base, "liriel", "nada", "varn", 1, 10) }
        assertFailsWith<IllegalArgumentException> { InventoryOps.give(base, "liriel", "pocion", "fantasma", 1, 10) }
    }

    @Test
    fun deletingTheItemEntryKeepsTheRowsByName() {
        val c = CampaignOps.deleteEntry(base, "rel", 10)
        val row = c.inv("liriel").single { it.id == "reliquia" }
        assertNull(row.itemEntryId)
        assertEquals("La reliquia", row.label(c))
    }

    @Test
    fun linkedRowShowsTheCurrentNameOfItsEntry() {
        val c = CampaignOps.upsertEntry(base, base.entries.single { it.id == "rel" }.copy(name = "Reliquia del Alba"), 10)
        assertEquals("Reliquia del Alba", c.inv("liriel").single { it.id == "reliquia" }.label(c))
    }

    @Test
    fun createItemEntryLinksTheRow() {
        val (c, id) = InventoryOps.createItemEntry(base, "liriel", "pocion", 10)
        val created = c.entries.single { it.id == id }
        assertEquals(Category.ITEM, created.category)
        assertEquals("Poción", created.name)
        assertEquals(id, c.inv("liriel").single { it.id == "pocion" }.itemEntryId)
    }

    @Test
    fun addUpdateAndRemoveRows() {
        var c = InventoryOps.addItem(base, "varn", InventoryItem("x", "Cuerda"), 10)
        c = InventoryOps.updateItem(c, "varn", InventoryItem("x", "Cuerda de seda", 12000), 11)
        assertEquals(9999, c.inv("varn").single { it.id == "x" }.quantity)
        c = InventoryOps.updateItem(c, "varn", InventoryItem("x", "Cuerda de seda", -3), 12)
        assertEquals(0, c.inv("varn").single { it.id == "x" }.quantity)
        c = InventoryOps.removeItem(c, "varn", "x", 13)
        assertTrue(c.inv("varn").none { it.id == "x" })
        assertEquals(13, c.entries.single { it.id == "varn" }.updatedAt)
    }

    @Test
    fun coinsAndQuantitiesNeverGoNegative() {
        val c = InventoryOps.setMoney(InventoryOps.setMoney(base, "liriel", "Oro", -5, 10), "liriel", "Plata", 3, 11)
        assertEquals(mapOf("Oro" to 0, "Plata" to 3), c.entries.single { it.id == "liriel" }.inventory.money)
    }

    @Test
    fun playerToNpcAndBackKeepsEverything() {
        val pj = base.entries.single { it.id == "liriel" }
        val back = pj.withCategory(Category.CHARACTER).withCategory(Category.PLAYER)
        assertEquals(pj.player, back.player)
        assertEquals(pj.stats, back.stats)
        assertEquals(pj.inventory, back.inventory)
        assertNotNull(back.npc)
    }

    @Test
    fun newPlayerGetsProfileAndSheet() {
        val e = Entry("n", Category.NOTE, "Nuevo").withCategory(Category.PLAYER)
        assertEquals(Category.PLAYER, e.category)
        assertNotNull(e.player)
        assertNotNull(e.stats)
        assertNull(e.npc)
        assertTrue(Category.PLAYER.hasInventory && Category.CHARACTER.hasInventory && Category.CREATURE.hasInventory)
        assertTrue(!Category.PLACE.hasInventory && !Category.ITEM.hasInventory)
    }

    @Test
    fun sampleCampaignShowsPlayersWithInventory() {
        val c = app.odin.core.SampleCampaign.build("Ejemplo", 1L)
        val pjs = c.entries.filter { it.category == Category.PLAYER }
        assertEquals(2, pjs.size)
        assertTrue(pjs.all { it.player != null && it.stats != null && it.inventory.items.isNotEmpty() })
        val llave = c.entries.single { it.name == "Llave de la marea" && it.category == Category.ITEM }
        assertEquals(listOf("Mirra Solveig"), InventoryOps.holdersOf(c, llave.id).map { it.first.name })
    }

    @Test
    fun givingAnEmptyRowCreatesNothing() {
        val c0 = InventoryOps.updateItem(base, "liriel", InventoryItem("pocion", "Poción", 0), 5)
        assertFailsWith<IllegalArgumentException> { InventoryOps.give(c0, "liriel", "pocion", "varn", 1, 10) }
    }

    @Test
    fun aFullStackOnlyTakesWhatFits() {
        val c0 = InventoryOps.updateItem(base, "varn", InventoryItem("p2", "poción ", 9998, "suya"), 5)
        val c = InventoryOps.give(c0, "liriel", "pocion", "varn", 3, 10)
        assertEquals(9999, c.inv("varn").single().quantity)
        assertEquals(2, c.inv("liriel").single { it.id == "pocion" }.quantity)
        val full = InventoryOps.updateItem(c, "varn", InventoryItem("p2", "poción ", 9999, "suya"), 11)
        assertFailsWith<IllegalArgumentException> { InventoryOps.give(full, "liriel", "pocion", "varn", 1, 12) }
    }

    private fun Campaign.money(id: String) = entries.single { it.id == id }.inventory.money

    @Test
    fun campaignsStartWithGoldSilverCopper() = assertEquals(listOf("Oro", "Plata", "Cobre"), Campaign("x", "x").currencies)

    @Test
    fun renamingACurrencyMovesEveryonesMoney() {
        val c0 = InventoryOps.setMoney(base, "varn", "Oro", 7, 5)
        val c = CurrencyOps.rename(c0, "Oro", "Coronas", 10)
        assertEquals(listOf("Coronas", "Plata", "Cobre"), c.currencies)
        assertEquals(mapOf("Coronas" to 10), c.money("liriel"))
        assertEquals(mapOf("Coronas" to 7), c.money("varn"))
    }

    @Test
    fun currencyNamesAreTrimmedAndNeverRepeated() {
        assertFailsWith<IllegalArgumentException> { CurrencyOps.add(base, " oro ", 10) }
        assertFailsWith<IllegalArgumentException> { CurrencyOps.add(base, "  ", 10) }
        assertFailsWith<IllegalArgumentException> { CurrencyOps.rename(base, "Plata", "ORO", 10) }
        assertEquals(listOf("Oro", "Plata", "Cobre", "Gemas"), CurrencyOps.add(base, " Gemas ", 10).currencies)
    }

    @Test
    fun aCurrencySomeoneHoldsCannotBeRemoved() {
        assertFailsWith<IllegalArgumentException> { CurrencyOps.remove(base, "Oro", 10) }
        assertEquals(listOf("Oro", "Cobre"), CurrencyOps.remove(base, "Plata", 10).currencies)
    }

    @Test
    fun moneyRowsShowCampaignCurrenciesThenLeftovers() {
        val pj = base.entries.single { it.id == "liriel" }.inventory.copy(money = mapOf("Oro" to 10, "Gemas" to 2, "Viejas" to 0))
        assertEquals(listOf("Oro" to 10, "Plata" to 0, "Cobre" to 0, "Gemas" to 2), pj.moneyRows(base))
    }

    @Test
    fun itemEntriesGetAnItemProfile() {
        assertEquals(ItemProfile(), Entry("i", Category.NOTE, "X").withCategory(Category.ITEM).item)
        val (c, id) = InventoryOps.createItemEntry(base, "liriel", "pocion", 10)
        assertEquals(ItemProfile(), c.entries.single { it.id == id }.item)
    }

    @Test
    fun renamingACurrencyToItselfChangesNothing() =
        assertEquals(base.entries, CurrencyOps.rename(base, "Oro", "Oro", 10).entries)

    @Test
    fun renamingIntoAnotherCurrencyIsRejected() {
        assertFailsWith<IllegalArgumentException> { CurrencyOps.rename(base, "Oro", "Plata", 10) }
    }

    @Test
    fun spendingAndReceivingAreLogged() {
        var c = base.copy(sessions = listOf(SessionLog("s1", 1), SessionLog("s3", 3)))
        c = InventoryOps.moveMoney(c, "liriel", "Oro", -4, "Cuerda", 20)
        c = InventoryOps.moveMoney(c, "liriel", "Oro", 7, "", 21)
        val inv = c.entries.single { it.id == "liriel" }.inventory
        assertEquals(13, inv.money["Oro"])
        assertEquals(listOf(7, -4), inv.history("Oro").map { it.delta })
        assertEquals("Cuerda", inv.history("Oro")[1].note)
        assertEquals(3, inv.history("Oro")[0].session)
        assertEquals(20, inv.history("Oro")[1].at)
    }

    @Test
    fun spendingMoreThanThereIsFailsAndZeroChangesNothing() {
        val e = assertFailsWith<IllegalArgumentException> { InventoryOps.moveMoney(base, "liriel", "Oro", -11, "", 10) }
        assertEquals("Liriel solo tiene 10 Oro", e.message)
        assertEquals(base, InventoryOps.moveMoney(base, "liriel", "Oro", 0, "", 10))
    }

    @Test
    fun settingAnExactAmountLogsTheDifference() {
        val c = InventoryOps.setMoneyExact(base, "liriel", "Oro", 4, 10)
        val inv = c.entries.single { it.id == "liriel" }.inventory
        assertEquals(4, inv.money["Oro"])
        assertEquals(-6, inv.history("Oro").single().delta)
        assertEquals("Ajuste", inv.history("Oro").single().note)
        assertNull(inv.history("Oro").single().session)
    }

    @Test
    fun renamingACurrencyRenamesItsHistory() {
        val c = CurrencyOps.rename(InventoryOps.moveMoney(base, "liriel", "Oro", 5, "", 10), "Oro", "Coronas", 11)
        val inv = c.entries.single { it.id == "liriel" }.inventory
        assertEquals(listOf(5), inv.history("Coronas").map { it.delta })
        assertTrue(inv.history("Oro").isEmpty())
    }

    @Test
    fun tradeExchangesItemsAndMoneyAtomically() {
        val withNpcMoney = InventoryOps.setMoney(base, "varn", "Oro", 20, 5)
        val swapped = InventoryOps.trade(
            c = withNpcMoney,
            leftId = "liriel",
            rightId = "varn",
            leftOffer = app.odin.core.TradeOffer(items = mapOf("pocion" to 1), money = mapOf("Oro" to 4)),
            rightOffer = app.odin.core.TradeOffer(money = mapOf("Oro" to 10)),
            now = 30,
        )
        val liriel = swapped.entries.single { it.id == "liriel" }.inventory
        val varn = swapped.entries.single { it.id == "varn" }.inventory
        assertEquals(16, liriel.money["Oro"])
        assertEquals(14, varn.money["Oro"])
        assertEquals(2, liriel.items.single { it.id == "pocion" }.quantity)
        assertEquals(2, varn.items.single { it.id == "p2" }.quantity)

        // Si falta dinero en un lado, se rechaza completo.
        assertFailsWith<IllegalArgumentException> {
            InventoryOps.trade(
                swapped,
                "liriel",
                "varn",
                app.odin.core.TradeOffer(money = mapOf("Oro" to 999)),
                app.odin.core.TradeOffer(),
                31,
            )
        }
    }
}
