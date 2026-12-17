package app.odin

import app.odin.core.Ability
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.Inventory
import app.odin.core.InventoryItem
import app.odin.core.InventoryOps
import app.odin.core.PlayerOps
import app.odin.core.Skill
import app.odin.core.Spellcasting
import app.odin.core.Tags
import app.odin.core.Mentions
import app.odin.core.withoutOverridesFor
import app.odin.core.skillTotal
import app.odin.core.ItemBases
import app.odin.core.ItemProfile
import app.odin.core.ItemType
import app.odin.core.MdBlock
import app.odin.core.MarkdownLite
import app.odin.core.PlayerProfile
import app.odin.core.Span
import app.odin.core.StatBlock
import app.odin.core.criticalOf
import app.odin.core.profile
import app.odin.core.saveTotal
import app.odin.core.withCategory
import kotlin.test.Test
import kotlin.test.assertEquals

class EquipmentTest {
    private val arco = ItemProfile(type = ItemType.WEAPON, category = "Armas marciales", range = "150/600", damage = "1d8", damageType = "perforante", price = "50 po", weight = "2 lb", tags = listOf("Munición", "Dos manos"))
    private val llave = Entry("llave", Category.ITEM, "Llave de la marea").withCategory(Category.ITEM).copy(item = ItemProfile(type = ItemType.WONDROUS, description = "Abre la ciudad"))
    private val pj = Entry("pj", Category.PLAYER, "Kael").withCategory(Category.PLAYER).copy(
        stats = StatBlock(abilities = mapOf("str" to 16, "dex" to 12, "con" to 14, "int" to 10, "wis" to 8, "cha" to 10), savingThrows = setOf("str")),
        player = PlayerProfile(saveOverrides = mapOf("dex" to 7)),
        inventory = Inventory(listOf(InventoryItem("r1", "Cuerda", profile = ItemProfile(type = ItemType.GEAR, price = "1 po")), InventoryItem("r2", "Llave", itemEntryId = "llave"))),
    )
    private val c = Campaign("c", "C", entries = listOf(pj, llave))

    @Test
    fun criticalDoublesEveryDie() {
        assertEquals("2d8 + 4", criticalOf("1d8 + 4"))
        assertEquals("4d6+3 cortante", criticalOf("2d6+3 cortante"))
        assertEquals("2d8 + 2d6", criticalOf("1d8 + 1d6"))
        assertEquals("5", criticalOf("5"))
    }

    @Test
    fun linkedRowsUseTheItemEntryProfile() {
        assertEquals("Abre la ciudad", pj.inventory.items[1].profile(c)?.description)
        assertEquals("1 po", pj.inventory.items[0].profile(c)?.price)
    }

    @Test
    fun addingFromABaseCopiesItsDataUnderTheNewName() {
        val x = InventoryOps.addFromBase(c, "pj", "Arco básico", "Arco largo", arco, 10)
        val row = x.entries.single { it.id == "pj" }.inventory.items.last()
        assertEquals("Arco básico", row.name)
        assertEquals("Arco largo", row.baseName)
        assertEquals(arco, row.profile)
    }

    @Test
    fun basesComeFromTheCatalogAndTheCampaignWithoutRepeats() {
        val names = ItemBases.forCampaign(c, listOf("Arco largo" to arco, "Cuerda" to ItemProfile())).map { it.first }
        assertEquals(listOf("Arco largo", "Cuerda", "Llave de la marea"), names)
    }

    @Test
    fun saveTotalsUseProficiencyOrTheImportedValue() {
        assertEquals(5, pj.saveTotal(Ability.STR))   // +3 y competencia +2
        assertEquals(7, pj.saveTotal(Ability.DEX))   // importado
        assertEquals(-1, pj.saveTotal(Ability.WIS))
    }

    @Test
    fun markdownLiteReadsHeadingsBoldAndBullets() {
        val b = MarkdownLite.blocks("**El pueblo**\nEhrind era *verde* y **lejano**.\n\n# Viaje\n* Mochila\n- Cuerda")
        assertEquals(MdBlock.Heading(3, "El pueblo"), b[0])
        assertEquals(MdBlock.Paragraph(listOf(Span("Ehrind era "), Span("verde", italic = true), Span(" y "), Span("lejano", bold = true), Span("."))), b[1])
        assertEquals(MdBlock.Heading(1, "Viaje"), b[2])
        assertEquals(MdBlock.Bullet(listOf(Span("Mochila"))), b[3])
        assertEquals(MdBlock.Bullet(listOf(Span("Cuerda"))), b[4])
    }

    @Test
    fun aNewItemEntryKeepsTheRowDetails() {
        val c0 = InventoryOps.addFromBase(c, "pj", "Arco básico", "Arco largo", arco, 5)
        val rowId = c0.entries.single { it.id == "pj" }.inventory.items.last().id
        val (c1, itemId) = InventoryOps.createItemEntry(c0, "pj", rowId, 10)
        assertEquals("1d8", c1.entries.single { it.id == itemId }.item!!.damage)
        assertEquals("150/600", c1.entries.single { it.id == "pj" }.inventory.items.last().profile(c1)!!.range)
    }

    @Test
    fun pastingSeveralTagsKeepsThemAll() =
        assertEquals(listOf("lobo", "orco", "Gremio"), Tags.addAll(listOf("lobo"), listOf("orco", " gremio", "LOBO", ""), Campaign("x", "x", entries = listOf(Entry("v", Category.CHARACTER, "V", tags = listOf("Gremio"))))))

    @Test
    fun changingAnAbilityDropsTheImportedTotalsThatDependOnIt() {
        val p = PlayerProfile(skillOverrides = mapOf("sigilo" to 9, "percepcion" to 8), saveOverrides = mapOf("dex" to 7, "wis" to 3))
        val q = p.withoutOverridesFor(Ability.DEX)
        assertEquals(mapOf("percepcion" to 8), q.skillOverrides)
        assertEquals(mapOf("wis" to 3), q.saveOverrides)
        val all = p.withoutOverridesFor(null)
        assertEquals(emptyMap(), all.skillOverrides); assertEquals(emptyMap(), all.saveOverrides)
    }

    @Test
    fun recoveringASlotWorksEvenIfTheMaximumWentDown() {
        val pj2 = pj.copy(player = pj.player!!.copy(spellcasting = Spellcasting(slots = mapOf(1 to 2), used = mapOf(1 to 4))))
        val x = PlayerOps.restoreSlot(c.copy(entries = listOf(pj2, llave)), "pj", 1, 10)
        assertEquals(1, x.entries.single { it.id == "pj" }.player!!.spellcasting!!.used[1])
    }

    @Test
    fun aMoveThatChangesNothingIsNotLogged() {
        val full = InventoryOps.moveMoney(c, "pj", "Oro", 9_999_999, "", 10)
        assertEquals(full, InventoryOps.moveMoney(full, "pj", "Oro", 5, "", 11))
    }

    @Test
    fun completingAtTheEndAddsASpaceAndAValidCursor() {
        val (text, cursor) = Mentions.complete("Hola @Va", 8, "Varn")
        assertEquals("Hola @[Varn] ", text)
        assertEquals(text.length, cursor)
    }
}
