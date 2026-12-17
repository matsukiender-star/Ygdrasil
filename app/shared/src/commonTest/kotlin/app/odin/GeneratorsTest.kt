package app.odin

import app.odin.core.CampaignGenerators
import app.odin.core.GeneratorKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class GeneratorsTest {
    @Test
    fun allGeneratorsFillEveryFieldAndBuildValidEntries() {
        for (kind in GeneratorKind.entries) {
            val state = CampaignGenerators.initial(kind) { 42 }
            val fields = CampaignGenerators.fields(kind)
            assertTrue(fields.isNotEmpty(), "$kind debe tener campos")
            for (f in fields) {
                assertTrue(state.values[f.key].orEmpty().isNotBlank(), "$kind.${f.key} vacío")
            }
            val entry = CampaignGenerators.toEntry(state, now = 1000L)
            assertEquals(kind.targetCategory, entry.category)
            assertTrue(entry.name.isNotBlank())
        }
    }

    @Test
    fun pinnedFieldStaysFixedOnRerollAndSingleFieldRollOnlyChangesThatField() {
        val initial = CampaignGenerators.initial(GeneratorKind.TAVERN_SHOP) { 101 }
        val pinned = CampaignGenerators.togglePin(initial, "name")
        val rerolled = CampaignGenerators.roll(pinned, overwrite = true) { 999 }
        assertEquals(initial.values["name"], rerolled.values["name"])
        assertEquals(999, rerolled.seeds["owner"])

        val oneOnly = CampaignGenerators.roll(initial, overwrite = true, only = "rumor") { 777 }
        assertEquals(initial.values["name"], oneOnly.values["name"])
        assertEquals(initial.values["owner"], oneOnly.values["owner"])
        assertEquals(777, oneOnly.seeds["rumor"])
        assertNotEquals(initial.seeds["rumor"], oneOnly.seeds["rumor"])
    }

    @Test
    fun deterministicForSameSeeds() {
        val a = CampaignGenerators.initial(GeneratorKind.LOOT) { 555 }
        val b = CampaignGenerators.initial(GeneratorKind.LOOT) { 555 }
        assertEquals(a.values, b.values)
    }

    @Test
    fun shopGeneratorBuildsVendorInventoryWithPricesAndSecretItem() {
        val shop = CampaignGenerators.initial(GeneratorKind.TAVERN_SHOP) { 123 }
        assertTrue(shop.shopStock.size >= 5, "La tienda debe tener inventario + objeto secreto")
        assertEquals(1, shop.shopStock.count { it.secret })
        assertTrue(shop.shopStock.all { it.price > 0 && it.quantity >= 1 })

        val entry = CampaignGenerators.toEntry(shop, now = 2000L)
        assertEquals(shop.shopStock.size, entry.inventory.items.size)
        assertTrue(entry.inventory.items.any { "Secreto" in it.note })
    }
}
